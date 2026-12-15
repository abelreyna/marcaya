package com.juanreyna.registrotiempo.domain.calc

import com.juanreyna.registrotiempo.util.Fechas

/**
 * Caché de meses cerrados. Un marcaje nunca se modifica (lo impiden las reglas): solo se puede agregar una salida
 * olvidada o borrar el historial. Por eso, para un mes que ya terminó basta preguntar al servidor cuántos hay
 * (1 lectura por cada 1 000) y, si el teléfono tiene los mismos, usar su copia en vez de descargarlos otra vez.
 */
object MesCerrado {
    /** El mes en curso cambia a cada momento: siempre se lee en vivo. */
    fun estaCerrado(mes: String, mesActual: String = Fechas.mesActual()): Boolean = mes < mesActual

    /**
     * true si la copia del teléfono está completa. [enServidor] es null si no se pudo preguntar.
     * Con marcajes por enviar ([pendientes]) la cuenta no es comparable.
     */
    fun copiaCompleta(guardados: Int, enServidor: Long?, pendientes: Boolean): Boolean =
        guardados > 0 && !pendientes && enServidor == guardados.toLong()
}
