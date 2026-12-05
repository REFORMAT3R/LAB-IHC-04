package com.example.labfips.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview as CameraXPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

// ---------- Regla del código de equipo ----------
private const val LONGITUD_CODIGO = 12
private val FORMATO_CODIGO_EQUIPO = Regex("^\\d{$LONGITUD_CODIGO}$")

/** El código de un equipo son exactamente 12 dígitos. */
fun esCodigoValido(codigo: String): Boolean = FORMATO_CODIGO_EQUIPO.matches(codigo.trim())

/** Devuelve el texto del error del código, o null si está bien. */
private fun errorDeCodigo(codigo: String): String? = when {
    codigo.isBlank() ->
        "Ingresa o escanea el código del equipo"
    codigo.length < LONGITUD_CODIGO ->
        "El código debe tener $LONGITUD_CODIGO dígitos (te faltan ${LONGITUD_CODIGO - codigo.length})"
    !esCodigoValido(codigo) ->
        "El código solo puede contener números"
    InventarioEquipos.laboratorio(codigo) == null ->
        "Equipo no registrado. Verifica el código e inténtalo nuevamente."
    else -> null
}

/** Hora actual del celular, sin segundos. */
private fun horaActual(): LocalTime = LocalTime.now().withSecond(0).withNano(0)

// ---------- Colores (privados de este archivo) ----------
private val Blue = Color(0xFF0A3D91)
private val BlueLight = Color(0xFF1D5BCB)
private val Background = Color(0xFFF3F5FA)
private val TextDark = Color(0xFF0F1B3D)
private val TextGray = Color(0xFF6B7280)
private val LabelGray = Color(0xFF8A94A8)
private val Border = Color(0xFFE1E6F0)
private val Amber = Color(0xFFF5A623)
private val ScanTop = Color(0xFF0E1B33)
private val ScanBottom = Color(0xFF173058)
private val CampoBloqueado = Color(0xFFEEF1F7)

// ---------- Pantalla 1: Escanear ----------
@Composable
fun ReportarEquipoScreen(
    onScan: (codigo: String, lab: String, fecha: LocalDate, hora: LocalTime) -> Unit = { _, _, _, _ -> }
) {
    val context = LocalContext.current

    var codigo by rememberSaveable { mutableStateOf("") }
    var lab by rememberSaveable { mutableStateOf("Lab. Computación IV") }
    var fecha by remember { mutableStateOf(LocalDate.now()) }
    var hora by remember { mutableStateOf(horaActual()) }
    var escaneando by remember { mutableStateOf(false) }

    // Indicadores de error / éxito (se muestran debajo de cada recuadro)
    var errorCodigo by remember { mutableStateOf<String?>(null) }
    var errorCamara by remember { mutableStateOf<String?>(null) }
    var codigoEscaneado by remember { mutableStateOf(false) }

    // Fecha y hora se mantienen siempre al día (no se pueden editar)
    LaunchedEffect(Unit) {
        while (true) {
            fecha = LocalDate.now()
            hora = horaActual()
            delay(1000)
        }
    }

    // Permiso de cámara
    val permisoCamara = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (concedido) {
            errorCamara = null
            escaneando = true
        } else {
            errorCamara = "Sin permiso de cámara. Actívalo en Ajustes > Aplicaciones > Permisos, o escribe el código a mano."
        }
    }

    // Texto e ícono del botón principal según el estado
    val (textoBoton, iconoBoton) = when {
        escaneando -> "Detener cámara" to Icons.Outlined.Close
        codigo.isNotBlank() -> "Continuar" to Icons.AutoMirrored.Filled.ArrowForward
        else -> "Escanear código" to Icons.Outlined.QrCodeScanner
    }

    Scaffold(
        containerColor = Background,
        topBar = {
            Box(Modifier.background(Color.White).statusBarsPadding()) {
                EncabezadoPaso(titulo = "Reportar equipo", pasoActual = 0)
            }
        },
        bottomBar = {
            BottomAction(
                texto = textoBoton,
                icono = iconoBoton,
                onClick = {
                    when {
                        escaneando -> {
                            escaneando = false
                            errorCamara = null
                        }

                        codigo.isNotBlank() -> {
                            val error = errorDeCodigo(codigo)
                            if (error != null) {
                                errorCodigo = error
                            } else {
                                // Fecha y hora se toman en el momento exacto en que se continúa
                                onScan(codigo, InventarioEquipos.laboratorio(codigo)!!, LocalDate.now(), horaActual())
                            }
                        }

                        !context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) -> {
                            errorCamara = "Este dispositivo no tiene cámara. Escribe el código a mano."
                        }

                        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED -> {
                            errorCamara = null
                            errorCodigo = null
                            escaneando = true
                        }

                        else -> permisoCamara.launch(Manifest.permission.CAMERA)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Apunta la cámara al código QR o de barras pegado al equipo para identificarlo.",
                color = TextGray, fontSize = 15.sp, lineHeight = 22.sp
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ScannerPreview(
                    escaneando = escaneando,
                    conError = errorCamara != null,
                    onCodigo = { valor ->
                        codigo = valor
                        escaneando = false
                        errorCodigo = null
                        errorCamara = null
                        codigoEscaneado = true
                        val error = errorDeCodigo(valor)
                        errorCodigo = error
                        if (error == null) {
                            lab = InventarioEquipos.laboratorio(valor)!!
                            onScan(valor, lab, LocalDate.now(), horaActual())
                        }
                    },
                    onNoValido = {
                        errorCamara = "Se leyó un código que no es válido: debe tener $LONGITUD_CODIGO dígitos. Apunta al código del equipo."
                    },
                    onErrorCamara = {
                        escaneando = false
                        errorCamara = "No se pudo iniciar la cámara. Escribe el código a mano."
                    }
                )
                MensajeError(errorCamara)
            }

            ManualDivider()

            OutlinedTextField(
                value = codigo,
                onValueChange = { nuevo ->
                    val digitos = nuevo.filter(Char::isDigit)
                    errorCodigo = when {
                        digitos.length != nuevo.length -> "Solo se permiten números, sin letras ni símbolos"
                        digitos.length > LONGITUD_CODIGO -> "El código tiene como máximo $LONGITUD_CODIGO dígitos"
                        else -> null
                    }
                    codigoEscaneado = false
                    codigo = digitos.take(LONGITUD_CODIGO)
                    InventarioEquipos.laboratorio(codigo)?.let { lab = it }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = errorCodigo != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(20.dp),
                placeholder = { Text("Ej: 202411030001", color = Color(0xFF9CA3AF)) },
                leadingIcon = { Icon(Icons.Outlined.ViewWeek, null, tint = Color(0xFF9CA3AF)) },
                trailingIcon = {
                    if (codigo.isNotEmpty()) {
                        IconButton(onClick = {
                            codigo = ""
                            errorCodigo = null
                            codigoEscaneado = false
                        }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Borrar código", tint = TextGray)
                        }
                    }
                },
                supportingText = {
                    val error = errorCodigo
                    when {
                        error != null -> Text(error, color = ColorError)
                        codigoEscaneado -> Text("✓ Código detectado correctamente", color = ColorExito)
                        else -> Text(
                            "El código tiene $LONGITUD_CODIGO dígitos y está pegado al monitor o al CPU del equipo.",
                            color = LabelGray
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    errorContainerColor = Color.White,
                    unfocusedBorderColor = Border,
                    focusedBorderColor = Blue,
                    errorBorderColor = ColorError
                )
            )

            Text(
                "DATOS DEL REPORTE",
                color = LabelGray, fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp
            )

            FieldLabel("Laboratorio")
            FieldBox(text = InventarioEquipos.laboratorio(codigo) ?: "Se identifica con el código")

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FieldLabel("Fecha")
                    // Sin onClick: la fecha es automática y no se puede cambiar
                    FieldBox(
                        text = fecha.format(DateTimeFormatter.ofPattern("dd / MM / yyyy")),
                        trailingIcon = Icons.Outlined.CalendarToday
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FieldLabel("Hora")
                    // Sin onClick: la hora es automática y no se puede cambiar
                    FieldBox(
                        text = hora.format(DateTimeFormatter.ofPattern("HH : mm")),
                        trailingIcon = Icons.Outlined.Schedule
                    )
                }
            }
            Text(
                "La fecha y la hora se registran automáticamente.",
                color = LabelGray, fontSize = 12.sp
            )
        }
    }
}

// ---------- Visor del escáner (cámara real) ----------
@Composable
private fun ScannerPreview(
    escaneando: Boolean,
    conError: Boolean,
    onCodigo: (String) -> Unit,
    onNoValido: () -> Unit,
    onErrorCamara: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(144.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(ScanTop, ScanBottom)))
            .then(
                if (conError) Modifier.border(2.dp, ColorError, RoundedCornerShape(24.dp))
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        // Cámara (solo cuando se está escaneando)
        if (escaneando) {
            CamaraEscaner(
                modifier = Modifier.matchParentSize(),
                onCodigo = onCodigo,
                onNoValido = onNoValido,
                onError = onErrorCamara
            )
        }

        // Marco y cuadrícula
        Canvas(Modifier.matchParentSize()) {
            if (!escaneando) {
                val step = 22.dp.toPx()
                val gridColor = Color.White.copy(alpha = 0.05f)
                var x = 0f
                while (x < size.width) { drawLine(gridColor, Offset(x, 0f), Offset(x, size.height)); x += step }
                var y = 0f
                while (y < size.height) { drawLine(gridColor, Offset(0f, y), Offset(size.width, y)); y += step }
            }

            val fw = 175.dp.toPx()
            val fh = 125.dp.toPx()
            val l = (size.width - fw) / 2
            val t = (size.height - fh) / 2
            val r = l + fw
            val b = t + fh
            val len = 28.dp.toPx()
            val rad = 10.dp.toPx()
            val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)

            fun corner(build: Path.() -> Unit) = drawPath(Path().apply(build), Amber, style = stroke)

            corner { moveTo(l, t + len); lineTo(l, t + rad); quadraticTo(l, t, l + rad, t); lineTo(l + len, t) }
            corner { moveTo(r - len, t); lineTo(r - rad, t); quadraticTo(r, t, r, t + rad); lineTo(r, t + len) }
            corner { moveTo(l, b - len); lineTo(l, b - rad); quadraticTo(l, b, l + rad, b); lineTo(l + len, b) }
            corner { moveTo(r - len, b); lineTo(r - rad, b); quadraticTo(r, b, r, b - rad); lineTo(r, b - len) }
        }

        if (!escaneando) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.QrCode2, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(6.dp))
                Text("Centra el código aquí", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
            }
        }
    }
}

/** Cámara trasera + lectura de QR / códigos de barras con ML Kit. Solo acepta códigos de 12 dígitos. */
@Composable
private fun CamaraEscaner(
    modifier: Modifier,
    onCodigo: (String) -> Unit,
    onNoValido: () -> Unit,
    onError: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = context as LifecycleOwner // la Activity es el LifecycleOwner
    val onCodigoActual by rememberUpdatedState(onCodigo)
    val onNoValidoActual by rememberUpdatedState(onNoValido)
    val onErrorActual by rememberUpdatedState(onError)

    val previewView = remember {
        PreviewView(context).apply {
            // COMPATIBLE permite recortar con esquinas redondeadas
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(Unit) {
        val executor = Executors.newSingleThreadExecutor()
        val scanner = BarcodeScanning.getClient()
        val entregado = AtomicBoolean(false)
        val futuro = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null

        futuro.addListener({
            try {
                val p = futuro.get()
                provider = p

                val vista = CameraXPreview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analisis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analisis.setAnalyzer(executor) { proxy ->
                    analizarImagen(proxy, scanner) { valores ->
                        val valido = valores.firstOrNull { esCodigoValido(it) }
                        if (valido != null) {
                            // Solo entregamos el primer código válido
                            if (entregado.compareAndSet(false, true)) onCodigoActual(valido)
                        } else {
                            onNoValidoActual()
                        }
                    }
                }

                p.unbindAll()
                p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, vista, analisis)
            } catch (e: Exception) {
                e.printStackTrace()
                onErrorActual()
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            provider?.unbindAll()
            executor.execute { scanner.close() }
            executor.shutdown()
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
private fun analizarImagen(
    proxy: ImageProxy,
    scanner: BarcodeScanner,
    onValores: (List<String>) -> Unit
) {
    val media = proxy.image
    if (media == null) {
        proxy.close()
        return
    }
    val imagen = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
    scanner.process(imagen)
        .addOnSuccessListener { codigos ->
            val valores = codigos.mapNotNull { it.rawValue?.trim() }
            if (valores.isNotEmpty()) onValores(valores)
        }
        .addOnCompleteListener { proxy.close() }
}

// ---------- Separador ----------
@Composable
private fun ManualDivider() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f), color = Border)
        Text(
            "O INGRESAR MANUALMENTE",
            modifier = Modifier.padding(horizontal = 12.dp),
            color = LabelGray, fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp
        )
        HorizontalDivider(Modifier.weight(1f), color = Border)
    }
}

// ---------- Componentes de formulario ----------
@Composable
private fun FieldLabel(text: String) {
    Text(text, color = TextDark, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
}

/** Caja de formulario. Si no recibe onClick, se muestra bloqueada (gris) y no se puede tocar. */
@Composable
private fun FieldBox(
    text: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val forma = RoundedCornerShape(20.dp)
    val borde = BorderStroke(if (highlighted) 1.5.dp else 1.dp, if (highlighted) Blue else Border)
    val base = modifier.fillMaxWidth().height(52.dp)

    val contenido: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, null, tint = TextGray, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
            }
            Text(text, color = TextDark, fontSize = 15.sp, modifier = Modifier.weight(1f))
            if (trailingIcon != null) {
                Icon(trailingIcon, null, tint = TextDark, modifier = Modifier.size(18.dp))
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = base,
            shape = forma,
            color = Color.White,
            border = borde,
            content = contenido
        )
    } else {
        Surface(
            modifier = base,
            shape = forma,
            color = CampoBloqueado,
            border = borde,
            content = contenido
        )
    }
}

@Composable
private fun LaboratorioDropdown(selected: String, onSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val labs = listOf(
        "Lab. Computación I", "Lab. Computación II", "Lab. Computación III",
        "Lab. Computación IV", "Lab. Redes", "Lab. Electrónica"
    )
    Box {
        FieldBox(
            text = selected,
            leadingIcon = Icons.Outlined.DesktopWindows,
            highlighted = true,
            onClick = { expanded = true }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            labs.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item) },
                    onClick = { onSelected(item); expanded = false }
                )
            }
        }
    }
}

// ---------- Barra inferior ----------
@Composable
private fun BottomAction(
    texto: String,
    icono: ImageVector,
    onClick: () -> Unit
) {
    Surface(color = Background) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.horizontalGradient(listOf(Blue, BlueLight)))
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icono, null, tint = Color.White)
                    Spacer(Modifier.width(10.dp))
                    Text(texto, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(10.dp))
            PasosInferiores(pasoActual = 0)
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ReportarEquipoPreview() {
    MaterialTheme { ReportarEquipoScreen() }
}