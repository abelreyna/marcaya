package com.juanreyna.registrotiempo.ui.admin

import com.juanreyna.registrotiempo.util.tr

import com.juanreyna.registrotiempo.domain.calc.ParametrosLegales
import com.juanreyna.registrotiempo.domain.model.TipoDocumento
import com.juanreyna.registrotiempo.util.AvisosIncidencias
import com.juanreyna.registrotiempo.domain.model.TipoIncidencia
import com.juanreyna.registrotiempo.domain.model.EstadoIncidencia
import com.juanreyna.registrotiempo.domain.model.Incidencia
import com.juanreyna.registrotiempo.domain.calc.DetectorIncidencias
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.juanreyna.registrotiempo.data.repository.FirestoreRepository
import com.juanreyna.registrotiempo.domain.calc.JornadaCalculator
import com.juanreyna.registrotiempo.domain.calc.PlanillaPeruCalculator
import com.juanreyna.registrotiempo.domain.calc.ResumenColaborador
import com.juanreyna.registrotiempo.domain.calc.ReporteCostos
import com.juanreyna.registrotiempo.domain.calc.ResumenMensual
import com.juanreyna.registrotiempo.domain.model.Alerta
import com.juanreyna.registrotiempo.domain.model.ConfigPago
import com.juanreyna.registrotiempo.domain.model.Descuento
import com.juanreyna.registrotiempo.domain.model.Empresa
import com.juanreyna.registrotiempo.domain.model.EstadoColaborador
import com.juanreyna.registrotiempo.domain.model.TipoMarcaje
import com.juanreyna.registrotiempo.domain.model.EstadoJustificacion
import com.juanreyna.registrotiempo.domain.model.Geocerca
import com.juanreyna.registrotiempo.domain.model.Justificacion
import com.juanreyna.registrotiempo.domain.model.Marcaje
import com.juanreyna.registrotiempo.domain.model.ModoPago
import com.juanreyna.registrotiempo.domain.model.Horario
import com.juanreyna.registrotiempo.domain.model.Usuario
import com.juanreyna.registrotiempo.util.Fechas
import com.juanreyna.registrotiempo.util.ReportExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import com.juanreyna.registrotiempo.data.repository.AvisoLectura
import com.juanreyna.registrotiempo.data.repository.MarcajesMes
import com.juanreyna.registrotiempo.domain.calc.VentanaLectura
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class FilaMonitoreo(
    val usuario: Usuario,
    val estado: EstadoColaborador,
    val ultimo: Marcaje?,
    val horasHoy: Double,
    val costoHoy: Double,
    val minutosSSHH: Long = 0,
    val inicioSSHHMillis: Long? = null
)

data class UiAdmin(
    val empresa: Empresa? = null,
    val colaboradores: List<Usuario> = emptyList(),
    val filas: List<FilaMonitoreo> = emptyList(),
    val alertas: List<Alerta> = emptyList(),
    val justificaciones: List<Justificacion> = emptyList(),
    val marcajesHoy: List<Marcaje> = emptyList()
) {
    val horasHoy get() = filas.sumOf { it.horasHoy }
    val costoHoy get() = filas.sumOf { it.costoHoy }
    val pendientes get() = justificaciones.count { it.estado == EstadoJustificacion.PENDIENTE }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AdminViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: FirestoreRepository,
    private val suscripcion: com.juanreyna.registrotiempo.data.repository.SuscripcionRepository,
    private val remoteConfig: com.juanreyna.registrotiempo.data.repository.RemoteConfigRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val adminId: String = checkNotNull(savedState["uid"])
    val mensaje = MutableStateFlow<String?>(null)
    val resumenMes = MutableStateFlow<List<ResumenColaborador>?>(null)
    val mesReporte = MutableStateFlow(Fechas.mesActual())

    val admin = repo.observarUsuario(adminId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val reloj = flow { while (true) { emit(System.currentTimeMillis()); delay(30_000) } }

    /** Aviso cuando los datos no se pueden actualizar (cuota agotada, sin conexión…). */
    val avisoLectura: StateFlow<AvisoLectura> = repo.avisoLectura.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AvisoLectura.NINGUNO)

    /** Mes en curso (cambia solo a medianoche del último día). */
    private val mesVivo = reloj.map { Fechas.mesActual() }.distinctUntilChanged()

    /** Marcajes del mes en curso de toda la empresa, en vivo: de aquí salen el panel de hoy, las incidencias y el reporte del mes. */
    private val marcajesMes: StateFlow<MarcajesMes?> = mesVivo.flatMapLatest { repo.observarMarcajesEmpresaMes(adminId, it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val ui: StateFlow<UiAdmin> = combine(
        repo.observarEmpresa(adminId),
        repo.observarColaboradores(adminId),
        marcajesMes.filterNotNull(),
        repo.observarAlertasHoy(adminId),
        mesVivo.flatMapLatest { repo.observarJustificacionesEmpresa(adminId, VentanaLectura.justificacionesDesde(it)) }
    ) { e, cols, mes, alertas, justif ->
        // Una versión anterior de la app puede enviar alertas que ya no aplican a los de confianza
        val porUid = cols.associateBy { it.uid }
        val visibles = alertas.filter { a ->
            val tipo = TipoIncidencia.entries.firstOrNull { it.name == a.tipo }
            tipo == null || porUid[a.colaboradorId]?.controla(tipo) != false
        }
        Triple(UiAdmin(e, cols, emptyList(), visibles, justif), mes.lista, cols)
    }.combine(reloj) { (base, delMes, cols), ahora ->
        val fechaHoy = Fechas.hoy()
        val hoy = delMes.filter { it.fecha == fechaHoy }
        val porColab = hoy.groupBy { it.colaboradorId }
        base.copy(marcajesHoy = hoy, filas = cols.map { u ->
            val ms = porColab[u.uid].orEmpty()
            val dia = ResumenMensual.diaDe(Fechas.hoy(), ms, ahora, u.horario)
            val horas = dia.minutosEfectivos / 60.0
            val costoHoy = PlanillaPeruCalculator.costoDiario(u.configPago, dia.horas, ParametrosLegales.delMes(Fechas.mesActual()))
            val r = JornadaCalculator.resumir(ms, ahora)
            val estado = JornadaCalculator.estado(JornadaCalculator.completar(ms, fechaHoy, u.horario.deFecha(fechaHoy), ahora), u.horario.deFecha(fechaHoy))
            FilaMonitoreo(u, estado, ms.lastOrNull(), horas, costoHoy, r.minutosSSHH, r.inicioSSHHMillis)
        })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiAdmin())

    /** Incidencias del mes de todo el equipo, con el estado de su justificación. */
    val incidencias: StateFlow<List<Incidencia>?> = combine(marcajesMes, ui) { ms, u ->
        if (ms == null || u.empresa == null) null
        else u.colaboradores.flatMap { c -> DetectorIncidencias.detectar(c, ms.lista, u.justificaciones, ms.mes, System.currentTimeMillis()) }
            .sortedWith(compareByDescending<Incidencia> { it.fecha }.thenBy { it.colaboradorNombre })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        // Renueva la vigencia Premium si la suscripción de Google Play sigue activa
        viewModelScope.launch { runCatching { suscripcion.verificar(adminId) } }
        // Prueba gratuita de Premium: se concede una sola vez a cada empresa (nuevas y existentes)
        viewModelScope.launch {
            runCatching {
                val cfg = remoteConfig.cargar()
                // Con Premium en pausa no se gasta la prueba: empezará a contar cuando se reactive
                if (com.juanreyna.registrotiempo.util.PremiumGate.activo) repo.activarPruebaPremium(adminId, cfg.premiumTrialDays.toInt().coerceIn(0, 30))
            }
        }
        // Avisos de la prueba: faltan 7, 3 y 1 días, y cuando termina
        viewModelScope.launch {
            ui.collect { u ->
                val e = u.empresa ?: return@collect
                val clave = "prueba_${adminId}"
                AvisosIncidencias.notificarNuevos(context, clave, emptyList(), registrarSiVacio = true)
                val dias = e.diasPruebaRestantes()
                val aviso = when {
                    e.enPruebaPremium() && dias in listOf(7, 3, 1) -> AvisosIncidencias.Aviso(
                        "prueba|${dias}", if (dias == 1) tr("Mañana termina tu prueba Premium") else tr("Te quedan {0} días de Premium gratis", dias),
                        tr("Suscríbete para seguir con el reconocimiento facial y los cierres de pago. Tu equipo nunca deja de marcar.")
                    )
                    e.pruebaTerminada() -> AvisosIncidencias.Aviso(
                        "prueba|fin", tr("Terminó tu prueba Premium"),
                        tr("Tu empresa volvió al plan gratis. Recupera Premium en Ajustes → Plan Premium.")
                    )
                    else -> null
                }
                aviso?.let { AvisosIncidencias.notificarNuevos(context, clave, listOf(it)) }
            }
        }
        // Notificación del sistema por cada alerta, incidencia o justificación nueva del equipo
        viewModelScope.launch {
            combine(ui, incidencias, marcajesMes) { u, inc, ms -> Triple(u, inc.orEmpty(), ms?.delServidor == true) }.collect { (u, inc, alDia) ->
                // Con datos guardados de días anteriores se verían faltas que no existen: se espera al servidor
                if (u.empresa == null || !alDia) return@collect
                val avisos = buildList {
                    u.alertas.forEach { add(AvisosIncidencias.Aviso("alerta|${it.id}", tituloAlerta(it.tipo), "${it.colaboradorNombre}: ${it.detalle}")) }
                    inc.filter { it.estado == EstadoIncidencia.POR_JUSTIFICAR && it.tipo in AVISAR }
                        .forEach { add(AvisosIncidencias.Aviso(it.clave, "${it.titulo} · ${it.colaboradorNombre}", "${it.fecha} · ${it.detalle}")) }
                    u.justificaciones.filter { it.estado == EstadoJustificacion.PENDIENTE }
                        .forEach { add(AvisosIncidencias.Aviso("just|${it.id}", tr("Nueva justificación por revisar"), "${it.colaboradorNombre} · ${it.incidencia?.etiqueta ?: it.motivo.etiqueta} (${it.fecha})")) }
                    sinIngresoHoy(u).forEach { add(AvisosIncidencias.Aviso("sining|${it.uid}|${Fechas.hoy()}", tr("{0} aún no marca ingreso", it.nombre), tr("Entrada programada a las {0}", it.horario.deFecha(Fechas.hoy()).entrada))) }
                }
                AvisosIncidencias.notificarNuevos(context, adminId, avisos)
            }
        }
    }

    // Notificaciones que el administrador ya leyó o descartó (guardadas en el teléfono)
    private val prefsNotif = context.getSharedPreferences(PREFS_NOTIF_LEIDAS, Context.MODE_PRIVATE)
    val leidas = MutableStateFlow(prefsNotif.getStringSet("leidas_${adminId}", emptySet()).orEmpty().toSet())

    fun marcarLeidas(claves: Collection<String>) {
        if (claves.isEmpty() || leidas.value.containsAll(claves)) return
        val nuevas = (leidas.value + claves).let { if (it.size > 1000) it.toList().takeLast(1000).toSet() else it }
        leidas.value = nuevas
        prefsNotif.edit().putStringSet("leidas_${adminId}", nuevas).apply()
    }

    /** Descuentos aplicados por el empleador en el mes en curso, del más reciente al más antiguo. */
    val descuentos: StateFlow<List<Descuento>> = mesVivo.flatMapLatest { repo.observarDescuentosEmpresa(adminId, listOf(it)) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Aplica un descuento a un colaborador en la fecha indicada; el colaborador lo verá como notificación. */
    fun aplicarDescuento(u: Usuario, concepto: String, motivo: String, monto: Double, fecha: String) =
        ejecutar(tr("Descuento de {0} aplicado a {1}", dineroTexto(monto), u.nombre)) {
            repo.aplicarDescuento(adminId, u, concepto, motivo, monto, fecha)
            if (resumenMes.value != null && fecha.take(7) == mesReporte.value) cargarMes()
        }

    fun anularDescuento(d: Descuento) = ejecutar(tr("Descuento anulado")) {
        repo.anularDescuento(d.id)
        if (resumenMes.value != null && d.mes == mesReporte.value) cargarMes()
    }

    private fun dineroTexto(monto: Double) = "${ui.value.empresa?.moneda?.simbolo ?: "S/"} %,.2f".format(monto)

    /** Colaboradores que dejaron la empresa: sus marcajes siguen saliendo en los reportes. */
    private val exColaboradores = repo.observarExColaboradores(adminId).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** true/false si el colaborador tiene huella facial; null si no se pudo consultar. */
    suspend fun tieneHuella(uid: String): Boolean? = runCatching { repo.tieneHuella(uid) }.getOrNull()

    /** Cuántos colaboradores tienen su rostro registrado (para el resumen de la prueba Premium). */
    suspend fun contarRostros(): Int = ui.value.colaboradores.count { runCatching { repo.tieneHuella(it.uid) }.getOrDefault(false) }

    fun restablecerHuella(u: Usuario) =
        ejecutar(tr("Rostro de {0} restablecido: lo registrará en su próximo marcaje", u.nombre)) { repo.borrarHuella(u.uid) }

    fun desvincular(u: Usuario) = ejecutar(tr("{0} fue desvinculado del equipo", u.nombre)) { repo.desvincularColaborador(u) }

    fun eliminarColaborador(u: Usuario, borrarHistorial: Boolean) =
        ejecutar(if (borrarHistorial) tr("Cuenta e historial de {0} eliminados", u.nombre) else tr("Cuenta de {0} eliminada", u.nombre)) {
            repo.eliminarColaboradorPorAdmin(u, borrarHistorial)
            mesesCerrados.clear()
        }

    fun guardarDatosEmpleador(ruc: String, razonSocial: String) =
        ejecutar(tr("Datos del empleador guardados")) { repo.guardarDatosEmpleador(adminId, ruc, razonSocial) }

    fun guardarGeocerca(g: Geocerca) = ejecutar(tr("Geocerca guardada")) { repo.guardarGeocerca(adminId, g) }

    fun guardarColaborador(u: Usuario, cfg: ConfigPago, horario: Horario, activo: Boolean, tipoDocumento: TipoDocumento, dni: String) =
        ejecutar(tr("Datos de {0} actualizados", u.nombre)) { repo.actualizarColaborador(u.uid, cfg, horario, activo, tipoDocumento, dni) }

    /** Horario que reciben automáticamente los colaboradores que se registren con el código. */
    fun guardarHorarioPredeterminado(horario: Horario) = ejecutar(tr("Horario predeterminado guardado")) {
        val e = ui.value.empresa ?: error(tr("Empresa no cargada"))
        repo.guardarHorarioPredeterminado(adminId, e.codigoAdministrador, horario)
    }

    /** Pestaña Horarios: aplica un mismo horario a los colaboradores seleccionados. */
    fun aplicarHorario(uids: List<String>, horario: Horario) =
        ejecutar(tr("Horario aplicado a {0} {1}", uids.size, if (uids.size == 1) "colaborador" else "colaboradores")) {
            repo.aplicarHorario(uids, horario)
        }

    fun cambiarSSHH(habilitado: Boolean) =
        ejecutar(if (habilitado) tr("Permiso a SS.HH. activado para el equipo") else tr("Permiso a SS.HH. desactivado")) {
            repo.guardarSSHHHabilitado(adminId, habilitado)
        }

    /** Aplica la modalidad de pago global a todo el equipo conservando tarifas individuales. */
    fun aplicarModoGlobal(modo: ModoPago, moneda: String) = ejecutar(tr("Modalidad aplicada a todo el equipo")) {
        repo.guardarModoGlobal(adminId, modo, moneda)
        ui.value.colaboradores.forEach { u ->
            repo.actualizarColaborador(u.uid, u.configPago.copy(modo = modo), u.horario, u.activo)
        }
    }

    /** Ida o regreso de SS.HH. del colaborador (botón único que alterna), con la hora del servidor. */
    fun alternarSSHH(f: FilaMonitoreo) {
        // Si se desactivó con alguien en SS.HH., aún se permite marcar su regreso
        if (ui.value.empresa?.sshhHabilitado != true && f.estado != EstadoColaborador.EN_SSHH) {
            mensaje.value = tr("Activa el permiso a SS.HH. en la pestaña Equipo"); return
        }
        val tipo = if (f.estado == EstadoColaborador.EN_SSHH) TipoMarcaje.FIN_SSHH else TipoMarcaje.INICIO_SSHH
        if (tipo !in JornadaCalculator.siguientesPermitidos(f.ultimo?.tipo)) {
            mensaje.value = tr("{0} debe estar trabajando (no en descanso) para ir a SS.HH.", f.usuario.nombre); return
        }
        val texto = if (tipo == TipoMarcaje.INICIO_SSHH) tr("salió a SS.HH.: su tiempo está en pausa") else tr("regresó de SS.HH.: su tiempo vuelve a correr")
        ejecutar("${f.usuario.nombre} ${texto}") { repo.registrarSSHHPorAdmin(adminId, f.usuario, tipo) }
    }

    /** Registra la salida de un colaborador con la hora elegida por el empleador (jornada de hoy). */
    fun marcarSalida(f: FilaMonitoreo, hhmm: String) {
        val salida = runCatching { Fechas.millisDe(Fechas.hoy(), hhmm) }.getOrNull() ?: return
        val ultimo = f.ultimo?.timestampMillis ?: 0L
        when {
            salida > System.currentTimeMillis() -> mensaje.value = tr("La hora de salida no puede ser posterior a la hora actual")
            salida <= ultimo -> mensaje.value = tr("La salida debe ser después del último marcaje ({0})", Fechas.hhmm(ultimo))
            else -> ejecutar(tr("Salida de {0} registrada a las {1}", f.usuario.nombre, hhmm)) {
                repo.registrarSalidaPorAdmin(adminId, f.usuario, Fechas.hoy(), salida)
            }
        }
    }

    /**
     * Salida de un día anterior que el colaborador olvidó marcar (incidencia "No marcó salida").
     * La hora debe ser posterior a su último marcaje de ese día.
     */
    fun marcarSalidaDia(i: Incidencia, hhmm: String) = viewModelScope.launch {
        val u = ui.value.colaboradores.firstOrNull { it.uid == i.colaboradorId } ?: run { mensaje.value = tr("Colaborador no encontrado"); return@launch }
        val salida = runCatching { Fechas.millisDe(i.fecha, hhmm) }.getOrNull() ?: return@launch
        val ultimo = runCatching { repo.marcajesDelDia(adminId, u.uid, i.fecha) }.getOrDefault(emptyList())
            .mapNotNull { it.timestampMillis }.maxOrNull() ?: 0L
        when {
            salida > System.currentTimeMillis() -> mensaje.value = tr("La hora de salida no puede ser posterior a la hora actual")
            salida <= ultimo -> mensaje.value = tr("La salida debe ser después del último marcaje de ese día ({0})", Fechas.hhmm(ultimo))
            else -> ejecutar(tr("Salida de {0} del {1} registrada a las {2}", u.nombre, i.fecha, hhmm)) {
                repo.registrarSalidaPorAdmin(adminId, u, i.fecha, salida)
            }
        }
    }

    /** Activa o quita el domingo como día laborable para todo el equipo (conserva el resto de cada horario). */
    fun habilitarDomingo(habilitar: Boolean) = ejecutar(if (habilitar) tr("Marcaje en domingo habilitado") else tr("Marcaje en domingo deshabilitado")) {
        ui.value.colaboradores.forEach { u ->
            val dias = if (habilitar) (u.horario.diasLaborables + 7).distinct().sorted() else u.horario.diasLaborables - 7
            if (dias.isNotEmpty() && dias != u.horario.diasLaborables) repo.actualizarDiasLaborables(u, dias)
        }
    }

    fun resolver(j: Justificacion, estado: EstadoJustificacion) =
        ejecutar(tr("Justificación {0}", if (estado == EstadoJustificacion.APROBADA) "aprobada" else tr("no autorizada"))) {
            repo.resolverJustificacion(j.id, estado)
        }

    /** Marcajes de meses anteriores ya consultados en esta sesión (ya no cambian): evita releerlos al volver a Reportes. */
    private val mesesCerrados = java.util.concurrent.ConcurrentHashMap<String, List<Marcaje>>()

    private suspend fun marcajesDe(mes: String): List<Marcaje> {
        marcajesMes.value?.let { if (it.mes == mes && it.delServidor) return it.lista }
        mesesCerrados[mes]?.let { return it }
        return repo.marcajesEmpresaMes(adminId, mes).also { if (mes < Fechas.mesActual()) mesesCerrados[mes] = it }
    }

    /** Las del mes pedido: en vivo si es reciente, o consultadas aparte si es un mes antiguo. */
    private suspend fun justificacionesDe(mes: String): List<Justificacion> =
        if ("${mes}-01" >= VentanaLectura.justificacionesDesde()) ui.value.justificaciones
        else repo.justificacionesEmpresaMes(adminId, mes)

    fun cargarMes(mes: String = mesReporte.value) = viewModelScope.launch {
        mesReporte.value = mes
        resumenMes.value = null
        runCatching { Triple(marcajesDe(mes), repo.descuentosEmpresaMes(adminId, mes), justificacionesDe(mes)) }
            .onSuccess { (ms, desc, justif) ->
                // Activos + ex colaboradores que tienen marcajes en el mes (desvinculados o con cuenta eliminada)
                val activos = ui.value.colaboradores
                val conMarcajes = ms.map { it.colaboradorId }.toSet() + desc.map { it.colaboradorId }
                val ex = exColaboradores.value.filter { x -> x.uid in conMarcajes && activos.none { it.uid == x.uid } }
                resumenMes.value = ResumenMensual.construir(activos + ex, ms, System.currentTimeMillis(), mes, justif, descuentos = desc)
            }
            .onFailure { mensaje.value = tr("No se pudo cargar el mes: {0}", it.message); resumenMes.value = emptyList() }
    }

    fun exportar(context: Context, formato: String) = viewModelScope.launch {
        val e = ui.value.empresa ?: return@launch
        val datos = resumenMes.value ?: return@launch
        val mes = mesReporte.value
        runCatching {
            withContext(Dispatchers.IO) {
                when (formato) {
                    "PDF" -> ReportExporter.asistenciaSunafilPdf(context, e, datos, Fechas.etiquetaMes(mes)) to "application/pdf"
                    "CSV" -> ReportExporter.planillaCsv(context, e, datos, mes) to "text/csv"
                    "COSTOS_PDF" -> ReportExporter.costosPdf(context, e, ReporteCostos.construir(datos), Fechas.etiquetaMes(mes)) to "application/pdf"
                    "COSTOS_CSV" -> ReportExporter.costosCsv(context, e, ReporteCostos.construir(datos), mes) to "text/csv"
                    else -> if (formato.startsWith("AVZ_")) {
                        val tipo = formato.removePrefix("AVZ_").substringBefore(":")
                        ReportExporter.planillaAvanzadaPdf(context, e, datos, mes, tipo, formato.substringAfter(":", "").ifBlank { null }) to "application/pdf"
                    } else {
                        require(e.ruc.length == 11) { tr("registra primero el RUC de la empresa en Reportes → Datos del empleador") }
                        ReportExporter.plameJor(context, datos, mes, e.ruc) to "text/plain"
                    }
                }
            }
        }.onSuccess { (f, mime) -> ReportExporter.compartir(context, f, mime) }
            .onFailure { mensaje.value = tr("Error al exportar: {0}", it.message) }
    }

    private fun ejecutar(ok: String, accion: suspend () -> Unit) = viewModelScope.launch {
        runCatching { accion() }
            .onSuccess { mensaje.value = ok }
            .onFailure { mensaje.value = tr("Error: {0}", it.message) }
    }

    fun consumirMensaje() { mensaje.value = null }
}

/** Incidencias que generan notificación al empleador. */
private val AVISAR = setOf(
    TipoIncidencia.FALTA, TipoIncidencia.TARDANZA, TipoIncidencia.SALIDA_ANTICIPADA, TipoIncidencia.SALIDA_TARDIA,
    TipoIncidencia.EXCESO_DESCANSO, TipoIncidencia.DESCANSO_FUERA_HORARIO, TipoIncidencia.SIN_SALIDA
)

fun tituloAlerta(tipo: String): String = when (tipo) {
    "GPS_FALSO" -> tr("¡Ubicación simulada!")
    "FUERA_RANGO" -> tr("Marcaje fuera de la zona")
    else -> TipoIncidencia.entries.firstOrNull { it.name == tipo }?.etiqueta ?: tr("Alerta")
}

const val PREFS_NOTIF_LEIDAS = "notif_leidas"

/** Una tarjeta del Centro de Notificaciones; agrupa una o varias claves (cada clave cuenta 1 en el contador). */
data class Notificacion(
    val claves: List<String>, val titulo: String, val detalle: String,
    val grave: Boolean = false, val alertaGrave: Boolean = false, val irAIncidencias: Boolean = false
)

/** Notificaciones del administrador que aún no ha leído. */
fun notificacionesSinLeer(u: UiAdmin, incidencias: List<Incidencia>, leidas: Set<String>): List<Notificacion> = buildList {
    u.alertas.filter { "alerta|${it.id}" !in leidas }.forEach {
        val grave = it.tipo == "GPS_FALSO" || it.tipo == "FUERA_RANGO"
        add(Notificacion(listOf("alerta|${it.id}"), tituloAlerta(it.tipo), "${Fechas.horaCorta(it.creadoMillis)} · ${it.colaboradorNombre}: ${it.detalle}", grave = grave, alertaGrave = grave))
    }
    sinIngresoHoy(u).forEach {
        val k = "sining|${it.uid}|${Fechas.hoy()}"
        if (k !in leidas) add(Notificacion(listOf(k), tr("Aún no marca ingreso"), tr("{0} · entrada programada {1}", it.nombre, it.horario.deFecha(Fechas.hoy()).entrada)))
    }
    val sinJustificar = incidencias.filter { it.estado == EstadoIncidencia.POR_JUSTIFICAR && "inc|${it.clave}" !in leidas }
    if (sinJustificar.isNotEmpty()) add(Notificacion(
        sinJustificar.map { "inc|${it.clave}" }, tr("Incidencias sin justificar"),
        sinJustificar.groupingBy { it.tipo.etiqueta }.eachCount().entries.joinToString(" · ") { "${it.value} ${it.key.lowercase()}" },
        grave = true, irAIncidencias = true
    ))
    val pendientes = u.justificaciones.filter { it.estado == EstadoJustificacion.PENDIENTE && "just|${it.id}" !in leidas }
    if (pendientes.isNotEmpty()) add(Notificacion(
        pendientes.map { "just|${it.id}" }, tr("Justificaciones por revisar"),
        pendientes.joinToString(" · ") { it.colaboradorNombre }.let { "${pendientes.size} pendiente(s): ${it}" }, irAIncidencias = true
    ))
}

/** Colaboradores que hoy deben trabajar, ya pasó su hora de entrada + tolerancia y no marcaron ingreso. */
fun sinIngresoHoy(u: UiAdmin, ahora: Long = System.currentTimeMillis()): List<Usuario> {
    val minuto = Fechas.minutosDelDia(ahora)
    val dia = Fechas.diaSemanaIso(Fechas.hoy())
    return u.filas.filter { f ->
        val h = f.usuario.horario.deFecha(Fechas.hoy())
        f.usuario.activo && f.usuario.controla(TipoIncidencia.TARDANZA) && f.estado == EstadoColaborador.SIN_MARCAR && h.trabajaEl(dia) &&
            minuto > Horario.minutos(h.entrada) + h.toleranciaMin
    }.map { it.usuario }
}
