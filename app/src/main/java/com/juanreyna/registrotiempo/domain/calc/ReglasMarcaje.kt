package com.juanreyna.registrotiempo.domain.calc

import com.juanreyna.registrotiempo.util.tr

import com.juanreyna.registrotiempo.domain.model.Horario
import com.juanreyna.registrotiempo.domain.model.TipoIncidencia
import com.juanreyna.registrotiempo.domain.model.TipoMarcaje
import com.juanreyna.registrotiempo.util.Fechas

/** Incidencia encontrada en un marcaje: tipo, minutos de diferencia con el horario y detalle legible. */
data class Hallazgo(val tipo: TipoIncidencia, val minutos: Long, val detalle: String)

/**
 * Compara cada marcaje con el horario del colaborador. Pasada la tolerancia (por defecto 5 min) genera una incidencia
 * que el colaborador debe justificar:
 * - Ingreso después de la entrada → Tardanza.
 * - Inicio de descanso antes o después de lo programado → Descanso fuera de horario.
 * - Fin de descanso después de lo programado (o descanso más largo de lo permitido) → Retorno tardío del descanso.
 * - Salida antes de la hora → Salida anticipada; después de la hora → Salida después del horario.
 */
object ReglasMarcaje {

    /** Diferencia con signo (−720..719) entre dos horas del día, en minutos: soporta turnos que cruzan la medianoche. */
    fun diferencia(minutoReal: Int, minutoProgramado: Int): Int = (minutoReal - minutoProgramado + 720).mod(1440) - 720

    fun evaluar(h: Horario, tipo: TipoMarcaje, millis: Long, inicioDescansoMillis: Long? = null): Hallazgo? {
        val tol = h.toleranciaMin.coerceAtLeast(0)
        val hora = Fechas.hhmm(millis)
        val dif = { prog: String -> diferencia(Fechas.minutosDelDia(millis), Horario.minutos(prog)) }
        return when (tipo) {
            TipoMarcaje.INGRESO -> dif(h.entrada).takeIf { it > tol }
                ?.let { Hallazgo(TipoIncidencia.TARDANZA, it.toLong(), tr("Ingresó a las {0} · {1} min tarde (entrada {2})", hora, it, h.entrada)) }

            // Si ese día no tiene descanso programado, el descanso no se compara con ninguna hora
            TipoMarcaje.INICIO_DESCANSO -> if (h.minutosDescansoProgramado == 0) null else dif(h.inicioDescanso).takeIf { kotlin.math.abs(it) > tol }?.let {
                Hallazgo(
                    TipoIncidencia.DESCANSO_FUERA_HORARIO, kotlin.math.abs(it).toLong(),
                    tr("Salió a descanso a las {0} · {1} min {2} (descanso {3}–{4})", hora, kotlin.math.abs(it), if (it < 0) "antes" else tr("después"), h.inicioDescanso, h.finDescanso)
                )
            }

            TipoMarcaje.FIN_DESCANSO -> if (h.minutosDescansoProgramado == 0) null else {
                val tarde = dif(h.finDescanso)
                val exceso = inicioDescansoMillis?.let { ((millis - it) / 60_000).toInt() - h.minutosDescansoProgramado } ?: 0
                when {
                    tarde > tol -> Hallazgo(TipoIncidencia.EXCESO_DESCANSO, tarde.toLong(), tr("Regresó del descanso a las {0} · {1} min tarde (fin {2})", hora, tarde, h.finDescanso))
                    exceso > tol -> Hallazgo(
                        TipoIncidencia.EXCESO_DESCANSO, exceso.toLong(),
                        tr("Descanso de {0} · {1} min más de lo permitido", Fechas.duracion((exceso + h.minutosDescansoProgramado).toLong()), exceso)
                    )
                    else -> null
                }
            }

            // Las idas a SS.HH. no se comparan con el horario: solo se descuentan del tiempo pagado
            TipoMarcaje.INICIO_SSHH, TipoMarcaje.FIN_SSHH -> null

            TipoMarcaje.SALIDA -> {
                val d = dif(h.salida)
                when {
                    d < -tol -> Hallazgo(TipoIncidencia.SALIDA_ANTICIPADA, -d.toLong(), tr("Salió a las {0} · {1} min antes (salida {2})", hora, -d, h.salida))
                    d > tol -> Hallazgo(TipoIncidencia.SALIDA_TARDIA, d.toLong(), tr("Salió a las {0} · {1} min después (salida {2})", hora, d, h.salida))
                    else -> null
                }
            }
        }
    }
}
