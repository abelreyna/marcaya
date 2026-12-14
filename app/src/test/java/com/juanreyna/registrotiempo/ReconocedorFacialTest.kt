package com.juanreyna.registrotiempo

import com.juanreyna.registrotiempo.util.ReconocedorFacial
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class ReconocedorFacialTest {

    private val t = ReconocedorFacial.PLANTILLA_ARCFACE

    @Test
    fun similitud_recuperaEscalaGiroYTraslacion() {
        // Puntos del rostro = plantilla girada 20°, escalada ×2.5 y desplazada
        val ang = Math.toRadians(20.0)
        val s = 2.5
        val origen = FloatArray(t.size)
        for (i in 0 until t.size / 2) {
            val x = t[2 * i].toDouble(); val y = t[2 * i + 1].toDouble()
            origen[2 * i] = (s * (x * cos(ang) - y * sin(ang)) + 300).toFloat()
            origen[2 * i + 1] = (s * (x * sin(ang) + y * cos(ang)) + 120).toFloat()
        }
        val (a, b, tx, ty) = ReconocedorFacial.similitud(origen, t)
        // Al aplicar la transformación debe volver a la plantilla
        for (i in 0 until t.size / 2) {
            val x = origen[2 * i]; val y = origen[2 * i + 1]
            assertEquals(t[2 * i], a * x - b * y + tx, 0.01f)
            assertEquals(t[2 * i + 1], b * x + a * y + ty, 0.01f)
        }
    }

    @Test
    fun parecido_cosenoDeHuellasNormalizadas() {
        val a = ReconocedorFacial.normalizar(FloatArray(128) { if (it == 0) 3f else 0f })
        val b = ReconocedorFacial.normalizar(FloatArray(128) { if (it == 0 || it == 1) 1f else 0f })
        assertEquals(1f, ReconocedorFacial.parecido(a, a), 1e-5f)
        assertEquals(0.7071f, ReconocedorFacial.parecido(a, b), 1e-3f)
        val prom = ReconocedorFacial.promedio(listOf(a, a))
        assertEquals(1f, ReconocedorFacial.parecido(prom, a), 1e-5f)
    }
}
