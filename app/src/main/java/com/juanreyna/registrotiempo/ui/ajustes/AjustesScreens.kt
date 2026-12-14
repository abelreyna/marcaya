package com.juanreyna.registrotiempo.ui.ajustes

import com.juanreyna.registrotiempo.util.tr

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Language
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.juanreyna.registrotiempo.BuildConfig
import com.juanreyna.registrotiempo.domain.vip.VipConfig
import com.juanreyna.registrotiempo.ui.components.BotonPill
import com.juanreyna.registrotiempo.ui.components.BotonPillContorno
import com.juanreyna.registrotiempo.ui.components.DegradadoMarino
import com.juanreyna.registrotiempo.ui.components.FilaDato
import com.juanreyna.registrotiempo.ui.components.Isotipo
import com.juanreyna.registrotiempo.ui.components.MarcoPantalla
import com.juanreyna.registrotiempo.ui.components.Seccion
import com.juanreyna.registrotiempo.ui.theme.Ambar
import com.juanreyna.registrotiempo.ui.theme.AzulMarino
import com.juanreyna.registrotiempo.ui.theme.Borde
import com.juanreyna.registrotiempo.ui.theme.Rojo
import com.juanreyna.registrotiempo.ui.theme.Teal
import com.juanreyna.registrotiempo.ui.theme.TextoSecundario

private const val CORREO_AUTOR = "abel.reynago@gmail.com"
/** WhatsApp del propietario en formato internacional (Perú +51), sin "+" ni espacios, como lo exige wa.me. */
private const val WHATSAPP_PROPIETARIO = "51943402706"
private const val URL_REPOSITORIO = "https://github.com/abelreyna/marcaya"
private const val URL_PRIVACIDAD = "https://abelreyna.github.io/marcaya/privacidad.html"

@Composable
private fun Grupo(titulo: String, contenido: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Text(titulo, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), fontWeight = FontWeight.Bold, color = AzulMarino, style = MaterialTheme.typography.titleMedium)
        Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)) { contenido() }
    }
}

@Composable
private fun Opcion(icono: ImageVector, texto: String, detalle: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icono, null, tint = AzulMarino, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(texto, fontWeight = FontWeight.Medium)
            if (detalle != null) Text(detalle, style = MaterialTheme.typography.bodySmall, color = TextoSecundario)
        }
    }
}

@Composable
fun AjustesScreen(
    alVolver: () -> Unit, alPerfil: () -> Unit, alAcercaDe: () -> Unit, alVip: () -> Unit, alCerrarSesion: () -> Unit,
    esAdmin: Boolean = false,
    estado: com.juanreyna.registrotiempo.ui.EstadoSesion = com.juanreyna.registrotiempo.ui.EstadoSesion(),
    alEliminarCuenta: () -> Unit = {},
    alGuia: () -> Unit = {}
) {
    var eliminar by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var confirmar by remember { mutableStateOf(false) }
    var terminos by remember { mutableStateOf(false) }
    var idioma by remember { mutableStateOf(false) }
    if (idioma) DialogoIdioma { idioma = false }
    MarcoPantalla(tr("Ajustes de la Aplicación"), alVolver = alVolver) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            Grupo(tr("Mi Cuenta")) {
                Opcion(Icons.Default.AccountCircle, tr("Mi Perfil"), tr("Foto, nombre, teléfono e información de la cuenta"), alPerfil)
                HorizontalDivider(color = Borde)
                Opcion(Icons.Default.Security, tr("Cuenta de Google vinculada"), tr("Sesión persistente cifrada con Android Keystore")) {}
                if (com.juanreyna.registrotiempo.util.PremiumGate.activo) {
                    HorizontalDivider(color = Borde)
                    Opcion(Icons.Default.WorkspacePremium, tr("Plan Premium"), tr("Reconocimiento facial y suscripción"), alVip)
                }
            }
            Grupo(tr("Idioma")) {
                val actual = com.juanreyna.registrotiempo.util.I18n.elegido(context)
                Opcion(
                    Icons.Default.Language, tr("Idioma de la app"),
                    if (actual == com.juanreyna.registrotiempo.util.Idioma.AUTO) tr("Automático (idioma del teléfono)") else actual.nombre
                ) { idioma = true }
            }
            Grupo(tr("Notificaciones")) {
                Opcion(Icons.Default.NotificationsActive, tr("Alertas de entrada/salida y geocerca"), tr("Gestionar permisos de notificación")) {
                    val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    runCatching { context.startActivity(i) }
                }
            }
            Grupo(tr("Ayuda y Soporte")) {
                Opcion(
                    Icons.AutoMirrored.Filled.MenuBook, tr("Guía de uso"),
                    if (esAdmin) tr("Manual del Administrador: paso a paso y beneficios") else tr("Manual del Colaborador: cómo marcar, pagos y justificaciones"),
                    alGuia
                )
                HorizontalDivider(color = Borde)
                Opcion(Icons.Default.Description, tr("Términos y condiciones")) { terminos = true }
                HorizontalDivider(color = Borde)
                Opcion(Icons.Default.Security, tr("Política de privacidad"), tr("Qué datos usamos y cómo los protegemos")) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(URL_PRIVACIDAD))) }
                }
                HorizontalDivider(color = Borde)
                Opcion(Icons.AutoMirrored.Filled.HelpOutline, tr("Soporte técnico"), CORREO_AUTOR) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${CORREO_AUTOR}"))) }
                }
                HorizontalDivider(color = Borde)
                Opcion(Icons.Default.Info, tr("Acerca de"), tr("Versión {0} · Autoría y contacto", BuildConfig.VERSION_NAME), alAcercaDe)
            }
            Spacer(Modifier.height(24.dp))
            BotonPill(tr("Cerrar Sesión"), { confirmar = true }, Modifier.padding(horizontal = 16.dp), color = Rojo, icono = Icons.AutoMirrored.Filled.Logout)
            Spacer(Modifier.height(12.dp))
            com.juanreyna.registrotiempo.ui.components.BotonPillContorno(
                if (esAdmin) tr("Eliminar empresa y cuenta") else tr("Eliminar mi cuenta"), { eliminar = true },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = Rojo
            )
            Text(
                if (esAdmin) tr("Borra tu empresa y todos sus datos. Tus colaboradores quedan desvinculados.")
                else tr("Borra tu perfil. Tus marcajes quedan con tu empleador como registro de asistencia."),
                Modifier.padding(horizontal = 24.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall,
                color = com.juanreyna.registrotiempo.ui.theme.TextoSecundario
            )
            Spacer(Modifier.height(24.dp))
        }
    }
    if (confirmar) AlertDialog(
        onDismissRequest = { confirmar = false },
        title = { Text(tr("¿Cerrar sesión?")) },
        text = { Text(tr("La app dejará de recordar tu cuenta en este dispositivo.")) },
        confirmButton = { TextButton(onClick = { confirmar = false; alCerrarSesion() }) { Text(tr("Cerrar sesión"), color = Rojo) } },
        dismissButton = { TextButton(onClick = { confirmar = false }) { Text(tr("Cancelar")) } }
    )
    if (terminos) DialogoLicencia { terminos = false }
    if (eliminar) com.juanreyna.registrotiempo.ui.components.DialogoEliminarCuenta(
        esAdmin = esAdmin, procesando = estado.procesando, progreso = estado.progreso, error = estado.error,
        alConfirmar = alEliminarCuenta, alCerrar = { eliminar = false }
    )
}

@Composable
private fun DialogoLicencia(alCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(tr("Licencia y Términos")) },
        text = {
            Text(
                tr("Software propietario. © 2026 Juan Abel Reyna Gonzales. Todos los derechos reservados.\n\n") +
                    tr("La validación facial se realiza en el dispositivo y ninguna imagen se almacena ni se transmite. ") +
                    tr("Los cálculos de planilla son referenciales y deben contrastarse con la normativa laboral y tributaria vigente en el Perú.")
            )
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text(tr("Entendido")) } }
    )
}

/** Pantalla 20 — Acerca de (fondo azul marino con isotipo y tarjeta de autor). */
@Composable
fun AcercaDeScreen(alVolver: () -> Unit) {
    val context = LocalContext.current
    var licencia by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(DegradadoMarino).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth()) {
            IconButton(onClick = alVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Volver"), tint = Color.White) }
            Text(tr("Acerca de"), Modifier.align(Alignment.CenterVertically), color = Color.White, style = MaterialTheme.typography.titleLarge)
        }
        Isotipo(150.dp)
        Text(tr("Marcaya"), color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Text(tr("Marca tu asistencia en un segundo"), color = Color(0xFF2EE6A6), fontWeight = FontWeight.SemiBold)
        Text(tr("Información de la app · Versión {0}", BuildConfig.VERSION_NAME), color = Color.White.copy(alpha = 0.75f))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Teal).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(tr("Autor y Desarrollador"), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
            Text(tr("Juan Abel Reyna Gonzales"), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(tr("Ingeniero Industrial"), color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(CORREO_AUTOR, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
        }
        Text(
            tr("Sistema integral de control de asistencia con validación biométrica facial instantánea, geocercas GPS y cálculo salarial (Modo Simple MYPE y Modo Avanzado Perú)."),
            color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium
        )
        BotonPill(tr("Contactar por Correo"), {
            val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${CORREO_AUTOR}")).apply {
                putExtra(Intent.EXTRA_SUBJECT, tr("Marcaya — Consulta"))
            }
            runCatching { context.startActivity(i) }
        }, icono = Icons.Default.Email)
        BotonPillContorno(tr("Repositorio en GitHub"), {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(URL_REPOSITORIO))) }
        }, Modifier.fillMaxWidth(), color = Color.White, icono = Icons.Default.Code)
        BotonPillContorno(tr("Licencia y Términos"), { licencia = true }, Modifier.fillMaxWidth(), color = Color.White, icono = Icons.Default.Gavel)
        Text(tr("© 2026 Juan Abel Reyna Gonzales - Todos los derechos reservados"), color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
    }
    if (licencia) DialogoLicencia { licencia = false }
}

/** Elegir idioma: automático (el del teléfono), español, inglés, francés o portugués. La app se reinicia al cambiarlo. */
@Composable
private fun DialogoIdioma(alCerrar: () -> Unit) {
    val context = LocalContext.current
    val actual = com.juanreyna.registrotiempo.util.I18n.elegido(context)
    var sel by remember { mutableStateOf(actual) }
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(tr("Idioma de la app")) },
        text = {
            Column {
                com.juanreyna.registrotiempo.util.Idioma.entries.forEach { op ->
                    androidx.compose.foundation.layout.Row(
                        Modifier.fillMaxWidth().clickable { sel = op }.padding(vertical = 4.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.RadioButton(sel == op, { sel = op })
                        Column {
                            // El nombre de cada idioma se muestra en su propio idioma
                            Text(if (op == com.juanreyna.registrotiempo.util.Idioma.AUTO) tr("Automático") else op.nombre)
                            if (op == com.juanreyna.registrotiempo.util.Idioma.AUTO) Text(
                                tr("Usa el idioma de tu teléfono"), style = MaterialTheme.typography.bodySmall,
                                color = com.juanreyna.registrotiempo.ui.theme.TextoSecundario
                            )
                        }
                    }
                }
                Text(
                    tr("La app se reiniciará para aplicar el cambio. Tu sesión se mantiene."),
                    style = MaterialTheme.typography.bodySmall, color = com.juanreyna.registrotiempo.ui.theme.TextoSecundario,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (sel == actual) alCerrar()
                else (context as? android.app.Activity)?.let { com.juanreyna.registrotiempo.util.I18n.cambiar(it, sel) }
            }) { Text(tr("Aplicar")) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(tr("Cancelar")) } }
    )
}
