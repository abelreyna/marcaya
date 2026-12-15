package com.juanreyna.registrotiempo

import com.juanreyna.registrotiempo.domain.calc.VentanaLectura
import com.juanreyna.registrotiempo.domain.model.EstadoJustificacion
import com.juanreyna.registrotiempo.domain.model.Justificacion
import org.junit.Assert.assertEquals
import org.junit.Test

class VentanaLecturaTest {
    private fun j(id: String, estado: EstadoJustificacion, creado: Long) = Justificacion(id = id, estado = estado, creadoMillis = creado)

    @Test fun `la ventana de justificaciones cubre el mes y los dos anteriores`() {
        assertEquals("2026-10-01", VentanaLectura.justificacionesDesde("2026-12"))
        assertEquals("2025-11-01", VentanaLectura.justificacionesDesde("2026-01"))
    }

    @Test fun `la ventana de pagos cubre un anio`() {
        assertEquals("2025-12-15", VentanaLectura.pagosDesde("2026-12-15"))
    }

    @Test fun `une sin repetir y conserva las pendientes antiguas`() {
        val r = VentanaLectura.unir(
            listOf(j("vieja", EstadoJustificacion.PENDIENTE, 1), j("a", EstadoJustificacion.PENDIENTE, 5)),
            listOf(j("a", EstadoJustificacion.APROBADA, 5), j("b", EstadoJustificacion.APROBADA, 9))
        )
        assertEquals(listOf("b", "a", "vieja"), r.map { it.id })
        assertEquals(EstadoJustificacion.APROBADA, r[1].estado)
    }
}
