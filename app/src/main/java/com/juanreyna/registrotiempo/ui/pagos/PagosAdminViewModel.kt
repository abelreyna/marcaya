package com.juanreyna.registrotiempo.ui.pagos

import com.juanreyna.registrotiempo.util.tr

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.juanreyna.registrotiempo.data.repository.FirestoreRepository
import com.juanreyna.registrotiempo.domain.calc.CierrePago
import com.juanreyna.registrotiempo.domain.calc.Liquidacion
import com.juanreyna.registrotiempo.domain.calc.Vencimiento
import com.juanreyna.registrotiempo.domain.calc.VentanaLectura
import com.juanreyna.registrotiempo.domain.model.Descuento
import com.juanreyna.registrotiempo.domain.model.Empresa
import com.juanreyna.registrotiempo.domain.model.EstadoPago
import com.juanreyna.registrotiempo.domain.model.FrecuenciaPago
import com.juanreyna.registrotiempo.domain.model.Marcaje
import com.juanreyna.registrotiempo.domain.model.MetodoPago
import com.juanreyna.registrotiempo.domain.model.Pago
import com.juanreyna.registrotiempo.domain.model.Usuario
import com.juanreyna.registrotiempo.util.AvisosIncidencias
import com.juanreyna.registrotiempo.util.Fechas
import com.juanreyna.registrotiempo.util.ReportExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Lo pendiente de un colaborador: desde su último pago hasta hoy. */
data class FilaPago(
    val usuario: Usuario,
    val pendiente: Liquidacion,
    val vence: Vencimiento,
    val ultimo: Pago?,
    /** Ya marcó su salida de hoy. */
    val hoyCerrado: Boolean = false
)

data class UiPagosAdmin(
    val empresa: Empresa? = null,
    val filas: List<FilaPago> = emptyList(),
    val pagos: List<Pago> = emptyList(),
    val cargando: Boolean = true
) {
    val totalPendiente get() = filas.sumOf { it.pendiente.neto }
    val porVencer get() = filas.count { it.pendiente.neto > 0 && (it.vence.vencido || it.vence.esHoy) }
    val observados get() = pagos.count { it.estado == EstadoPago.OBSERVADO }
    val porConfirmar get() = pagos.count { it.estado == EstadoPago.PENDIENTE }
    /** Total pagado en el mes en curso (según la fecha de registro del pago). */
    val pagadoEsteMes get() = pagos.filter { (it.creadoMillis?.let { m -> Fechas.fechaDe(m) } ?: it.hasta).take(7) == Fechas.mesActual() }.sumOf { it.monto }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PagosAdminViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: FirestoreRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val adminId: String = checkNotNull(savedState["uid"])
    val mensaje = MutableStateFlow<String?>(null)
    val procesando = MutableStateFlow(false)

    private val empresa = repo.observarEmpresa(adminId).filterNotNull()
    private val colaboradores = repo.observarColaboradores(adminId)

    /** false: solo el último año; true: todo el historial. */
    val verTodo = MutableStateFlow(false)
    fun verPagosAnteriores() { verTodo.value = true }

    private val pagosLeidos = verTodo
        .flatMapLatest { todo -> repo.observarPagosEmpresa(adminId, if (todo) null else VentanaLectura.pagosDesde()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Último pago de quienes no tienen ninguno en el último año: sin él se calcularía mal desde cuándo se les debe. */
    private val ultimosAntiguos = java.util.concurrent.ConcurrentHashMap<String, List<Pago>>()
    private val refrescar = MutableStateFlow(0)

    private val pagos = repo.reintentar(
        combine(pagosLeidos.filterNotNull(), colaboradores, refrescar) { ps, cols, _ -> ps to cols }.mapLatest { (ps, cols) ->
            val conPago = ps.map { it.colaboradorId }.toSet()
            ps + cols.filter { it.uid !in conPago }.flatMap { u ->
                ultimosAntiguos[u.uid] ?: repo.ultimoPago(adminId, u.uid).let { (p, delServidor) ->
                    listOfNotNull(p).also { if (delServidor) ultimosAntiguos[u.uid] = it }
                }
            }
        }
    ).stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val reloj = flow { while (true) { emit(System.currentTimeMillis()); delay(60_000) } }

    /** Meses a leer: desde el inicio pendiente más antiguo del equipo hasta hoy. */
    private val meses = combine(colaboradores, pagos.filterNotNull()) { cols, ps ->
        val inicio = cols.minOfOrNull { CierrePago.inicioLectura(it, ps) } ?: Fechas.hoy()
        CierrePago.mesesPara(inicio)
    }.distinctUntilChanged()

    private val marcajes = meses.flatMapLatest { repo.observarMarcajesMeses("adminId", adminId, it) }
    private val descuentos = meses.flatMapLatest { repo.observarDescuentosEmpresa(adminId, it) }

    val ui: StateFlow<UiPagosAdmin> = combine(empresa, colaboradores, pagos, descuentos, marcajes) { e, cols, ps, ds, ms ->
        Datos(e, cols, ps, ds, ms)
    }.combine(reloj) { d, ahora ->
        val hoy = Fechas.hoy()
        val ps = d.pagos.orEmpty()
        UiPagosAdmin(
            empresa = d.empresa,
            filas = d.cols.map { u ->
                val desde = CierrePago.inicioPendiente(u, ps, hoy)
                val ultimo = CierrePago.ultimoDe(u, ps)
                FilaPago(
                    usuario = u,
                    pendiente = CierrePago.liquidar(u, d.marcajes, d.descuentos, desde, hoy, ahora, ultimo),
                    vence = CierrePago.vencimiento(d.empresa.frecuenciaPago, d.empresa.diaPago, desde, hoy, ultimo),
                    ultimo = ultimo,
                    hoyCerrado = CierrePago.diaCerrado(u, d.marcajes, hoy)
                )
            }.sortedWith(compareByDescending<FilaPago> { it.pendiente.neto > 0 && it.vence.vencido }.thenByDescending { it.pendiente.neto }),
            pagos = ps,
            cargando = d.pagos == null
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiPagosAdmin())

    private data class Datos(val empresa: Empresa, val cols: List<Usuario>, val pagos: List<Pago>?, val descuentos: List<Descuento>, val marcajes: List<Marcaje>)

    /** Marcajes y descuentos ya cargados, para recalcular la liquidación al cambiar la fecha de corte. */
    private val ultimosDatos = combine(marcajes, descuentos) { ms, ds -> ms to ds }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList<Marcaje>() to emptyList())

    init {
        // Aviso cuando un colaborador confirma u observa un pago
        viewModelScope.launch {
            pagosLeidos.filterNotNull().collect { ps ->
                AvisosIncidencias.notificarNuevos(context, "pagos_admin_${adminId}", ps.mapNotNull { p ->
                    when (p.estado) {
                        EstadoPago.CONFIRMADO -> AvisosIncidencias.Aviso("pago|${p.id}|OK", tr("{0} confirmó tu pago", p.colaboradorNombre), tr("Recibió {0} ({1})", dineroTexto(p.monto), p.metodo.etiqueta))
                        EstadoPago.OBSERVADO -> AvisosIncidencias.Aviso("pago|${p.id}|OBS", tr("{0} observó un pago", p.colaboradorNombre), p.observacion.ifBlank { tr("Revisa el pago de {0}", dineroTexto(p.monto)) })
                        EstadoPago.PENDIENTE -> null
                    }
                }, registrarSiVacio = true)
            }
        }
    }

    /** Liquidación del colaborador con otra fecha de corte (hasta hoy como máximo). */
    fun liquidacion(f: FilaPago, hasta: String): Liquidacion {
        val (ms, ds) = ultimosDatos.value
        return CierrePago.liquidar(f.usuario, ms, ds, f.pendiente.desde, minOf(hasta, Fechas.hoy()), ultimoPago = f.ultimo)
    }

    fun registrarPago(f: FilaPago, hasta: String, monto: Double, metodo: MetodoPago, referencia: String, nota: String, alTerminar: () -> Unit) =
        viewModelScope.launch {
            if (procesando.value) return@launch
            procesando.value = true
            val liq = liquidacion(f, hasta)
            runCatching { repo.registrarPago(adminId, f.usuario, liq, monto, metodo, referencia, nota) }
                .onSuccess {
                    mensaje.value = tr("Pago de {0} registrado. El contador de {1} empieza de cero desde el {2}.", dineroTexto(monto), f.usuario.nombre.substringBefore(" "), Fechas.fechaCorta(Fechas.sumarDias(liq.hasta, 1)))
                    alTerminar()
                }
                .onFailure { mensaje.value = tr("No se pudo registrar el pago: {0}", it.message) }
            procesando.value = false
        }

    fun anularPago(p: Pago) = viewModelScope.launch {
        runCatching { repo.anularPago(p.id) }
            .onSuccess { ultimosAntiguos.remove(p.colaboradorId); refrescar.value++; mensaje.value = tr("Pago anulado: ese periodo vuelve a estar por cobrar") }
            .onFailure { mensaje.value = tr("No se pudo anular: {0}", it.message) }
    }

    fun guardarFrecuencia(f: FrecuenciaPago, dia: Int) = viewModelScope.launch {
        runCatching { repo.guardarFrecuenciaPago(adminId, f, dia) }
            .onSuccess { mensaje.value = tr("Día de pago guardado: {0}", CierrePago.textoFrecuencia(f, dia)) }
            .onFailure { mensaje.value = tr("No se pudo guardar: {0}", it.message) }
    }

    fun compartirConstancia(p: Pago) = viewModelScope.launch {
        val e = ui.value.empresa ?: return@launch
        runCatching { withContext(Dispatchers.IO) { ReportExporter.constanciaPagoPdf(context, e, p) } }
            .onSuccess { ReportExporter.compartir(context, it, "application/pdf") }
            .onFailure { mensaje.value = tr("No se pudo generar la constancia: {0}", it.message) }
    }

    private fun dineroTexto(monto: Double) = "${ui.value.empresa?.moneda?.simbolo ?: "S/"} %,.2f".format(monto)

    fun consumirMensaje() { mensaje.value = null }
}
