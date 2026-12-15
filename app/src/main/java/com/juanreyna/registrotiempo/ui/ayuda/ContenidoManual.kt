package com.juanreyna.registrotiempo.ui.ayuda

import com.juanreyna.registrotiempo.util.tr

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PunchClock
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.ui.graphics.vector.ImageVector

/** Un tema del manual: qué es, pasos para usarlo y consejos. */
data class Tema(
    val titulo: String,
    val icono: ImageVector,
    val resumen: String,
    val pasos: List<String>,
    val consejos: List<String> = emptyList()
) {
    fun coincide(q: String): Boolean {
        val t = q.trim().lowercase()
        return t.isEmpty() || (listOf(titulo, resumen) + pasos + consejos).any { it.lowercase().contains(t) }
    }
}

data class Capitulo(val titulo: String, val temas: List<Tema>)

/** Beneficio de usar la app, para la portada de la guía. */
data class Beneficio(val icono: ImageVector, val titulo: String, val detalle: String)

/** Pantalla del recorrido de bienvenida. */
data class PasoRecorrido(val icono: ImageVector, val titulo: String, val texto: String)

object ContenidoManual {
    /** Premium activo (si está en pausa, el manual no menciona planes ni pruebas). */
    private val P get() = com.juanreyna.registrotiempo.util.PremiumGate.activo

    // ---------------------------------------------------------------- Administrador

    val beneficiosAdmin get() = listOf(
        Beneficio(Icons.Default.Verified, tr("Asistencia que no se puede falsear"),
            tr("Cada marca lleva rostro en vivo, GPS real dentro de tu zona y la hora del servidor de Google. Se acabaron el «marca por mí», el GPS falso y el reloj adelantado.")),
        Beneficio(Icons.Default.Payments, tr("Planilla en minutos"),
            tr("Las horas, tardanzas, extras y descuentos se calculan solos. Pagas exactamente lo trabajado, sin hojas de cálculo ni errores de digitación.")),
        Beneficio(Icons.Default.Dashboard, tr("Control en tiempo real"),
            tr("Ves quién está trabajando, en descanso o fuera de la zona en este momento, y cuánto te cuesta el día, desde cualquier lugar.")),
        Beneficio(Icons.Default.Description, tr("Listo para SUNAFIL"),
            tr("Registro de asistencia (DS 004-2006-TR), PLAME, boletas y planilla en PDF con la normativa peruana vigente: evitas multas por no llevar el registro.")),
        Beneficio(Icons.Default.Groups, tr("Menos discusiones, más confianza"),
            tr("Tus trabajadores ven sus mismas horas y pagos. Las justificaciones y descuentos quedan registrados con motivo y fecha."))
    )

    val recorridoAdmin get() = listOf(
        PasoRecorrido(Icons.Default.Share, tr("1. Comparte tu código"),
            tr("En el Panel está tu Código de Administrador (ej. ADM-1234-KXWTR). Envíalo por WhatsApp: cada trabajador lo ingresa al registrarse y queda en tu equipo con tu horario.")),
        PasoRecorrido(Icons.Default.Map, tr("2. Define tu zona de trabajo"),
            tr("En Zonas fija el punto de tu local u obra y el radio en metros. Solo se podrá marcar dentro de esa zona.")),
        PasoRecorrido(Icons.Default.Groups, tr("3. Configura cómo pagas"),
            tr("En Equipo elige Modo Simple (pago por hora) o Modo Avanzado Perú (planilla con beneficios) y la tarifa o sueldo de cada trabajador.")),
        PasoRecorrido(Icons.Default.Dashboard, tr("4. Controla en vivo"),
            tr("El Panel muestra quién está trabajando ahora, el costo del día y las alertas. La campana te avisa de tardanzas, faltas y justificaciones.")),
        PasoRecorrido(Icons.Default.Assessment, tr("5. Reportes y planilla"),
            tr("En Reportes descargas la asistencia para SUNAFIL, costos, PLAME y boletas. Toda esta guía está en Ajustes → Guía de uso."))
    )

    val manualAdmin get() = listOf(
        Capitulo(tr("Primeros pasos"), listOf(
            Tema(tr("Crear tu empresa"), Icons.Default.Badge,
                tr("Tu cuenta de administrador crea la empresa y su código único para vincular trabajadores."),
                listOf(
                    tr("Abre Marcaya y toca «Continuar con Google». Deja activado «Mantener sesión iniciada» para no volver a ingresar."),
                    tr("Elige la tarjeta «Administrador»."),
                    tr("Escribe tu nombre y la razón social o nombre comercial."),
                    tr("Revisa el «Horario de trabajo de tus colaboradores»: días, entrada, salida, descanso y tolerancia. Es el horario que recibirá cada trabajador nuevo."),
                    tr("Toca «Crear Cuenta». Se genera tu Código de Administrador y la empresa empieza en plan FREE.")
                ),
                listOf(tr("Podrás cambiar el horario predeterminado cuando quieras en Horarios."))),
            Tema(tr("Invitar a tu equipo"), Icons.Default.Share,
                tr("Cada trabajador se une con tu Código de Administrador."),
                listOf(
                    tr("En el Panel ubica «Código para Colaboradores»."),
                    tr("Usa el botón de copiar o el de compartir para enviarlo por WhatsApp o correo."),
                    tr("El trabajador instala Marcaya, entra con su cuenta de Google, elige «Colaborador» y escribe el código con su DNI y celular."),
                    tr("Aparecerá en tu pestaña Equipo con el horario predeterminado ya asignado.")
                ),
                listOf(tr("No compartas el código en grupos públicos: cualquiera que lo tenga puede unirse a tu equipo."))),
            Tema(tr("Configurar la zona de trabajo (geocerca)"), Icons.Default.Map,
                tr("Define dónde se puede marcar asistencia."),
                listOf(
                    tr("Ve a la pestaña «Zonas»."),
                    tr("Mueve el mapa o usa tu ubicación actual para fijar el centro del local u obra."),
                    tr("Elige el radio de cobertura (por ejemplo 50, 100 o 150 metros)."),
                    tr("Escribe el nombre de la sede y toca «Guardar Zona».")
                ),
                listOf(
                    tr("Un radio muy pequeño puede dejar fuera a quien marca en la puerta; 50–100 m suele funcionar bien."),
                    tr("Si alguien marca fuera de la zona, la marca se guarda igual pero recibes una alerta y se pide justificación.")
                ))
        )),
        Capitulo(tr("Día a día"), listOf(
            Tema(tr("Panel en vivo"), Icons.Default.Dashboard,
                tr("Lo que pasa hoy en tu empresa, en tiempo real."),
                listOf(
                    tr("Los contadores muestran cuántos están activos, en descanso, fuera de rango y con falta."),
                    tr("«Actividad en Vivo» lista a cada trabajador con su estado, última marca, distancia y horas del día."),
                    tr("La barra inferior muestra el costo estimado de hoy y las horas totales del equipo."),
                    tr("Si alguien olvidó marcar su salida, toca «Marcar hora de salida» en su tarjeta y elige la hora real."),
                    tr("Si activaste el permiso a SS.HH. (al registrarte o en la pestaña Equipo) y un colaborador va a los servicios higiénicos, toca «Enviar a SS.HH. (pausa)» en su tarjeta: su tiempo deja de correr y no se paga. Cuando regrese toca «Regresó de SS.HH.».")
                ),
                listOf(tr("La salida que registras queda marcada como «registrada por el empleador» para transparencia."))),
            Tema(tr("Notificaciones"), Icons.Default.Notifications,
                tr("La campana reúne todo lo que necesita tu atención."),
                listOf(
                    tr("El número rojo indica cuántas notificaciones tienes sin leer."),
                    tr("Recibes avisos de GPS falso, marcas fuera de la zona, tardanzas, faltas, trabajadores que aún no marcan ingreso y justificaciones nuevas."),
                    tr("Toca la X para descartar una, o «Marcar como leídas» para limpiar todas."),
                    tr("«Ver incidencias» te lleva directo a revisar justificaciones.")
                ),
                listOf(tr("Activa las notificaciones del sistema en Ajustes → Alertas de entrada/salida y geocerca."))),
            Tema(tr("Incidencias y justificaciones"), Icons.Default.Rule,
                tr("Faltas, tardanzas y salidas anticipadas detectadas automáticamente según el horario."),
                listOf(
                    tr("Abre la pestaña «Incid.». El número en el ícono indica lo pendiente."),
                    tr("«Por revisar» son justificaciones enviadas por tus trabajadores: lee el motivo y el detalle."),
                    tr("Toca «Aprobar» para que no se descuente, o «No autorizar» para mantener la incidencia."),
                    tr("En «No marcó salida» puedes registrar la hora en que salió ese día.")
                ),
                listOf(tr("Una falta o tardanza aprobada deja de descontarse en el Modo Avanzado."))),
            Tema(tr("Aplicar un descuento"), Icons.Default.MoneyOff,
                tr("Adelantos, faltantes de caja, daños de material, préstamos, etc."),
                listOf(
                    tr("Ve a Equipo → «Descuentos al personal» → «Aplicar descuento»."),
                    tr("Busca al trabajador por nombre o DNI y selecciónalo."),
                    tr("Escribe el nombre del descuento (o elige una sugerencia) y el motivo."),
                    tr("Indica el monto y el día al que se aplica; revisa el resumen y toca «Aplicar descuento».")
                ),
                listOf(
                    tr("El trabajador recibe una notificación y el monto se resta de su pago de ese día y de su boleta."),
                    tr("Si te equivocaste, toca el ícono de borrar junto al descuento para anularlo.")
                ))
        )),
        Capitulo(tr("Equipo, horarios y pagos"), listOf(
            Tema(tr("Modo Simple o Modo Avanzado"), Icons.Default.Payments,
                tr("Elige cómo se calcula el pago de tu equipo."),
                listOf(
                    tr("En Equipo → «Modo de Cálculo» elige Modo Simple (pago directo por hora, ideal para MYPE) o Modo Avanzado (planilla y leyes de Perú)."),
                    tr("Elige la moneda (Soles o Dólares)."),
                    tr("Toca «Aplicar a todo el equipo». Las tarifas individuales se conservan.")
                ),
                listOf(
                    tr("Modo Simple: horas trabajadas × tarifa, sin descuentos de ley. Las horas extras se pagan a la misma tarifa."),
                    tr("Modo Avanzado: ONP/AFP, renta de 5.ª, EsSalud, CTS, gratificaciones, vacaciones, horas extras al 25 % y 35 %.")
                )),
            Tema(tr("Ficha de cada trabajador"), Icons.Default.Badge,
                tr("Tarifa, sueldo, datos legales y horario individual."),
                listOf(
                    tr("En Equipo toca al trabajador."),
                    tr("Modo Simple: escribe el pago por hora."),
                    tr("Modo Avanzado: elige «Sueldo mensual» o «Por hora», régimen laboral, sistema de pensiones, asignación familiar, cargo, fecha de ingreso y apellidos y nombres completos."),
                    tr("Ajusta su horario si es distinto al del equipo y toca «Guardar».")
                ),
                listOf(
                    tr("«Trabajador de confianza»: solo te avisa si marca fuera de la zona o si no marca su salida. No cambia sus horas ni su pago."),
                    tr("Desactiva «Activo» para que deje de marcar sin perder su historial."),
                    tr("«Desvincular» lo retira del equipo; «Eliminar cuenta» borra su perfil.")
                )),
            Tema(tr("Horarios de trabajo"), Icons.Default.Schedule,
                tr("Horario predeterminado, domingos y horarios por grupo."),
                listOf(
                    tr("En «Horario para nuevos colaboradores» ves y cambias el horario que recibe cada trabajador que se une con tu código."),
                    tr("El interruptor «Marcaje en domingo» habilita o deshabilita el domingo para todo el equipo."),
                    tr("En «1. Define el horario» elige días, horas, descanso y tolerancia. Activa «Horario distinto según el día» si cada día tiene horas propias."),
                    tr("En «2. ¿A quiénes aplica?» marca a los trabajadores (o «Todos») y toca «Aplicar horario».")
                ),
                listOf(
                    tr("Toca un grupo de «Horarios actuales del equipo» para seleccionarlo y editarlo de una vez."),
                    tr("La tolerancia son los minutos de gracia antes de contar una tardanza.")
                ))
        )),
        Capitulo(tr("Reportes y planilla"), listOf(
            Tema(tr("Reporte de asistencia y planilla"), Icons.Default.Assessment,
                tr("Documentos del mes listos para compartir o presentar."),
                listOf(
                    tr("Abre «Reportes» y elige el mes con las flechas."),
                    tr("«Generar Reporte de Asistencia (DS 004-2006-TR)» crea el PDF que exige SUNAFIL."),
                    tr("«Exportar Reporte Excel (CSV)» descarga horas, ingresos, descuentos y neto por trabajador."),
                    tr("«Reporte de Costos» muestra cuánto pagaste por día o por persona, en PDF o CSV.")
                )),
            Tema(tr("PLAME y datos del empleador"), Icons.Default.ReceiptLong,
                tr("Archivo para declarar en el PDT PLAME / T-Registro."),
                listOf(
                    tr("En «Datos del empleador» escribe el RUC (11 dígitos) y la razón social y toca «Guardar»."),
                    tr("Toca «Exportar PLAME / T-Registro (.TXT)» y compártelo con tu contador.")
                ),
                listOf(tr("Los cálculos son referenciales: revísalos con tu contador antes de declarar."))),
            Tema(tr("Planilla del Modo Avanzado (PDF)"), Icons.Default.Description,
                tr("Planilla completa, parámetros legales y boletas individuales."),
                listOf(
                    tr("Pasa al menos un trabajador a Modo Avanzado."),
                    tr("En Reportes → «Planilla Modo Avanzado Perú (PDF)» elige: Planilla completa, Planilla mensual, Parámetros legales o Boleta individual."),
                    tr("Comparte el PDF por WhatsApp, correo o imprímelo para firmar.")
                ),
                listOf(tr("Completa apellidos, nombres y DNI de cada trabajador para que la boleta salga con sus datos legales.")))
        )),
        Capitulo((if (P) tr("Pagos al equipo (Premium)") else tr("Pagos al equipo")), listOf(
            Tema(tr("Cierres de pago y día de pago"), Icons.Default.Payments,
                tr("Paga cuando quieras y deja el contador en cero."),
                listOf(
                    tr("En el Panel toca «Pagos del equipo» para ver cuánto le debes a cada colaborador desde su último pago."),
                    tr("Elige tu día de pago: diario, semanal (un día fijo), quincenal (15 y fin de mes) o mensual. Verás quién tiene el pago de hoy o vencido."),
                    tr("«Pagar y cerrar» muestra días, horas, lo ganado y los descuentos. Elige hasta qué día pagas, ajusta el monto si das un bono y registra el medio de pago (efectivo, Yape, Plin o transferencia)."),
                    tr("Al registrar el pago, lo trabajado hasta esa fecha queda saldado y el contador del colaborador empieza de cero al día siguiente."),
                    tr("El colaborador confirma que lo recibió o lo observa; en «Historial» ves el estado de cada pago, compartes la constancia en PDF o anulas un pago registrado por error.")
                ),
                listOf(
                    tr("Si aún no le pagaste con la app, lo pendiente se cuenta desde el inicio del mes."),
                    tr("Si pagas hasta hoy antes de que marque su salida, lo que trabaje después quedará por cobrar en el siguiente pago.")
                ))
        )),
        Capitulo(tr("Cuenta y seguridad"), listOf(
            Tema((if (P) tr("Perfil, plan Premium y sesión") else tr("Perfil y sesión")), Icons.Default.AccountCircle,
                tr("Tu cuenta y la de tu empresa."),
                listOfNotNull(
                    tr("Toca tu foto (arriba a la izquierda) para cambiar foto, nombre o teléfono."),
                    if (P) tr("Cada empresa recibe 30 días de Premium gratis. Al terminar vuelve al plan gratis: no se borra nada y tu equipo sigue marcando.") else null,
                    if (P) tr("En Ajustes → «Plan Premium» ves los beneficios (reconocimiento facial y cierres de pago) y te suscribes con Google Play: mensual, trimestral, semestral o anual.") else null,
                    tr("«Cerrar Sesión» hace que el teléfono deje de recordar tu cuenta."),
                    tr("«Eliminar empresa y cuenta» borra todos los datos y desvincula a tu equipo (no se puede deshacer).")
                )),
            Tema(tr("Cómo te protege Marcaya"), Icons.Default.Security,
                tr("Controles antifraude incluidos."),
                listOf(
                    tr("Rostro en vivo con prueba de parpadeo y giro: una foto o pantalla no sirve."),
                    tr("Bloqueo de GPS falso: si alguien usa una app de ubicación simulada, no puede marcar y tú recibes una alerta."),
                    tr("Hora oficial del servidor: cambiar el reloj del celular no altera las marcas."),
                    tr("Las marcas no se pueden editar ni borrar desde el celular del trabajador.")
                ),
                listOf(tr("La imagen del rostro se analiza en el celular y se descarta al instante: no se guarda ninguna foto.")))
        ))
    )

    // ---------------------------------------------------------------- Colaborador

    val beneficiosColaborador get() = listOf(
        Beneficio(Icons.Default.PunchClock, tr("Marca en segundos"),
            tr("Desde tu celular, sin colas ni relojes de tarjeta: tu rostro y tu ubicación bastan.")),
        Beneficio(Icons.Default.Payments, tr("Sabes cuánto ganas"),
            tr("Ves tus horas y tu pago del día y del mes en tiempo real, con el mismo cálculo que usa tu empleador.")),
        Beneficio(Icons.Default.Verified, tr("Tus horas quedan registradas"),
            tr("Cada marca queda guardada con la hora oficial: nadie puede cambiarla. Es tu respaldo ante cualquier reclamo.")),
        Beneficio(Icons.Default.Description, tr("Justifica sin papeles"),
            tr("Si llegas tarde o faltas por un motivo válido, envías tu justificación desde la app y ves si fue aprobada.")),
        Beneficio(Icons.Default.Face, tr("Tu privacidad, protegida"),
            tr("La verificación del rostro se hace en tu celular y la imagen se descarta al instante: no se guarda ninguna foto."))
    )

    val recorridoColaborador get() = listOf(
        PasoRecorrido(Icons.Default.PunchClock, tr("1. Marca tu asistencia"),
            tr("En Marcaje usa los 4 botones en orden: Ingreso, Inicio Descanso, Fin Descanso y Salida.")),
        PasoRecorrido(Icons.Default.Face, tr("2. Verifica tu rostro"),
            tr("Al ingresar y al volver del descanso, mira la cámara de frente (se confirma que eres tú), luego parpadea y gira un poco la cabeza. La primera vez registras tu rostro con tu consentimiento. No se guarda ninguna foto.")),
        PasoRecorrido(Icons.Default.LocationOn, tr("3. Marca dentro de tu zona"),
            tr("Activa el GPS. La app te dice si estás dentro de tu lugar de trabajo antes de marcar.")),
        PasoRecorrido(Icons.Default.History, tr("4. Revisa tus pagos"),
            tr("En Historial ves tus días trabajados, tu boleta del mes y puedes descargarla en PDF.")),
        PasoRecorrido(Icons.Default.Rule, tr("5. Justifica y entérate"),
            tr("Si tienes una tardanza o falta, justifícala en Justificar. La campana te avisa de descuentos. Toda la guía está en Ajustes → Guía de uso."))
    )

    val manualColaborador get() = listOf(
        Capitulo(tr("Primeros pasos"), listOf(
            Tema(tr("Registrarte y unirte a tu empresa"), Icons.Default.Badge,
                tr("Necesitas el Código de Administrador que te da tu empleador."),
                listOf(
                    tr("Abre Marcaya y toca «Continuar con Google»."),
                    tr("Elige la tarjeta «Colaborador»."),
                    tr("Escribe tu nombre completo, elige DNI o Carnet de Extranjería y escribe el número."),
                    tr("Escribe tu celular (9 dígitos, empieza con 9) y el Código de Administrador (ADM-0000-XXXXX)."),
                    tr("Toca «Registrarse»: quedas en el equipo con el horario de tu empresa.")
                ),
                listOf(tr("La app recuerda tu sesión: la próxima vez se abre directo en Marcaje."))),
            Tema(tr("Permisos del celular"), Icons.Default.Security,
                tr("La app necesita cámara, ubicación y notificaciones."),
                listOf(
                    tr("Ubicación: para comprobar que estás en tu lugar de trabajo. Elige «Mientras usas la app»."),
                    tr("Cámara: para verificar tu rostro al ingresar y al volver del descanso."),
                    tr("Notificaciones: para avisarte de tardanzas, justificaciones y descuentos.")
                ),
                listOf(tr("Si negaste un permiso, actívalo en Ajustes del teléfono → Apps → Marcaya → Permisos.")))
        )),
        Capitulo(tr("Marcar asistencia"), listOf(
            Tema(tr("Los 4 marcajes del día"), Icons.Default.PunchClock,
                tr("Ingreso, Inicio Descanso, Fin Descanso y Salida."),
                listOf(
                    tr("Al llegar toca «Ingreso» y verifica tu rostro."),
                    tr("Al salir a refrigerio toca «Inicio Descanso»."),
                    tr("Al volver toca «Fin Descanso» y verifica tu rostro."),
                    tr("Si ya no regresas del descanso, toca «Salida»: cobras lo trabajado hasta que empezó. Si lo olvidas, tu día se cierra solo a esa hora."),
                    tr("Si tu empleador activó el permiso a SS.HH. y vas a los servicios higiénicos, toca «Ir a SS.HH. (pausa)»: tu tiempo se detiene y no se paga. Al regresar toca «Regresé de SS.HH.» para que vuelva a correr."),
                    tr("Al terminar toca «Salida»: se cierra tu jornada y se calcula tu pago.")
                ),
                listOf(
                    tr("Solo se habilita el botón que corresponde en cada momento."),
                    tr("Debes esperar al menos 60 segundos entre un marcaje y otro."),
                    tr("Si hoy no es día laborable en tu horario, no podrás marcar Ingreso: pide a tu empleador que habilite el día.")
                )),
            Tema(tr("Verificación del rostro"), Icons.Default.Face,
                tr("Prueba de vida en tres pasos: rostro, parpadeo y giro."),
                listOf(
                    tr("Pon tu rostro dentro del óvalo, con buena luz y el celular a la altura de tus ojos."),
                    tr("Cuando lo indique, parpadea una vez despacio."),
                    tr("Luego gira ligeramente la cabeza a un lado."),
                    tr("Al ver el check verde, tu marcaje se registra.")
                ),
                listOf(tr("Debe aparecer solo una persona en la cámara. Lentes oscuros o mucha sombra pueden impedir la verificación."))),
            Tema(tr("Ubicación (semáforo)"), Icons.Default.LocationOn,
                tr("Antes de marcar la app comprueba dónde estás."),
                listOf(
                    tr("Verde: estás dentro de tu zona de trabajo; se muestra a cuántos metros del centro."),
                    tr("Rojo: estás fuera de la zona. Puedes marcar, pero se avisa a tu empleador y deberás justificar."),
                    tr("Ámbar: no hay señal GPS; activa la ubicación y toca el ícono de ubicación para reintentar.")
                ),
                listOf(tr("Las apps de GPS falso se detectan: el marcaje se bloquea y se avisa al empleador.")))
        )),
        Capitulo(tr("Pagos e historial"), listOf(
            Tema(tr("Tu ganancia del día y del mes"), Icons.Default.Payments,
                tr("Transparencia total de lo que ganas."),
                listOf(
                    tr("En Marcaje, «Total acumulado hoy» muestra lo ganado según tus horas y tu tarifa."),
                    tr("Abajo ves las horas de hoy y el acumulado (o neto proyectado) del mes."),
                    tr("Si tu empleador aplicó un descuento, se resta de tu pago de ese día.")
                )),
            Tema((if (P) tr("Por cobrar y confirmar pagos (Premium)") else tr("Por cobrar y confirmar pagos")), Icons.Default.Payments,
                tr("Cuánto te deben y qué ya te pagaron."),
                listOf(
                    (if (P) tr("Si tu empresa tiene Premium, en Marcaje ves «Por cobrar»: lo ganado desde tu último pago, tu próximo día de pago y el último pago recibido.") else tr("En Marcaje ves «Por cobrar»: lo ganado desde tu último pago, tu próximo día de pago y el último pago recibido.")),
                    tr("Cuando tu empleador registra un pago aparece un aviso: toca «Sí, lo recibí» o «Tengo un problema» para explicarle qué pasó."),
                    tr("Después de cada pago, el contador vuelve a cero. En Historial → «Mis pagos recibidos» descargas la constancia de cada pago.")
                )),
            Tema(tr("Historial y boleta"), Icons.Default.History,
                tr("Tus días trabajados y tu boleta mensual."),
                listOf(
                    tr("Abre «Historial» y cambia de mes con las flechas."),
                    tr("Cada día muestra horas, ingreso y salida, pago y avisos (tardanza, extras, fuera de zona)."),
                    tr("Al final está tu boleta: ingresos, descuentos y neto a recibir."),
                    tr("Toca el botón de descarga para obtener la boleta en PDF.")
                ))
        )),
        Capitulo(tr("Justificaciones y avisos"), listOf(
            Tema(tr("Justificar una incidencia"), Icons.Default.Rule,
                tr("Tardanzas, faltas, salidas anticipadas o marcas fuera de la zona."),
                listOf(
                    tr("Si tienes incidencias, verás un aviso rojo en Marcaje; tócalo o abre «Justificar»."),
                    tr("Elige la incidencia y toca «Justificar»."),
                    tr("Elige el motivo (cita médica, transporte, comisión de servicios, etc.) y escribe el detalle."),
                    tr("Envía: tu empleador la aprobará o no, y te llegará una notificación.")
                ),
                listOf(tr("Con «Solicitar permiso para otra fecha» puedes pedir un permiso por adelantado."))),
            Tema(tr("Notificaciones y descuentos"), Icons.Default.Notifications,
                tr("La campana te informa de los descuentos aplicados por tu empleador."),
                listOf(
                    tr("El número rojo en la campana indica avisos sin leer."),
                    tr("Toca la campana para ver cada descuento: monto, concepto, fecha y motivo."),
                    tr("Toca «Marcar como leído» y el aviso desaparece.")
                ))
        )),
        Capitulo(tr("Cuenta"), listOf(
            Tema(tr("Perfil y sesión"), Icons.Default.AccountCircle,
                tr("Tu foto, tus datos y tu cuenta."),
                listOf(
                    tr("Toca tu foto (arriba a la izquierda) para cambiarla o editar tu nombre y teléfono."),
                    tr("En Ajustes → «Cerrar Sesión» la app deja de recordar tu cuenta en ese celular."),
                    tr("«Eliminar mi cuenta» borra tu perfil; tus marcajes quedan con tu empleador como registro legal.")
                )),
            Tema(tr("Cambiar de empresa"), Icons.AutoMirrored.Filled.Logout,
                tr("Si tu empleador te desvincula, puedes unirte a otra."),
                listOf(
                    tr("Al abrir la app verás «Unirme a una empresa»."),
                    tr("Escribe el nuevo Código de Administrador y toca «Vincularme».")
                ))
        ))
    )

    fun beneficios(esAdmin: Boolean) = if (esAdmin) beneficiosAdmin else beneficiosColaborador
    fun recorrido(esAdmin: Boolean) = if (esAdmin) recorridoAdmin else recorridoColaborador
    fun manual(esAdmin: Boolean) = if (esAdmin) manualAdmin else manualColaborador
    val iconoPremium get() = Icons.Default.WorkspacePremium
}
