package com.juanreyna.registrotiempo.util

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Interruptor global de Premium (Remote Config `premium_enabled`).
 *
 * - `false` (en pausa, valor actual): todas las funciones Premium (reconocimiento facial 1:1, cierres de pago,
 *   por cobrar) son gratis para todas las empresas; se ocultan el plan, las insignias, la prueba y los avisos.
 *   La prueba de 30 días no se activa, así que empezará a contar cuando Premium se reactive.
 * - `true`: vuelve el modelo Premium normal (prueba gratis + suscripción de Google Play), sin publicar otra versión.
 */
object PremiumGate {
    var activo by mutableStateOf(false)
}
