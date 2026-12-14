package com.juanreyna.registrotiempo.ui.pagos

import com.juanreyna.registrotiempo.util.tr

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.juanreyna.registrotiempo.domain.model.Empresa
import com.juanreyna.registrotiempo.ui.components.dinero
import com.juanreyna.registrotiempo.ui.theme.AzulMarino
import com.juanreyna.registrotiempo.ui.theme.TextoSecundario
import com.juanreyna.registrotiempo.util.Fechas

/**
 * Tarjeta del Panel durante la prueba Premium (cuenta regresiva) y al terminar (resumen de lo que logró y oferta).
 * En los últimos 7 días muestra el resumen de valor con los datos reales de su empresa.
 */
@Composable
fun TarjetaPruebaPremium(e: Empresa, pagosVm: PagosAdminViewModel, contarRostros: suspend () -> Int, alVerPremium: () -> Unit) {
    val enPrueba = e.enPruebaPremium()
    val terminada = e.pruebaTerminada()
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("prueba_premium", Context.MODE_PRIVATE) }
    var descartada by remember { mutableStateOf(prefs.getBoolean("fin_${e.adminId}", false)) }
    if (!enPrueba && !(terminada && !descartada)) return

    val dias = e.diasPruebaRestantes()
    val mostrarResumen = terminada || dias <= 7
    val pagos by pagosVm.ui.collectAsStateWithLifecycle()
    val rostros by produceState<Int?>(null, mostrarResumen) { if (mostrarResumen) value = contarRostros() }
    val mon = e.moneda.simbolo
    val pagosPrueba = pagos.pagos.filter { (it.creadoMillis ?: 0L) <= e.pruebaPremiumHastaMillis }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2A1E00), AzulMarino)))
            .border(1.5.dp, Brush.horizontalGradient(listOf(DoradoPremium, DoradoClaro, DoradoPremium)), RoundedCornerShape(20.dp))
            .clickable(onClick = alVerPremium).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.WorkspacePremium, null, tint = DoradoClaro, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        terminada -> tr("Terminó tu prueba Premium")
                        dias == 1 -> tr("Último día de Premium gratis")
                        else -> tr("Premium gratis · te quedan {0} días", dias)
                    },
                    color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium
                )
                Text(
                    if (terminada) tr("Tu equipo sigue marcando con el plan gratis.")
                    else tr("Hasta el {0}: reconocimiento facial y cierres de pago incluidos.", Fechas.fechaCorta(Fechas.fechaDe(e.pruebaPremiumHastaMillis))),
                    color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall
                )
            }
            if (terminada) IconButton(onClick = { prefs.edit().putBoolean("fin_${e.adminId}", true).apply(); descartada = true }) {
                Icon(Icons.Default.Close, tr("Cerrar"), tint = Color.White.copy(alpha = 0.7f))
            }
        }
        if (enPrueba) LinearProgressIndicator(
            progress = { (dias / 30f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
            color = DoradoPremium, trackColor = Color.White.copy(alpha = 0.15f)
        )
        if (mostrarResumen) {
            Text(if (terminada) tr("Lo que lograste con Premium:") else tr("En tu prueba llevas:"), color = DoradoClaro, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DatoResumen("${rostros ?: "…"}", tr("colaboradores con rostro protegido"), Modifier.weight(1f))
                DatoResumen("${pagosPrueba.size}", tr("pagos cerrados por {0}", dinero(mon, pagosPrueba.sumOf { it.monto })), Modifier.weight(1f))
            }
        }
        Text(
            if (terminada) tr("Recuperar Premium") else tr("Suscribirme y no perderlo"),
            Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(DoradoPremium, DoradoClaro))).padding(vertical = 10.dp),
            color = AzulMarino, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DatoResumen(valor: String, texto: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.1f)).padding(10.dp)) {
        Text(valor, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Text(texto, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
    }
}

/** Línea discreta para el colaborador: su empresa está probando Premium. */
@Composable
fun AvisoPruebaColaborador(e: Empresa) {
    if (!e.enPruebaPremium()) return
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Color(0xFFFFF3D6)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.WorkspacePremium, null, tint = DoradoPremium, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            tr("Tu empresa está probando Premium gratis ({0} días)", e.diasPruebaRestantes()),
            style = MaterialTheme.typography.labelMedium, color = TextoSecundario, fontWeight = FontWeight.SemiBold
        )
    }
}
