package com.juanreyna.registrotiempo.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceLandmark
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.sqrt

/**
 * Reconocimiento facial 1:1 en el dispositivo con MobileFaceNet (LiteRT, Apache 2.0).
 * Convierte un rostro en una "huella" de 128 números; la imagen nunca se guarda ni se sube.
 * El rostro se alinea con 5 puntos de ML Kit (ojos, nariz y comisuras) a la plantilla estándar de 112×112.
 */
class ReconocedorFacial(context: Context) : AutoCloseable {

    private val interprete: Interpreter
    private val chw: Boolean
    private val entrada1: ByteBuffer
    private val entrada2: ByteBuffer
    private val salida = Array(2) { FloatArray(DIM) }
    private val lienzo = Bitmap.createBitmap(LADO, LADO, Bitmap.Config.ARGB_8888)
    private val pixeles = IntArray(LADO * LADO)
    private val pintura = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    init {
        val fd = context.assets.openFd(MODELO)
        val modelo = FileInputStream(fd.fileDescriptor).channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
        interprete = Interpreter(modelo, Interpreter.Options().setNumThreads(4))
        chw = interprete.getInputTensor(0).shape().let { it.size == 4 && it[1] == 3 }
        entrada1 = ByteBuffer.allocateDirect(4 * 3 * LADO * LADO).order(ByteOrder.nativeOrder())
        entrada2 = ByteBuffer.allocateDirect(4 * 3 * LADO * LADO).order(ByteOrder.nativeOrder())
    }

    /**
     * Huella normalizada (norma 1) del rostro [cara] detectado sobre [cuadro] (fotograma sin rotar).
     * Las coordenadas de ML Kit vienen en la imagen ya rotada [rotacion] grados.
     * Devuelve null si faltan puntos de referencia.
     */
    fun huella(cuadro: Bitmap, rotacion: Int, cara: Face): FloatArray? {
        val tipos = intArrayOf(FaceLandmark.LEFT_EYE, FaceLandmark.RIGHT_EYE, FaceLandmark.NOSE_BASE, FaceLandmark.MOUTH_LEFT, FaceLandmark.MOUTH_RIGHT)
        val p = tipos.map { cara.getLandmark(it)?.position ?: return null }
        // Ojos y comisuras ordenados de izquierda a derecha en la imagen (independiente del espejo)
        val (ojoI, ojoD) = listOf(p[0], p[1]).sortedBy { it.x }
        val (bocaI, bocaD) = listOf(p[3], p[4]).sortedBy { it.x }
        val origen = floatArrayOf(ojoI.x, ojoI.y, ojoD.x, ojoD.y, p[2].x, p[2].y, bocaI.x, bocaI.y, bocaD.x, bocaD.y)
        val (a, b, tx, ty) = similitud(origen, PLANTILLA_ARCFACE)

        // Fotograma sin rotar → imagen vertical (la de ML Kit) → rostro alineado 112×112
        val m = Matrix().apply {
            postRotate(rotacion.toFloat())
            val r = RectF(0f, 0f, cuadro.width.toFloat(), cuadro.height.toFloat()).also { mapRect(it) }
            postTranslate(-r.left, -r.top)
            postConcat(Matrix().apply { setValues(floatArrayOf(a, -b, tx, b, a, ty, 0f, 0f, 1f)) })
        }
        lienzo.eraseColor(0)
        Canvas(lienzo).drawBitmap(cuadro, m, pintura)
        lienzo.getPixels(pixeles, 0, LADO, 0, 0, LADO, LADO)
        llenar(entrada1, espejo = false)
        llenar(entrada2, espejo = true) // la versión en espejo mejora la estabilidad de la huella

        interprete.runForMultipleInputsOutputs(arrayOf<Any>(entrada1, entrada2), mapOf(0 to salida))
        val v = FloatArray(DIM) { salida[0][it] + salida[1][it] }
        return normalizar(v)
    }

    private fun llenar(buf: ByteBuffer, espejo: Boolean) {
        buf.rewind()
        val area = LADO * LADO
        if (chw) {
            for (c in 0 until 3) {
                val desplazar = 16 - 8 * c // R, G, B
                for (y in 0 until LADO) for (x in 0 until LADO) {
                    val px = pixeles[y * LADO + if (espejo) LADO - 1 - x else x]
                    buf.putFloat(((px shr desplazar) and 0xFF) / 255f)
                }
            }
        } else {
            for (i in 0 until area) {
                val y = i / LADO; val x = i % LADO
                val px = pixeles[y * LADO + if (espejo) LADO - 1 - x else x]
                buf.putFloat(((px shr 16) and 0xFF) / 255f)
                buf.putFloat(((px shr 8) and 0xFF) / 255f)
                buf.putFloat((px and 0xFF) / 255f)
            }
        }
        buf.rewind()
    }

    override fun close() = interprete.close()

    companion object {
        const val MODELO = "face_recognizer.tflite"
        const val DIM = 128
        private const val LADO = 112

        /** Similitud mínima (coseno) para aceptar que es la misma persona. */
        const val UMBRAL = 0.55f

        /** Puntos de referencia estándar ArcFace para un rostro de 112×112. */
        val PLANTILLA_ARCFACE = floatArrayOf(
            38.2946f, 51.6963f, 73.5318f, 51.5014f, 56.0252f, 71.7366f, 41.5493f, 92.3655f, 70.7299f, 92.2041f
        )

        /**
         * Transformación de similitud (escala, giro y traslación) por mínimos cuadrados que lleva [origen] a [destino].
         * Puntos intercalados x,y. Devuelve (a, b, tx, ty) con x' = a·x − b·y + tx, y' = b·x + a·y + ty.
         */
        fun similitud(origen: FloatArray, destino: FloatArray): FloatArray {
            val n = origen.size / 2
            var sx = 0f; var sy = 0f; var dx = 0f; var dy = 0f
            for (i in 0 until n) { sx += origen[2 * i]; sy += origen[2 * i + 1]; dx += destino[2 * i]; dy += destino[2 * i + 1] }
            sx /= n; sy /= n; dx /= n; dy /= n
            var num1 = 0f; var num2 = 0f; var den = 0f
            for (i in 0 until n) {
                val px = origen[2 * i] - sx; val py = origen[2 * i + 1] - sy
                val qx = destino[2 * i] - dx; val qy = destino[2 * i + 1] - dy
                num1 += px * qx + py * qy
                num2 += px * qy - py * qx
                den += px * px + py * py
            }
            if (den == 0f) return floatArrayOf(1f, 0f, 0f, 0f)
            val a = num1 / den
            val b = num2 / den
            return floatArrayOf(a, b, dx - (a * sx - b * sy), dy - (b * sx + a * sy))
        }

        fun normalizar(v: FloatArray): FloatArray {
            val n = sqrt(v.fold(0f) { s, x -> s + x * x })
            return if (n == 0f) v else FloatArray(v.size) { v[it] / n }
        }

        /** Similitud coseno entre dos huellas ya normalizadas (1 = idénticas). */
        fun parecido(a: FloatArray, b: FloatArray): Float {
            if (a.size != b.size) return 0f
            var s = 0f
            for (i in a.indices) s += a[i] * b[i]
            return s
        }

        /** Promedio normalizado de varias huellas (plantilla de registro). */
        fun promedio(huellas: List<FloatArray>): FloatArray =
            normalizar(FloatArray(DIM) { i -> huellas.sumOf { it[i].toDouble() }.toFloat() })
    }
}
