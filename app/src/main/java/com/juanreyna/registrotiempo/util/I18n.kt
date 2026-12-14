package com.juanreyna.registrotiempo.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONObject
import java.util.Locale

/** Idiomas disponibles. [AUTO] usa el idioma del dispositivo (o el elegido para la app en los ajustes de Android). */
enum class Idioma(val codigo: String, val nombre: String) {
    AUTO("auto", "Automático"),
    ES("es", "Español"),
    EN("en", "English"),
    FR("fr", "Français"),
    PT("pt", "Português")
}

/**
 * Traducciones de la app. El texto fuente (español) es la clave: si falta una traducción se muestra en español.
 * Los archivos están en assets/i18n/{en,fr,pt}.json. Los documentos legales peruanos (boletas, planilla,
 * SUNAFIL, PLAME) se generan siempre en español.
 */
object I18n {
    private const val PREFS = "idioma_app"
    private const val CLAVE = "idioma"

    @Volatile private var tabla: Map<String, String> = emptyMap()

    /** Idioma efectivo: "es", "en", "fr" o "pt". */
    @Volatile var actual: String = "es"; private set

    /** Locale para fechas y números (zona Lima se mantiene). */
    val locale: Locale get() = when (actual) {
        "en" -> Locale("en", "US")
        "fr" -> Locale("fr", "FR")
        "pt" -> Locale("pt", "BR")
        else -> Locale("es", "PE")
    }

    fun elegido(context: Context): Idioma =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(CLAVE, null)
            ?.let { c -> Idioma.entries.firstOrNull { it.codigo == c } } ?: Idioma.AUTO

    /** Se llama en Application.onCreate, antes de mostrar cualquier texto. */
    fun iniciar(context: Context) {
        val e = elegido(context)
        val dispositivo = context.resources.configuration.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) it.locales[0] else @Suppress("DEPRECATION") it.locale
        }?.language ?: "es"
        actual = (if (e == Idioma.AUTO) dispositivo else e.codigo).takeIf { it in setOf("es", "en", "fr", "pt") } ?: if (e == Idioma.AUTO) "en" else "es"
        // Un dispositivo en un idioma que no tenemos (p. ej. alemán) ve la app en inglés; en español, en español.
        tabla = if (actual == "es") emptyMap() else cargar(context, actual)
    }

    private fun cargar(context: Context, codigo: String): Map<String, String> = runCatching {
        val json = JSONObject(context.assets.open("i18n/$codigo.json").bufferedReader().use { it.readText() })
        buildMap { json.keys().forEach { k -> put(k, json.getString(k)) } }
    }.getOrDefault(emptyMap())

    /** Guarda el idioma y reinicia la app para que todas las pantallas lo usen. */
    fun cambiar(activity: Activity, idioma: Idioma) {
        activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(CLAVE, idioma.codigo).commit()
        val intent = activity.packageManager.getLaunchIntentForPackage(activity.packageName)!!
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        activity.startActivity(intent)
        activity.finishAffinity()
        Runtime.getRuntime().exit(0)
    }

    fun t(texto: String): String = tabla[texto] ?: texto

    /** Texto con marcadores {0}, {1}… reemplazados por [args]. */
    fun t(texto: String, vararg args: Any?): String {
        var s = t(texto)
        args.forEachIndexed { i, a -> s = s.replace("{$i}", a.toString()) }
        return s
    }
}

/** Traduce un texto de la interfaz (el español es la clave). */
fun tr(texto: String): String = I18n.t(texto)

/** Traduce un texto con marcadores {0}, {1}… */
fun tr(texto: String, vararg args: Any?): String = I18n.t(texto, *args)
