package com.example.labfips.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun AyudaScreen(onAtras: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Color(0xFFEFF4F9)).statusBarsPadding()
        .navigationBarsPadding().padding(16.dp)) {
        TextButton(onClick = onAtras) { Text("‹ Volver") }
        Text("Ayuda de LabFIPS", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF0B3C91))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val preguntas = listOf(
                "¿Cómo reporto un equipo?" to "Escanea el código o escríbelo, selecciona el daño y revisa el resumen antes de enviar.",
                "¿Qué códigos puedo usar?" to "Inventario de demostración: 202411030001, 202411030008, 202411030014 y 202411030027.",
                "¿Qué hago si falla la cámara?" to "Activa el permiso de cámara en Ajustes o escribe el código manualmente.",
                "¿Qué hago si falla la foto?" to "Reintenta el guardado o vuelve al formulario para elegir otra fotografía.",
                "¿Cómo corrijo un reporte?" to "En Mis reportes, abre un reporte pendiente y pulsa Editar reporte."
            )
            preguntas.forEach { (pregunta, respuesta) ->
                Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(pregunta, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(respuesta)
                    }
                }
            }
        }
    }
}
