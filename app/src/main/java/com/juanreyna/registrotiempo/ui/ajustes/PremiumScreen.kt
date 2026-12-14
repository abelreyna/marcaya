package com.juanreyna.registrotiempo.ui.ajustes

import com.juanreyna.registrotiempo.util.tr

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.juanreyna.registrotiempo.data.repository.EstadoCompra
import com.juanreyna.registrotiempo.data.repository.SuscripcionRepository
import com.juanreyna.registrotiempo.domain.model.Rol
import com.juanreyna.registrotiempo.domain.vip.VipConfig
import com.juanreyna.registrotiempo.ui.components.BotonPill
import com.juanreyna.registrotiempo.ui.components.BotonPillContorno
import com.juanreyna.registrotiempo.ui.components.MarcoPantalla
import com.juanreyna.registrotiempo.ui.components.Seccion
import com.juanreyna.registrotiempo.ui.theme.Ambar
import com.juanreyna.registrotiempo.ui.theme.Borde
import com.juanreyna.registrotiempo.ui.theme.Rojo
import com.juanreyna.registrotiempo.ui.theme.Teal
import com.juanreyna.registrotiempo.ui.theme.TextoSecundario

/** Periodo mostrado aunque Google Play aún no haya devuelto precios (texto de Remote Config). */
private data class OpcionPlan(val id: String, val nombre: String, val precio: String, val meses: Int, val precioIntro: String? = null, val ciclosIntro: Int = 0)

/**
 * Plan Premium: reconocimiento facial del colaborador (identidad 1:1 antes de la prueba de vida).
 * El administrador se suscribe con Google Play (mensual, trimestral, semestral o anual).
 */
@Composable
fun VipScreen(uid: String, config: VipConfig, diasRestantes: Long, bloqueado: Boolean, alVolver: () -> Unit, vm: PremiumViewModel = hiltViewModel()) {
    val context = LocalContext.current
    LaunchedEffect(uid) { vm.iniciar(uid) }
    val usuario by vm.usuario.collectAsStateWithLifecycle()
    val empresa by vm.empresa.collectAsStateWithLifecycle()
    val planesPlay by vm.planes.collectAsStateWithLifecycle()
    val compra by vm.compra.collectAsStateWithLifecycle()
    val esAdmin = usuario?.rol == Rol.ADMINISTRADOR
    val premium = empresa?.esPremiumPagado() == true
    val enPrueba = empresa?.enPruebaPremium() == true
    val pruebaTerminada = empresa?.pruebaTerminada() == true

    val opciones = remember(planesPlay, config) {
        if (planesPlay.isNotEmpty()) planesPlay.map { OpcionPlan(it.basePlanId, it.nombre, it.precio, it.meses, it.precioIntro, it.ciclosIntro) }
        else listOf(
            OpcionPlan("mensual", tr("Mensual"), config.monthlyPrice, 1),
            OpcionPlan("trimestral", tr("Trimestral"), config.quarterlyPrice, 3),
            OpcionPlan("semestral", tr("Semestral"), config.semiannualPrice, 6),
            OpcionPlan("anual", tr("Anual"), config.annualPrice, 12)
        )
    }
    var elegido by remember { mutableStateOf("anual") }

    MarcoPantalla(tr("Plan Premium"), alVolver = alVolver) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Default.WorkspacePremium, null, tint = Ambar, modifier = Modifier.size(64.dp).align(Alignment.CenterHorizontally))
            Text(
                when {
                    premium -> tr("Tu empresa tiene Premium")
                    enPrueba -> tr("Estás disfrutando Premium gratis")
                    pruebaTerminada -> tr("Vuelve a Premium cuando quieras")
                    else -> tr("Identidad garantizada y pagos al día con tu equipo")
                },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
            if (bloqueado) Text(tr("Tu periodo gratuito terminó. Los nuevos marcajes están bloqueados; el historial sigue disponible."), color = Rojo)
            else if (config.isGateEnabled && !premium) Text(tr("Días gratuitos restantes: {0}", diasRestantes.coerceAtLeast(0)))

            empresa?.takeIf { enPrueba }?.let { e ->
                val dias = e.diasPruebaRestantes()
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFFFFF3D6), Color(0xFFFFF8E8))))
                        .border(1.5.dp, Ambar, RoundedCornerShape(16.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        if (dias == 1) tr("Último día de tu prueba gratis") else tr("Te quedan {0} días de prueba gratis", dias),
                        fontWeight = FontWeight.Bold, color = Color(0xFF7A5A00), style = MaterialTheme.typography.titleMedium
                    )
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { (dias / 30f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                        color = Ambar, trackColor = Color.White
                    )
                    Text(
                        tr("Termina el {0}. ", com.juanreyna.registrotiempo.util.Fechas.fechaCorta(com.juanreyna.registrotiempo.util.Fechas.fechaDe(e.pruebaPremiumHastaMillis))) +
                            tr("Después tu empresa vuelve al plan gratis: no se borra nada ni se bloquea el marcaje, solo se apagan las funciones Premium."),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (pruebaTerminada) Text(
                tr("Tu prueba Premium terminó. Tu equipo sigue marcando con el plan gratis; suscríbete para recuperar el reconocimiento facial y los cierres de pago."),
                style = MaterialTheme.typography.bodyMedium, color = TextoSecundario
            )

            Seccion(tr("Incluye Premium"), borde = Borde) {
                Beneficio(tr("Reconocimiento facial del colaborador: compara su rostro con el registrado y rechaza a cualquier otra persona."))
                Beneficio(tr("Antisuplantación: la identidad se vuelve a comprobar durante y al final de la prueba de vida."))
                Beneficio(tr("Restablecer el rostro de cada colaborador desde su ficha."))
                Beneficio(tr("Cierres de pago: paga por día, semana, quincena o mes; al cerrar, el contador de horas y salario vuelve a cero."))
                Beneficio(tr("Día de pago con avisos de pago vencido y constancia de pago en PDF."))
                Beneficio(tr("El colaborador ve cuánto tiene por cobrar y confirma en la app cada pago recibido."))
                Beneficio(tr("Todo lo del plan gratuito: marcaje con prueba de vida, geocerca, reportes y planilla."))
            }

            when {
                premium -> Seccion(borde = Teal) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, null, tint = Teal)
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Premium activo"), fontWeight = FontWeight.Bold, color = Teal)
                    }
                    if (empresa?.plan == "VIP") Text(tr("Licencia asignada por el desarrollador."), style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
                    else Text(
                        tr("Suscripción de Google Play. Se renueva sola; puedes cambiar de periodo o cancelarla en Google Play."),
                        style = MaterialTheme.typography.bodySmall, color = TextoSecundario
                    )
                    if (esAdmin && empresa?.plan != "VIP") BotonPillContorno(tr("Administrar en Google Play"), {
                        val url = "https://play.google.com/store/account/subscriptions?sku=${SuscripcionRepository.PRODUCTO}&package=${context.packageName}"
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    }, Modifier.fillMaxWidth(), color = Teal)
                }
                !esAdmin -> Seccion(borde = Borde) {
                    Text(
                        if (enPrueba) tr("Tu empresa está probando Premium gratis. Para seguir usándolo, tu empleador puede suscribirse desde su cuenta de administrador.")
                        else tr("El plan Premium lo contrata tu empleador desde su cuenta de administrador."),
                        color = TextoSecundario
                    )
                }
                else -> {
                    Text(if (enPrueba) tr("Suscríbete ahora y sigue con Premium al terminar tu prueba") else tr("Elige tu periodo"), fontWeight = FontWeight.SemiBold)
                    opciones.forEach { o ->
                        TarjetaPlan(o, elegido == o.id, ahorro = ahorro(o, opciones)) { elegido = o.id }
                    }
                    val plan = planesPlay.firstOrNull { it.basePlanId == elegido }
                    when (val c = compra) {
                        EstadoCompra.Procesando -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                        is EstadoCompra.Error -> Text(c.mensaje, color = Rojo, style = MaterialTheme.typography.bodySmall)
                        EstadoCompra.Exito -> Text(tr("¡Listo! Premium activado."), color = Teal, fontWeight = FontWeight.Bold)
                        EstadoCompra.Inactivo -> Unit
                    }
                    BotonPill(
                        when {
                            plan == null -> tr("Suscribirme")
                            plan.precioIntro != null -> tr("Suscribirme · {0} {1}", plan.precioIntro, textoCiclos(plan.meses, plan.ciclosIntro))
                            else -> tr("Suscribirme · {0}", plan.precio)
                        },
                        { (context as? Activity)?.let { a -> plan?.let { vm.comprar(a, it) } } },
                        enabled = plan != null && compra != EstadoCompra.Procesando,
                        icono = Icons.Default.WorkspacePremium
                    )
                    Text(
                        if (planesPlay.isEmpty()) tr("Los planes se cargan desde Google Play. Si no aparecen, revisa tu conexión o actualiza la app desde Play Store.")
                        else tr("Pago seguro con tu cuenta de Google Play. Se renueva automáticamente; cancela cuando quieras en Google Play."),
                        style = MaterialTheme.typography.bodySmall, color = TextoSecundario
                    )
                }
            }
            empresa?.takeIf { it.premiumHastaMillis > 0 && it.plan != "VIP" }?.let {
                Text(tr("Vigencia verificada hasta el ") + java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale("es", "PE")).format(java.util.Date(it.premiumHastaMillis)),
                    style = MaterialTheme.typography.labelSmall, color = TextoSecundario)
            }
        }
    }
}

private fun ahorro(o: OpcionPlan, todas: List<OpcionPlan>): String? {
    val mensual = todas.firstOrNull { it.meses == 1 }?.let { numero(it.precio) } ?: return null
    val total = numero(o.precio) ?: return null
    if (o.meses <= 1 || mensual <= 0) return null
    val pct = ((1 - total / (mensual * o.meses)) * 100).toInt()
    return if (pct >= 5) tr("Ahorra {0}%", pct) else null
}

/** Extrae el monto de un precio formateado ("S/ 290.00", "PEN 79,90"). */
private fun numero(precio: String): Double? =
    Regex("""\d+(?:[.,]\d{3})*(?:[.,]\d{1,2})?""").find(precio)?.value?.let { v ->
        val limpio = if (v.count { it == ',' || it == '.' } > 1) v.replace(Regex("""[.,](?=\d{3})"""), "") else v
        limpio.replace(',', '.').toDoubleOrNull()
    }

@Composable
private fun Beneficio(texto: String) {
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 2.dp)) {
        Icon(Icons.Default.Face, null, tint = Teal, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Spacer(Modifier.width(8.dp))
        Text(texto, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TarjetaPlan(o: OpcionPlan, seleccionado: Boolean, ahorro: String?, alElegir: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = alElegir),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (seleccionado) Teal.copy(alpha = 0.08f) else Color.White),
        border = BorderStroke(if (seleccionado) 2.dp else 1.dp, if (seleccionado) Teal else Borde)
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(seleccionado, alElegir, colors = RadioButtonDefaults.colors(selectedColor = Teal))
            Column(Modifier.weight(1f)) {
                Text(o.nombre, fontWeight = FontWeight.Bold)
                ahorro?.let { Text(it, color = Ambar, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) }
                o.precioIntro?.let {
                    Text(tr("Bienvenida: {0} {1}, luego {2}", it, textoCiclos(o.meses, o.ciclosIntro), o.precio), color = VerdeOferta, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
            Text(o.precio, fontWeight = FontWeight.Bold, color = Teal)
            Spacer(Modifier.width(8.dp))
        }
    }
}

private val VerdeOferta = Color(0xFF0F8B6D)

/** "el primer mes", "los 3 primeros meses", "el primer trimestre"… */
private fun textoCiclos(meses: Int, ciclos: Int): String {
    val unidad = when (meses) { 1 -> "mes" to "meses"; 3 -> "trimestre" to "trimestres"; 6 -> "semestre" to "semestres"; else -> tr("año") to tr("años") }
    return if (ciclos <= 1) tr("el primer {0}", unidad.first) else tr("los {0} primeros {1}", ciclos, unidad.second)
}
