package com.juanreyna.registrotiempo.util

import android.content.Context
import java.io.File

/** Reportes, boletas y fotos que la app deja en su caché para compartir: contienen DNI y sueldos, no deben quedarse. */
object ArchivosTemporales {
    private const val UN_DIA_MS = 24L * 60 * 60 * 1000

    /** Al abrir la app: borra lo que tenga más de un día (lo reciente puede estar aún enviándose por WhatsApp o correo). */
    fun borrarAntiguos(context: Context) = borrar(context) { System.currentTimeMillis() - it.lastModified() > UN_DIA_MS }

    /** Al cerrar sesión o eliminar la cuenta. */
    fun borrarTodo(context: Context) = borrar(context) { true }

    private fun borrar(context: Context, si: (File) -> Boolean) {
        listOf("reportes", "fotos").forEach { c ->
            File(context.cacheDir, c).listFiles()?.filter(si)?.forEach { it.delete() }
        }
    }
}
