package com.juanreyna.registrotiempo.ui.colaborador

import com.juanreyna.registrotiempo.util.tr

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.TableChart
import com.juanreyna.registrotiempo.domain.calc.ReporteCostos
import com.juanreyna.registrotiempo.ui.admin.diasTexto
import com.juanreyna.registrotiempo.ui.components.TarjetaAviso
import androidx.compose.material.icons.filled.EventBusy
import com.juanreyna.registrotiempo.ui.components.AvisoIncidencias
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.PunchClock
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.juanreyna.registrotiempo.domain.calc.JornadaCalculator
import com.juanreyna.registrotiempo.domain.model.EstadoJustificacion
import com.juanreyna.registrotiempo.domain.model.ModoPago
import com.juanreyna.registrotiempo.domain.model.MotivoJustificacion
import com.juanreyna.registrotiempo.data.repository.EstadoHuella
import com.juanreyna.registrotiempo.domain.model.TipoMarcaje
import com.juanreyna.registrotiempo.ui.components.BannerVip
import com.juanreyna.registrotiempo.ui.components.BotonPill
import com.juanreyna.registrotiempo.ui.components.BotonPillContorno
import com.juanreyna.registrotiempo.ui.components.Cargando
import com.juanreyna.registrotiempo.ui.components.ChipSimple
import com.juanreyna.registrotiempo.ui.components.FilaDato
import com.juanreyna.registrotiempo.ui.components.FormaCampo
import com.juanreyna.registrotiempo.ui.components.InsigniaFecha
import com.juanreyna.registrotiempo.ui.components.MarcoPantalla
import com.juanreyna.registrotiempo.ui.components.Seccion
import com.juanreyna.registrotiempo.ui.components.Semaforo
import com.juanreyna.registrotiempo.ui.components.TarjetaDosMetricas
import com.juanreyna.registrotiempo.ui.components.TextoCentrado
import com.juanreyna.registrotiempo.ui.components.TituloSeccion
import com.juanreyna.registrotiempo.ui.components.coloresCampo
import com.juanreyna.registrotiempo.ui.components.dinero
import com.juanreyna.registrotiempo.ui.theme.Ambar
import com.juanreyna.registrotiempo.ui.theme.MoradoSSHH
import androidx.compose.material.icons.filled.Wc
import com.juanreyna.registrotiempo.ui.theme.AzulDescanso
import com.juanreyna.registrotiempo.ui.theme.AzulMarino
import com.juanreyna.registrotiempo.ui.theme.Borde
import com.juanreyna.registrotiempo.ui.theme.Rojo
import com.juanreyna.registrotiempo.ui.theme.RojoTinte
import com.juanreyna.registrotiempo.ui.theme.Teal
import com.juanreyna.registrotiempo.ui.theme.TealClaro
import com.juanreyna.registrotiempo.ui.theme.TextoSecundario
import com.juanreyna.registrotiempo.ui.theme.VerdeEsmeralda
import com.juanreyna.registrotiempo.ui.theme.VerdeIngreso
import com.juanreyna.registrotiempo.util.Fechas
import com.juanreyna.registrotiempo.util.ReportExporter
import com.juanreyna.registrotiempo.util.ResultadoUbicacion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InfoVip(val mensaje: String?, val bloqueado: Boolean, val cerrable: Boolean)

@Composable
fun NavInferior(items: List<Triple<String, androidx.compose.ui.graphics.vector.ImageVector, Int>>, seleccion: Int, alElegir: (Int) -> Unit, insignia: (Int) -> Int = { 0 }) {
    NavigationBar(containerColor = Color.White) {
        items.forEach { (t, i, idx) ->
            NavigationBarItem(
                selected = seleccion == idx, onClick = { alElegir(idx) },
                icon = {
                    if (insignia(idx) > 0) androidx.compose.material3.BadgedBox(badge = { androidx.compose.material3.Badge { Text("${insignia(idx)}") } }) { Icon(i, null) }
                    else Icon(i, null)
                },
                label = {
                    Text(
                        t, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        style = if (items.size > 5) MaterialTheme.typography.labelSmall.copy(fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp)) else MaterialTheme.typography.labelMedium
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Color.White, indicatorColor = Teal,
                    selectedTextColor = Teal, unselectedIconColor = TextoSecundario, unselectedTextColor = TextoSecundario
                )
            )
        }
    }
}

@Composable
fun ColaboradorScreen(
    infoVip: InfoVip,
    alVerVip: () -> Unit,
    alCerrarBanner: () -> Unit,
    alAjustes: () -> Unit,
    alPerfil: () -> Unit,
    alQuedarSinEmpresa: () -> Unit = {},
    vm: ColaboradorViewModel = hiltViewModel()
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    // Si el empleador lo desvincula mientras la app está abierta, pasa a la pantalla "Sin empresa"
    val sinEmpresa = ui.usuario?.adminId?.isBlank() == true
    LaunchedEffect(sinEmpresa) { if (sinEmpresa) alQuedarSinEmpresa() }
    val perfilEliminado by vm.perfilEliminado.collectAsStateWithLifecycle()
    LaunchedEffect(perfilEliminado) { if (perfilEliminado) alQuedarSinEmpresa() }
    val avisoLectura by vm.avisoLectura.collectAsStateWithLifecycle()
    val mensaje by vm.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var pestana by rememberSaveable { mutableIntStateOf(0) }
    var verificando by remember { mutableStateOf<TipoMarcaje?>(null) }

    LaunchedEffect(mensaje) { mensaje?.let { snackbar.showSnackbar(it); vm.consumirMensaje() } }

    val huella by vm.huella.collectAsStateWithLifecycle()
    val premium = ui.empresa?.esPremium() == true
    verificando?.let { tipo ->
        // Plan gratuito: solo prueba de vida. Premium: identidad del colaborador + prueba de vida.
        if (!premium) {
            VerificacionFacial(
                tipo = tipo, plantilla = null, conIdentidad = false,
                alVerificar = { verificando = null; vm.marcar(tipo, validacionFacial = true, bloqueadoPorVip = infoVip.bloqueado) },
                alCancelar = { verificando = null }
            )
            return
        }
        when (val h = huella) {
            EstadoHuella.Cargando -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            EstadoHuella.Error -> LaunchedEffect(Unit) {
                verificando = null
                snackbar.showSnackbar(tr("No se pudo leer tu rostro registrado. Revisa tu conexión e inténtalo de nuevo."))
            }
            else -> VerificacionFacial(
                tipo = tipo,
                plantilla = (h as? EstadoHuella.Registrada)?.vector,
                alVerificar = { nueva ->
                    verificando = null
                    if (nueva != null) vm.registrarHuellaYMarcar(nueva, tipo, infoVip.bloqueado)
                    else vm.marcar(tipo, validacionFacial = true, bloqueadoPorVip = infoVip.bloqueado)
                },
                alCancelar = { verificando = null }
            )
        }
        return
    }

    val leidos by vm.descuentosLeidos.collectAsStateWithLifecycle()
    val sinLeer = ui.descuentos.filter { it.id !in leidos }
    var verNotificaciones by remember { mutableStateOf(false) }
    if (verNotificaciones) {
        val mon = ui.empresa?.moneda?.simbolo ?: "S/"
        NotificacionesDescuento(
            sinLeer, mon,
            alMarcarLeido = { vm.marcarDescuentosLeidos(listOf(it.id)) },
            alMarcarTodo = { vm.marcarDescuentosLeidos(sinLeer.map { it.id }); verNotificaciones = false },
            alCerrar = { verNotificaciones = false }
        )
    }

    val primerNombre = ui.usuario?.nombre?.substringBefore(" ")?.ifBlank { null }
    val titulos = listOf(primerNombre?.let { tr("Hola, {0}", it) } ?: tr("Registrar Marcaje"), tr("Mi Historial de Pagos"), tr("Justificar Incidencia"))
    Box(Modifier.fillMaxSize()) {
        MarcoPantalla(
            titulo = titulos[pestana],
            subtitulo = if (pestana == 0) Fechas.fechaLarga(ui.ahora).replaceFirstChar { it.uppercase() } else ui.empresa?.nombreComercial,
            avatar = if (pestana == 0) ui.usuario?.nombre ?: "?" else null,
            avatarFoto = ui.usuario?.foto.orEmpty(),
            alTocarAvatar = alPerfil,
            acciones = {
                IconButton(onClick = { verNotificaciones = true }) {
                    androidx.compose.material3.BadgedBox(badge = {
                        if (sinLeer.isNotEmpty()) androidx.compose.material3.Badge { Text(if (sinLeer.size > 99) "99+" else "${sinLeer.size}") }
                    }) { Icon(Icons.Default.Notifications, tr("Notificaciones"), tint = Color.White) }
                }
                IconButton(onClick = alAjustes) { Icon(Icons.Default.Settings, tr("Ajustes"), tint = Color.White) }
            },
            pie = {
                NavInferior(
                    listOf(Triple(tr("Marcaje"), Icons.Default.PunchClock, 0), Triple(tr("Historial"), Icons.Default.History, 1), Triple(tr("Justificar"), Icons.Default.Description, 2)),
                    pestana, { pestana = it }
                )
            }
        ) {
            infoVip.mensaje?.let { BannerVip(it, alVerVip, if (infoVip.cerrable) alCerrarBanner else null) }
            com.juanreyna.registrotiempo.ui.components.BannerLectura(avisoLectura)
            if (ui.usuario == null || ui.empresa == null) { Cargando(); return@MarcoPantalla }
            when (pestana) {
                0 -> PestanaMarcaje(vm, ui, infoVip.bloqueado, premium, alVerVip, alJustificar = { pestana = 2 }) { verificando = it }
                1 -> PestanaHistorial(vm, ui, premium)
                else -> PestanaJustificar(vm, ui)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
    }
}

@Composable
private fun PestanaMarcaje(vm: ColaboradorViewModel, ui: UiColaborador, bloqueado: Boolean, premium: Boolean, alVerVip: () -> Unit, alJustificar: () -> Unit, pedirRostro: (TipoMarcaje) -> Unit) {
    val pagos by vm.pagos.collectAsStateWithLifecycle()
    val porCobrar by vm.porCobrar.collectAsStateWithLifecycle()
    val incidencias by vm.incidencias.collectAsStateWithLifecycle()
    val porJustificar = incidencias.count { it.estado == com.juanreyna.registrotiempo.domain.model.EstadoIncidencia.POR_JUSTIFICAR }
    val ubic by vm.ultimaUbicacion.collectAsStateWithLifecycle()
    val procesando by vm.procesando.collectAsStateWithLifecycle()
    var tipoPendiente by remember { mutableStateOf<TipoMarcaje?>(null) }
    val permisoGps = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) {
            vm.verificarUbicacion()
            tipoPendiente?.let { t -> if (t.requiereRostro) pedirRostro(t) else vm.marcar(t, false, bloqueado) }
        }
        tipoPendiente = null
    }
    val pedir = { t: TipoMarcaje? ->
        tipoPendiente = t
        permisoGps.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    LaunchedEffect(Unit) { pedir(null) }

    val empresa = ui.empresa!!
    val cfg = ui.usuario!!.configPago
    val resumenHoy = JornadaCalculator.resumir(ui.marcajesHoy, ui.ahora)
    val permitidos = JornadaCalculator.siguientesPermitidos(ui.marcajesHoy.lastOrNull()?.tipo)
    val mon = empresa.moneda.simbolo
    // Día no laborable (p. ej. domingo sin habilitar): no se puede iniciar jornada; una jornada abierta sí puede cerrarse
    val diaLaborable = ui.usuario.horario.trabajaEl(Fechas.diaSemanaIso(Fechas.hoy()))
    // Salir desde el descanso termina el día y no se puede deshacer: se confirma antes
    var confirmarSalida by remember { mutableStateOf(false) }
    if (confirmarSalida) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmarSalida = false },
        title = { Text(tr("¿Terminar tu día?"), fontWeight = FontWeight.Bold, color = AzulMarino) },
        text = { Text(tr("Se registrará tu salida y hoy ya no podrás marcar tu regreso. Cobras {0} trabajadas.", Fechas.duracion(resumenHoy.minutosEfectivos))) },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { confirmarSalida = false; pedir(TipoMarcaje.SALIDA) }) { Text(tr("Terminar mi día"), color = Rojo) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmarSalida = false }) { Text(tr("Cancelar")) } }
    )
    val activo = { t: TipoMarcaje -> !procesando && !bloqueado && t in permitidos && (t != TipoMarcaje.INGRESO || diaLaborable) }
    val valorHora = cfg.valorHora
    val descuentosHoy = ui.descuentos.filter { it.fecha == Fechas.hoy() }
    val totalDescHoy = descuentosHoy.sumOf { it.monto }
    val brutoHoy = resumenHoy.horasEfectivas * valorHora
    val pagoHoy = brutoHoy - totalDescHoy

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Pagos registrados por el empleador que aún no confirma (Premium)
        if (premium) pagos.filter { it.estado == com.juanreyna.registrotiempo.domain.model.EstadoPago.PENDIENTE }.forEach { p ->
            com.juanreyna.registrotiempo.ui.pagos.AvisoPagoPorConfirmar(p, ui.empresa!!.moneda.simbolo) { ok, obs -> vm.responderPago(p, ok, obs) }
        }
        if (porJustificar > 0) AvisoIncidencias(porJustificar, alJustificar)
        if (!diaLaborable && ui.marcajesHoy.isEmpty()) TarjetaAviso(
            Icons.Default.EventBusy, tr("Hoy no es día laborable"),
            tr("Tu horario es {0}. Si te toca trabajar hoy, pide a tu administrador que habilite este día.", ui.usuario.horario.diasTexto()), Ambar
        )
        // Recuadro "Selfie de Validación"
        Box(
            Modifier.fillMaxWidth().heightIn(min = 170.dp).clip(RoundedCornerShape(20.dp)).background(AzulMarino).padding(vertical = 14.dp, horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr("Selfie de Validación"), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.size(84.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Face, null, tint = Color(0xFF8FD3D0), modifier = Modifier.size(64.dp)) }
                Spacer(Modifier.height(8.dp))
                Text(
                    tr("Al ingresar y al volver del descanso\nLa foto no se guarda"),
                    color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center
                )
            }
        }
        if (procesando) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Teal)

        BotonPill(tr("Ingreso"), { pedir(TipoMarcaje.INGRESO) }, color = VerdeIngreso, enabled = activo(TipoMarcaje.INGRESO), alto = 56.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotonPillContorno(tr("Inicio Descanso"), { pedir(TipoMarcaje.INICIO_DESCANSO) }, Modifier.weight(1f), color = AzulDescanso, enabled = activo(TipoMarcaje.INICIO_DESCANSO))
            BotonPillContorno(tr("Fin Descanso"), { pedir(TipoMarcaje.FIN_DESCANSO) }, Modifier.weight(1f), color = AzulDescanso, enabled = activo(TipoMarcaje.FIN_DESCANSO))
        }
        // Permiso a SS.HH.: pausa el tiempo pagado; el mismo botón marca el regreso
        if (resumenHoy.enSSHH) {
            val min = ((ui.ahora - (resumenHoy.inicioSSHHMillis ?: ui.ahora)) / 60_000).coerceAtLeast(0)
            BotonPill(
                tr("Regresé de SS.HH. · %d min").format(min), { pedir(TipoMarcaje.FIN_SSHH) },
                color = MoradoSSHH, enabled = activo(TipoMarcaje.FIN_SSHH), alto = 52.dp
            )
            Text(
                tr("Tu tiempo está en pausa desde las {0}. Toca el botón al regresar para que vuelva a correr.", Fechas.horaCorta(resumenHoy.inicioSSHHMillis)),
                color = MoradoSSHH, style = MaterialTheme.typography.bodySmall
            )
        } else if (empresa.sshhHabilitado) {
            BotonPillContorno(
                tr("Ir a SS.HH. (pausa)"), { pedir(TipoMarcaje.INICIO_SSHH) }, Modifier.fillMaxWidth(), color = MoradoSSHH,
                enabled = activo(TipoMarcaje.INICIO_SSHH), icono = Icons.Default.Wc,
                extra = if (resumenHoy.minutosSSHH > 0) tr("{0} min hoy", resumenHoy.minutosSSHH) else null
            )
        }
        BotonPillContorno(
            tr("Salida"), { if (resumenHoy.enDescanso) confirmarSalida = true else pedir(TipoMarcaje.SALIDA) }, Modifier.fillMaxWidth(), color = Rojo, enabled = activo(TipoMarcaje.SALIDA),
            icono = Icons.AutoMirrored.Filled.Logout, extra = tr("%d:%02d hrs").format(resumenHoy.minutosEfectivos / 60, resumenHoy.minutosEfectivos % 60)
        )
        if (resumenHoy.enDescanso) Text(
            tr("¿Ya no regresas hoy? Toca «Salida» para terminar tu día: cobras lo trabajado hasta tu descanso."),
            color = TextoSecundario, style = MaterialTheme.typography.bodySmall
        )
        if (bloqueado) Text(tr("Marcajes bloqueados hasta activar el plan Premium. Tu historial sigue disponible."), color = Rojo, style = MaterialTheme.typography.bodySmall)

        // Hora y ubicación
        Seccion(borde = Borde) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(Fechas.horaCorta(ui.ahora), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = AzulMarino)
                    Text(tr("Hora oficial del servidor al marcar"), style = MaterialTheme.typography.labelSmall, color = TextoSecundario)
                }
                IconButton(onClick = { pedir(null) }) { Icon(Icons.Default.LocationOn, tr("Actualizar ubicación"), tint = Teal) }
            }
            when (val u = ubic) {
                is ResultadoUbicacion.Valida -> if (u.dentro)
                    Semaforo(VerdeEsmeralda, tr("Ubicación: {0} (Dentro del rango)", empresa.geocerca.nombre), tr("a {0} m del centro · radio {1} m", u.distanciaMetros.toInt(), empresa.geocerca.radioMetros.toInt()), Icons.Default.LocationOn)
                else Semaforo(Rojo, tr("Fuera de rango: {0}", empresa.geocerca.nombre), tr("a {0} m del centro · radio {1} m", u.distanciaMetros.toInt(), empresa.geocerca.radioMetros.toInt()), Icons.Default.LocationOn)
                ResultadoUbicacion.GpsFalso -> Semaforo(Rojo, tr("Ubicación simulada detectada"), tr("Desactiva apps de GPS falso para poder marcar"), Icons.Default.ErrorOutline)
                ResultadoUbicacion.SinSenal -> Semaforo(Ambar, tr("Sin señal GPS"), tr("Activa la ubicación del dispositivo"), Icons.Default.LocationOn)
                null -> Semaforo(Ambar, tr("Verificando ubicación…"), icono = Icons.Default.LocationOn)
            }
        }

        run {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Teal).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(tr("Total acumulado hoy:"), color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(dinero(mon, pagoHoy), color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                if (totalDescHoy > 0) Text(
                    tr("{0} ganado − {1} de descuento", dinero(mon, brutoHoy), dinero(mon, totalDescHoy)),
                    color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold
                )
                Text(
                    when {
                        cfg.modo == ModoPago.SIMPLE -> tr("({0} por hora{1})", dinero(mon, valorHora), if (totalDescHoy > 0) "" else tr(", sin descuentos"))
                        cfg.pagoPorHora -> tr("(bruto, {0} por hora)", dinero(mon, valorHora))
                        else -> tr("(bruto, {0} por hora = sueldo ÷ 240)", dinero(mon, valorHora))
                    },
                    color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall
                )
            }
        }
        com.juanreyna.registrotiempo.ui.pagos.AvisoPruebaColaborador(empresa)
        com.juanreyna.registrotiempo.ui.pagos.TarjetaPorCobrar(porCobrar, mon, premium, alVerVip)
        TarjetaDosMetricas(
            tr("Horas de Hoy"), "%.1fh".format(resumenHoy.horasEfectivas),
            if (cfg.modo == ModoPago.SIMPLE) tr("Pago del Día") else tr("Bruto del Día"), dinero(mon, pagoHoy)
        )
        ui.resumenMes?.let { r ->
            Seccion(borde = Borde) {
                if (cfg.modo == ModoPago.AVANZADO) {
                    FilaDato(tr("Horas del mes"), tr("%.1f h").format(r.horasTotales))
                    FilaDato(tr("Ganado por horas (bruto)"), dinero(mon, ReporteCostos.construir(listOf(r)).first().pagadoPorDias))
                }
                FilaDato(
                    if (cfg.modo == ModoPago.SIMPLE) tr("Acumulado del mes ({0} h)", "%.1f".format(r.horasTotales)) else tr("Neto proyectado del mes"),
                    dinero(mon, r.boleta.netoAPagar), destacado = true, colorValor = Teal
                )
                if (cfg.modo == ModoPago.AVANZADO) Text(
                    if (cfg.pagoPorHora) tr("Horas trabajadas × tarifa + extras, con descuentos de ley (ver Historial → Boleta).")
                    else tr("Sueldo mensual completo menos faltas y tardanzas, con descuentos de ley (ver Historial → Boleta)."),
                    style = MaterialTheme.typography.bodySmall, color = TextoSecundario
                )
            }
        }
        if (ui.marcajesHoy.isNotEmpty()) {
            TituloSeccion(tr("Marcajes de hoy"))
            Seccion(borde = Borde) {
                ui.marcajesHoy.forEach { m ->
                    FilaDato(
                        m.tipo.etiqueta + (if (m.validacionFacial && m.tipo.requiereRostro) tr(" · rostro ✓") else "") + (if (m.registradoPorAdmin) tr(" · registrada por el empleador") else ""),
                        tr("{0} · {1} m", Fechas.horaCorta(m.timestampMillis), m.distanciaMetros.toInt()),
                        colorValor = if (m.dentroGeocerca) Color.Unspecified else Rojo
                    )
                }
            }
        }
    }
}

@Composable
private fun PestanaHistorial(vm: ColaboradorViewModel, ui: UiColaborador, premium: Boolean) {
    val pagos by vm.pagos.collectAsStateWithLifecycle()
    val mes by vm.mesSeleccionado.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val r = ui.resumenMes
    val mon = ui.empresa!!.moneda.simbolo
    val descargar = {
        if (r != null) scope.launch {
            val f = withContext(Dispatchers.IO) { ReportExporter.boletaPdf(context, ui.empresa, r, Fechas.etiquetaMes(mes), mes) }
            ReportExporter.compartir(context, f, "application/pdf")
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { vm.cambiarMes(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, tr("Mes anterior")) }
                    Text(Fechas.etiquetaMes(mes), Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { vm.cambiarMes(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Mes siguiente")) }
                }
                Spacer(Modifier.width(12.dp))
                FilledIconButton(
                    onClick = { descargar() }, modifier = Modifier.size(48.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = AzulMarino)
                ) { Icon(Icons.Default.Download, tr("Descargar boleta PDF"), tint = Color.White) }
            }
        }
        if (r == null) { item { Cargando() }; return@LazyColumn }
        if (premium && pagos.isNotEmpty()) {
            item { TituloSeccion(tr("Mis pagos recibidos")) }
            items(pagos.take(12), key = { "pago_" + it.id }) { p ->
                com.juanreyna.registrotiempo.ui.pagos.TarjetaMiPago(p, mon) { vm.compartirConstancia(p) }
            }
        }
        item { TituloSeccion(tr("Días trabajados")) }
        items(r.dias.reversed()) { d ->
            val (ds, dn, mm) = Fechas.partesFecha(d.fecha)
            val valorHora = r.usuario.configPago.valorHora
            val descDia = r.descuentosDel(d.fecha)
            Seccion(borde = Borde) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InsigniaFecha(ds, dn, mm)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tr("%dh %02dm").format(d.minutosEfectivos / 60, d.minutosEfectivos % 60), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("${Fechas.horaCorta(d.ingreso)} - ${Fechas.horaCorta(d.salida)}", style = MaterialTheme.typography.bodySmall)
                        Text(tr("Pago: {0}", dinero(mon, d.minutosEfectivos / 60.0 * valorHora - descDia.sumOf { it.monto })), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        // Las etiquetas saltan de línea si no caben (antes se aplastaban y dejaban la tarjeta muy alta)
                        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                        androidx.compose.foundation.layout.FlowRow(
                            Modifier.padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            when {
                                d.fueraRango -> ChipSimple(tr("Fuera de geocerca"), Rojo)
                                d.minutosEfectivos < 300 && !d.tardanza && d.minutosExtra == 0L && d.minutosExcesoDescanso == 0L -> ChipSimple(tr("Medio día"), TextoSecundario)
                                d.validacionFacial && !d.tardanza && d.minutosExtra == 0L && d.minutosExcesoDescanso == 0L -> ChipSimple(tr("✓ Validado"), VerdeEsmeralda)
                            }
                            if (d.salidaAutomatica) ChipSimple(tr("Salida automática"), TextoSecundario)
                            if (d.tardanza) ChipSimple(tr("Tardanza {0} min", d.minutosTarde), Ambar)
                            if (d.minutosExcesoDescanso > 0) ChipSimple(tr("Exceso desc. {0} min", d.minutosExcesoDescanso), Rojo)
                            if (d.minutosExtra > 0) ChipSimple(tr("Extra {0}", Fechas.duracion(d.minutosExtra)), Teal)
                        }

                    }
                }
            }
        }
        if (r.dias.isEmpty()) item { TextoCentrado(tr("Sin registros en este mes.")) }

        item {
            val b = r.boleta
            Seccion(tr("Mi Boleta de Pago — {0}", Fechas.etiquetaMes(mes)), borde = Borde) {
                Text(
                    if (b.modo == ModoPago.SIMPLE) tr("Modo Simple (pago directo por hora)") else tr("Modo Avanzado (Perú) · {0}", r.usuario.configPago.regimen.etiqueta),
                    fontWeight = FontWeight.SemiBold
                )
                Text(tr("Ingresos"), fontWeight = FontWeight.Bold, color = AzulMarino)
                b.ingresos.forEach { FilaDato(it.concepto, dinero(mon, it.monto)) }
                FilaDato(tr("Total Bruto"), dinero(mon, b.totalIngresos), destacado = true)
                if (b.descuentos.isNotEmpty()) {
                    HorizontalDivider(color = Borde)
                    Text(tr("Descuentos"), fontWeight = FontWeight.Bold, color = AzulMarino)
                    b.descuentos.forEach { FilaDato(it.concepto, "- ${dinero(mon, it.monto)}", colorValor = Rojo) }
                    FilaDato(tr("Total Descuentos"), dinero(mon, b.totalDescuentos), destacado = true)
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TealClaro).padding(14.dp),
                    horizontalArrangement = Arrangement.Center
                ) { Text(tr("Neto a Recibir: {0}", dinero(mon, b.netoAPagar)), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = AzulMarino) }
                if (b.aportesEmpleador.isNotEmpty() || b.provisiones.isNotEmpty()) {
                    Text(tr("Aportes Empleador y Beneficios"), fontWeight = FontWeight.Bold, color = AzulMarino)
                    (b.aportesEmpleador + b.provisiones).forEach { FilaDato(it.concepto, dinero(mon, it.monto)) }
                }
                BotonPill(tr("Descargar Boleta PDF"), { descargar() }, icono = Icons.Default.Download)
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                FilaDato(tr("Días trabajados:"), "${r.dias.size}", destacado = true)
                FilaDato(tr("Total acumulado estimado:"), dinero(mon, r.boleta.netoAPagar), destacado = true)
            }
        }
    }
}



/** Notificaciones de descuentos aplicados por el empleador: solo informan; cada una se marca como leída. */
@Composable
private fun NotificacionesDescuento(
    sinLeer: List<com.juanreyna.registrotiempo.domain.model.Descuento>, mon: String,
    alMarcarLeido: (com.juanreyna.registrotiempo.domain.model.Descuento) -> Unit, alMarcarTodo: () -> Unit, alCerrar: () -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(tr("Notificaciones"), fontWeight = FontWeight.Bold, color = AzulMarino) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (sinLeer.isEmpty()) Text(tr("No tienes notificaciones nuevas."), color = TextoSecundario)
                sinLeer.forEach { d ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(RojoTinte).padding(start = 14.dp, top = 12.dp, end = 6.dp, bottom = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Default.MoneyOff, null, tint = Rojo, modifier = Modifier.padding(top = 2.dp).size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tr("Se aplicó un descuento de {0}", dinero(mon, d.monto)), fontWeight = FontWeight.Bold, color = Color(0xFF7A1F1C))
                                Text("${d.concepto} · ${Fechas.fechaCorta(d.fecha)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                if (d.motivo.isNotBlank()) Text(d.motivo, style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
                            }
                        }
                        androidx.compose.material3.TextButton(onClick = { alMarcarLeido(d) }, modifier = Modifier.align(Alignment.End)) {
                            Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Marcar como leído"))
                        }
                    }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = if (sinLeer.size > 1) alMarcarTodo else alCerrar) {
                Text(if (sinLeer.size > 1) tr("Marcar todas como leídas") else tr("Cerrar"))
            }
        },
        dismissButton = if (sinLeer.size > 1) ({ androidx.compose.material3.TextButton(onClick = alCerrar) { Text(tr("Cerrar")) } }) else null
    )
}
