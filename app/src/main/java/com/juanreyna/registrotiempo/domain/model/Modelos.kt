package com.juanreyna.registrotiempo.domain.model

import com.juanreyna.registrotiempo.util.tr

/** Roles soportados por la aplicación. */
enum class Rol { ADMINISTRADOR, COLABORADOR }

/** Modalidad de cálculo salarial seleccionable por el Administrador. */
enum class ModoPago { SIMPLE, AVANZADO }

/** Regímenes laborales soportados en el Modo Avanzado Perú. */
enum class RegimenLaboral(val etiqueta: String) {
    GENERAL(tr("Régimen General")),
    MICROEMPRESA(tr("REMYPE — Microempresa")),
    PEQUENA_EMPRESA(tr("REMYPE — Pequeña Empresa"))
}

enum class SistemaPension(val etiqueta: String) {
    ONP("ONP"),
    AFP_INTEGRA(tr("AFP Integra")),
    AFP_PRIMA(tr("AFP Prima")),
    AFP_PROFUTURO(tr("AFP Profuturo")),
    AFP_HABITAT(tr("AFP Hábitat"))
}

enum class Moneda(val simbolo: String) { PEN("S/"), USD("$") }

enum class TipoMarcaje(val etiqueta: String, val requiereRostro: Boolean) {
    // Rostro solo al iniciar el turno de la mañana (Ingreso) y el de la tarde (Fin Descanso)
    INGRESO(tr("Ingreso"), true),
    INICIO_DESCANSO(tr("Inicio Descanso"), false),
    FIN_DESCANSO(tr("Fin Descanso"), true),
    SALIDA(tr("Salida"), false),
    // Permiso a los servicios higiénicos: pausa sin pago; lo puede marcar el colaborador o el empleador
    INICIO_SSHH(tr("Ida a SS.HH."), false),
    FIN_SSHH(tr("Regreso de SS.HH."), false)
}

enum class EstadoColaborador(val etiqueta: String) {
    SIN_MARCAR(tr("Sin marcar")),
    DENTRO_AREA(tr("Dentro del área")),
    EN_DESCANSO(tr("En descanso")),
    EN_SSHH(tr("En SS.HH.")),
    FUERA_RANGO(tr("Fuera de rango")),
    TARDANZA(tr("Tardanza")),
    JORNADA_CERRADA(tr("Jornada cerrada"))
}

enum class EstadoJustificacion { PENDIENTE, APROBADA, RECHAZADA }

/** Tipos de incidencia de asistencia detectados automáticamente a partir del horario. */
enum class TipoIncidencia(val etiqueta: String) {
    FALTA(tr("Falta (inasistencia)")),
    TARDANZA(tr("Tardanza en ingreso")),
    DESCANSO_FUERA_HORARIO(tr("Descanso fuera de horario")),
    EXCESO_DESCANSO(tr("Retorno tardío del descanso")),
    SALIDA_ANTICIPADA(tr("Salida anticipada")),
    SALIDA_TARDIA(tr("Salida después del horario")),
    SIN_SALIDA(tr("No marcó salida")),
    FUERA_GEOCERCA(tr("Marcaje fuera de la zona"));

    companion object {
        /** Lo único que se avisa de los trabajadores de confianza. */
        val DE_CONFIANZA = setOf(FUERA_GEOCERCA, SIN_SALIDA)
    }
}

/** Estado de una incidencia según su justificación. */
enum class EstadoIncidencia(val etiqueta: String) {
    POR_JUSTIFICAR(tr("Por justificar")),
    EN_REVISION(tr("En revisión")),
    JUSTIFICADA(tr("Justificada")),
    NO_AUTORIZADA(tr("No autorizada"))
}

/** Motivos de justificación; [aplica] indica a qué incidencias corresponde (vacío = a todas). */
enum class MotivoJustificacion(val etiqueta: String, val aplica: Set<TipoIncidencia> = emptySet()) {
    DESCANSO_MEDICO(tr("Enfermedad / descanso médico"), setOf(TipoIncidencia.FALTA, TipoIncidencia.TARDANZA, TipoIncidencia.SALIDA_ANTICIPADA)),
    CITA_MEDICA(tr("Cita médica"), setOf(TipoIncidencia.FALTA, TipoIncidencia.TARDANZA, TipoIncidencia.SALIDA_ANTICIPADA, TipoIncidencia.EXCESO_DESCANSO, TipoIncidencia.DESCANSO_FUERA_HORARIO)),
    EMERGENCIA_FAMILIAR(tr("Emergencia familiar"), setOf(TipoIncidencia.FALTA, TipoIncidencia.TARDANZA, TipoIncidencia.SALIDA_ANTICIPADA, TipoIncidencia.EXCESO_DESCANSO, TipoIncidencia.DESCANSO_FUERA_HORARIO)),
    DUELO(tr("Fallecimiento de familiar (duelo)"), setOf(TipoIncidencia.FALTA, TipoIncidencia.SALIDA_ANTICIPADA)),
    TRANSPORTE(tr("Problemas de transporte / tránsito"), setOf(TipoIncidencia.TARDANZA, TipoIncidencia.EXCESO_DESCANSO)),
    PERMISO_AUTORIZADO(tr("Permiso autorizado por el jefe"), setOf(TipoIncidencia.FALTA, TipoIncidencia.TARDANZA, TipoIncidencia.SALIDA_ANTICIPADA, TipoIncidencia.EXCESO_DESCANSO, TipoIncidencia.DESCANSO_FUERA_HORARIO, TipoIncidencia.SALIDA_TARDIA)),
    HORAS_EXTRA(tr("Horas extras / trabajo pendiente"), setOf(TipoIncidencia.SALIDA_TARDIA, TipoIncidencia.DESCANSO_FUERA_HORARIO)),
    ATENCION_CLIENTE(tr("Atención a cliente o urgencia del trabajo"), setOf(TipoIncidencia.SALIDA_TARDIA, TipoIncidencia.DESCANSO_FUERA_HORARIO, TipoIncidencia.EXCESO_DESCANSO)),
    VACACIONES(tr("Vacaciones"), setOf(TipoIncidencia.FALTA)),
    LICENCIA(tr("Licencia (maternidad, paternidad u otra)"), setOf(TipoIncidencia.FALTA)),
    TRAMITE(tr("Trámite personal / judicial"), setOf(TipoIncidencia.FALTA, TipoIncidencia.TARDANZA, TipoIncidencia.SALIDA_ANTICIPADA)),
    COMISION_SERVICIOS(tr("Comisión de servicios"), setOf(TipoIncidencia.FALTA, TipoIncidencia.FUERA_GEOCERCA, TipoIncidencia.SALIDA_ANTICIPADA, TipoIncidencia.TARDANZA)),
    TRABAJO_CAMPO(tr("Trabajo de campo"), setOf(TipoIncidencia.FUERA_GEOCERCA, TipoIncidencia.FALTA, TipoIncidencia.SIN_SALIDA)),
    CAPACITACION(tr("Capacitación / curso"), setOf(TipoIncidencia.FALTA, TipoIncidencia.TARDANZA, TipoIncidencia.SALIDA_ANTICIPADA)),
    OLVIDO_MARCAJE(tr("Olvidé marcar a tiempo"), setOf(TipoIncidencia.SIN_SALIDA, TipoIncidencia.SALIDA_TARDIA, TipoIncidencia.DESCANSO_FUERA_HORARIO, TipoIncidencia.EXCESO_DESCANSO)),
    PROBLEMA_TECNICO(tr("Problemas técnicos (app / GPS / celular)")),
    OTRO(tr("Otro"));

    companion object {
        fun para(tipo: TipoIncidencia?): List<MotivoJustificacion> =
            if (tipo == null) entries else entries.filter { it.aplica.isEmpty() || tipo in it.aplica }
    }
}

/** Configuración de pago individual del colaborador. */
data class ConfigPago(
    val modo: ModoPago = ModoPago.SIMPLE,
    val tarifaPorHora: Double = 0.0,
    val sueldoBase: Double = 0.0,
    val regimen: RegimenLaboral = RegimenLaboral.GENERAL,
    val asignacionFamiliar: Boolean = false,
    val sistemaPension: SistemaPension = SistemaPension.ONP,
    val comisionMixta: Boolean = false,
    /** Modo Simple: recargo (%) de las 2 primeras horas extra del día y desde la tercera. */
    val recargoExtra1: Double = 25.0,
    val recargoExtra2: Double = 35.0,
    /** Datos de la boleta (Modo Avanzado): cargo, código CUSPP de la AFP y fecha de ingreso "yyyy-MM-dd". */
    val cargo: String = "",
    val cuspp: String = "",
    val fechaIngreso: String = "",
    /**
     * Modo Avanzado: true = remuneración por hora (se paga cada hora trabajada × [tarifaPorHora], con beneficios de ley);
     * false = sueldo mensual fijo ([sueldoBase] por 30 días).
     */
    val pagoPorHora: Boolean = false,
    /** Datos completos para la planilla y la boleta (Modo Avanzado): apellidos y nombres como en el DNI, y centro de costo. */
    val apellidoPaterno: String = "",
    val apellidoMaterno: String = "",
    val nombres: String = "",
    val centroCosto: String = "",
    /**
     * Trabajador de confianza: solo se avisa si marca fuera de la zona o no marca su salida. No cambia horas ni pagos.
     * Va dentro de configPago porque las reglas de Firestore solo dejan que lo cambie el administrador.
     */
    val trabajadorConfianza: Boolean = false
) {
    /** Valor de una hora ordinaria: tarifa (Simple o Avanzado por hora) o sueldo mensual ÷ 240 h. */
    val valorHora: Double get() = if (modo == ModoPago.SIMPLE || pagoPorHora) tarifaPorHora else sueldoBase / 240.0
}

/** Horas de un día concreto de la semana. Sin descanso: inicio y fin de descanso iguales. */
data class Turno(val entrada: String, val inicioDescanso: String, val finDescanso: String, val salida: String) {
    val tieneDescanso: Boolean get() = inicioDescanso != finDescanso
}

/**
 * Horario de trabajo del colaborador (horas "HH:mm", zona Lima).
 * - [turnos]: horas propias de algunos días (ISO 1 = lunes … 7 = domingo); los demás días usan el horario general.
 * - Ingreso después de [entrada] + [toleranciaMin] → tardanza.
 * - Descanso más largo que el programado + tolerancia → exceso de descanso (no se paga).
 * - Salida después de [salida] + tolerancia → horas extras (desde la hora de salida programada).
 */
data class Horario(
    val entrada: String = "08:00",
    val inicioDescanso: String = "13:00",
    val finDescanso: String = "14:00",
    val salida: String = "17:00",
    val toleranciaMin: Int = 5,
    /** Días laborables (ISO: 1 = lunes … 7 = domingo). Por defecto lunes a sábado. */
    val diasLaborables: List<Int> = listOf(1, 2, 3, 4, 5, 6),
    val turnos: Map<Int, Turno> = emptyMap()
) {
    fun trabajaEl(diaIso: Int) = diaIso in diasLaborables

    val turnoGeneral: Turno get() = Turno(entrada, inicioDescanso, finDescanso, salida)

    /** true si algún día laborable tiene horas propias. */
    val porDia: Boolean get() = turnos.keys.any { it in diasLaborables }

    /** Horario efectivo de un día de la semana: las horas propias de ese día o, si no tiene, las generales. */
    fun delDia(diaIso: Int): Horario = turnos[diaIso]?.let {
        copy(entrada = it.entrada, inicioDescanso = it.inicioDescanso, finDescanso = it.finDescanso, salida = it.salida, turnos = emptyMap())
    } ?: this

    /** Horario efectivo de una fecha "yyyy-MM-dd". */
    fun deFecha(fecha: String): Horario = if (turnos.isEmpty()) this else delDia(com.juanreyna.registrotiempo.util.Fechas.diaSemanaIso(fecha))

    val minutosDescansoProgramado: Int get() = diferencia(inicioDescanso, finDescanso)
    val minutosJornadaProgramada: Int get() = diferencia(entrada, salida) - minutosDescansoProgramado

    private fun diferencia(desde: String, hasta: String): Int {
        val d = minutos(hasta) - minutos(desde)
        return if (d < 0) d + 24 * 60 else d
    }

    companion object {
        private val FORMATO = Regex("([01]\\d|2[0-3]):[0-5]\\d")
        fun esHoraValida(h: String) = FORMATO.matches(h)
        fun minutos(h: String): Int = runCatching { h.split(":").let { it[0].trim().toInt() * 60 + it[1].trim().toInt() } }.getOrDefault(0)
    }
}

data class Usuario(
    val uid: String = "",
    val rol: Rol = Rol.COLABORADOR,
    val adminId: String = "",
    val nombre: String = "",
    val correo: String = "",
    val dni: String = "",
    val tipoDocumento: TipoDocumento = TipoDocumento.DNI,
    val telefono: String = "",
    val activo: Boolean = true,
    val horario: Horario = Horario(),
    val configPago: ConfigPago = ConfigPago(),
    /** Foto de perfil como JPEG 320×320 en Base64 (vacía = iniciales). Se guarda en Firestore: sin Firebase Storage. */
    val foto: String = "",
    /** Fecha de registro: las faltas se cuentan desde ese día. */
    val creadoMillis: Long? = null
) {
    /** false si esa incidencia no se avisa: de los trabajadores de confianza solo importan [TipoIncidencia.DE_CONFIANZA]. */
    fun controla(tipo: TipoIncidencia): Boolean = !configPago.trabajadorConfianza || tipo in TipoIncidencia.DE_CONFIANZA
}

data class Geocerca(
    val nombre: String = tr("Oficina Central"),
    val latitud: Double = -12.046374,
    val longitud: Double = -77.042793,
    val radioMetros: Double = 100.0
)

data class Empresa(
    val adminId: String = "",
    val nombreComercial: String = "",
    val codigoAdministrador: String = "",
    val plan: String = "FREE",
    val fechaCreacionMillis: Long = 0L,
    val moneda: Moneda = Moneda.PEN,
    val modoPagoGlobal: ModoPago = ModoPago.SIMPLE,
    val geocerca: Geocerca = Geocerca(),
    /** Datos del empleador exigidos en boletas y registros (DS 001-98-TR, DS 004-2006-TR). */
    val ruc: String = "",
    val razonSocial: String = "",
    /** Horario que se asigna automáticamente a cada colaborador que se registra con el código (null = no definido). */
    val horarioPredeterminado: Horario? = null,
    /** Permiso a SS.HH. (pausa sin pago): solo aparece si el administrador lo activa. */
    val sshhHabilitado: Boolean = false,
    /** Vigencia de la suscripción Premium pagada con Google Play (la app del administrador la renueva). */
    val premiumHastaMillis: Long = 0L,
    /** Cada cuánto paga el empleador (Premium: cierres de pago). */
    val frecuenciaPago: FrecuenciaPago = FrecuenciaPago.MENSUAL,
    /**
     * Día de pago: semanal = día ISO (1 lunes … 7 domingo); mensual = día del mes (1–31, si el mes es más corto se usa el último);
     * diario y quincenal (15 y fin de mes) no lo usan.
     */
    val diaPago: Int = 31,
    /** Fin de la prueba gratuita de Premium (se concede una sola vez por empresa; 0 = aún no concedida). */
    val pruebaPremiumHastaMillis: Long = 0L
) {
    /** Premium pagado: suscripción de Google Play vigente o plan VIP asignado por el desarrollador. */
    fun esPremiumPagado(ahora: Long = System.currentTimeMillis()) = plan == "VIP" || premiumHastaMillis > ahora

    /** Premium: pagado o dentro de la prueba gratuita. */
    fun esPremium(ahora: Long = System.currentTimeMillis()) = !com.juanreyna.registrotiempo.util.PremiumGate.activo || esPremiumPagado(ahora) || pruebaPremiumHastaMillis > ahora

    fun enPruebaPremium(ahora: Long = System.currentTimeMillis()) = com.juanreyna.registrotiempo.util.PremiumGate.activo && !esPremiumPagado(ahora) && pruebaPremiumHastaMillis > ahora

    /** La prueba ya se usó y terminó, y no se suscribió. */
    fun pruebaTerminada(ahora: Long = System.currentTimeMillis()) = com.juanreyna.registrotiempo.util.PremiumGate.activo && !esPremiumPagado(ahora) && pruebaPremiumHastaMillis in 1..ahora

    /** Días que le quedan a la prueba (redondeado hacia arriba). */
    fun diasPruebaRestantes(ahora: Long = System.currentTimeMillis()): Int =
        if (pruebaPremiumHastaMillis <= ahora) 0 else ((pruebaPremiumHastaMillis - ahora + 86_399_999) / 86_400_000).toInt()
}

data class Marcaje(
    val id: String = "",
    val colaboradorId: String = "",
    val colaboradorNombre: String = "",
    val adminId: String = "",
    val tipo: TipoMarcaje = TipoMarcaje.INGRESO,
    val timestampMillis: Long? = null,
    val fecha: String = "",
    val mes: String = "",
    val latitud: Double = 0.0,
    val longitud: Double = 0.0,
    val distanciaMetros: Double = 0.0,
    val dentroGeocerca: Boolean = false,
    val validacionFacial: Boolean = false,
    /** Salida registrada manualmente por el empleador (olvido de marcaje). */
    val registradoPorAdmin: Boolean = false
)

data class Alerta(
    val id: String,
    val colaboradorNombre: String,
    val tipo: String,
    val detalle: String,
    val creadoMillis: Long?,
    val colaboradorId: String = ""
)

data class Justificacion(
    val id: String = "",
    val colaboradorId: String = "",
    val colaboradorNombre: String = "",
    val adminId: String = "",
    val motivo: MotivoJustificacion = MotivoJustificacion.OTRO,
    val detalle: String = "",
    val fecha: String = "",
    val estado: EstadoJustificacion = EstadoJustificacion.PENDIENTE,
    val creadoMillis: Long? = null,
    /** Incidencia que justifica (null en justificaciones antiguas: cubren cualquier incidencia de esa fecha). */
    val incidencia: TipoIncidencia? = null
)

/**
 * Descuento que el empleador aplica a un colaborador en un día concreto (p. ej. adelanto, daño de material, faltante de caja).
 * Se resta del pago de ese día y del neto del mes. El colaborador solo lo ve: no puede modificarlo.
 */
data class Descuento(
    val id: String = "",
    val colaboradorId: String = "",
    val colaboradorNombre: String = "",
    val adminId: String = "",
    /** Nombre corto del descuento ("Adelanto de sueldo"). */
    val concepto: String = "",
    /** Motivo o explicación para el colaborador. */
    val motivo: String = "",
    val monto: Double = 0.0,
    /** Día al que se aplica, "yyyy-MM-dd". */
    val fecha: String = "",
    val mes: String = "",
    val creadoMillis: Long? = null
)

/** Incidencia detectada en un día, con el estado de su justificación. */
data class Incidencia(
    val colaboradorId: String,
    val colaboradorNombre: String,
    val fecha: String,
    val tipo: TipoIncidencia,
    val minutos: Long,
    val detalle: String,
    val estado: EstadoIncidencia,
    val justificacion: Justificacion?
) {
    val clave get() = "${colaboradorId}|${fecha}|${tipo.name}"
    /** "Falta no autorizada", "Tardanza justificada", etc. */
    val titulo get() = when {
        tipo == TipoIncidencia.FALTA && estado == EstadoIncidencia.NO_AUTORIZADA -> tr("Falta no autorizada")
        tipo == TipoIncidencia.FALTA && estado == EstadoIncidencia.JUSTIFICADA -> tr("Falta justificada")
        tipo == TipoIncidencia.FALTA && estado == EstadoIncidencia.POR_JUSTIFICAR -> tr("Falta injustificada")
        else -> tipo.etiqueta
    }
}

/** Frecuencia con la que el empleador paga a su equipo. */
enum class FrecuenciaPago(val etiqueta: String, val detalle: String) {
    DIARIA(tr("Diario"), tr("Pagas al terminar cada jornada")),
    SEMANAL(tr("Semanal"), tr("Un día fijo de cada semana")),
    QUINCENAL(tr("Quincenal"), tr("El 15 y el último día del mes")),
    MENSUAL(tr("Mensual"), tr("Un día fijo de cada mes"))
}

enum class MetodoPago(val etiqueta: String) {
    EFECTIVO(tr("Efectivo")), YAPE(tr("Yape")), PLIN(tr("Plin")), TRANSFERENCIA(tr("Transferencia")), OTRO(tr("Otro"))
}

/** Estado de un pago: el colaborador confirma que lo recibió o lo observa. */
enum class EstadoPago(val etiqueta: String) {
    PENDIENTE(tr("Por confirmar")), CONFIRMADO(tr("Recibido")), OBSERVADO(tr("Observado"))
}

/**
 * Cierre de pago (Premium): el empleador declara pagado el periodo [desde]–[hasta] (fechas "yyyy-MM-dd", inclusive).
 * Desde el día siguiente a [hasta], el contador "por cobrar" del colaborador vuelve a cero.
 */
data class Pago(
    val id: String = "",
    val adminId: String = "",
    val colaboradorId: String = "",
    val colaboradorNombre: String = "",
    val desde: String = "",
    val hasta: String = "",
    val dias: Int = 0,
    val minutos: Long = 0,
    /** Ganado por horas en el periodo, descuentos del empleador y monto calculado (bruto − descuentos). */
    val bruto: Double = 0.0,
    val descuentos: Double = 0.0,
    val calculado: Double = 0.0,
    /** Monto realmente pagado (el empleador puede ajustarlo: bonos, redondeo, adelantos). */
    val monto: Double = 0.0,
    val metodo: MetodoPago = MetodoPago.EFECTIVO,
    val referencia: String = "",
    val nota: String = "",
    val estado: EstadoPago = EstadoPago.PENDIENTE,
    val observacion: String = "",
    val creadoMillis: Long? = null,
    val respondidoMillis: Long? = null
) {
    /** Diferencia entre lo pagado y lo calculado (positivo = bono o redondeo a favor del colaborador). */
    val ajuste: Double get() = monto - calculado
}
