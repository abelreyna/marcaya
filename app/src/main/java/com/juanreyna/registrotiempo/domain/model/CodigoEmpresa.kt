package com.juanreyna.registrotiempo.domain.model

import java.security.SecureRandom

/**
 * Código de Administrador. Los nuevos llevan cinco letras (ADM-8392-KXWTR): unos 51 000 millones de combinaciones,
 * imposibles de encontrar probando. Los antiguos de una letra (ADM-8392-X) siguen siendo válidos.
 */
object CodigoEmpresa {
    const val LARGO_MAXIMO = 14
    private const val LETRAS = "ABCDEFGHJKMNPQRSTUVWXYZ" // sin I, L ni O: se confunden con números al dictarlas
    private val formato = Regex("ADM-[0-9]{4}-([A-Z]|[A-Z]{5})")
    private val azar = SecureRandom()

    fun generar(): String =
        "ADM-" + (1..4).map { azar.nextInt(10) }.joinToString("") + "-" + (1..5).map { LETRAS[azar.nextInt(LETRAS.length)] }.joinToString("")

    fun esValido(codigo: String): Boolean = formato.matches(codigo.trim())
}
