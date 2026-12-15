package com.juanreyna.registrotiempo

import com.juanreyna.registrotiempo.domain.calc.MesCerrado
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MesCerradoTest {
    @Test fun `solo los meses anteriores estan cerrados`() {
        assertTrue(MesCerrado.estaCerrado("2026-11", "2026-12"))
        assertTrue(MesCerrado.estaCerrado("2025-12", "2026-01"))
        assertFalse(MesCerrado.estaCerrado("2026-12", "2026-12"))
        assertFalse(MesCerrado.estaCerrado("2027-01", "2026-12"))
    }

    @Test fun `la copia sirve solo si el servidor confirma la misma cantidad`() {
        assertTrue(MesCerrado.copiaCompleta(1040, 1040, pendientes = false))
        // Se agregó una salida olvidada desde otro celular, o se borró un historial
        assertFalse(MesCerrado.copiaCompleta(1040, 1041, pendientes = false))
        assertFalse(MesCerrado.copiaCompleta(1040, 1000, pendientes = false))
    }

    @Test fun `sin respuesta, sin copia o con marcajes por enviar se lee del servidor`() {
        assertFalse(MesCerrado.copiaCompleta(1040, null, pendientes = false))
        assertFalse(MesCerrado.copiaCompleta(0, 0, pendientes = false))
        assertFalse(MesCerrado.copiaCompleta(1040, 1040, pendientes = true))
    }
}
