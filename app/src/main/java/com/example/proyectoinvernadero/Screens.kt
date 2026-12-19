package com.example.proyectoinvernadero

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Muestra las lecturas y el estado de los equipos.
@Composable
fun InicioScreen(
    deviceName: String,
    isConnected: Boolean,
    temperatura: String,
    humedad: Int,
    ventiladorOn: Boolean,
    bombaOn: Boolean,
    onBluetoothClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        ScreenHeader(
            tag = "PANEL DE CONTROL",
            title = "Control ambiental",
            subtitle = "Gestiona tu Arduino por Bluetooth."
        )

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onBluetoothClick() },
            shape = RoundedCornerShape(20.dp),
            color = NavyDark
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "DISPOSITIVO VINCULADO",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = deviceName,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = NavyLight
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isConnected) Color(0xFF60A5FA) else Color(0xFF94A3B8))
                            )
                            Text(
                                text = if (isConnected) "Bluetooth conectado" else "Tocar para conectar",
                                color = Color(0xFFE2E8F0),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(NavyLight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bluetooth,
                        contentDescription = "Bluetooth",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Lecturas actuales",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            StatusPill(text = "Sensor Arduino", isActive = isConnected)
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SensorCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Outlined.Thermostat,
                label = "Temperatura",
                value = temperatura,
                unit = "°C"
            )
            SensorCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Outlined.WaterDrop,
                label = "Humedad",
                value = if (humedad < 0) "--" else humedad.toString(),
                unit = "%"
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Estado de los equipos",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = CardWhite,
            border = BorderStroke(1.dp, BorderSubtle)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                EquipmentStatusRow(
                    icon = Icons.Rounded.Air,
                    name = "Ventilador",
                    statusText = if (ventiladorOn) "Encendido" else "Apagado",
                    isActive = ventiladorOn
                )
                HorizontalDivider(color = BorderSubtle, thickness = 1.dp)
                EquipmentStatusRow(
                    icon = Icons.Outlined.WaterDrop,
                    name = "Bomba de agua",
                    statusText = if (bombaOn) "Encendida" else "Apagada",
                    isActive = bombaOn
                )
            }
        }
    }
}

// Permite configurar el modo automático y sus umbrales.
@Composable
fun AutomaticoScreen(
    modoAutomatico: Boolean,
    tempUmbral: Int,
    humedadUmbral: Int,
    onToggleAuto: (Boolean) -> Unit,
    onTempUmbralChange: (Int) -> Unit,
    onHumedadUmbralChange: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        ScreenHeader(
            tag = "CONTROL AMBIENTAL",
            title = "Automatización",
            subtitle = null
        )

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = CardWhite,
            border = BorderStroke(1.dp, Color(0xFF94A3B8))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Modo automático",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Usa los umbrales para activar los equipos.",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = modoAutomatico,
                        onCheckedChange = onToggleAuto,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = BlueAccent,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFF94A3B8),
                            uncheckedBorderColor = Color.Transparent
                        )
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Umbrales de activación",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThresholdDropdown(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.Thermostat,
                        title = "Temperatura",
                        subtitle = "Ventilador",
                        selectedValue = tempUmbral,
                        unit = "°C",
                        options = (20..40).toList(),
                        onValueSelected = onTempUmbralChange
                    )

                    ThresholdDropdown(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.WaterDrop,
                        title = "Humedad",
                        subtitle = "Bomba de agua",
                        selectedValue = humedadUmbral,
                        unit = "%",
                        options = listOf(15, 20, 25, 30, 35, 40, 45, 50, 60, 70),
                        onValueSelected = onHumedadUmbralChange
                    )
                }
            }
        }
    }
}

// Presenta los controles manuales de los actuadores.
@Composable
fun ManualScreen(
    modoAutomatico: Boolean,
    ventiladorOn: Boolean,
    bombaOn: Boolean,
    onToggleVentilador: () -> Unit,
    onToggleBomba: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        ScreenHeader(
            tag = "CONTROL AMBIENTAL",
            title = "Control manual",
            subtitle = "Gestiona el ventilador y la bomba de agua."
        )

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = NavyDark
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NavyLight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = if (!modoAutomatico) "Modo manual activo" else "Modo automático en curso",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (!modoAutomatico)
                            "El modo automático está desactivado."
                        else
                            "Al activar un equipo pasará a modo manual.",
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Equipos",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Text(
            text = "Enciende o apaga cada equipo por separado.",
            fontSize = 13.sp,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(14.dp))

        ManualEquipmentCard(
            icon = Icons.Rounded.Air,
            title = "Ventilador",
            statusText = if (ventiladorOn) "Encendido" else "Apagado",
            isChecked = ventiladorOn,
            onToggle = { onToggleVentilador() }
        )

        Spacer(modifier = Modifier.height(12.dp))

        ManualEquipmentCard(
            icon = Icons.Outlined.WaterDrop,
            title = "Bomba de agua",
            statusText = if (bombaOn) "Encendida" else "Apagada",
            isChecked = bombaOn,
            onToggle = { onToggleBomba() }
        )
    }
}
