package com.juanreyna.registrotiempo

import com.juanreyna.registrotiempo.domain.calc.DetectorIncidencias
import com.juanreyna.registrotiempo.domain.calc.ResumenMensual
import com.juanreyna.registrotiempo.domain.model.*
import com.juanreyna.registrotiempo.util.Fechas
import org.junit.Assert.assertEquals
import org.junit.Test

class TrabajadorConfianzaTest {
    private fun t(f: String, hm: String) = Fechas.millisDe(f, hm)
    private fun m(f: String, tipo: TipoMarcaje, hm: String, dentro: Boolean = true) =
        Marcaje(colaboradorId = "c1", adminId = "a1", tipo = tipo, timestampMillis = t(f, hm), fecha = f, mes = f.take(7), dentroGeocerca = dentro)

    private fun usuario(confianza: Boolean) = Usuario(
        uid = "c1", adminId = "a1", nombre = "Ana", creadoMillis = t("2026-11-17", "00:00"),
        configPago = ConfigPago(modo = ModoPago.AVANZADO, sueldoBase = 2400.0, trabajadorConfianza = confianza)
    )

    // Martes 17: tarde y sale después · miércoles 18: sale antes, fuera de zona · jueves 19: falta · viernes 20: sin salida
    private val ms = listOf(
        m("2026-11-17", TipoMarcaje.INGRESO, "08:40"), m("2026-11-17", TipoMarcaje.SALIDA, "19:00"),
        m("2026-11-18", TipoMarcaje.INGRESO, "08:00", dentro = false), m("2026-11-18", TipoMarcaje.SALIDA, "15:00"),
        m("2026-11-20", TipoMarcaje.INGRESO, "09:00")
    )
    private val ahora = t("2026-11-20", "23:30")

    private fun tipos(confianza: Boolean) =
        DetectorIncidencias.detectar(usuario(confianza), ms, emptyList(), "2026-11", ahora).map { it.tipo }.toSet()

    @Test fun normal_avisaEntradaYSalida() {
        assertEquals(
            setOf(TipoIncidencia.TARDANZA, TipoIncidencia.SALIDA_TARDIA, TipoIncidencia.SALIDA_ANTICIPADA,
                TipoIncidencia.FUERA_GEOCERCA, TipoIncidencia.FALTA, TipoIncidencia.SIN_SALIDA), tipos(false)
        )
    }

    @Test fun deConfianza_soloFueraDeZonaYSinSalida() {
        assertEquals(setOf(TipoIncidencia.FUERA_GEOCERCA, TipoIncidencia.SIN_SALIDA), tipos(true))
    }

    @Test fun deConfianza_descansoSinRegreso_avisaQueNoMarcoSalida() {
        val dia = listOf(m("2026-11-20", TipoMarcaje.INGRESO, "09:00"), m("2026-11-20", TipoMarcaje.INICIO_DESCANSO, "11:00"))
        fun de(c: Boolean) = DetectorIncidencias.detectar(usuario(c), dia, emptyList(), "2026-11", ahora).filter { it.fecha == "2026-11-20" }.map { it.tipo }
        assertEquals(listOf(TipoIncidencia.SIN_SALIDA), de(true))
        assertEquals(false, TipoIncidencia.SIN_SALIDA in de(false))
    }

    @Test fun deConfianza_horasYPlanillaNoCambian() {
        fun periodo(c: Boolean) = ResumenMensual.periodoDe(usuario(c), ms, emptyList(), "2026-11", ahora)
        assertEquals(periodo(false), periodo(true))
        fun boleta(c: Boolean) = ResumenMensual.construir(listOf(usuario(c)), ms, ahora, "2026-11").single()
        assertEquals(boleta(false).dias, boleta(true).dias)
        assertEquals(boleta(false).boleta.netoAPagar, boleta(true).boleta.netoAPagar, 0.0)
    }
}
