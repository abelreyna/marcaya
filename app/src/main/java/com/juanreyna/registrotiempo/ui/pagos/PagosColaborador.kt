package com.juanreyna.registrotiempo.ui.pagos

import com.juanreyna.registrotiempo.util.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.juanreyna.registrotiempo.domain.model.EstadoPago
import com.juanreyna.registrotiempo.domain.model.Pago
import com.juanreyna.registrotiempo.ui.colaborador.PorCobrar
import com.juanreyna.registrotiempo.ui.components.BotonPill
import com.juanreyna.registrotiempo.ui.components.BotonPillContorno
import com.juanreyna.registrotiempo.ui.components.Seccion
import com.juanreyna.registrotiempo.ui.components.coloresCampo
import com.juanreyna.registrotiempo.ui.components.dinero
import com.juanreyna.registrotiempo.ui.theme.AzulMarino
import com.juanreyna.registrotiempo.ui.theme.Borde
import com.juanreyna.registrotiempo.ui.theme.Rojo
import com.juanreyna.registrotiempo.ui.theme.RojoTinte
import com.juanreyna.registrotiempo.ui.theme.Teal
import com.juanreyna.registrotiempo.ui.theme.TextoSecundario
import com.juanreyna.registrotiempo.ui.theme.VerdeEsmeralda
import com.juanreyna.registrotiempo.util.Fechas

/** Contador "Por cobrar" del colaborador: lo ganado desde su último pago; vuelve a cero con cada pago. */
@Composable
fun TarjetaPorCobrar(pc: PorCobrar?, mon: String, premium: Boolean, alVerPremium: () -> Unit) {
    if (!premium) {
        TarjetaBloqueadaPremium(
            Icons.Default.Savings, tr("Mi contador de pagos"),
            tr("Cuando tu empleador active Premium verás cuánto te debe desde tu último pago, tu próximo día de pago y podrás confirmar cada pago recibido."),
            listOf(tr("El contador vuelve a cero con cada pago"), tr("Constancia de cada pago en PDF")),
            tr("Ver Premium"), alVerPremium
        )
        return
    }
    if (pc == null) return
    val l = pc.liq
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(DegradadoPagos).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Savings, null, tint = DoradoClaro)
            Spacer(Modifier.width(8.dp))
            Text(tr("Por cobrar"), Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            InsigniaPremium()
        }
        Text(dinero(mon, l.neto), color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Text(
            tr("Desde el {0} · {1} {2} · {3}", Fechas.diaCorto(l.desde), l.diasTrabajados, if (l.diasTrabajados == 1) tr("día") else tr("días"), Fechas.duracion(l.minutos)),
            color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium
        )
        l.trasUltimoPago?.let { d ->
            Text(
                tr("Incluye {0} del {1}, trabajadas después de tu último pago", Fechas.duracion(d.minutosEfectivos), Fechas.diaCorto(d.fecha)),
                color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall
            )
        }
        if (l.totalDescuentos > 0) Text(
            tr("{0} ganado − {1} de descuentos", dinero(mon, l.bruto), dinero(mon, l.totalDescuentos)),
            color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { if (l.neto > 0) ChipVencimiento(pc.vence, sobreOscuro = true) }
        }
        Text(pc.frecuencia, color = DoradoClaro, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        pc.ultimo?.let { u ->
            Text(
                tr("Último pago: {0} el {1}", dinero(mon, u.monto), Fechas.diaCorto(u.hasta)) + if (u.estado == EstadoPago.CONFIRMADO) " ✓" else "",
                color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

/** Aviso llamativo cuando el empleador registró un pago: el colaborador confirma que lo recibió o lo observa. */
@Composable
fun AvisoPagoPorConfirmar(p: Pago, mon: String, alResponder: (recibido: Boolean, observacion: String) -> Unit) {
    var observar by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFE6F6EF), Color.White)))
            .border(1.5.dp, VerdeEsmeralda, RoundedCornerShape(20.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(VerdeEsmeralda), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Payments, null, tint = Color.White)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("¡Tu empleador registró un pago!"), fontWeight = FontWeight.Bold, color = AzulMarino)
                Text(tr("Del {0} al {1}", Fechas.fechaCorta(p.desde), Fechas.fechaCorta(p.hasta)), style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
            }
        }
        Text(dinero(mon, p.monto), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = VerdeEsmeralda)
        Text(
            tr("{0}{1} · {2} días · {3}", p.metodo.etiqueta, if (p.referencia.isNotBlank()) tr(" · Op. {0}", p.referencia) else "", p.dias, Fechas.duracion(p.minutos)),
            style = MaterialTheme.typography.bodySmall
        )
        if (p.nota.isNotBlank()) Text("“${p.nota}”", style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
        Text(tr("¿Lo recibiste?"), fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonPill(tr("Sí, lo recibí"), { alResponder(true, "") }, Modifier.weight(1f), color = VerdeEsmeralda, icono = Icons.Default.CheckCircle, alto = 46.dp)
            BotonPillContorno(tr("Tengo un problema"), { observar = true }, Modifier.weight(1f), color = Rojo)
        }
    }
    if (observar) {
        var texto by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { observar = false },
            title = { Text(tr("¿Qué pasó con este pago?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Tu empleador verá tu mensaje junto al pago de {0}.", dinero(mon, p.monto)), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        texto, { texto = it.take(300) }, label = { Text(tr("Ej.: No me llegó el Yape / el monto no coincide")) },
                        modifier = Modifier.fillMaxWidth(), colors = coloresCampo()
                    )
                }
            },
            confirmButton = { TextButton(onClick = { alResponder(false, texto); observar = false }, enabled = texto.isNotBlank()) { Text(tr("Enviar")) } },
            dismissButton = { TextButton(onClick = { observar = false }) { Text(tr("Cancelar")) } }
        )
    }
}

/** Un pago del historial del colaborador. */
@Composable
fun TarjetaMiPago(p: Pago, mon: String, alCompartir: () -> Unit) {
    Seccion(borde = Borde) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, tint = Teal)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("Del {0} al {1}", Fechas.fechaCorta(p.desde), Fechas.fechaCorta(p.hasta)), fontWeight = FontWeight.SemiBold, color = AzulMarino)
                Text(tr("{0} · {1} días · {2}", p.metodo.etiqueta, p.dias, Fechas.duracion(p.minutos)), style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(dinero(mon, p.monto), fontWeight = FontWeight.Bold, color = AzulMarino)
                ChipEstadoPago(p.estado)
            }
        }
        if (p.estado == EstadoPago.OBSERVADO) Text(
            tr("Tu observación: {0}", p.observacion),
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(RojoTinte).padding(8.dp),
            color = Rojo, style = MaterialTheme.typography.bodySmall
        )
        TextButton(onClick = alCompartir) {
            Icon(Icons.Default.Share, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Constancia PDF"))
        }
    }
}
