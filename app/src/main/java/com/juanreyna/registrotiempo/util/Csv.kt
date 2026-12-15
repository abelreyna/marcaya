package com.juanreyna.registrotiempo.util

/** Filas CSV seguras para Excel. */
object Csv {
    fun fila(vararg valores: Any?): String = valores.joinToString(";") { celda(it) }

    /**
     * El nombre lo escribe el propio colaborador: si empieza con = + - @ Excel lo ejecutaría como fórmula al abrir
     * el reporte del empleador. Se antepone un apóstrofo para que quede como texto. Los números no se alteran.
     */
    fun celda(valor: Any?): String {
        val t = valor?.toString().orEmpty()
        val esNumero = t.matches(Regex("-?[0-9]+([.,][0-9]+)?"))
        val seguro = if (!esNumero && t.isNotEmpty() && t.trimStart().firstOrNull().let { it == null || it in "=+-@" || t[0] in "\t\r\n" }) "'$t" else t
        return if (seguro.any { it in ";\"\r\n" }) "\"" + seguro.replace("\"", "\"\"") + "\"" else seguro
    }
}
