package com.example.proyectoinvernadero

object Protocol {
    data class Frame(val temperature: String, val humidity: Int, val fan: Boolean, val pump: Boolean, val auto: Boolean, val tempLimit: Int, val humidityLimit: Int)
    // Calcula el XOR compartido con Arduino.
    fun checksum(s: String): Int = s.fold(0) { a, c -> a xor c.code }
    fun encode(s: String) = "$s*${checksum(s).toString(16).uppercase().padStart(2,'0')}\n"
    // Valida la trama y convierte sus campos en datos del panel.
    fun parse(line: String): Frame? {
        val parts = line.trim().split('*')
        if (parts.size != 2 || parts[1].toIntOrNull(16) != checksum(parts[0])) return null
        val fields = parts[0].split(';').map { it.split(':') }
        if (fields.size != 7 || fields.any { it.size != 2 }) return null
        val m = fields.associate { it[0] to it[1] }
        val t = m["TEMP"] ?: return null
        if (t != "NA" && (t.toDoubleOrNull()?.let { it.isFinite() && it in -40.0..80.0 } != true)) return null
        val h = m["HUM"]?.toIntOrNull()?.takeIf { it in 0..100 } ?: return null
        fun bit(k: String): Boolean? = when(m[k]) { "0" -> false; "1" -> true; else -> null }
        return Frame(if(t == "NA") "--" else t, h, bit("VENT") ?: return null, bit("BOMB") ?: return null, bit("AUTO") ?: return null, m["TL"]?.toIntOrNull()?.takeIf { it in 20..40 } ?: return null, m["HL"]?.toIntOrNull()?.takeIf { it in 0..100 } ?: return null)
    }
}
