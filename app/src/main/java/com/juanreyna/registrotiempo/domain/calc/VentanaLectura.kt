package com.juanreyna.registrotiempo.domain.calc

import com.juanreyna.registrotiempo.domain.model.Justificacion
import com.juanreyna.registrotiempo.util.Fechas

/**
 * Cuánto historial lee el administrador de entrada. Firestore cobra por documento leído (no por el tamaño
 * de la colección), así que lo antiguo se consulta solo cuando hace falta.
 */
object VentanaLectura {
    /** Días de pagos que se cargan al abrir; los anteriores, con «Ver pagos anteriores». */
    const val DIAS_PAGOS = 365

    /** Primer día de las justificaciones en vivo: el mes indicado y los dos anteriores. */
    fun justificacionesDesde(mes: String = Fechas.mesActual()): String =
        Fechas.mesAnterior(Fechas.mesAnterior(mes)) + "-01"

    fun pagosDesde(hoy: String = Fechas.hoy()): String = Fechas.sumarDias(hoy, -DIAS_PAGOS)

    /** Une las pendientes (de cualquier fecha) con las recientes sin repetir; si difieren, vale la reciente. */
    fun unir(pendientes: List<Justificacion>, recientes: List<Justificacion>): List<Justificacion> =
        (pendientes + recientes).associateBy { it.id }.values.sortedByDescending { it.creadoMillis ?: 0 }
}
