package com.juanreyna.registrotiempo.ui.colaborador

import com.juanreyna.registrotiempo.util.tr

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.concurrent.futures.await
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.juanreyna.registrotiempo.domain.model.TipoMarcaje
import com.juanreyna.registrotiempo.util.LivenessAnalyzer
import com.juanreyna.registrotiempo.util.PasoVida
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

private val Menta = Color(0xFF2EE6A6)
private val Esmeralda = Color(0xFF0F8B6D)
private val Velo = Color(0xFF0A1C38)
private val AmbarAviso = Color(0xFFFFC145)

/** Índice de avance: 0 identidad, 1 parpadeo, 2 giro, 3 verificado. */
private val PasoVida.indice
    get() = when (this) {
        PasoVida.BUSCANDO_ROSTRO, PasoVida.VARIOS_ROSTROS, PasoVida.IDENTIDAD, PasoVida.NO_COINCIDE -> 0
        PasoVida.PARPADEA -> 1
        PasoVida.GIRA_CABEZA, PasoVida.MIRA_FRENTE -> 2
        PasoVida.VERIFICADO -> 3
    }

private val PasoVida.esAviso get() = this == PasoVida.VARIOS_ROSTROS || this == PasoVida.NO_COINCIDE

/**
 * Verificación facial efímera: primero confirma que es el colaborador (comparando con su huella facial)
 * y luego la prueba de vida (parpadeo y giro). Ningún fotograma se guarda ni se sube.
 * Si aún no tiene huella ([plantilla] = null), pide su consentimiento y la registra; [alVerificar] la entrega.
 */
@Composable
fun VerificacionFacial(
    tipo: TipoMarcaje, plantilla: FloatArray?, alVerificar: (huellaNueva: FloatArray?) -> Unit, alCancelar: () -> Unit,
    conIdentidad: Boolean = true
) {
    val registro = conIdentidad && plantilla == null
    var consentido by remember { mutableStateOf(!registro) }
    if (!consentido) {
        ConsentimientoRostro(alAceptar = { consentido = true }, alCancelar = alCancelar)
        return
    }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var permiso by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val solicitar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permiso = it }
    LaunchedEffect(Unit) { if (!permiso) solicitar.launch(Manifest.permission.CAMERA) }

    var paso by remember { mutableStateOf(PasoVida.BUSCANDO_ROSTRO) }
    // Poca luz: aviso mientras dure; la pantalla-linterna (velo blanco) queda encendida desde la primera vez
    var pocaLuz by remember { mutableStateOf(false) }
    var linterna by remember { mutableStateOf(false) }
    val analizador = remember {
        LivenessAnalyzer(context.applicationContext, plantilla, conIdentidad, alCambiarLuz = { oscuro -> pocaLuz = oscuro; if (oscuro) linterna = true }) { nuevo -> paso = nuevo }
    }
    BrilloMaximo()
    LaunchedEffect(paso) {
        if (paso == PasoVida.VERIFICADO) {
            delay(900) // deja ver la confirmación antes de registrar el marcaje
            alVerificar(if (registro) analizador.huellaRegistrada else null)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Velo)) {
        val densidad = LocalDensity.current
        // El óvalo se ajusta al espacio libre entre la barra superior y el panel inferior
        var finBarra by remember { mutableStateOf(0f) }
        var inicioPanel by remember { mutableStateOf(0f) }
        val libreDp = with(densidad) { (if (inicioPanel > 0f) inicioPanel else constraints.maxHeight * 0.62f).toDp() - finBarra.toDp() }
        val altoOvalo = minOf(maxWidth * 0.70f * 1.3f, libreDp - 56.dp).coerceAtLeast(160.dp)
        val anchoOvalo = altoOvalo / 1.3f
        val centroY = with(densidad) { finBarra.toDp() } + libreDp / 2

        if (permiso) {
            val ejecutor = remember { Executors.newSingleThreadExecutor() }
            val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
            var proveedor by remember { mutableStateOf<ProcessCameraProvider?>(null) }
            LaunchedEffect(Unit) {
                val p = ProcessCameraProvider.getInstance(context).await()
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                val analisis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build().also { it.setAnalyzer(ejecutor, analizador) }
                p.unbindAll()
                p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analisis)
                proveedor = p
            }
            DisposableEffect(Unit) {
                onDispose {
                    proveedor?.unbindAll()
                    ejecutor.execute { analizador.cerrar() } // en el mismo hilo que analiza
                    ejecutor.shutdown()
                }
            }
            AndroidView({ previewView }, Modifier.fillMaxSize())
            MascaraEscaneo(paso, anchoOvalo.value, altoOvalo.value, centroY.value, linterna)

            // Confirmación sobre el rostro
            val escalaCheck by animateFloatAsState(
                if (paso == PasoVida.VERIFICADO) 1f else 0f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow), label = "check"
            )
            if (escalaCheck > 0.01f) {
                Box(
                    Modifier.align(Alignment.TopCenter).offset(y = centroY - 44.dp).size(88.dp).scale(escalaCheck)
                        .clip(CircleShape).background(Esmeralda).border(3.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(54.dp)) }
            }
        } else {
            SinPermiso(Modifier.align(Alignment.Center)) { solicitar.launch(Manifest.permission.CAMERA) }
        }

        // Barra superior
        val fondoTextos by animateColorAsState(if (linterna) Velo.copy(alpha = 0.9f) else Color.Transparent, label = "fondo")
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(28.dp)).background(fondoTextos)
                .onGloballyPositioned { finBarra = it.boundsInRoot().bottom },
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = alCancelar, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.14f))) {
                Icon(Icons.Default.Close, tr("Cancelar"), tint = Color.White)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (registro) tr("Registro de tu rostro") else tr("Verificación facial"), color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    tr("Marcaje de {0}", tipo.etiqueta.lowercase()), color = Menta,
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.width(48.dp))
        }

        // Panel inferior: instrucción, pasos y privacidad
        if (permiso) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                    .onGloballyPositioned { inicioPanel = it.boundsInRoot().top }
                    .padding(horizontal = 12.dp).padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(24.dp)).background(fondoTextos)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (pocaLuz) {
                    Row(
                        Modifier.padding(bottom = 10.dp).clip(RoundedCornerShape(50)).background(AmbarAviso)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.LightMode, null, tint = Velo, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Poca luz: acércate a una luz o mírala de frente"), color = Velo,
                            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
                AnimatedContent(
                    targetState = paso,
                    transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(200)) },
                    label = "instruccion"
                ) { p ->
                    Text(
                        if (registro && p == PasoVida.IDENTIDAD) tr("Registrando tu rostro") else p.instruccion,
                        color = if (p.esAviso) AmbarAviso else Color.White,
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    when (paso) {
                        PasoVida.BUSCANDO_ROSTRO -> tr("Mantén el celular a la altura de tus ojos, con buena luz.")
                        PasoVida.IDENTIDAD -> if (registro || !conIdentidad) tr("Mira de frente a la cámara un momento.") else tr("Mira de frente: comparamos con tu rostro registrado.")
                        PasoVida.NO_COINCIDE -> tr("No se reconoce como el colaborador de esta cuenta. Mira de frente con buena luz; si cambió tu apariencia, pide a tu empleador restablecer tu rostro.")
                        PasoVida.PARPADEA -> tr("Cierra y abre los ojos una vez.")
                        PasoVida.GIRA_CABEZA -> tr("Un giro suave hacia la izquierda o la derecha.")
                        PasoVida.MIRA_FRENTE -> tr("Confirmamos una última vez que eres tú.")
                        PasoVida.VARIOS_ROSTROS -> tr("Asegúrate de estar solo frente a la cámara.")
                        PasoVida.VERIFICADO -> tr("Registrando tu {0}…", tipo.etiqueta.lowercase())
                    },
                    color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                IndicadorPasos(paso.indice, if (!conIdentidad) tr("Rostro") else if (registro) tr("Registro") else tr("Identidad"))
                Spacer(Modifier.height(22.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.10f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Lock, null, tint = Menta, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        tr("Se procesa en tu celular · no se guarda la foto"),
                        color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

/** Velo oscuro con ventana ovalada, anillo de progreso, esquinas guía y línea de escaneo. */
@Composable
private fun MascaraEscaneo(paso: PasoVida, anchoDp: Float, altoDp: Float, centroYDp: Float, linterna: Boolean) {
    // Pantalla-linterna: con poca luz el velo se vuelve blanco para iluminar el rostro
    val velo by animateColorAsState(if (linterna) Color.White else Velo, tween(400), label = "velo")
    val progreso by animateFloatAsState(
        when (paso.indice) { 0 -> 0.06f; 1 -> 0.36f; 2 -> 0.68f; else -> 1f },
        tween(600, easing = FastOutSlowInEasing), label = "progreso"
    )
    val colorAnillo by animateColorAsState(
        when (paso) {
            PasoVida.VARIOS_ROSTROS, PasoVida.NO_COINCIDE -> AmbarAviso
            PasoVida.VERIFICADO -> Esmeralda
            else -> Menta
        }, label = "anillo"
    )
    val infinita = rememberInfiniteTransition(label = "escaneo")
    val barrido by infinita.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Reverse), label = "barrido"
    )
    val pulso by infinita.animateFloat(
        0.35f, 1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulso"
    )
    val verificado = paso == PasoVida.VERIFICADO

    Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val w = anchoDp.dp.toPx()
        val h = altoDp.dp.toPx()
        val ovalo = Rect(Offset((size.width - w) / 2f, centroYDp.dp.toPx() - h / 2f), Size(w, h))

        // Velo con degradado y ventana transparente
        if (linterna) drawRect(velo)
        else drawRect(Brush.verticalGradient(listOf(velo.copy(alpha = 0.92f), velo.copy(alpha = 0.78f), velo.copy(alpha = 0.96f))))
        drawOval(Color.Black, ovalo.topLeft, ovalo.size, blendMode = BlendMode.Clear)

        val trazo = 4.dp.toPx()
        val anillo = Rect(ovalo.left - 10.dp.toPx(), ovalo.top - 10.dp.toPx(), ovalo.right + 10.dp.toPx(), ovalo.bottom + 10.dp.toPx())

        // Pista y progreso
        drawOval(Color.White.copy(alpha = 0.18f), anillo.topLeft, anillo.size, style = Stroke(trazo))
        drawArc(
            colorAnillo, startAngle = -90f, sweepAngle = 360f * progreso, useCenter = false,
            topLeft = anillo.topLeft, size = anillo.size, style = Stroke(trazo, cap = StrokeCap.Round)
        )
        // Borde fino del óvalo
        drawOval(Color.White.copy(alpha = if (verificado) 0.9f else 0.55f), ovalo.topLeft, ovalo.size, style = Stroke(1.5.dp.toPx()))

        val forma = Path().apply { addOval(ovalo) }
        clipPath(forma) {
            if (verificado) {
                drawRect(Esmeralda.copy(alpha = 0.28f), ovalo.topLeft, ovalo.size)
            } else {
                // Línea de escaneo con estela
                val y = ovalo.top + ovalo.height * barrido
                val estela = 70.dp.toPx()
                drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, colorAnillo.copy(alpha = 0.30f)), y - estela, y),
                    Offset(ovalo.left, y - estela), Size(ovalo.width, estela)
                )
                drawLine(
                    Brush.horizontalGradient(listOf(Color.Transparent, colorAnillo, Color.Transparent), ovalo.left, ovalo.right),
                    Offset(ovalo.left, y), Offset(ovalo.right, y), strokeWidth = 2.5.dp.toPx()
                )
            }
        }

        // Esquinas guía (marco de enfoque)
        val m = 14.dp.toPx()
        val l = 30.dp.toPx()
        val marco = Rect(anillo.left - m, anillo.top - m, anillo.right + m, anillo.bottom + m)
        val colorEsquina = colorAnillo.copy(alpha = if (verificado) 1f else pulso)
        val sw = 3.dp.toPx()
        listOf(
            Triple(marco.topLeft, 1f, 1f), Triple(marco.topRight, -1f, 1f),
            Triple(marco.bottomLeft, 1f, -1f), Triple(marco.bottomRight, -1f, -1f)
        ).forEach { (p, dx, dy) ->
            val esquina = Path().apply {
                moveTo(p.x, p.y + dy * l)
                lineTo(p.x, p.y + dy * 8.dp.toPx())
                quadraticTo(p.x, p.y, p.x + dx * 8.dp.toPx(), p.y)
                lineTo(p.x + dx * l, p.y)
            }
            drawPath(esquina, colorEsquina, style = Stroke(sw, cap = StrokeCap.Round))
        }
    }
}

/** Tres pasos de la prueba de vida con su estado. */
@Composable
private fun IndicadorPasos(actual: Int, primero: String) {
    val pasos = listOf<Pair<String, ImageVector>>(
        primero to Icons.Default.Face,
        tr("Parpadeo") to Icons.Default.RemoveRedEye,
        tr("Giro") to Icons.Default.ScreenRotation
    )
    Row(verticalAlignment = Alignment.Top) {
        pasos.forEachIndexed { i, (nombre, icono) ->
            val hecho = i < actual
            val activo = i == actual
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(78.dp)) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape)
                        .background(
                            when {
                                hecho -> Esmeralda
                                activo -> Color.White.copy(alpha = 0.16f)
                                else -> Color.White.copy(alpha = 0.06f)
                            }
                        )
                        .border(2.dp, if (hecho || activo) Menta else Color.White.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (hecho) Icons.Default.Check else icono, null,
                        tint = if (hecho || activo) Color.White else Color.White.copy(alpha = 0.4f),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    nombre, style = MaterialTheme.typography.labelMedium,
                    color = if (hecho || activo) Color.White else Color.White.copy(alpha = 0.45f),
                    fontWeight = if (activo) FontWeight.Bold else FontWeight.Normal
                )
            }
            if (i < pasos.lastIndex) {
                Box(
                    Modifier.padding(top = 21.dp).width(22.dp).height(2.dp)
                        .background(if (i < actual) Menta else Color.White.copy(alpha = 0.2f))
                )
            }
        }
    }
}

@Composable
private fun SinPermiso(modifier: Modifier, alSolicitar: () -> Unit) {
    Column(
        modifier.padding(32.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.08f)).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(Esmeralda), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.PhotoCamera, null, tint = Color.White, modifier = Modifier.size(36.dp))
        }
        Text(tr("Activa la cámara"), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            tr("La usamos solo para comprobar que eres tú. La imagen se analiza en tu celular y se descarta al instante."),
            color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center
        )
        Button(onClick = alSolicitar, colors = ButtonDefaults.buttonColors(containerColor = Esmeralda)) { Text(tr("Conceder permiso")) }
    }
}

/** Consentimiento expreso antes de registrar la huella facial (dato biométrico, Ley 29733). */
@Composable
private fun ConsentimientoRostro(alAceptar: () -> Unit, alCancelar: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Velo).statusBarsPadding().navigationBarsPadding(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(24.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.08f)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(Esmeralda), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Face, null, tint = Color.White, modifier = Modifier.size(40.dp))
            }
            Text(tr("Registra tu rostro"), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                tr("Para que nadie más pueda marcar por ti, la primera vez registraremos tu rostro. ") +
                    tr("En cada marcaje se comparará con este registro antes de la prueba de vida."),
                color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center
            )
            Text(
                tr("No se guarda ninguna foto: solo una huella facial de 128 números que no permite reconstruir tu imagen. ") +
                    tr("Se usa únicamente para verificar tu asistencia y tu empleador puede borrarla cuando lo pidas."),
                color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center
            )
            Button(onClick = alAceptar, colors = ButtonDefaults.buttonColors(containerColor = Esmeralda), modifier = Modifier.fillMaxWidth()) {
                Text(tr("Acepto y registro mi rostro"))
            }
            TextButton(onClick = alCancelar) { Text(tr("Ahora no"), color = Color.White.copy(alpha = 0.8f)) }
        }
    }
}

/** Sube el brillo de la pantalla al máximo mientras se verifica el rostro y lo restaura al salir. */
@Composable
private fun BrilloMaximo() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        var c: android.content.Context? = context
        while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
        val ventana = (c as? android.app.Activity)?.window
        val anterior = ventana?.attributes?.screenBrightness
        ventana?.let { w -> w.attributes = w.attributes.apply { screenBrightness = 1f } }
        onDispose {
            ventana?.let { w -> w.attributes = w.attributes.apply { screenBrightness = anterior ?: -1f } }
        }
    }
}
