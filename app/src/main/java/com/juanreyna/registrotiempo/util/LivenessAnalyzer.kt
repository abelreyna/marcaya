package com.juanreyna.registrotiempo.util

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.juanreyna.registrotiempo.BuildConfig
import kotlin.math.abs

enum class PasoVida(val instruccion: String) {
    BUSCANDO_ROSTRO("Ubica tu rostro dentro del óvalo"),
    IDENTIDAD("Verificando que seas tú"),
    NO_COINCIDE("El rostro no coincide"),
    PARPADEA("Parpadea lentamente"),
    GIRA_CABEZA("Gira ligeramente la cabeza a un lado"),
    MIRA_FRENTE("Vuelve a mirar de frente"),
    VERIFICADO("Rostro verificado"),
    VARIOS_ROSTROS("Solo debe aparecer una persona")
}

/**
 * Verificación facial en dispositivo, en este orden:
 * 1) identidad: el rostro se compara con la huella registrada del colaborador (MobileFaceNet);
 *    si aún no tiene huella ([plantilla] = null) se toman muestras para registrarla;
 * 2) prueba de vida con ML Kit: parpadeo (abiertos → cerrados → abiertos) y giro de cabeza.
 *    Contra el cambio de una foto por otra cara a mitad de la prueba, la identidad se vuelve a comparar
 *    en cada fotograma de frente durante la prueba de vida, y se exige coincidir después del parpadeo
 *    y otra vez al volver de frente tras el giro; si el rostro se pierde o cambia, todo se reinicia.
 * Cada fotograma se procesa en RAM y se libera de inmediato; nunca se guarda ni se sube.
 * [analyze] corre en el hilo del ejecutor de la cámara: el reconocimiento no bloquea la interfaz.
 */
class LivenessAnalyzer(
    private val context: Context,
    private val plantilla: FloatArray?,
    /** false (plan gratuito): solo prueba de vida, sin comparar la identidad. */
    private val conIdentidad: Boolean = true,
    private val alCambiarLuz: (pocaLuz: Boolean) -> Unit = {},
    private val alCambiarPaso: (PasoVida) -> Unit
) : ImageAnalysis.Analyzer {

    private var pocaLuz = false

    /**
     * Brillo medio (0–255) de la zona central del fotograma (donde va el rostro), leído del plano Y
     * sin convertir la imagen. Con histéresis para no parpadear entre estados.
     */
    private fun medirLuz(imageProxy: ImageProxy) {
        val plano = imageProxy.planes.firstOrNull() ?: return
        val buf = plano.buffer
        val w = imageProxy.width; val h = imageProxy.height
        val fila = plano.rowStride; val paso = plano.pixelStride
        var suma = 0L; var n = 0
        var y = h / 4
        while (y < h * 3 / 4) {
            var x = w / 4
            while (x < w * 3 / 4) {
                val i = y * fila + x * paso
                if (i < buf.limit()) { suma += buf.get(i).toInt() and 0xFF; n++ }
                x += 8
            }
            y += 8
        }
        if (n == 0) return
        val brillo = suma / n
        val nuevo = if (pocaLuz) brillo < LUZ_SALIDA else brillo < LUZ_ENTRADA
        if (nuevo != pocaLuz) { pocaLuz = nuevo; alCambiarLuz(nuevo) }
    }

    private val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .enableTracking()
            .setMinFaceSize(0.25f)
            .build()
    )
    private var reconocedor: ReconocedorFacial? = null

    @Volatile private var paso = PasoVida.BUSCANDO_ROSTRO
    private var ojosCerradosVistos = false
    private var anguloInicial: Float? = null
    private var caraVerificada: Int? = null
    private var coincidencias = 0
    private var fallos = 0
    private val muestras = mutableListOf<FloatArray>()

    /** Huella promedio tomada durante el registro (solo cuando no había [plantilla]). */
    @Volatile var huellaRegistrada: FloatArray? = null
        private set

    private fun emitir(nuevo: PasoVida) {
        if (nuevo != paso) { paso = nuevo; alCambiarPaso(nuevo) }
    }

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        try {
            val media = imageProxy.image ?: return
            if (paso == PasoVida.VERIFICADO) return
            medirLuz(imageProxy)
            val rotacion = imageProxy.imageInfo.rotationDegrees
            val caras = Tasks.await(detector.process(InputImage.fromMediaImage(media, rotacion)))
            when {
                caras.isEmpty() -> if (paso != PasoVida.BUSCANDO_ROSTRO) reiniciar()
                caras.size > 1 -> { reiniciar(); emitir(PasoVida.VARIOS_ROSTROS) }
                else -> evaluar(caras[0]) { reconocedorListo().huella(imageProxy.toBitmap(), rotacion, caras[0]) }
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Fotograma omitido", e)
        } finally {
            imageProxy.close() // descarte inmediato del fotograma
        }
    }

    private fun reconocedorListo() = reconocedor ?: ReconocedorFacial(context).also { reconocedor = it }

    private fun evaluar(cara: Face, huella: () -> FloatArray?) {
        val izq = cara.leftEyeOpenProbability ?: return
        val der = cara.rightEyeOpenProbability ?: return
        val abiertos = izq > 0.7f && der > 0.7f
        when (paso) {
            PasoVida.BUSCANDO_ROSTRO, PasoVida.VARIOS_ROSTROS, PasoVida.IDENTIDAD, PasoVida.NO_COINCIDE -> {
                // La identidad se evalúa de frente y con los ojos abiertos
                if (!abiertos || !deFrente(cara)) { if (paso == PasoVida.VARIOS_ROSTROS) emitir(PasoVida.BUSCANDO_ROSTRO); return }
                if (caraVerificada != cara.trackingId) { caraVerificada = cara.trackingId; coincidencias = 0; muestras.clear() }
                if (!conIdentidad) { emitir(PasoVida.PARPADEA); return }
                val h = huella() ?: return
                if (plantilla != null) compararIdentidad(h) else tomarMuestra(h)
            }
            PasoVida.PARPADEA -> {
                if (cara.trackingId != caraVerificada) { reiniciar(); return }
                if (izq < 0.2f && der < 0.2f) ojosCerradosVistos = true
                if (!conIdentidad) {
                    if (ojosCerradosVistos && abiertos) { anguloInicial = cara.headEulerAngleY; emitir(PasoVida.GIRA_CABEZA) }
                    return
                }
                if (abiertos && deFrente(cara)) {
                    // Sigue siendo la misma persona; tras el parpadeo debe coincidir para avanzar
                    val p = parecidoActual(huella) ?: return
                    if (p < UMBRAL_CAMBIO) { reiniciar(); return }
                    if (ojosCerradosVistos && p >= ReconocedorFacial.UMBRAL) {
                        anguloInicial = cara.headEulerAngleY
                        emitir(PasoVida.GIRA_CABEZA)
                    }
                }
            }
            PasoVida.GIRA_CABEZA -> {
                if (cara.trackingId != caraVerificada) { reiniciar(); return }
                val base = anguloInicial ?: cara.headEulerAngleY.also { anguloInicial = it }
                if (abs(cara.headEulerAngleY - base) > 15f) emitir(if (conIdentidad) PasoVida.MIRA_FRENTE else PasoVida.VERIFICADO)
            }
            PasoVida.MIRA_FRENTE -> {
                // Comprobación final: quien terminó la prueba de vida es el colaborador
                if (cara.trackingId != caraVerificada) { reiniciar(); return }
                if (!abiertos || !deFrente(cara)) return
                val p = parecidoActual(huella) ?: return
                when {
                    p < UMBRAL_CAMBIO -> reiniciar()
                    p >= ReconocedorFacial.UMBRAL -> {
                        if (plantilla == null) huellaRegistrada = ReconocedorFacial.promedio(muestras)
                        emitir(PasoVida.VERIFICADO)
                    }
                }
            }
            PasoVida.VERIFICADO -> Unit
        }
    }

    private fun deFrente(cara: Face) = abs(cara.headEulerAngleY) < 12f && abs(cara.headEulerAngleZ) < 15f

    /** Parecido con la huella registrada (o, en el registro, con las muestras ya tomadas). */
    private fun parecidoActual(huella: () -> FloatArray?): Float? {
        val ref = plantilla ?: muestras.takeIf { it.isNotEmpty() }?.let { ReconocedorFacial.promedio(it) } ?: return null
        val h = huella() ?: return null
        return ReconocedorFacial.parecido(h, ref).also { if (BuildConfig.DEBUG) Log.d(TAG, "${paso.name} parecido=%.3f".format(it)) }
    }

    /** Dos fotogramas seguidos por encima del umbral confirman que es el colaborador. */
    private fun compararIdentidad(h: FloatArray) {
        val parecido = ReconocedorFacial.parecido(h, plantilla!!)
        if (BuildConfig.DEBUG) Log.d(TAG, "parecido=%.3f".format(parecido))
        if (parecido >= ReconocedorFacial.UMBRAL) {
            fallos = 0
            if (++coincidencias >= 2) emitir(PasoVida.PARPADEA) else emitir(PasoVida.IDENTIDAD)
        } else {
            coincidencias = 0
            emitir(if (++fallos >= 5) PasoVida.NO_COINCIDE else PasoVida.IDENTIDAD)
        }
    }

    /** Registro: tres muestras del mismo rostro forman la huella. */
    private fun tomarMuestra(h: FloatArray) {
        muestras += h
        if (muestras.size >= 3) emitir(PasoVida.PARPADEA) else emitir(PasoVida.IDENTIDAD)
    }

    private fun reiniciar() {
        ojosCerradosVistos = false
        anguloInicial = null
        caraVerificada = null
        coincidencias = 0
        muestras.clear()
        emitir(PasoVida.BUSCANDO_ROSTRO)
    }

    /** Llamar desde el hilo del ejecutor de la cámara, al cerrar la pantalla. */
    fun cerrar() {
        detector.close()
        reconocedor?.close()
        reconocedor = null
    }

    private companion object {
        const val TAG = "MarcayaRostro"
        /** Por debajo de este parecido se considera que entró otra cara durante la prueba de vida. */
        const val UMBRAL_CAMBIO = 0.40f
        /** Brillo medio por debajo del cual se avisa "poca luz", y por encima del cual se retira el aviso. */
        const val LUZ_ENTRADA = 60L
        const val LUZ_SALIDA = 85L
    }
}
