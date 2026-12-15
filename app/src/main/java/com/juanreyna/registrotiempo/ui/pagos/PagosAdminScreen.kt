package com.juanreyna.registrotiempo.ui.pagos

import com.juanreyna.registrotiempo.util.tr

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.juanreyna.registrotiempo.domain.calc.CierrePago
import com.juanreyna.registrotiempo.domain.model.EstadoPago
import com.juanreyna.registrotiempo.domain.model.FrecuenciaPago
import com.juanreyna.registrotiempo.domain.model.MetodoPago
import com.juanreyna.registrotiempo.domain.model.ModoPago
import com.juanreyna.registrotiempo.domain.model.Pago
import com.juanreyna.registrotiempo.ui.admin.CampoFecha
import com.juanreyna.registrotiempo.ui.components.Avatar
import com.juanreyna.registrotiempo.ui.components.BotonPill
import com.juanreyna.registrotiempo.ui.components.BotonPillContorno
import com.juanreyna.registrotiempo.ui.components.Cargando
import com.juanreyna.registrotiempo.ui.components.FilaDato
import com.juanreyna.registrotiempo.ui.components.MarcoPantalla
import com.juanreyna.registrotiempo.ui.components.Seccion
import com.juanreyna.registrotiempo.ui.components.TextoCentrado
import com.juanreyna.registrotiempo.ui.components.coloresCampo
import com.juanreyna.registrotiempo.ui.components.dinero
import com.juanreyna.registrotiempo.ui.theme.Ambar
import com.juanreyna.registrotiempo.ui.theme.AmbarTinte
import com.juanreyna.registrotiempo.ui.theme.AzulMarino
import com.juanreyna.registrotiempo.ui.theme.Borde
import com.juanreyna.registrotiempo.ui.theme.Rojo
import com.juanreyna.registrotiempo.ui.theme.RojoTinte
import com.juanreyna.registrotiempo.ui.theme.Teal
import com.juanreyna.registrotiempo.ui.theme.TealClaro
import com.juanreyna.registrotiempo.ui.theme.TextoSecundario
import com.juanreyna.registrotiempo.ui.theme.VerdeEsmeralda
import com.juanreyna.registrotiempo.util.Fechas

/** Tarjeta del Panel del administrador: resumen de pagos (Premium) o invitación a activarlo. */
@Composable
fun TarjetaPagosPanel(vm: PagosAdminViewModel, premium: Boolean, alAbrir: () -> Unit, alVerPremium: () -> Unit) {
    if (!premium) {
        TarjetaBloqueadaPremium(
            Icons.Default.Payments, tr("Cierres y pagos al equipo"),
            tr("Paga por día, semana, quincena o mes. Al cerrar un pago, el contador de horas y salario del colaborador vuelve a cero."),
            listOf(tr("Día de pago y avisos de pago vencido"), tr("El colaborador confirma que recibió su pago"), tr("Constancia de pago en PDF")),
            tr("Activar Premium"), alVerPremium
        )
        return
    }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val mon = ui.empresa?.moneda?.simbolo ?: "S/"
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(DegradadoPagos).clickable(onClick = alAbrir).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Payments, null, tint = DoradoClaro)
            Spacer(Modifier.width(8.dp))
            Text(tr("Pagos del equipo"), Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            InsigniaPremium()
        }
        Text(tr("Por pagar a la fecha"), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
        Text(dinero(mon, ui.totalPendiente), color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (ui.porVencer > 0) EtiquetaClara(tr("{0} por pagar hoy o vencidos", ui.porVencer), Rojo)
            if (ui.observados > 0) EtiquetaClara("${ui.observados} observados", Ambar)
            if (ui.porVencer == 0 && ui.observados == 0) EtiquetaClara(CierrePago.textoFrecuencia(ui.empresa?.frecuenciaPago ?: FrecuenciaPago.MENSUAL, ui.empresa?.diaPago ?: 31), null)
        }
        Text(tr("Toca para pagar y cerrar periodos →"), color = DoradoClaro, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EtiquetaClara(texto: String, color: Color?) {
    Text(
        texto,
        Modifier.clip(RoundedCornerShape(50)).background(color ?: Color.White.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 3.dp),
        color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold
    )
}

/** Pantalla completa de pagos del empleador: por pagar, día de pago e historial. */
@Composable
fun PagosAdminScreen(vm: PagosAdminViewModel, aviso: com.juanreyna.registrotiempo.data.repository.AvisoLectura, alVolver: () -> Unit) {
    BackHandler(onBack = alVolver)
    val verTodo by vm.verTodo.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val mensaje by vm.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(mensaje) { mensaje?.let { snackbar.showSnackbar(it); vm.consumirMensaje() } }
    var pestana by rememberSaveable { mutableIntStateOf(0) }
    var pagarA by remember { mutableStateOf<FilaPago?>(null) }
    var editarFrecuencia by remember { mutableStateOf(false) }
    var anular by remember { mutableStateOf<Pago?>(null) }
    val e = ui.empresa
    val mon = e?.moneda?.simbolo ?: "S/"

    Box(Modifier.fillMaxSize()) {
        MarcoPantalla(titulo = tr("Pagos del equipo"), subtitulo = e?.nombreComercial, alVolver = alVolver) {
            com.juanreyna.registrotiempo.ui.components.BannerLectura(aviso)
            if (e == null || ui.cargando) { Cargando(); return@MarcoPantalla }
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Column(
                        Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(DegradadoPagos).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Total por pagar"), Modifier.weight(1f), color = Color.White.copy(alpha = 0.85f))
                            InsigniaPremium()
                        }
                        Text(dinero(mon, ui.totalPendiente), color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MiniMetrica(tr("Pagado este mes"), dinero(mon, ui.pagadoEsteMes), Modifier.weight(1f))
                            MiniMetrica(tr("Por confirmar"), "${ui.porConfirmar}", Modifier.weight(1f))
                        }
                    }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)
                            .border(1.dp, Borde, RoundedCornerShape(16.dp)).clickable { editarFrecuencia = true }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CalendarMonth, null, tint = Teal)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tr("Día de pago · {0}", e.frecuenciaPago.etiqueta), fontWeight = FontWeight.Bold, color = AzulMarino)
                            Text(CierrePago.textoFrecuencia(e.frecuenciaPago, e.diaPago), style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
                        }
                        Icon(Icons.Default.Edit, tr("Cambiar día de pago"), tint = Teal)
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            pestana == 0, { pestana = 0 }, { Text(tr("Por pagar ({0})", ui.filas.count { it.pendiente.neto > 0 })) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AzulMarino, selectedLabelColor = Color.White)
                        )
                        FilterChip(
                            pestana == 1, { pestana = 1 }, { Text(tr("Historial ({0})", ui.pagos.size) + if (ui.observados > 0) " ⚠" else "") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AzulMarino, selectedLabelColor = Color.White)
                        )
                    }
                }
                if (pestana == 0) {
                    if (ui.filas.isEmpty()) item { TextoCentrado(tr("Aún no tienes colaboradores vinculados.")) }
                    items(ui.filas, key = { it.usuario.uid }) { f -> TarjetaFilaPago(f, mon) { pagarA = f } }
                    item {
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Default.Info, null, tint = TextoSecundario, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                tr("Lo pendiente se cuenta desde el día siguiente al último pago (o desde el inicio del mes si aún no le pagaste con la app). ") +
                                    tr("Monto = horas efectivas × tarifa − descuentos aplicados en esos días."),
                                style = MaterialTheme.typography.bodySmall, color = TextoSecundario
                            )
                        }
                    }
                } else {
                    if (ui.pagos.isEmpty()) item { TextoCentrado(tr("Todavía no registraste pagos. Usa \"Pagar y cerrar\" en la pestaña Por pagar.")) }
                    items(ui.pagos, key = { it.id }) { p ->
                        TarjetaPagoHistorial(p, mon, alCompartir = { vm.compartirConstancia(p) }, alAnular = if (p.estado != EstadoPago.CONFIRMADO) ({ anular = p }) else null)
                    }
                    if (!verTodo) item {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr("Se muestran los pagos de los últimos 12 meses."), style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
                            TextButton(onClick = { vm.verPagosAnteriores() }) { Text(tr("Ver pagos anteriores"), color = Teal, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp))
    }

    pagarA?.let { f -> DialogoPagar(vm, f, e?.frecuenciaPago ?: FrecuenciaPago.MENSUAL, e?.diaPago ?: 31, mon) { pagarA = null } }
    if (editarFrecuencia && e != null) DialogoFrecuencia(e.frecuenciaPago, e.diaPago, alCerrar = { editarFrecuencia = false }) { fr, d ->
        vm.guardarFrecuencia(fr, d); editarFrecuencia = false
    }
    anular?.let { p ->
        AlertDialog(
            onDismissRequest = { anular = null },
            title = { Text(tr("¿Anular este pago?")) },
            text = {
                Text(
                    tr("Se borrará el pago de {0} a {1} (del {2} al {3}). ", dinero(mon, p.monto), p.colaboradorNombre, Fechas.fechaCorta(p.desde), Fechas.fechaCorta(p.hasta)) +
                        tr("Ese periodo volverá a sumarse a lo que tiene por cobrar.")
                )
            },
            confirmButton = { TextButton(onClick = { vm.anularPago(p); anular = null }) { Text(tr("Anular pago"), color = Rojo) } },
            dismissButton = { TextButton(onClick = { anular = null }) { Text(tr("Cancelar")) } }
        )
    }
}

@Composable
private fun MiniMetrica(titulo: String, valor: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f)).padding(10.dp)) {
        Text(titulo, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
        Text(valor, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TarjetaFilaPago(f: FilaPago, mon: String, alPagar: () -> Unit) {
    val p = f.pendiente
    Seccion(borde = if (p.neto > 0 && f.vence.vencido) Rojo.copy(alpha = 0.5f) else Borde) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(f.usuario.nombre, tamano = 44.dp, foto = f.usuario.foto)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(f.usuario.nombre, fontWeight = FontWeight.Bold, color = AzulMarino)
                Text(
                    tr("Desde {0} · {1} {2} · {3}", Fechas.diaCorto(p.desde), p.diasTrabajados, if (p.diasTrabajados == 1) tr("día") else tr("días"), Fechas.duracion(p.minutos)),
                    style = MaterialTheme.typography.bodySmall, color = TextoSecundario
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(dinero(mon, p.neto), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = if (p.neto > 0) AzulMarino else TextoSecundario)
                if (p.totalDescuentos > 0) Text(tr("−{0} desc.", dinero(mon, p.totalDescuentos)), style = MaterialTheme.typography.labelSmall, color = Rojo)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (p.neto > 0) ChipVencimiento(f.vence)
                else Text(
                    f.ultimo?.let { tr("Al día · último pago {0}", Fechas.diaCorto(it.hasta)) } ?: tr("Sin horas pendientes"),
                    style = MaterialTheme.typography.labelMedium, color = VerdeEsmeralda, fontWeight = FontWeight.SemiBold
                )
            }
            if (f.ultimo?.estado == EstadoPago.OBSERVADO) ChipEstadoPago(EstadoPago.OBSERVADO)
        }
        BotonPill(
            if (p.vacia) tr("Sin nada que pagar") else tr("Pagar y cerrar · {0}", dinero(mon, p.neto)), alPagar,
            color = if (f.vence.vencido && p.neto > 0) Rojo else Teal, enabled = !p.vacia && p.desde <= Fechas.hoy(), icono = Icons.Default.Payments, alto = 46.dp
        )
    }
}

@Composable
private fun TarjetaPagoHistorial(p: Pago, mon: String, alCompartir: () -> Unit, alAnular: (() -> Unit)?) {
    Seccion(borde = if (p.estado == EstadoPago.OBSERVADO) Rojo.copy(alpha = 0.5f) else Borde) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, tint = Teal)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(p.colaboradorNombre, fontWeight = FontWeight.Bold, color = AzulMarino)
                Text(tr("Del {0} al {1}", Fechas.fechaCorta(p.desde), Fechas.fechaCorta(p.hasta)), style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
            }
            Text(dinero(mon, p.monto), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AzulMarino)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                tr("{0}{1} · {2} días · {3}", p.metodo.etiqueta, if (p.referencia.isNotBlank()) tr(" · Op. {0}", p.referencia) else "", p.dias, Fechas.duracion(p.minutos)),
                Modifier.weight(1f), style = MaterialTheme.typography.bodySmall
            )
            ChipEstadoPago(p.estado)
        }
        if (kotlin.math.abs(p.ajuste) >= 0.01) Text(
            tr("Calculado {0} · ajuste {1}{2}", dinero(mon, p.calculado), if (p.ajuste > 0) "+" else "", dinero(mon, p.ajuste)),
            style = MaterialTheme.typography.labelSmall, color = TextoSecundario
        )
        if (p.nota.isNotBlank()) Text(tr("Nota: {0}", p.nota), style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
        if (p.estado == EstadoPago.OBSERVADO) Text(
            tr("Observación del colaborador: {0}", p.observacion),
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(RojoTinte).padding(10.dp),
            color = Rojo, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonPillContorno(tr("Constancia"), alCompartir, Modifier.weight(1f), color = Teal, icono = Icons.Default.Share)
            if (alAnular != null) BotonPillContorno(tr("Anular"), alAnular, Modifier.weight(1f), color = Rojo)
        }
    }
}

/** Frecuencia y día de pago de la empresa. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogoFrecuencia(actual: FrecuenciaPago, diaActual: Int, alCerrar: () -> Unit, alGuardar: (FrecuenciaPago, Int) -> Unit) {
    var fr by remember { mutableStateOf(actual) }
    var semana by remember { mutableIntStateOf(if (actual == FrecuenciaPago.SEMANAL) diaActual.coerceIn(1, 7) else 6) }
    var mes by remember { mutableIntStateOf(if (actual == FrecuenciaPago.MENSUAL) diaActual.coerceIn(1, 31) else 31) }
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(tr("¿Cada cuánto pagas?"), fontWeight = FontWeight.Bold, color = AzulMarino) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FrecuenciaPago.entries.forEach { op ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (fr == op) TealClaro else Color.Transparent)
                            .border(1.dp, if (fr == op) Teal else Borde, RoundedCornerShape(14.dp))
                            .clickable { fr = op }.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(fr == op, { fr = op })
                        Column {
                            Text(op.etiqueta, fontWeight = FontWeight.SemiBold)
                            Text(op.detalle, style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
                        }
                    }
                }
                when (fr) {
                    FrecuenciaPago.SEMANAL -> {
                        Text(tr("Día de pago"), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CierrePago.DIAS_SEMANA.forEachIndexed { i, d ->
                                FilterChip(semana == i + 1, { semana = i + 1 }, { Text(d.take(3)) })
                            }
                        }
                    }
                    FrecuenciaPago.MENSUAL -> {
                        Text(tr("Día del mes"), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1, 5, 10, 15, 20, 25, 30).forEach { d -> FilterChip(mes == d, { mes = d }, { Text("${d}") }) }
                            FilterChip(mes == 31, { mes = 31 }, { Text(tr("Último día")) })
                        }
                    }
                    else -> Unit
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                alGuardar(fr, when (fr) { FrecuenciaPago.SEMANAL -> semana; FrecuenciaPago.MENSUAL -> mes; else -> 0 })
            }) { Text(tr("Guardar")) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(tr("Cancelar")) } }
    )
}

/** Registrar un pago: fecha de corte, desglose, monto final, medio de pago y aviso de reinicio del contador. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogoPagar(vm: PagosAdminViewModel, f: FilaPago, frecuencia: FrecuenciaPago, diaPago: Int, mon: String, alCerrar: () -> Unit) {
    val hoy = Fechas.hoy()
    val desde = f.pendiente.desde
    val diaDePago = CierrePago.diaDePago(frecuencia, diaPago, desde).takeIf { it in desde..hoy }
    // Por defecto se paga hasta hoy solo si ya marcó su salida; si no, hasta ayer
    val ayer = Fechas.sumarDias(hoy, -1)
    var hasta by remember { mutableStateOf(if (f.hoyCerrado || ayer < desde) hoy else ayer) }
    val liq = remember(hasta, f) { vm.liquidacion(f, hasta) }
    var montoTexto by remember(liq.neto) { mutableStateOf("%.2f".format(java.util.Locale.US, liq.neto)) }
    var metodo by remember { mutableStateOf(MetodoPago.EFECTIVO) }
    var referencia by remember { mutableStateOf("") }
    var nota by remember { mutableStateOf("") }
    val procesando by vm.procesando.collectAsStateWithLifecycle()
    val monto = montoTexto.replace(",", ".").toDoubleOrNull()
    val nombre = f.usuario.nombre.substringBefore(" ")
    val avanzadoMensual = f.usuario.configPago.modo == ModoPago.AVANZADO && !f.usuario.configPago.pagoPorHora

    AlertDialog(
        onDismissRequest = { if (!procesando) alCerrar() },
        title = {
            Column {
                InsigniaPremium()
                Text(tr("Pagar a {0}", f.usuario.nombre), fontWeight = FontWeight.Bold, color = AzulMarino)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("¿Hasta qué día le pagas?"), fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(hasta == hoy, { hasta = hoy }, { Text(tr("Hasta hoy")) })
                    if (ayer >= desde) FilterChip(hasta == ayer, { hasta = ayer }, { Text(tr("Hasta ayer")) })
                    if (diaDePago != null && diaDePago != hoy && diaDePago != ayer) FilterChip(hasta == diaDePago, { hasta = diaDePago }, { Text(tr("Día de pago {0}", Fechas.diaCorto(diaDePago))) })
                }
                CampoFecha(tr("Fecha de corte (incluida)"), hasta) { nueva -> hasta = nueva.coerceIn(desde, hoy) }
                if (hasta == hoy && !f.hoyCerrado) Text(
                    tr("{0} aún no marca su salida de hoy: lo que trabaje después de este pago quedará por cobrar en el siguiente.", nombre),
                    style = MaterialTheme.typography.bodySmall, color = Ambar
                )

                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFF7F9FC)).border(1.dp, Borde, RoundedCornerShape(14.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilaDato(tr("Periodo"), "${Fechas.fechaCorta(liq.desde)} – ${Fechas.fechaCorta(liq.hasta)}")
                    FilaDato(tr("Días trabajados"), "${liq.diasTrabajados}")
                    FilaDato(tr("Horas efectivas"), Fechas.duracion(liq.minutos))
                    liq.trasUltimoPago?.let { d -> FilaDato(tr("Incluye del {0}, tras el último pago", Fechas.diaCorto(d.fecha)), Fechas.duracion(d.minutosEfectivos)) }
                    FilaDato(tr("Ganado ({0}/h)", dinero(mon, liq.valorHora)), dinero(mon, liq.bruto))
                    liq.descuentos.forEach { d -> FilaDato("− ${d.concepto} (${Fechas.diaCorto(d.fecha)})", "−${dinero(mon, d.monto)}", colorValor = Rojo) }
                    HorizontalDivider(color = Borde)
                    FilaDato(tr("Total calculado"), dinero(mon, liq.neto), destacado = true, colorValor = Teal)
                }
                if (avanzadoMensual) Text(
                    tr("Modo Avanzado con sueldo mensual: el cálculo es bruto por horas. Ajusta el monto si pagas el sueldo con descuentos de ley."),
                    style = MaterialTheme.typography.bodySmall, color = Ambar
                )

                OutlinedTextField(
                    montoTexto, { montoTexto = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(10) },
                    label = { Text(tr("Monto pagado ({0})", mon)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = coloresCampo(),
                    isError = monto == null,
                    supportingText = {
                        val dif = (monto ?: liq.neto) - liq.neto
                        if (kotlin.math.abs(dif) >= 0.01) Text(if (dif > 0) tr("Bono o redondeo a favor: +{0}", dinero(mon, dif)) else tr("Pagas {0} menos de lo calculado", dinero(mon, -dif)))
                    }
                )
                Text(tr("Medio de pago"), fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetodoPago.entries.forEach { m -> FilterChip(metodo == m, { metodo = m }, { Text(m.etiqueta) }) }
                }
                if (metodo != MetodoPago.EFECTIVO) OutlinedTextField(
                    referencia, { referencia = it.take(60) }, label = { Text(tr("N.° de operación (opcional)")) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(), colors = coloresCampo()
                )
                OutlinedTextField(
                    nota, { nota = it.take(300) }, label = { Text(tr("Nota para {0} (opcional)", nombre)) },
                    modifier = Modifier.fillMaxWidth(), colors = coloresCampo()
                )
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AmbarTinte).padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Default.RestartAlt, null, tint = Ambar)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        tr("Lo trabajado hasta el {0} quedará pagado y el contador de {1} vuelve a {2} ", Fechas.fechaCorta(liq.hasta), nombre, dinero(mon, 0.0)) +
                            tr("desde el {0}. {1} recibirá un aviso para confirmar que recibió el pago.", Fechas.fechaCorta(Fechas.sumarDias(liq.hasta, 1)), nombre),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            BotonPill(
                if (procesando) tr("Registrando…") else tr("Registrar pago · {0}", dinero(mon, monto ?: 0.0)),
                { if (monto != null) vm.registrarPago(f, liq.hasta, monto, metodo, referencia, nota, alCerrar) },
                enabled = !procesando && monto != null && !liq.vacia, icono = Icons.Default.CheckCircle, color = VerdeEsmeralda
            )
        },
        dismissButton = { TextButton(onClick = alCerrar, enabled = !procesando) { Text(tr("Cancelar")) } }
    )
}
