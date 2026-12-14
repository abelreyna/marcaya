package com.juanreyna.registrotiempo.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Utilidades de fecha en zona horaria de Perú (America/Lima). La hora oficial siempre viene del servidor. */
object Fechas {
    val zonaLima: TimeZone = TimeZone.getTimeZone("America/Lima")
    private fun fmt(patron: String) = SimpleDateFormat(patron, I18n.locale).apply { timeZone = zonaLima }

    fun hoy(): String = fmt("yyyy-MM-dd").format(Date())

    /** "2026-11-22" + "17:30" → milisegundos en hora de Lima. */
    fun millisDe(fecha: String, hhmm: String): Long = fmt("yyyy-MM-dd HH:mm").parse("$fecha $hhmm")!!.time
    fun hhmm(millis: Long): String = fmt("HH:mm").format(Date(millis))
    fun hhmmOpt(millis: Long?): String = millis?.let { hhmm(it) } ?: "--:--"
    fun fechaDe(millis: Long): String = fmt("yyyy-MM-dd").format(Date(millis))

    /** Día de la semana ISO (1 = lunes … 7 = domingo) de "AAAA-MM-DD". */
    fun diaSemanaIso(fecha: String): Int {
        val c = Calendar.getInstance(zonaLima).apply { time = fmt("yyyy-MM-dd").parse(fecha)!! }
        return (c.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1
    }

    /** Todas las fechas "AAAA-MM-DD" del mes "AAAA-MM". */
    fun diasDelMes(mes: String): List<String> = runCatching {
        val c = Calendar.getInstance(zonaLima).apply { time = fmt("yyyy-MM").parse(mes)!! }
        val n = c.getActualMaximum(Calendar.DAY_OF_MONTH)
        (1..n).map { "$mes-%02d".format(it) }
    }.getOrDefault(emptyList())
    /** "2026-11-24" → "24/11/2026". */
    fun fechaCorta(fecha: String): String = fecha.split("-").takeIf { it.size == 3 }?.let { "${it[2]}/${it[1]}/${it[0]}" } ?: fecha
    fun mesActual(): String = fmt("yyyy-MM").format(Date())
    fun hora(millis: Long?): String = millis?.let { fmt("HH:mm:ss").format(Date(it)) } ?: "--:--"
    fun fechaLarga(millis: Long): String = fmt(when (I18n.actual) {
        "en" -> "EEEE, MMMM d, yyyy"
        "fr" -> "EEEE d MMMM yyyy"
        "pt" -> "EEEE, d 'de' MMMM 'de' yyyy"
        else -> "EEEE d 'de' MMMM, yyyy"
    }).format(Date(millis))
    fun etiquetaMes(mes: String): String = runCatching {
        fmt("MMMM yyyy").format(fmt("yyyy-MM").parse(mes)!!).replaceFirstChar { it.uppercase() }
    }.getOrDefault(mes)

    fun mesAnterior(mes: String): String {
        val c = Calendar.getInstance(zonaLima).apply { time = fmt("yyyy-MM").parse(mes)!!; add(Calendar.MONTH, -1) }
        return fmt("yyyy-MM").format(c.time)
    }

    /** "2026-11-17" → ("Mar", "17", "Nov") para la insignia del historial. */
    fun partesFecha(fecha: String): Triple<String, String, String> = runCatching {
        val d = fmt("yyyy-MM-dd").parse(fecha)!!
        Triple(
            fmt("EEE").format(d).take(3).replaceFirstChar { it.uppercase() },
            fmt("d").format(d),
            fmt("MMM").format(d).take(3).replaceFirstChar { it.uppercase() }
        )
    }.getOrDefault(Triple("", fecha, ""))

    fun horaCorta(millis: Long?): String = millis?.let { fmt("hh:mm a").format(Date(it)).uppercase() } ?: "--:--"

    fun mesSiguiente(mes: String): String {
        val c = Calendar.getInstance(zonaLima).apply { time = fmt("yyyy-MM").parse(mes)!!; add(Calendar.MONTH, 1) }
        return fmt("yyyy-MM").format(c.time)
    }

    /** Tardanza calculada con la hora oficial del servidor (tolerancia de 5 minutos). */
    fun esTardanza(ingresoMillis: Long?, horaEsperada: String, toleranciaMin: Int = 5): Boolean =
        ingresoMillis != null && minutosDelDia(ingresoMillis) > parseHora(horaEsperada) + toleranciaMin

    /** Minutos desde medianoche (hora Lima) del instante indicado. */
    fun minutosDelDia(millis: Long): Int {
        val c = Calendar.getInstance(zonaLima).apply { timeInMillis = millis }
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    fun parseHora(hhmm: String): Int = runCatching {
        val (h, m) = hhmm.split(":").map { it.trim().toInt() }
        h * 60 + m
    }.getOrDefault(8 * 60)

    /** "2026-12-12" + n días → "2026-12-12" desplazada (n puede ser negativo). */
    fun sumarDias(fecha: String, n: Int): String {
        val c = Calendar.getInstance(zonaLima).apply { time = fmt("yyyy-MM-dd").parse(fecha)!!; add(Calendar.DAY_OF_MONTH, n) }
        return fmt("yyyy-MM-dd").format(c.time)
    }

    /** Días de [desde] a [hasta] ("yyyy-MM-dd"); negativo si [hasta] es anterior. */
    fun diasEntre(desde: String, hasta: String): Int {
        val a = fmt("yyyy-MM-dd").parse(desde)!!.time
        val b = fmt("yyyy-MM-dd").parse(hasta)!!.time
        return Math.round((b - a) / 86_400_000.0).toInt()
    }

    /** "2026-12-12" → "sáb 12/12". */
    fun diaCorto(fecha: String): String = runCatching {
        val d = fmt("yyyy-MM-dd").parse(fecha)!!
        fmt("EEE dd/MM").format(d).replace(".", "")
    }.getOrDefault(fecha)

    /** Meses "yyyy-MM" de [desde] a [hasta], ambos incluidos. */
    fun mesesEntre(desde: String, hasta: String): List<String> {
        val res = mutableListOf<String>()
        var m = desde.take(7)
        while (m <= hasta.take(7) && res.size < 36) { res += m; m = mesSiguiente(m) }
        return res
    }

    fun duracion(minutos: Long): String = "%dh %02dm".format(minutos / 60, minutos % 60)
}
