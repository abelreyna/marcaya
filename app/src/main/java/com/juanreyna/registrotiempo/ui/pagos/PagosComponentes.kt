package com.juanreyna.registrotiempo.ui.pagos

import com.juanreyna.registrotiempo.util.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.juanreyna.registrotiempo.domain.calc.Vencimiento
import com.juanreyna.registrotiempo.domain.model.EstadoPago
import com.juanreyna.registrotiempo.ui.components.ChipSimple
import com.juanreyna.registrotiempo.ui.theme.Ambar
import com.juanreyna.registrotiempo.ui.theme.AzulMarino
import com.juanreyna.registrotiempo.ui.theme.AzulMarinoClaro
import com.juanreyna.registrotiempo.ui.theme.Rojo
import com.juanreyna.registrotiempo.ui.theme.Teal
import com.juanreyna.registrotiempo.ui.theme.TextoSecundario
import com.juanreyna.registrotiempo.ui.theme.VerdeEsmeralda

/** Dorado de los elementos Premium. */
val DoradoPremium = Color(0xFFE0A100)
val DoradoClaro = Color(0xFFFFE08A)

/** Degradado de las tarjetas Premium de pagos (azul marino → verde esmeralda). */
val DegradadoPagos = Brush.linearGradient(listOf(AzulMarino, AzulMarinoClaro, Teal))

/** Insignia dorada "PREMIUM". */
@Composable
fun InsigniaPremium(modifier: Modifier = Modifier, sobreOscuro: Boolean = false) {
    if (!com.juanreyna.registrotiempo.util.PremiumGate.activo) return
    Row(
        modifier.clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(listOf(DoradoPremium, DoradoClaro)))
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.WorkspacePremium, null, tint = AzulMarino, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text("PREMIUM", color = AzulMarino, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun ChipVencimiento(v: Vencimiento, sobreOscuro: Boolean = false) {
    val color = when {
        v.vencido -> Rojo
        v.esHoy || v.diasRestantes == 1 -> Ambar
        else -> if (sobreOscuro) Color.White else Teal
    }
    if (sobreOscuro) Text(
        v.texto,
        Modifier.clip(RoundedCornerShape(50)).background(if (color == Color.White) Color.White.copy(alpha = 0.16f) else color).padding(horizontal = 10.dp, vertical = 3.dp),
        color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold
    ) else ChipSimple(v.texto, color)
}

@Composable
fun ChipEstadoPago(e: EstadoPago) = when (e) {
    EstadoPago.CONFIRMADO -> ChipSimple(tr("✓ Recibido"), VerdeEsmeralda)
    EstadoPago.PENDIENTE -> ChipSimple(tr("Por confirmar"), Ambar)
    EstadoPago.OBSERVADO -> ChipSimple(tr("⚠ Observado"), Rojo)
}

/**
 * Tarjeta bloqueada que invita a activar Premium (borde dorado y candado).
 * @param alVer abre la pantalla del Plan Premium.
 */
@Composable
fun TarjetaBloqueadaPremium(icono: ImageVector, titulo: String, detalle: String, puntos: List<String>, accion: String, alVer: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFFFF8E1), Color.White)))
            .border(1.5.dp, Brush.horizontalGradient(listOf(DoradoPremium, DoradoClaro, DoradoPremium)), RoundedCornerShape(20.dp))
            .clickable(onClick = alVer)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(AzulMarino), contentAlignment = Alignment.Center) {
                Icon(icono, null, tint = DoradoClaro, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                InsigniaPremium()
                Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AzulMarino)
            }
            Icon(Icons.Default.Lock, tr("Bloqueado"), tint = DoradoPremium)
        }
        Text(detalle, style = MaterialTheme.typography.bodyMedium, color = TextoSecundario)
        puntos.forEach { Text("✓  ${it}", style = MaterialTheme.typography.bodySmall, color = AzulMarino, fontWeight = FontWeight.Medium) }
        Text(
            accion, Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(AzulMarino).padding(vertical = 10.dp),
            color = DoradoClaro, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
