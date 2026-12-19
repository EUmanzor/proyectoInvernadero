package com.example.proyectoinvernadero

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

private class Accounts(context: Context) {
    private val p = context.getSharedPreferences("accounts", Context.MODE_PRIVATE)
    private val key: SecretKey by lazy {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey("proyectoinvernadero-auth", null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder("proyectoinvernadero-auth", KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY).build()); generateKey()
        }
    }
    private fun digest(password: String, salt: ByteArray): ByteArray {
        // Deriva un verificador de contraseña protegido por Android Keystore.
        val spec = javax.crypto.spec.PBEKeySpec(password.toCharArray(), salt, 210000, 256)
        val derived = try { javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded } finally { spec.clearPassword() }
        return Mac.getInstance("HmacSHA256").run { init(key); doFinal(derived) }
    }
    private fun enc(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun dec(s: String) = Base64.decode(s, Base64.NO_WRAP)
    fun exists(role: String) = p.contains("hash_$role")
    // Guarda el verificador y restablece los intentos de la cuenta.
    fun save(role: String, password: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        check(p.edit().putString("salt_$role", enc(salt)).putString("hash_$role", enc(digest(password,salt))).putInt("fails_$role",0).commit())
    }
    fun locked(role: String) = p.getInt("fails_$role",0) >= 3
    // Comprueba la clave y persiste los intentos fallidos.
    fun verify(role: String, password: String): Boolean {
        if (!exists(role) || locked(role)) return false
        val ok = MessageDigest.isEqual(dec(p.getString("hash_$role", "")!!), digest(password,dec(p.getString("salt_$role", "")!!)))
        check(p.edit().putInt("fails_$role",if(ok) 0 else p.getInt("fails_$role",0)+1).commit()); return ok
    }
}

@Composable
fun SecurityGate() {
    val context = LocalContext.current
    val accounts = remember { Accounts(context) }
    var session by remember { mutableStateOf<String?>(null) }
    var role by remember { mutableStateOf("admin") }
    var password by remember { mutableStateOf("") }
    var recovery by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var setup by remember { mutableStateOf(!accounts.exists("admin")) }
    var manage by remember { mutableStateOf(false) }
    var recover by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Ejecuta la autenticación fuera del hilo de interfaz.
    fun runAuth(action: () -> String) {
        busy = true
        scope.launch {
            message = try { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { action() } } catch (_: Exception) { "Error de almacenamiento seguro" }
            password = ""; recovery = ""; busy = false
        }
    }
    if (session != null && !manage) {
        Column {
            if (session == "admin") TextButton(onClick = { manage = true }) { Text("Administrar acceso") }
            ControlAmbientalApp(session == "admin") { session = null; message = "" }
        }
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (setup) "Configurar administrador" else if (manage) "Crear o desbloquear operador" else if (recover) "Recuperar administrador" else "Acceso seguro", style = MaterialTheme.typography.headlineSmall)
        if (!setup && !manage && !recover) Row { TextButton(onClick = { role = "admin" }) { Text(if(role=="admin") "✓ Administrador" else "Administrador") }; TextButton(onClick = { role = "operator" }) { Text(if(role=="operator") "✓ Operador" else "Operador") } }
        OutlinedTextField(password, { password = it }, label = { Text(if(setup || manage || recover) "Nueva clave (mín. 12 caracteres)" else "Contraseña") }, visualTransformation = PasswordVisualTransformation(), enabled = !busy, singleLine = true)
        if (setup || recover) OutlinedTextField(recovery, { recovery = it }, label = { Text("Clave de recuperación independiente") }, visualTransformation = PasswordVisualTransformation(), enabled = !busy)
        Button(enabled = !busy, onClick = {
            val pw = password; val rc = recovery; val r = role
            if ((setup || manage || recover) && pw.length < 12) { message = "Mínimo 12 caracteres"; return@Button }
            if (setup && (rc.length < 16 || rc == pw)) { message = "Recuperación: mínimo 16 caracteres y distinta de la clave"; return@Button }
            runAuth {
                when {
                    setup -> { accounts.save("recovery",rc); accounts.save("admin",pw); setup = false; "Administrador creado" }
                    manage -> { accounts.save("operator",pw); "Operador creado o desbloqueado" }
                    recover -> if (accounts.verify("recovery",rc)) { accounts.save("admin",pw); "Administrador recuperado" } else "Recuperación inválida o bloqueada"
                    accounts.verify(r,pw) -> { session = r; "" }
                    accounts.locked(r) -> "Cuenta bloqueada. Solicite recuperación o desbloqueo administrativo."
                    else -> "Credenciales inválidas"
                }
            }
        }) { Text(if(setup || manage || recover) "Guardar" else "Ingresar") }
        Text(message)
        if (!setup && !manage) TextButton(enabled = !busy,onClick = { recover = !recover; message = "" }) { Text(if(recover) "Volver" else "Recuperar administrador") }
        if (manage) TextButton(enabled = !busy,onClick = { manage = false }) { Text("Volver al panel") }
    }
}
