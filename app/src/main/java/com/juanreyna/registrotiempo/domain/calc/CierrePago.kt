package com.juanreyna.registrotiempo.domain.calc

import com.juanreyna.registrotiempo.util.tr

import com.juanreyna.registrotiempo.domain.model.Descuento
import com.juanreyna.registrotiempo.domain.model.FrecuenciaPago
import com.juanreyna.registrotiempo.domain.model.Marcaje
import com.juanreyna.registrotiempo.domain.model.Pago
import com.juanreyna.registrotiempo.domain.model.Usuario
import com.juanreyna.registrotiempo.util.Fechas

/** Lo que se le debe a un colaborador en un periodo: días, horas, bruto, descuentos y neto. */
data class Liquidacion(
    val desde: String,
    val hasta: String,
    val dias: List<DiaTrabajado>,
    val descuentos: List<Descuento>,
    val valorHora: Double
) {
    val minutos: Long get() = dias.sumOf { it.minutosEfectivos }
    val horas: Double get() = minutos / 60.0
    val diasTrabajados: Int get() = dias.count { it.minutosEfectivos > 0 }
    val bruto: Double get() = dias.sumOf { it.minutosEfectivos / 60.0 * valorHora }.r2()
    val totalDescuentos: Double get() = descuentos.sumOf { it.monto }.r2()
    /** Monto a pagar: nunca negativo (si los descuentos superan lo ganado, el saldo queda en cero). */
    val neto: Double get() = (bruto - totalDescuentos).coerceAtLeast(0.0).r2()
    val vacia: Boolean get() = minutos == 0L && descuentos.isEmpty()
}

/** Situación del siguiente pago de un colaborador según la frecuencia de la empresa. */
data class Vencimiento(val fecha: String, val diasRestantes: Int) {
    val vencido get() = diasRestantes < 0
    val esHoy get() = diasRestantes == 0
    val texto: String get() = when {
        diasRestantes < -1 -> tr("Vencido hace {0} días", -diasRestantes)
        diasRestantes == -1 -> tr("Vencido desde ayer")
        diasRestantes == 0 -> tr("Hoy toca pagar")
        diasRestantes == 1 -> tr("Mañana toca pagar")
        else -> tr("Pago en {0} días · {1}", diasRestantes, Fechas.diaCorto(fecha))
    }
}

/**
 * Cierres de pago (Premium).
 * El empleador marca "pagado hasta tal día": lo trabajado hasta esa fecha queda saldado y el contador
 * "por cobrar" del colaborador empieza otra vez desde cero al día siguiente.
 */
object CierrePago {

    /** Máximo de meses hacia atrás que se cargan para calcular lo pendiente. */
    const val MESES_MAXIMO = 6

    /**
     * Primer día aún no pagado: el siguiente al último cierre o, si nunca se le pagó con la app,
     * el inicio del mes en curso (nunca antes de la fecha en que ingresó).
     */
    fun inicioPendiente(u: Usuario, pagos: List<Pago>, hoy: String = Fechas.hoy()): String {
        val ultimo = pagos.filter { it.colaboradorId == u.uid && it.adminId == u.adminId }.maxOfOrNull { it.hasta }
        if (ultimo != null) return Fechas.sumarDias(ultimo, 1)
        val inicioMes = hoy.take(7) + "-01"
        val ingreso = ResumenMensual.fechaIngreso(u)
        return if (ingreso != null && ingreso > inicioMes && ingreso <= hoy) ingreso else inicioMes
    }

    /** Liquida lo trabajado de [desde] a [hasta] (incluidos) con la tarifa actual del colaborador. */
    fun liquidar(
        u: Usuario, marcajes: List<Marcaje>, descuentos: List<Descuento>,
        desde: String, hasta: String, ahoraMillis: Long = System.currentTimeMillis()
    ): Liquidacion {
        val propios = marcajes.filter { it.colaboradorId == u.uid && it.adminId == u.adminId && it.fecha in desde..hasta }
        return Liquidacion(
            desde = desde,
            hasta = hasta,
            dias = ResumenMensual.diasDe(propios, ahoraMillis, u.horario),
            descuentos = descuentos.filter { it.colaboradorId == u.uid && it.adminId == u.adminId && it.fecha in desde..hasta }
                .sortedBy { it.fecha },
            valorHora = u.configPago.valorHora
        )
    }

    /** Meses "yyyy-MM" que hay que leer para liquidar desde [desde] hasta hoy (como máximo [MESES_MAXIMO]). */
    fun mesesPara(desde: String, hoy: String = Fechas.hoy()): List<String> =
        Fechas.mesesEntre(minOf(desde, hoy), hoy).takeLast(MESES_MAXIMO)

    /** Primer día de pago en o después de [desde] según la frecuencia. */
    fun diaDePago(frecuencia: FrecuenciaPago, diaPago: Int, desde: String): String = when (frecuencia) {
        FrecuenciaPago.DIARIA -> desde
        FrecuenciaPago.SEMANAL -> {
            val objetivo = diaPago.coerceIn(1, 7)
            val actual = Fechas.diaSemanaIso(desde)
            Fechas.sumarDias(desde, (objetivo - actual + 7) % 7)
        }
        FrecuenciaPago.QUINCENAL -> {
            val mes = desde.take(7)
            val quince = "${mes}-15"
            if (desde <= quince) quince else Fechas.diasDelMes(mes).last()
        }
        FrecuenciaPago.MENSUAL -> {
            val enMes = { mes: String -> Fechas.diasDelMes(mes).let { d -> d[(diaPago.coerceIn(1, 31) - 1).coerceAtMost(d.size - 1)] } }
            val este = enMes(desde.take(7))
            if (desde <= este) este else enMes(Fechas.mesSiguiente(desde.take(7)))
        }
    }

    /** Próximo pago de un periodo pendiente que empezó en [desde]. */
    fun vencimiento(frecuencia: FrecuenciaPago, diaPago: Int, desde: String, hoy: String = Fechas.hoy()): Vencimiento {
        val fecha = diaDePago(frecuencia, diaPago, minOf(desde, hoy))
        return Vencimiento(fecha, Fechas.diasEntre(hoy, fecha))
    }

    /** "Viernes de cada semana", "Día 30 de cada mes", etc. */
    fun textoFrecuencia(frecuencia: FrecuenciaPago, diaPago: Int): String = when (frecuencia) {
        FrecuenciaPago.DIARIA -> tr("Pago diario, al cerrar cada jornada")
        FrecuenciaPago.SEMANAL -> tr("Cada {0}", DIAS_SEMANA[diaPago.coerceIn(1, 7) - 1].lowercase())
        FrecuenciaPago.QUINCENAL -> tr("El 15 y el último día de cada mes")
        FrecuenciaPago.MENSUAL -> if (diaPago >= 31) tr("El último día de cada mes") else tr("El día {0} de cada mes", diaPago)
    }

    val DIAS_SEMANA = listOf(tr("Lunes"), tr("Martes"), tr("Miércoles"), tr("Jueves"), tr("Viernes"), tr("Sábado"), tr("Domingo"))
}
