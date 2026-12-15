package com.juanreyna.registrotiempo.ui.colaborador

import com.juanreyna.registrotiempo.util.tr

import com.juanreyna.registrotiempo.domain.calc.ReglasMarcaje
import kotlinx.coroutines.flow.map
import com.juanreyna.registrotiempo.util.AvisosIncidencias
import com.juanreyna.registrotiempo.domain.model.Horario
import com.juanreyna.registrotiempo.domain.model.TipoIncidencia
import com.juanreyna.registrotiempo.domain.model.EstadoIncidencia
import com.juanreyna.registrotiempo.domain.model.Incidencia
import com.juanreyna.registrotiempo.domain.calc.DetectorIncidencias
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.juanreyna.registrotiempo.data.repository.EstadoHuella
import com.juanreyna.registrotiempo.data.repository.FirestoreRepository
import com.juanreyna.registrotiempo.domain.calc.JornadaCalculator
import com.juanreyna.registrotiempo.domain.calc.ResumenColaborador
import com.juanreyna.registrotiempo.domain.calc.ResumenMensual
import com.juanreyna.registrotiempo.domain.model.Descuento
import com.juanreyna.registrotiempo.domain.model.Empresa
import com.juanreyna.registrotiempo.domain.model.Justificacion
import com.juanreyna.registrotiempo.domain.model.Marcaje
import com.juanreyna.registrotiempo.domain.model.MotivoJustificacion
import com.juanreyna.registrotiempo.domain.model.TipoMarcaje
import com.juanreyna.registrotiempo.domain.model.Usuario
import com.juanreyna.registrotiempo.util.Fechas
import com.juanreyna.registrotiempo.util.LocationValidator
import com.juanreyna.registrotiempo.util.ResultadoUbicacion
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Contador de lo que el empleador le debe desde su último pago (Premium). */
data class PorCobrar(
    val liq: com.juanreyna.registrotiempo.domain.calc.Liquidacion,
    val vence: com.juanreyna.registrotiempo.domain.calc.Vencimiento,
    val ultimo: com.juanreyna.registrotiempo.domain.model.Pago?,
    val frecuencia: String
)

data class UiColaborador(
    val usuario: Usuario? = null,
    val empresa: Empresa? = null,
    val marcajesHoy: List<Marcaje> = emptyList(),
    val resumenMes: ResumenColaborador? = null,
    val justificaciones: List<Justificacion> = emptyList(),
    /** Descuentos que le aplicó su empleador (empresa actual, todos los meses). */
    val descuentos: List<Descuento> = emptyList(),
    val ahora: Long = System.currentTimeMillis()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ColaboradorViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: FirestoreRepository,
    private val ubicacion: LocationValidator,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val uid: String = checkNotNull(savedState["uid"])
    val mesSeleccionado = MutableStateFlow(Fechas.mesActual())
    val ultimaUbicacion = MutableStateFlow<ResultadoUbicacion?>(null)
    val mensaje = MutableStateFlow<String?>(null)
    val procesando = MutableStateFlow(false)

    /** Aviso cuando los datos no se pueden actualizar (cuota agotada, sin conexión…). */
    val avisoLectura = repo.avisoLectura.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.juanreyna.registrotiempo.data.repository.AvisoLectura.NINGUNO)

    private val usuario = repo.observarUsuario(uid).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** true cuando el servidor confirma que el perfil ya no existe (el empleador eliminó la cuenta). */
    val perfilEliminado = repo.observarExistePerfil(uid).map { !it }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    private val empresa = usuario.filterNotNull().flatMapLatest { if (it.adminId.isBlank()) flowOf(null) else repo.observarEmpresa(it.adminId) }
    private val hoy = repo.observarMarcajesColaborador(uid, "fecha", Fechas.hoy())
    private val mes = mesSeleccionado.flatMapLatest { repo.observarMarcajesColaborador(uid, "mes", it) }
    private val justif = repo.observarJustificacionesColaborador(uid)
    private val reloj = flow { while (true) { emit(System.currentTimeMillis()); delay(30_000) } }
    private val descuentos = repo.observarDescuentosColaborador(uid)

    val ui: StateFlow<UiColaborador> = combine(usuario, empresa, hoy, mes, justif) { u, e, h, m, j ->
        // Solo los datos de la empresa actual (si antes trabajó en otra, sus marcajes no se mezclan)
        val delAdmin = { mm: List<Marcaje> -> mm.filter { it.adminId == u?.adminId } }
        UiColaborador(u, e, delAdmin(h), u?.let { ResumenMensual.construir(
            listOf(it), delAdmin(m), System.currentTimeMillis(), mesSeleccionado.value, j.filter { x -> x.adminId == it.adminId }
        ).first() }, j.filter { it.adminId == u?.adminId })
    }.combine(descuentos) { estado, ds ->
        val propios = ds.filter { it.adminId == estado.usuario?.adminId }
        val r = estado.resumenMes
        estado.copy(
            descuentos = propios,
            resumenMes = r?.let {
                val delMes = propios.filter { d -> d.mes == mesSeleccionado.value }.sortedBy { d -> d.fecha }
                it.copy(boleta = ResumenMensual.conDescuentos(it.boleta, delMes), descuentos = delMes)
            }
        )
    }.combine(reloj) { estado, t -> estado.copy(ahora = t) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiColaborador())

    /** Incidencias del mes actual (tardanzas, faltas, etc.) con el estado de su justificación. */
    private val mesActualMarcajes = repo.observarMarcajesColaborador(uid, "mes", Fechas.mesActual())
    val incidencias: StateFlow<List<Incidencia>> = combine(usuario.filterNotNull(), mesActualMarcajes, justif, reloj) { u, ms, js, ahora ->
        DetectorIncidencias.detectar(u, ms.filter { it.adminId == u.adminId }, js.filter { it.adminId == u.adminId }, Fechas.mesActual(), ahora)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        // Notificación del sistema por cada descuento que aplica el empleador
        viewModelScope.launch {
            combine(usuario.filterNotNull(), empresa, descuentos) { u, e, ds -> Triple(u, e, ds.filter { it.adminId == u.adminId }) }.collect { (_, e, ds) ->
                val mon = e?.moneda?.simbolo ?: "S/"
                AvisosIncidencias.notificarNuevos(context, "desc_${uid}", ds.map { d ->
                    AvisosIncidencias.Aviso(
                        "desc|${d.id}", tr("Descuento aplicado: {0}", d.concepto),
                        tr("−{0} {1} el {2} · {3}", mon, "%,.2f".format(d.monto), Fechas.fechaCorta(d.fecha), d.motivo)
                    )
                }, registrarSiVacio = true)
            }
        }
        // Notificación del sistema por cada incidencia nueva o justificación resuelta
        viewModelScope.launch {
            incidencias.collect { lista ->
                AvisosIncidencias.notificarNuevos(context, uid, lista.mapNotNull { i ->
                    when (i.estado) {
                        EstadoIncidencia.POR_JUSTIFICAR -> AvisosIncidencias.Aviso(i.clave, tr("Incidencia: {0}", i.titulo), tr("{0} · {1}. Envía tu justificación.", i.fecha, i.detalle))
                        EstadoIncidencia.JUSTIFICADA -> AvisosIncidencias.Aviso(i.clave + "|OK", tr("Justificación aprobada"), "${i.tipo.etiqueta} del ${i.fecha}")
                        EstadoIncidencia.NO_AUTORIZADA -> AvisosIncidencias.Aviso(i.clave + "|NO", i.titulo, tr("Tu justificación del {0} no fue autorizada", i.fecha))
                        EstadoIncidencia.EN_REVISION -> null
                    }
                })
            }
        }
    }

    // ---------- Pagos (Premium) ----------
    /** Pagos que le registró su empleador actual, del más reciente al más antiguo. */
    val pagos: StateFlow<List<com.juanreyna.registrotiempo.domain.model.Pago>> =
        combine(usuario.filterNotNull(), repo.observarPagosColaborador(uid)) { u, ps -> ps.filter { it.adminId == u.adminId } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val marcajesPendientes = combine(usuario.filterNotNull(), pagos) { u, ps ->
        com.juanreyna.registrotiempo.domain.calc.CierrePago.mesesPara(com.juanreyna.registrotiempo.domain.calc.CierrePago.inicioLectura(u, ps))
    }.distinctUntilChanged().flatMapLatest { repo.observarMarcajesMeses("colaboradorId", uid, it) }

    /** Por cobrar desde el último pago: vuelve a cero cada vez que el empleador registra un pago. */
    val porCobrar: StateFlow<PorCobrar?> = combine(usuario.filterNotNull(), empresa.filterNotNull(), pagos, descuentos, marcajesPendientes) { u, e, ps, ds, ms ->
        listOf(u, e, ps, ds, ms)
    }.combine(reloj) { d, ahora ->
        @Suppress("UNCHECKED_CAST") val u = d[0] as Usuario
        val e = d[1] as Empresa
        @Suppress("UNCHECKED_CAST") val ps = d[2] as List<com.juanreyna.registrotiempo.domain.model.Pago>
        @Suppress("UNCHECKED_CAST") val ds = d[3] as List<Descuento>
        @Suppress("UNCHECKED_CAST") val ms = d[4] as List<Marcaje>
        val hoy = Fechas.hoy()
        val desde = com.juanreyna.registrotiempo.domain.calc.CierrePago.inicioPendiente(u, ps, hoy)
        val ultimo = com.juanreyna.registrotiempo.domain.calc.CierrePago.ultimoDe(u, ps)
        PorCobrar(
            liq = com.juanreyna.registrotiempo.domain.calc.CierrePago.liquidar(u, ms, ds, desde, hoy, ahora, ultimo),
            vence = com.juanreyna.registrotiempo.domain.calc.CierrePago.vencimiento(e.frecuenciaPago, e.diaPago, desde, hoy, ultimo),
            ultimo = ultimo,
            frecuencia = com.juanreyna.registrotiempo.domain.calc.CierrePago.textoFrecuencia(e.frecuenciaPago, e.diaPago)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Confirma que recibió el pago, u observa el pago explicando qué pasó. */
    fun responderPago(p: com.juanreyna.registrotiempo.domain.model.Pago, recibido: Boolean, observacion: String = "") = viewModelScope.launch {
        runCatching { repo.responderPago(p.id, recibido, observacion) }
            .onSuccess { mensaje.value = if (recibido) tr("¡Gracias! Confirmaste que recibiste tu pago") else tr("Tu observación se envió a tu empleador") }
            .onFailure { mensaje.value = tr("No se pudo enviar: {0}", it.message) }
    }

    fun compartirConstancia(p: com.juanreyna.registrotiempo.domain.model.Pago) = viewModelScope.launch {
        val e = ui.value.empresa ?: return@launch
        runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.juanreyna.registrotiempo.util.ReportExporter.constanciaPagoPdf(context, e, p) } }
            .onSuccess { com.juanreyna.registrotiempo.util.ReportExporter.compartir(context, it, "application/pdf") }
            .onFailure { mensaje.value = tr("No se pudo generar la constancia: {0}", it.message) }
    }

    init {
        // Notificación del sistema por cada pago que registra el empleador
        viewModelScope.launch {
            pagos.collect { ps ->
                val mon = ui.value.empresa?.moneda?.simbolo ?: "S/"
                AvisosIncidencias.notificarNuevos(context, "pagos_${uid}", ps.map { p ->
                    AvisosIncidencias.Aviso(
                        "pago|${p.id}", tr("Tu empleador registró un pago"),
                        tr("{0} {1} ({2}) por lo trabajado del {3} al {4}. Confírmalo en la app.", mon, "%,.2f".format(p.monto), p.metodo.etiqueta, Fechas.fechaCorta(p.desde), Fechas.fechaCorta(p.hasta))
                    )
                }, registrarSiVacio = true)
            }
        }
    }

    /** Huella facial del colaborador: con ella se confirma su identidad antes de la prueba de vida. */
    val huella: StateFlow<EstadoHuella> = repo.observarHuella(uid).stateIn(viewModelScope, SharingStarted.Eagerly, EstadoHuella.Cargando)

    /** Primer marcaje con rostro: guarda la huella (con consentimiento) y luego registra el marcaje. */
    fun registrarHuellaYMarcar(vector: FloatArray, tipo: TipoMarcaje, bloqueadoPorVip: Boolean) = viewModelScope.launch {
        procesando.value = true
        val ok = runCatching { repo.registrarHuella(uid, vector) }
        procesando.value = false
        ok.onSuccess { marcar(tipo, validacionFacial = true, bloqueadoPorVip = bloqueadoPorVip) }
            .onFailure { mensaje.value = tr("No se pudo registrar tu rostro: {0}", it.message) }
    }

    fun siguientesPermitidos(): Set<TipoMarcaje> =
        JornadaCalculator.siguientesPermitidos(ui.value.marcajesHoy.lastOrNull()?.tipo)

    fun verificarUbicacion() = viewModelScope.launch {
        val e = ui.value.empresa ?: return@launch
        ultimaUbicacion.value = ubicacion.validar(e.geocerca)
    }

    /**
     * Registra un marcaje: valida transición, anti-spam de 60 s, GPS real y geocerca.
     * El rostro se valida antes (pantalla de verificación) y solo se envía el booleano.
     */
    fun marcar(tipo: TipoMarcaje, validacionFacial: Boolean, bloqueadoPorVip: Boolean) = viewModelScope.launch {
        val u = ui.value.usuario ?: return@launch
        val e = ui.value.empresa ?: return@launch
        if (bloqueadoPorVip) { mensaje.value = tr("Periodo gratuito finalizado: activa el plan Premium para registrar nuevos marcajes."); return@launch }
        if (tipo == TipoMarcaje.INICIO_SSHH && !e.sshhHabilitado) { mensaje.value = tr("Tu empleador no tiene activado el permiso a SS.HH."); return@launch }
        if (tipo !in siguientesPermitidos()) { mensaje.value = tr("Marcaje no permitido en este momento"); return@launch }
        if (tipo.requiereRostro && !validacionFacial) { mensaje.value = tr("Se requiere verificación facial"); return@launch }
        if (tipo == TipoMarcaje.INGRESO && !u.horario.trabajaEl(Fechas.diaSemanaIso(Fechas.hoy()))) {
            mensaje.value = tr("Hoy no es día laborable en tu horario. Pide a tu administrador que habilite este día."); return@launch
        }
        val ultimo = ui.value.marcajesHoy.mapNotNull { it.timestampMillis }.maxOrNull()
        if (ultimo != null && System.currentTimeMillis() - ultimo < 60_000) {
            mensaje.value = tr("Espera al menos 60 segundos entre marcajes"); return@launch
        }
        // Termina su día desde el descanso: ya no estaba trabajando, así que puede marcar desde cualquier lugar
        val desdeDescanso = tipo == TipoMarcaje.SALIDA && ui.value.marcajesHoy.lastOrNull()?.tipo == TipoMarcaje.INICIO_DESCANSO
        procesando.value = true
        try {
            when (val r = ubicacion.validar(e.geocerca).also { ultimaUbicacion.value = it }) {
                ResultadoUbicacion.GpsFalso -> {
                    mensaje.value = tr("Ubicación simulada detectada. Marcaje bloqueado y notificado al Administrador.")
                    runCatching { repo.registrarAlerta(u, "GPS_FALSO", tr("Intento de marcaje {0} con ubicación simulada", tipo.etiqueta)) }
                }
                ResultadoUbicacion.SinSenal -> mensaje.value = tr("No se pudo obtener tu ubicación. Activa el GPS e inténtalo de nuevo.")
                is ResultadoUbicacion.Valida -> {
                    repo.registrarMarcaje(u, tipo, r.latitud, r.longitud, r.distanciaMetros, r.dentro, validacionFacial && tipo.requiereRostro)
                    if (!r.dentro && !desdeDescanso) runCatching {
                        repo.registrarAlerta(u, "FUERA_RANGO", tr("{0} a {1} m del centro de {2}", tipo.etiqueta, r.distanciaMetros.toInt(), e.geocerca.nombre))
                    }
                    val incidencia = incidenciaAlMarcar(u, tipo)
                    incidencia?.let { (t, det) -> runCatching { repo.registrarAlerta(u, t.name, det) } }
                    mensaje.value = "${tipo.etiqueta} registrado" + when {
                        incidencia != null -> tr(" · {0}: justifícala en la pestaña Justificar", incidencia.first.etiqueta)
                        !r.dentro && !desdeDescanso -> tr(" (fuera de la geocerca: envía una justificación)")
                        else -> ""
                    }
                }
            }
        } catch (ex: Exception) {
            val denegado = (ex as? com.google.firebase.firestore.FirebaseFirestoreException)?.code ==
                com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
            mensaje.value = if (denegado) tr("El servidor no aceptó el marcaje. Pon la fecha y hora del teléfono en automático, espera un minuto e inténtalo de nuevo.")
                else tr("Error al registrar: {0}", ex.message)
        } finally {
            procesando.value = false
        }
    }

    /** Incidencia del marcaje recién registrado frente al horario (tardanza, descanso fuera de horario, retorno tardío, salida antes o después). */
    private fun incidenciaAlMarcar(u: Usuario, tipo: TipoMarcaje): Pair<TipoIncidencia, String>? {
        // Salida desde el descanso: dejó de trabajar cuando empezó el descanso
        val ultimo = ui.value.marcajesHoy.lastOrNull()
        val hora = ultimo?.timestampMillis?.takeIf { tipo == TipoMarcaje.SALIDA && ultimo.tipo == TipoMarcaje.INICIO_DESCANSO } ?: System.currentTimeMillis()
        return ReglasMarcaje.evaluar(
            u.horario.deFecha(ui.value.marcajesHoy.firstOrNull()?.fecha ?: Fechas.hoy()), tipo, hora,
            ui.value.marcajesHoy.lastOrNull { it.tipo == TipoMarcaje.INICIO_DESCANSO }?.timestampMillis
        )?.takeIf { u.controla(it.tipo) }?.let { it.tipo to it.detalle }
    }

    fun enviarJustificacion(motivo: MotivoJustificacion, detalle: String, fecha: String, incidencia: TipoIncidencia?) = viewModelScope.launch {
        val u = ui.value.usuario ?: return@launch
        runCatching { repo.enviarJustificacion(u, motivo, detalle, fecha, incidencia) }
            .onSuccess { mensaje.value = tr("Justificación enviada al Administrador") }
            .onFailure { mensaje.value = tr("No se pudo enviar: {0}", it.message) }
    }

    fun cambiarMes(delta: Int) = mesSeleccionado.update {
        if (delta < 0) Fechas.mesAnterior(it) else if (it == Fechas.mesActual()) it else Fechas.mesSiguiente(it)
    }

    // Notificaciones de descuento que el colaborador ya marcó como leídas
    private val prefsLeidas = context.getSharedPreferences("notif_leidas", Context.MODE_PRIVATE)
    val descuentosLeidos = MutableStateFlow(prefsLeidas.getStringSet("desc_${uid}", emptySet()).orEmpty().toSet())

    fun marcarDescuentosLeidos(ids: Collection<String>) {
        if (ids.isEmpty() || descuentosLeidos.value.containsAll(ids)) return
        val nuevas = (descuentosLeidos.value + ids).let { if (it.size > 1000) it.toList().takeLast(1000).toSet() else it }
        descuentosLeidos.value = nuevas
        prefsLeidas.edit().putStringSet("desc_${uid}", nuevas).apply()
    }

    fun consumirMensaje() { mensaje.value = null }
}
