package com.example.labfips.navigation

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.remember
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.window.DialogProperties
import com.example.labfips.ui.AyudaScreen
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.labfips.ui.ConfirmarScreen
import com.example.labfips.ui.DescribirDanioScreen
import com.example.labfips.ui.DetalleSeguimientoScreen
import com.example.labfips.ui.EncargadoDashboardScreen
import com.example.labfips.ui.GestionReporteScreen
import com.example.labfips.ui.HistorialScreen
import com.example.labfips.ui.InicioScreen
import com.example.labfips.ui.InicioUsuarioScreen
import com.example.labfips.ui.ListaReportesScreen
import com.example.labfips.ui.ReportarEquipoScreen
import com.example.labfips.ui.ReporteEncargado
import com.example.labfips.ui.ReporteEnviadoDialog
import com.example.labfips.ui.ReporteEstudiante
import com.example.labfips.ui.TipoDanio
import com.example.labfips.ui.guardarFotoReporte
import com.example.labfips.ui.reportesEstudianteMock
import com.example.labfips.ui.reportesMock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private object Rutas {
    const val INICIO = "inicio"
    const val INICIO_USUARIO = "inicio_usuario"
    const val ESCANEAR = "escanear"
    const val DETALLAR = "detallar"
    const val CONFIRMAR = "confirmar"

    // Integrante 2
    const val HISTORIAL = "historial"
    const val DETALLE = "detalle/{id}"

    // Integrante 3
    const val ENCARGADO = "encargado"
    const val LISTA_REPORTES = "lista_reportes"

    // Integrante 4
    const val GESTION = "gestion/{id}"
}

/** Genera un ticket que no exista todavía en ninguna de las dos listas. */
private fun generarTicket(): String {
    var nuevo: String
    do {
        nuevo = "#TI-${(1000..9999).random()}"
    } while (
        reportesMock.any { it.ticket == nuevo } ||
        reportesEstudianteMock.any { it.ticket == nuevo }
    )
    return nuevo
}

@Composable
fun AppNavigation() {
    val nav = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var codigo by rememberSaveable { mutableStateOf("") }
    var lab by rememberSaveable { mutableStateOf("") }
    var fecha by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var hora by rememberSaveable { mutableStateOf<LocalTime?>(null) }
    var tiposNombres by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val tipos = tiposNombres.mapNotNull { nombre -> TipoDanio.entries.find { it.name == nombre } }.toSet()
    var descripcion by rememberSaveable { mutableStateOf("") }
    var fotoUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    var mostrarConfirmacion by rememberSaveable { mutableStateOf(false) }
    var mostrarExito by rememberSaveable { mutableStateOf(false) }
    var ticket by rememberSaveable { mutableStateOf("") }

    // enviando: mientras se copia la foto (evita enviar dos veces)
    // fotoEnviada: si la foto realmente se guardó con el reporte
    var enviando by remember { mutableStateOf(false) }
    var fotoEnviada by rememberSaveable { mutableStateOf(false) }

    var errorEnvio by remember { mutableStateOf<String?>(null) }
    var editandoId by rememberSaveable { mutableStateOf<String?>(null) }
    var mostrarResumen by rememberSaveable { mutableStateOf(false) }

    fun limpiarReporte() {
        editandoId = null
        errorEnvio = null
        mostrarResumen = false
        codigo = ""
        lab = ""
        fecha = null
        hora = null
        tiposNombres = arrayListOf()
        descripcion = ""
        fotoUri = null
        ticket = ""
        mostrarConfirmacion = false
        mostrarExito = false
        enviando = false
        fotoEnviada = false
    }

    /**
     * Guarda el reporte recién enviado en las dos listas compartidas:
     * aparece en el Historial del estudiante y en la Lista del encargado, como "Pendiente".
     * [rutaFoto] es la copia de la foto guardada dentro de la app (o null si no hay foto).
     */
    fun registrarReporte(id: String, nuevoTicket: String, rutaFoto: String?) {
        val fechaTexto = (fecha ?: LocalDate.now()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        val horaTexto = (hora ?: LocalTime.now()).format(DateTimeFormatter.ofPattern("HH:mm"))
        val tiposTexto = tipos.joinToString(", ") { it.etiqueta }
        val descripcionTexto = descripcion.trim().ifEmpty { "Sin descripción adicional." }

        reportesEstudianteMock.add(
            0,
            ReporteEstudiante(
                id = id,
                ticket = nuevoTicket,
                codigoEquipo = codigo,
                laboratorio = lab,
                fecha = fechaTexto,
                hora = horaTexto,
                tipoDanio = tiposTexto,
                descripcion = descripcionTexto,
                estado = "Pendiente",
                pasoActual = 1,
                fotoUri = rutaFoto
            )
        )
        reportesMock.add(
            0,
            ReporteEncargado(
                id = id,
                ticket = nuevoTicket,
                codigoEquipo = codigo,
                laboratorio = lab,
                fecha = fechaTexto,
                descripcion = descripcionTexto,
                estado = "Pendiente",
                fotoUri = rutaFoto
            )
        )
    }

    fun enviar() {
        if (enviando) return
        val idEdicion = editandoId
        val anterior = reportesEstudianteMock.find { it.id == idEdicion }
        if (idEdicion != null && anterior?.estado != "Pendiente") {
            errorEnvio = "El reporte ya no está pendiente y no puede editarse."
            return
        }
        enviando = true
        errorEnvio = null
        val id = idEdicion ?: java.util.UUID.randomUUID().toString()
        val nuevoTicket = anterior?.ticket ?: generarTicket()
        val origen = fotoUri
        scope.launch {
            try {
                val ruta = if (origen != null && origen.toString() == anterior?.fotoUri) {
                    anterior?.fotoUri
                } else if (origen != null) {
                    withContext(Dispatchers.IO) {
                        guardarFotoReporte(context, origen, java.util.UUID.randomUUID().toString())
                    }
                } else null
                if (origen != null && ruta == null) {
                    errorEnvio = "No se pudo guardar la fotografía. Reintenta o vuelve para elegir otra imagen."
                    return@launch
                }
                if (idEdicion == null) {
                    registrarReporte(id, nuevoTicket, ruta)
                } else {
                    val i = reportesEstudianteMock.indexOfFirst { it.id == id && it.estado == "Pendiente" }
                    val j = reportesMock.indexOfFirst { it.id == id && it.estado == "Pendiente" }
                    if (i < 0 || j < 0) {
                        errorEnvio = "El reporte ya no está pendiente."
                        return@launch
                    }
                    val texto = descripcion.trim().ifEmpty { "Sin descripción adicional." }
                    reportesEstudianteMock[i] = reportesEstudianteMock[i].copy(
                        tipoDanio = tipos.joinToString(", ") { it.etiqueta }, descripcion = texto, fotoUri = ruta)
                    reportesMock[j] = reportesMock[j].copy(descripcion = texto, fotoUri = ruta)
                }
                ticket = nuevoTicket
                fotoEnviada = ruta != null
                mostrarExito = true
            } finally {
                enviando = false
            }
        }
    }

    fun puedeNavegar() =
        nav.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED

    fun irA(ruta: String) {
        if (puedeNavegar()) nav.navigate(ruta)
    }

    fun volver() {
        if (puedeNavegar()) nav.popBackStack()
    }

    NavHost(navController = nav, startDestination = Rutas.INICIO) {
        composable(Rutas.INICIO) {
            InicioScreen(
                onEstudiante = { irA(Rutas.INICIO_USUARIO) },
                onEncargado = { irA(Rutas.ENCARGADO) }
            )
        }

        composable(Rutas.INICIO_USUARIO) {
            InicioUsuarioScreen(
                onNuevoReporte = {
                    limpiarReporte()
                    irA(Rutas.ESCANEAR)
                },
                onMisReportes = { irA(Rutas.HISTORIAL) },
                onAyuda = { irA("ayuda") },
                onSalir = {
                    if (puedeNavegar()) {
                        nav.navigate(Rutas.INICIO) {
                            popUpTo(Rutas.INICIO) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable("ayuda") { AyudaScreen(onAtras = { volver() }) }

        composable(Rutas.ESCANEAR) {
            ReportarEquipoScreen(
                onScan = { c, l, f, h ->
                    codigo = c.trim()
                    lab = l
                    fecha = f
                    hora = h
                    irA(Rutas.DETALLAR)
                }
            )
        }

        composable(Rutas.DETALLAR) {
            DescribirDanioScreen(
                codigoEquipo = codigo,
                tiposSeleccionados = tipos,
                descripcion = descripcion,
                fotoUri = fotoUri,
                onTipoToggle = { t -> tiposNombres = ArrayList((if (t in tipos) tipos - t else tipos + t).map { it.name }) },
                onDescripcionChange = { descripcion = it },
                onFotoChange = { fotoUri = it },
                onAtras = { volver() },
                onContinuar = { mostrarResumen = true },
                textoAccion = if (editandoId == null) "Revisar y enviar" else "Revisar cambios",
                modifier = Modifier
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            )
            BackHandler(enabled = enviando || mostrarExito) { }
            if (mostrarResumen && !enviando && !mostrarExito && errorEnvio == null) {
                AlertDialog(
                    onDismissRequest = { mostrarResumen = false },
                    title = { Text(if (editandoId == null) "Confirmar reporte" else "Confirmar cambios") },
                    text = { Text("Equipo: $codigo\nLaboratorio: $lab\nDaño: ${tipos.joinToString(", ") { it.etiqueta }}\nDescripción: ${descripcion.ifBlank { "Sin descripción adicional." }}\nFoto: ${if (fotoUri != null) "Adjunta" else "Sin foto"}", modifier = Modifier.verticalScroll(rememberScrollState())) },
                    confirmButton = { TextButton(onClick = { mostrarResumen = false; enviar() }) { Text("Confirmar") } },
                    dismissButton = { TextButton(onClick = { mostrarResumen = false }) { Text("Revisar") } }
                )
            }
            if (enviando) {
                AlertDialog(onDismissRequest = {}, title = { Text("Guardando reporte…") },
                    text = { Column { CircularProgressIndicator(); Text(if (fotoUri != null) "Guardando fotografía…" else "Registrando datos…") } },
                    confirmButton = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false))
            }
            errorEnvio?.let { mensaje ->
                AlertDialog(onDismissRequest = { errorEnvio = null }, title = { Text("No se pudo guardar") },
                    text = { Text(mensaje) },
                    confirmButton = { TextButton(onClick = { errorEnvio = null; enviar() }) { Text("Reintentar") } },
                    dismissButton = { TextButton(onClick = { errorEnvio = null }) { Text("Volver al formulario") } })
            }
            if (mostrarExito) {
                if (editandoId != null) {
                    AlertDialog(onDismissRequest = {}, title = { Text("Cambios guardados") },
                        text = { Text("El reporte se actualizó correctamente.") },
                        confirmButton = { TextButton(onClick = { limpiarReporte(); nav.popBackStack() }) { Text("Listo") } })
                } else {
                    ReporteEnviadoDialog(ticket = ticket, conFoto = fotoEnviada, onListo = {
                        limpiarReporte()
                        nav.navigate(Rutas.HISTORIAL) { popUpTo(Rutas.INICIO_USUARIO) }
                    })
                }
            }
        }

        // La confirmación se presenta como diálogo en la pantalla de descripción.
        // INTEGRANTE 2
        composable(Rutas.HISTORIAL) {
            HistorialScreen(
                onAtras = { volver() },
                onReporteClick = { id -> irA("detalle/$id") }
            )
        }

        composable(
            route = Rutas.DETALLE,
            arguments = listOf(navArgument("id") { type = NavType.StringType })
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getString("id") ?: "1"
            DetalleSeguimientoScreen(
                reporteId = id,
                onAtras = { volver() },
                onEditar = {
                    val r = reportesEstudianteMock.find { it.id == id && it.estado == "Pendiente" }
                    if (r != null) {
                        limpiarReporte()
                        editandoId = r.id
                        codigo = r.codigoEquipo
                        lab = r.laboratorio
                        tiposNombres = ArrayList(TipoDanio.entries.filter { it.etiqueta in r.tipoDanio.split(", ") || (it == TipoDanio.RED && r.tipoDanio.contains("Red", ignoreCase = true)) }.map { it.name })
                        descripcion = r.descripcion.takeUnless { it == "Sin descripción adicional." } ?: ""
                        fotoUri = r.fotoUri?.let { Uri.parse(it) }
                        irA(Rutas.DETALLAR)
                    }
                }
            )
        }

        // INTEGRANTE 3
        composable(Rutas.ENCARGADO) {
            EncargadoDashboardScreen(
                onVerReportes = { irA(Rutas.LISTA_REPORTES) },
                onVolver = { volver() }
            )
        }

        composable(Rutas.LISTA_REPORTES) {
            ListaReportesScreen(
                onAtras = { volver() },
                onReporteClick = { id -> irA("gestion/$id") }
            )
        }

        // INTEGRANTE 4
        composable(
            route = Rutas.GESTION,
            arguments = listOf(navArgument("id") { type = NavType.StringType })
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getString("id") ?: ""
            GestionReporteScreen(
                reporteId = id,
                onAtras = { volver() },
                onGuardado = { volver() }
            )
        }
    }
}