package com.juanreyna.registrotiempo

import com.juanreyna.registrotiempo.domain.calc.CierrePago
import com.juanreyna.registrotiempo.domain.model.ConfigPago
import com.juanreyna.registrotiempo.domain.model.Descuento
import com.juanreyna.registrotiempo.domain.model.FrecuenciaPago
import com.juanreyna.registrotiempo.domain.model.Marcaje
import com.juanreyna.registrotiempo.domain.model.Pago
import com.juanreyna.registrotiempo.domain.model.TipoMarcaje
import com.juanreyna.registrotiempo.domain.model.Usuario
import com.juanreyna.registrotiempo.util.Fechas
import org.junit.Assert.assertEquals
import org.junit.Test

class CierrePagoTest {

    private val u = Usuario(uid = "c1", adminId = "a1", nombre = "Ana", configPago = ConfigPago(tarifaPorHora = 10.0))

    private fun dia(fecha: String, entrada: String, salida: String) = listOf(
        Marcaje(colaboradorId = "c1", adminId = "a1", tipo = TipoMarcaje.INGRESO, timestampMillis = Fechas.millisDe(fecha, entrada), fecha = fecha, mes = fecha.take(7), dentroGeocerca = true),
        Marcaje(colaboradorId = "c1", adminId = "a1", tipo = TipoMarcaje.SALIDA, timestampMillis = Fechas.millisDe(fecha, salida), fecha = fecha, mes = fecha.take(7), dentroGeocerca = true)
    )

    @Test
    fun inicioPendiente_esElDiaSiguienteAlUltimoPago() {
        val pagos = listOf(Pago(colaboradorId = "c1", adminId = "a1", desde = "2026-11-01", hasta = "2026-11-30"))
        assertEquals("2026-12-01", CierrePago.inicioPendiente(u, pagos, "2026-12-12"))
        // Sin pagos: desde el inicio del mes
        assertEquals("2026-12-01", CierrePago.inicioPendiente(u.copy(creadoMillis = Fechas.millisDe("2026-01-10", "08:00")), emptyList(), "2026-12-12"))
    }

    @Test
    fun liquidar_sumaSoloLosDiasDelPeriodoYRestaDescuentos() {
        val ms = dia("2026-12-04", "08:00", "12:00") + dia("2026-12-05", "08:00", "13:00") + dia("2026-12-06", "08:00", "10:00")
        val ds = listOf(Descuento(colaboradorId = "c1", adminId = "a1", concepto = "Adelanto", monto = 15.0, fecha = "2026-12-05"))
        val l = CierrePago.liquidar(u, ms, ds, "2026-12-05", "2026-12-06", Fechas.millisDe("2026-12-07", "09:00"))
        assertEquals(2, l.diasTrabajados)
        assertEquals(7 * 60L, l.minutos)
        assertEquals(70.0, l.bruto, 0.001)
        assertEquals(55.0, l.neto, 0.001)
    }

    @Test
    fun diaDePago_segunFrecuencia() {
        // 2026-12-12 es sábado; pago los viernes → viernes 18
        assertEquals("2026-12-18", CierrePago.diaDePago(FrecuenciaPago.SEMANAL, 5, "2026-12-12"))
        assertEquals("2026-12-12", CierrePago.diaDePago(FrecuenciaPago.SEMANAL, 6, "2026-12-12"))
        assertEquals("2026-12-15", CierrePago.diaDePago(FrecuenciaPago.QUINCENAL, 0, "2026-12-03"))
        assertEquals("2026-12-31", CierrePago.diaDePago(FrecuenciaPago.QUINCENAL, 0, "2026-12-16"))
        assertEquals("2027-02-28", CierrePago.diaDePago(FrecuenciaPago.MENSUAL, 31, "2027-02-01"))
        assertEquals("2027-01-05", CierrePago.diaDePago(FrecuenciaPago.MENSUAL, 5, "2026-12-06"))
        assertEquals(-2, CierrePago.vencimiento(FrecuenciaPago.DIARIA, 0, "2026-12-10", "2026-12-12").diasRestantes)
    }
}

class PruebaPremiumTest {
    private val dia = 86_400_000L
    private val ahora = 1_800_000_000_000L

    @Test
    fun prueba_activaRestantesYFin() {
        com.juanreyna.registrotiempo.util.PremiumGate.activo = true
        val e = com.juanreyna.registrotiempo.domain.model.Empresa(pruebaPremiumHastaMillis = ahora + 6 * dia + 1000)
        org.junit.Assert.assertTrue(e.esPremium(ahora))
        org.junit.Assert.assertTrue(e.enPruebaPremium(ahora))
        assertEquals(7, e.diasPruebaRestantes(ahora))
        org.junit.Assert.assertFalse(e.pruebaTerminada(ahora))
        val fin = e.copy(pruebaPremiumHastaMillis = ahora - 1)
        org.junit.Assert.assertFalse(fin.esPremium(ahora))
        org.junit.Assert.assertTrue(fin.pruebaTerminada(ahora))
        // Suscrito: no cuenta como prueba
        val pagado = e.copy(plan = "VIP")
        org.junit.Assert.assertFalse(pagado.enPruebaPremium(ahora))
        org.junit.Assert.assertFalse(com.juanreyna.registrotiempo.domain.model.Empresa().pruebaTerminada(ahora))
    }

    @Test
    fun enPausa_todoGratisYSinPrueba() {
        com.juanreyna.registrotiempo.util.PremiumGate.activo = false
        val gratis = com.juanreyna.registrotiempo.domain.model.Empresa()
        org.junit.Assert.assertTrue(gratis.esPremium(ahora))
        val vencida = gratis.copy(pruebaPremiumHastaMillis = ahora - 1)
        org.junit.Assert.assertTrue(vencida.esPremium(ahora))
        org.junit.Assert.assertFalse(vencida.pruebaTerminada(ahora))
        org.junit.Assert.assertFalse(gratis.copy(pruebaPremiumHastaMillis = ahora + dia).enPruebaPremium(ahora))
    }
}
