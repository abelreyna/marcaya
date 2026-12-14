package com.juanreyna.registrotiempo.ui.admin

import com.juanreyna.registrotiempo.util.tr

import com.juanreyna.registrotiempo.domain.model.Turno
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Switch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.juanreyna.registrotiempo.domain.model.Horario
import com.juanreyna.registrotiempo.ui.components.Avatar
import com.juanreyna.registrotiempo.ui.components.BotonPill
import com.juanreyna.registrotiempo.ui.components.FormaCampo
import com.juanreyna.registrotiempo.ui.components.Seccion
import com.juanreyna.registrotiempo.ui.components.TextoCentrado
import com.juanreyna.registrotiempo.ui.components.TituloSeccion
import com.juanreyna.registrotiempo.ui.theme.AzulMarino
import com.juanreyna.registrotiempo.ui.theme.Borde
import com.juanreyna.registrotiempo.ui.theme.Rojo
import com.juanreyna.registrotiempo.ui.theme.Teal
import com.juanreyna.registrotiempo.ui.theme.TealClaro
import com.juanreyna.registrotiempo.ui.theme.TextoSecundario
import com.juanreyna.registrotiempo.util.Fechas

/** Texto corto de un horario: "08:00–17:00 · desc. 13:00–14:00 · tol. 5 min". */
internal fun Horario.resumen() =
    if (porDia) tr("Por día: {0} · tol. {1} min", porDiaTexto(), toleranciaMin)
    else tr("{0}–{1} · desc. {2}–{3} · tol. {4} min · {5}", entrada, salida, inicioDescanso, finDescanso, toleranciaMin, diasTexto())

private val NOMBRES_DIA = listOf(tr("Lunes"), tr("Martes"), tr("Miércoles"), tr("Jueves"), tr("Viernes"), tr("Sábado"), tr("Domingo"))

/** Horas de cada día laborable: [("Lun", "08:00–13:00"), ("Mar", "14:00–19:00 · desc. 16:00–16:30")…]. */
internal fun Horario.horasPorDia(): List<Pair<String, String>> = diasLaborables.sorted().map { d ->
    val h = delDia(d)
    NOMBRES_DIA[d - 1].take(3) to ("${h.entrada}–${h.salida}" + if (h.minutosDescansoProgramado > 0) tr(" · desc. {0}–{1}", h.inicioDescanso, h.finDescanso) else tr(" · sin descanso"))
}

/** "Lun 08:00–13:00, Mar 14:00–19:00…". */
internal fun Horario.porDiaTexto(): String = diasLaborables.sorted().joinToString(", ") { d -> delDia(d).let { "${NOMBRES_DIA[d - 1].take(3)} ${it.entrada}–${it.salida}" } }

/** Horas de entrada y salida para mostrar en listas. */
internal fun Horario.horasTexto(): String = if (porDia) tr("Varía por día") else "${entrada}–${salida}"

/**
 * Interruptor "Horario distinto según el día" y, si está activo, las horas de cada día laborable
 * (por ejemplo lunes en la mañana, martes en la tarde, domingo en la mañana).
 */
@Composable
internal fun EditorTurnos(horario: Horario, alCambiar: (Horario) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tr("Horario distinto según el día"), fontWeight = FontWeight.SemiBold)
            Text(
                if (horario.porDia) tr("Cada día laborable tiene sus propias horas.") else tr("Todos los días laborables usan las mismas horas."),
                style = MaterialTheme.typography.bodySmall, color = TextoSecundario
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            horario.porDia,
            { on ->
                alCambiar(
                    if (on) horario.copy(turnos = horario.diasLaborables.associateWith { horario.turnos[it] ?: horario.turnoGeneral })
                    else horario.copy(turnos = emptyMap())
                )
            },
            colors = SwitchDefaults.colors(checkedTrackColor = Teal)
        )
    }
    if (!horario.porDia) return
    horario.diasLaborables.sorted().forEach { dia ->
        val t = horario.turnos[dia] ?: horario.turnoGeneral
        val poner = { nuevo: Turno -> alCambiar(horario.copy(turnos = horario.turnos + (dia to nuevo))) }
        val jornada = horario.copy(turnos = mapOf(dia to t)).delDia(dia).minutosJornadaProgramada
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, if (jornada > 0) Borde else Rojo, RoundedCornerShape(14.dp)).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(NOMBRES_DIA[dia - 1], Modifier.weight(1f), fontWeight = FontWeight.Bold, color = AzulMarino)
                Text(
                    if (jornada > 0) tr("Jornada {0}", Fechas.duracion(jornada.toLong())) else tr("Revisa las horas"),
                    style = MaterialTheme.typography.bodySmall, color = if (jornada > 0) TextoSecundario else Rojo
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoHora(tr("Entrada"), t.entrada, Modifier.weight(1f)) { poner(t.copy(entrada = it)) }
                CampoHora(tr("Salida"), t.salida, Modifier.weight(1f)) {
                    // Sin descanso, el descanso sigue a la salida para seguir en cero
                    poner(if (t.tieneDescanso) t.copy(salida = it) else t.copy(salida = it, inicioDescanso = it, finDescanso = it))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Descanso"), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Switch(
                    t.tieneDescanso,
                    { on ->
                        poner(
                            if (on) t.copy(
                                inicioDescanso = horario.inicioDescanso.takeIf { it != horario.finDescanso } ?: "13:00",
                                finDescanso = horario.finDescanso.takeIf { it != horario.inicioDescanso } ?: "14:00"
                            ) else t.copy(inicioDescanso = t.salida, finDescanso = t.salida)
                        )
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = Teal)
                )
            }
            if (t.tieneDescanso) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoHora(tr("Inicio descanso"), t.inicioDescanso, Modifier.weight(1f)) { poner(t.copy(inicioDescanso = it)) }
                CampoHora(tr("Fin descanso"), t.finDescanso, Modifier.weight(1f)) { poner(t.copy(finDescanso = it)) }
            }
        }
    }
}

/** true si la jornada de cada día laborable dura más de cero. */
internal fun Horario.jornadasValidas(): Boolean = diasLaborables.all { delDia(it).minutosJornadaProgramada > 0 }

/** Total de horas programadas a la semana. */
internal fun Horario.minutosSemana(): Long = diasLaborables.sumOf { delDia(it).minutosJornadaProgramada.toLong() }

/** "Lun–Sáb", "Lun–Vie" o lista de días. */
internal fun Horario.diasTexto(): String {
    val n = listOf(tr("Lun"), tr("Mar"), tr("Mié"), tr("Jue"), tr("Vie"), tr("Sáb"), tr("Dom"))
    val d = diasLaborables.sorted()
    return if (d.size > 2 && d.zipWithNext().all { (a, b) -> b == a + 1 }) "${n[d.first() - 1]}–${n[d.last() - 1]}" else d.joinToString(", ") { n[it - 1] }
}

/** Días laborables L–D: el día marcado permite marcar ingreso; debe quedar al menos uno. */
@Composable
internal fun SelectorDias(dias: List<Int>, alCambiar: (List<Int>) -> Unit) {
    Text(tr("Días laborables (permiten marcar ingreso)"), style = MaterialTheme.typography.labelLarge, color = TextoSecundario)
    // Cada día ocupa 1/7 del ancho: el domingo (D) siempre queda visible, aun en pantallas angostas
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("L", "M", "M", "J", "V", "S", "D").forEachIndexed { idx, letra ->
            val dia = idx + 1
            val activo = dia in dias
            Box(
                Modifier.weight(1f).aspectRatio(1f).widthIn(max = 44.dp).clip(CircleShape).background(if (activo) Teal else Color.White)
                    .border(1.dp, if (activo) Teal else Borde, CircleShape)
                    .clickable {
                        val nuevos = if (activo) dias - dia else (dias + dia).sorted()
                        if (nuevos.isNotEmpty()) alCambiar(nuevos)
                    },
                contentAlignment = Alignment.Center
            ) { Text(letra, color = if (activo) Color.White else AzulMarino, fontWeight = FontWeight.SemiBold) }
        }
    }
}

/**
 * Campos para definir un horario: días laborables, horas (generales o por día), descanso y tolerancia.
 * La tolerancia va como texto aparte para poder escribirla libremente; ver [toleranciaValida].
 */
@Composable
internal fun CamposHorario(horario: Horario, tolerancia: String, alCambiar: (Horario) -> Unit, alCambiarTolerancia: (String) -> Unit) {
    SelectorDias(horario.diasLaborables) { alCambiar(horario.copy(diasLaborables = it)) }
    EditorTurnos(horario, alCambiar)
    if (!horario.porDia) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CampoHora(tr("Entrada"), horario.entrada, Modifier.weight(1f)) { alCambiar(horario.copy(entrada = it)) }
            CampoHora(tr("Salida"), horario.salida, Modifier.weight(1f)) { alCambiar(horario.copy(salida = it)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CampoHora(tr("Inicio descanso"), horario.inicioDescanso, Modifier.weight(1f)) { alCambiar(horario.copy(inicioDescanso = it)) }
            CampoHora(tr("Fin descanso"), horario.finDescanso, Modifier.weight(1f)) { alCambiar(horario.copy(finDescanso = it)) }
        }
    }
    OutlinedTextField(
        tolerancia, { alCambiarTolerancia(it.filter(Char::isDigit).take(2)) }, Modifier.fillMaxWidth(),
        label = { Text(tr("Tolerancia (minutos)")) }, shape = FormaCampo, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        isError = !toleranciaValida(tolerancia)
    )
    Text(
        when {
            !horario.jornadasValidas() -> tr("Revisa el horario: la jornada no puede quedar en cero.")
            horario.porDia -> tr("Total semanal: {0}", Fechas.duracion(horario.minutosSemana()))
            else -> tr("Jornada: {0} · Descanso: {1}", Fechas.duracion(horario.minutosJornadaProgramada.toLong()), Fechas.duracion(horario.minutosDescansoProgramado.toLong()))
        },
        style = MaterialTheme.typography.bodySmall,
        color = if (horario.jornadasValidas()) TextoSecundario else Rojo
    )
}

internal fun toleranciaValida(t: String) = t.toIntOrNull()?.let { it in 0..60 } == true

/** Horario predeterminado de la empresa: lo recibe automáticamente cada colaborador que se registra con el código. */
@Composable
private fun SeccionHorarioPredeterminado(actual: Horario?, alGuardar: (Horario) -> Unit) {
    var editando by remember { mutableStateOf(false) }
    Seccion(tr("Horario para nuevos colaboradores"), borde = Borde) {
        Text(
            tr("Se asigna automáticamente a cada trabajador que se registre con tu Código de Administrador. Después puedes cambiarle el horario a cualquiera."),
            style = MaterialTheme.typography.bodySmall, color = TextoSecundario
        )
        if (actual != null) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TealClaro).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (actual.porDia) actual.horasPorDia().forEach { (d, h) -> Text("${d}  ${h}", style = MaterialTheme.typography.bodySmall, color = AzulMarino) }
                else {
                    Text("${actual.entrada}–${actual.salida} · ${actual.diasTexto()}", fontWeight = FontWeight.Bold, color = AzulMarino)
                    Text(
                        if (actual.minutosDescansoProgramado > 0) tr("Descanso {0}–{1}", actual.inicioDescanso, actual.finDescanso) else tr("Sin descanso"),
                        style = MaterialTheme.typography.bodySmall, color = AzulMarino
                    )
                }
                Text(tr("Tolerancia: {0} min", actual.toleranciaMin), style = MaterialTheme.typography.bodySmall, color = AzulMarino)
            }
        } else Text(tr("Aún no definido: los nuevos colaboradores reciben el horario estándar (L–S 08:00–17:00)."), style = MaterialTheme.typography.bodySmall, color = Rojo)
        BotonPill(if (actual != null) tr("Cambiar horario predeterminado") else tr("Definir horario predeterminado"), { editando = true }, alto = 44.dp)
    }
    if (editando) {
        var h by remember { mutableStateOf(actual ?: Horario()) }
        var tol by remember { mutableStateOf((actual ?: Horario()).toleranciaMin.toString()) }
        val ok = h.jornadasValidas() && toleranciaValida(tol)
        AlertDialog(
            onDismissRequest = { editando = false },
            icon = { androidx.compose.material3.Icon(Icons.Default.Schedule, null, tint = Teal) },
            title = { Text(tr("Horario para nuevos colaboradores")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CamposHorario(h, tol, { h = it }, { tol = it })
                    Text(tr("No cambia el horario de quienes ya están en tu equipo."), style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
                }
            },
            confirmButton = {
                TextButton({ alGuardar(h.copy(toleranciaMin = tol.toInt())); editando = false }, enabled = ok) {
                    Text(tr("Guardar"), color = if (ok) Teal else TextoSecundario, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton({ editando = false }) { Text(tr("Cancelar")) } }
        )
    }
}

/**
 * Pestaña "Horarios": el administrador define un horario y elige qué colaboradores lo usan
 * (uno, un grupo o todo el equipo). Muestra los horarios vigentes agrupados para seleccionar grupos.
 */
@Composable
internal fun PestanaHorarios(vm: AdminViewModel, ui: UiAdmin) {
    val cols = ui.colaboradores
    // Parte del horario más usado del equipo (o el horario por defecto)
    val inicial = remember(cols.isEmpty()) {
        cols.groupingBy { it.horario }.eachCount().maxByOrNull { it.value }?.key ?: Horario()
    }
    var horario by remember(inicial) { mutableStateOf(inicial) }
    var tolerancia by remember(inicial) { mutableStateOf(inicial.toleranciaMin.toString()) }
    var seleccion by remember { mutableStateOf(setOf<String>()) }
    var confirmar by remember { mutableStateOf(false) }

    val toleranciaMin = tolerancia.toIntOrNull()
    val horarioFinal = horario.copy(toleranciaMin = toleranciaMin ?: 0)
    val valido = horario.jornadasValidas() && toleranciaMin != null && toleranciaMin in 0..60
    val grupos = cols.groupBy { it.horario }.toList().sortedByDescending { it.second.size }

    fun cargar(h: Horario) { horario = h; tolerancia = h.toleranciaMin.toString() }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Spacer(Modifier.height(6.dp)) }
        item { SeccionHorarioPredeterminado(ui.empresa?.horarioPredeterminado) { vm.guardarHorarioPredeterminado(it) } }
        if (cols.isNotEmpty()) item {
            // Interruptor rápido: domingo laborable para todo el equipo
            val conDomingo = cols.count { 7 in it.horario.diasLaborables }
            Seccion(tr("Marcaje en domingo"), borde = Borde) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            when (conDomingo) {
                                0 -> tr("Deshabilitado: nadie puede marcar ingreso los domingos.")
                                cols.size -> tr("Habilitado para todo el equipo.")
                                else -> tr("Habilitado para {0} de {1} colaboradores.", conDomingo, cols.size)
                            },
                            style = MaterialTheme.typography.bodySmall, color = TextoSecundario
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(conDomingo == cols.size, { vm.habilitarDomingo(it) }, colors = SwitchDefaults.colors(checkedTrackColor = Teal))
                }
                Text(tr("Para elegir otros días o solo algunos colaboradores, usa los días laborables de abajo."), style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
            }
        }
        item {
            Seccion(tr("1. Define el horario"), borde = Borde) {
                CamposHorario(horario, tolerancia, { horario = it }, { tolerancia = it })
            }
        }

        if (grupos.size > 1) {
            item { TituloSeccion(tr("Horarios actuales del equipo")) }
            items(grupos, key = { it.first.resumen() }) { (h, miembros) ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(androidx.compose.ui.graphics.Color.White)
                        .border(1.dp, Borde, RoundedCornerShape(12.dp))
                        .clickable { cargar(h); seleccion = miembros.map { it.uid }.toSet() }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(h.horasTexto(), fontWeight = FontWeight.Bold, color = AzulMarino)
                        Text(
                            if (h.porDia) tr("{0} · tol. {1} min", h.porDiaTexto(), h.toleranciaMin)
                            else tr("Descanso {0}–{1} · tol. {2} min · {3}", h.inicioDescanso, h.finDescanso, h.toleranciaMin, h.diasTexto()),
                            style = MaterialTheme.typography.bodySmall, color = TextoSecundario
                        )
                    }
                    Text("${miembros.size} ${if (miembros.size == 1) "persona" else "personas"}", style = MaterialTheme.typography.bodySmall, color = Teal, fontWeight = FontWeight.SemiBold)
                }
            }
            item { Text(tr("Toca un grupo para seleccionarlo y editar su horario."), style = MaterialTheme.typography.bodySmall, color = TextoSecundario) }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TituloSeccion(tr("2. ¿A quiénes aplica?"), Modifier.weight(1f))
                if (cols.isNotEmpty()) TextButton({
                    seleccion = if (seleccion.size == cols.size) emptySet() else cols.map { it.uid }.toSet()
                }) { Text(if (seleccion.size == cols.size) tr("Ninguno") else tr("Todos"), color = Teal, fontWeight = FontWeight.SemiBold) }
            }
        }
        if (cols.isEmpty()) item { TextoCentrado(tr("Aún no hay colaboradores vinculados.")) }
        items(cols, key = { it.uid }) { u ->
            val marcado = u.uid in seleccion
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(if (marcado) TealClaro else androidx.compose.ui.graphics.Color.White)
                    .border(1.dp, if (marcado) Teal else Borde, RoundedCornerShape(16.dp))
                    .clickable { seleccion = if (marcado) seleccion - u.uid else seleccion + u.uid }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(marcado, { seleccion = if (it) seleccion + u.uid else seleccion - u.uid }, colors = CheckboxDefaults.colors(checkedColor = Teal))
                Avatar(u.nombre, 40.dp, foto = u.foto)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(u.nombre, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (u.horario.porDia) {
                        Text(tr("Horario por día: {0}", u.horario.porDiaTexto()), style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
                    } else {
                        Text(tr("Horario: {0}–{1} · {2}", u.horario.entrada, u.horario.salida, u.horario.diasTexto()), style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
                        Text(tr("Descanso: {0}–{1}", u.horario.inicioDescanso, u.horario.finDescanso), style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
                    }
                }
                if (u.horario == horarioFinal) {
                    androidx.compose.material3.Icon(Icons.Default.Schedule, tr("Ya tiene este horario"), tint = Teal, modifier = Modifier.padding(end = 4.dp))
                }
            }
        }
        item {
            BotonPill(
                when (seleccion.size) {
                    0 -> tr("Selecciona colaboradores")
                    1 -> tr("Aplicar horario a 1 colaborador")
                    else -> tr("Aplicar horario a {0} colaboradores", seleccion.size)
                },
                { confirmar = true }, Modifier.padding(vertical = 8.dp),
                enabled = valido && seleccion.isNotEmpty()
            )
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (confirmar) {
        val nombres = cols.filter { it.uid in seleccion }.map { it.nombre }
        AlertDialog(
            onDismissRequest = { confirmar = false },
            icon = { androidx.compose.material3.Icon(Icons.Default.Schedule, null, tint = Teal) },
            title = { Text(tr("¿Aplicar este horario?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(horarioFinal.resumen(), fontWeight = FontWeight.SemiBold, color = AzulMarino)
                    Text(tr("Se cambiará para: {0}.", nombres.joinToString(", ")))
                    Text(tr("Las tardanzas, horas extras y excesos de descanso se recalculan con el nuevo horario."), style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
                }
            },
            confirmButton = {
                TextButton({
                    vm.aplicarHorario(seleccion.toList(), horarioFinal)
                    seleccion = emptySet(); confirmar = false
                }) { Text(tr("Aplicar"), color = Teal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton({ confirmar = false }) { Text(tr("Cancelar")) } }
        )
    }
}
