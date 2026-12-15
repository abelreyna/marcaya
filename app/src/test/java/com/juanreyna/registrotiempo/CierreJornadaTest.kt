package com.juanreyna.registrotiempo

import com.juanreyna.registrotiempo.domain.calc.CierrePago
import com.juanreyna.registrotiempo.domain.calc.DetectorIncidencias
import com.juanreyna.registrotiempo.domain.calc.JornadaCalculator
import com.juanreyna.registrotiempo.domain.calc.ResumenMensual
import com.juanreyna.registrotiempo.domain.model.*
import com.juanreyna.registrotiempo.util.Fechas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Días que terminan en el descanso, salidas olvidadas y pagos registrados antes de acabar la jornada. */
class CierreJornadaTest {

    private val h = Horario(entrada = "07:00", salida = "20:00", inicioDescanso = "13:00", finDescanso = "17:00")
    private val u = Usuario(uid = "c1", adminId = "a1", nombre = "Ana", horario = h, configPago = ConfigPago(tarifaPorHora = 5.0), creadoMillis = t("2026-12-14", "00:00"))

    private fun t(f: String, hm: String) = Fechas.millisDe(f, hm)
    private fun m(f: String, tipo: TipoMarcaje, hm: String, dentro: Boolean = true) = Marcaje(
        colaboradorId = "c1", adminId = "a1", tipo = tipo, timestampMillis = t(f, hm), fecha = f, mes = f.take(7), dentroGeocerca = dentro
    )

    private val lunes = "2026-12-14"
    private val sinRegreso = listOf(m(lunes, TipoMarcaje.INGRESO, "08:25"), m(lunes, TipoMarcaje.INICIO_DESCANSO, "13:25"))

    @Test fun desdeElDescansoSePuedeSalir() {
        assertEquals(setOf(TipoMarcaje.FIN_DESCANSO, TipoMarcaje.SALIDA), JornadaCalculator.siguientesPermitidos(TipoMarcaje.INICIO_DESCANSO))
    }

    @Test fun noRegresoDelDescanso_seCierraSoloALaHoraDelDescanso() {
        // Aún en horario: sigue en descanso
        val tarde = ResumenMensual.diaDe(lunes, sinRegreso, t(lunes, "18:00"), h)
        assertNull(tarde.salida); assertFalse(tarde.salidaAutomatica)
        // Pasada la salida programada + 2 h, y también al día siguiente
        listOf(t(lunes, "22:01"), t("2026-12-15", "04:48")).forEach { ahora ->
            val d = ResumenMensual.diaDe(lunes, sinRegreso, ahora, h)
            assertEquals(t(lunes, "13:25"), d.salida)
            assertTrue(d.salidaAutomatica)
            assertEquals(300L, d.minutosEfectivos)
            assertEquals(0L, d.minutosExcesoDescanso) // antes: 681 min de exceso
            assertEquals(0L, d.minutosExtra)
        }
        val tipos = DetectorIncidencias.detectar(u, sinRegreso, emptyList(), "2026-12", t(lunes, "23:00")).map { it.tipo }
        assertTrue(TipoIncidencia.SALIDA_ANTICIPADA in tipos)
        assertFalse(TipoIncidencia.SIN_SALIDA in tipos)
    }

    @Test fun siRegresaTarde_mandaElMarcajeReal() {
        val ms = sinRegreso + m(lunes, TipoMarcaje.FIN_DESCANSO, "22:10") + m(lunes, TipoMarcaje.SALIDA, "22:40")
        val d = ResumenMensual.diaDe(lunes, ms, t("2026-12-15", "09:00"), h)
        assertEquals(330L, d.minutosEfectivos)
        assertFalse(d.salidaAutomatica)
    }

    @Test fun salidaMarcadaDesdeElDescanso_noInventaHorasExtraNiFueraDeZona() {
        val ms = sinRegreso + m(lunes, TipoMarcaje.SALIDA, "21:30", dentro = false)
        val d = ResumenMensual.diaDe(lunes, ms, t(lunes, "21:31"), h)
        assertEquals(300L, d.minutosEfectivos)
        assertEquals(0L, d.minutosExtra)
        assertEquals(0L, d.minutosExcesoDescanso)
        assertEquals(t(lunes, "21:30"), d.salida)
        assertFalse(d.fueraRango); assertFalse(d.salidaAutomatica)
    }

    @Test fun salidaOlvidada_noSigueSumandoHoras() {
        val ms = listOf(m(lunes, TipoMarcaje.INGRESO, "07:00"))
        // El mismo día cuenta hasta ahora; en días posteriores se detiene en la salida programada
        assertEquals(60L, ResumenMensual.diaDe(lunes, ms, t(lunes, "08:00"), h).minutosEfectivos)
        val d = ResumenMensual.diaDe(lunes, ms, t("2026-12-17", "10:00"), h)
        assertEquals(13 * 60L, d.minutosEfectivos)
        assertNull(d.salida) // sigue pendiente de que el empleador registre la salida
        assertTrue(DetectorIncidencias.detectar(u, ms, emptyList(), "2026-12", t("2026-12-15", "06:00")).any { it.tipo == TipoIncidencia.SIN_SALIDA })
    }

    @Test fun turnoDeNoche_cuentaHastaSuSalidaDelDiaSiguiente() {
        val noche = Horario(entrada = "22:00", salida = "06:00")
        val ms = listOf(m(lunes, TipoMarcaje.INGRESO, "22:00"))
        assertEquals(180L, ResumenMensual.diaDe(lunes, ms, t("2026-12-15", "01:00"), noche).minutosEfectivos)
        assertEquals(480L, ResumenMensual.diaDe(lunes, ms, t("2026-12-15", "12:00"), noche).minutosEfectivos)
    }

    private fun pago(hasta: String, creado: Long) = Pago(colaboradorId = "c1", adminId = "a1", desde = "2026-12-02", hasta = hasta, creadoMillis = creado)

    @Test fun pagoAntesDeTerminarElDia_loTrabajadoDespuesSigueporCobrar() {
        val ahora = t("2026-12-15", "04:48")
        fun neto(creado: Long) = CierrePago.liquidar(u, sinRegreso, emptyList(), "2026-12-15", "2026-12-15", ahora, pago(lunes, creado))
        val antesDeIngresar = neto(t(lunes, "07:50"))
        assertEquals(25.0, antesDeIngresar.neto, 0.001)
        assertEquals(300L, antesDeIngresar.trasUltimoPago?.minutos())
        assertEquals(10.0, neto(t(lunes, "11:25")).neto, 0.001)  // ya se pagaron 3 h
        assertEquals(0.0, neto(t(lunes, "19:00")).neto, 0.001)   // ya se pagó todo
        assertEquals(0.0, neto(t("2026-12-15", "01:00")).neto, 0.001) // pagado al día siguiente: completo
    }

    private fun com.juanreyna.registrotiempo.domain.calc.DiaTrabajado.minutos() = minutosEfectivos

    @Test fun lecturaIncluyeElDiaDelPagoYElVencimientoPasaAlSiguiente() {
        val p = pago("2026-11-30", t("2026-11-30", "10:00"))
        assertEquals("2026-11-30", CierrePago.inicioLectura(u, listOf(p), "2026-12-02"))
        assertEquals("2026-12-01", CierrePago.inicioPendiente(u, listOf(p), "2026-12-02"))
        // Día 15: pagó hasta ayer. Lo de hoy no queda "vencido" mañana
        val q = pago("2026-12-14", t("2026-12-15", "10:00"))
        assertEquals("2026-12-31", CierrePago.vencimiento(FrecuenciaPago.QUINCENAL, 0, "2026-12-15", "2026-12-15", q).fecha)
    }

    @Test fun diaCerrado_soloConSalidaMarcada() {
        assertFalse(CierrePago.diaCerrado(u, emptyList(), lunes))
        assertFalse(CierrePago.diaCerrado(u, sinRegreso, lunes))
        assertTrue(CierrePago.diaCerrado(u, sinRegreso + m(lunes, TipoMarcaje.SALIDA, "13:40"), lunes))
    }
}
