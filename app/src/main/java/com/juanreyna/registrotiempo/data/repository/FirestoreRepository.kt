package com.juanreyna.registrotiempo.data.repository

import com.juanreyna.registrotiempo.util.tr

import com.juanreyna.registrotiempo.domain.model.Celular
import com.juanreyna.registrotiempo.domain.model.TipoDocumento
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import com.google.firebase.Timestamp
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenSource
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SnapshotListenOptions
import com.google.firebase.firestore.Source
import com.juanreyna.registrotiempo.domain.calc.MesCerrado
import com.juanreyna.registrotiempo.domain.calc.VentanaLectura
import com.juanreyna.registrotiempo.domain.model.Alerta
import com.juanreyna.registrotiempo.domain.model.ConfigPago
import com.juanreyna.registrotiempo.domain.model.Descuento
import com.juanreyna.registrotiempo.domain.model.Empresa
import com.juanreyna.registrotiempo.domain.model.EstadoJustificacion
import com.juanreyna.registrotiempo.domain.model.Geocerca
import com.juanreyna.registrotiempo.domain.model.Horario
import com.juanreyna.registrotiempo.domain.model.Justificacion
import com.juanreyna.registrotiempo.domain.model.CodigoEmpresa
import com.juanreyna.registrotiempo.domain.model.Marcaje
import com.juanreyna.registrotiempo.domain.model.ModoPago
import com.juanreyna.registrotiempo.domain.model.MotivoJustificacion
import com.juanreyna.registrotiempo.domain.model.TipoIncidencia
import com.juanreyna.registrotiempo.domain.model.Rol
import com.juanreyna.registrotiempo.domain.model.TipoMarcaje
import com.juanreyna.registrotiempo.domain.model.Usuario
import com.juanreyna.registrotiempo.util.Fechas
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/**
 * Acceso a Cloud Firestore. Colecciones: usuarios, empresas, codigos, marcajes, justificaciones.
 * Los índices compuestos están en firestore.indexes.json. Las consultas por rango (justificaciones desde una
 * fecha, pagos desde una fecha y último pago) los NECESITAN: hay que publicarlos antes que la versión de la app.
 *
 * Cada documento leído cuenta para la cuota: los marcajes se piden siempre con la misma consulta por mes, porque
 * Firestore comparte una sola lectura entre todas las pantallas que observan la misma consulta.
 */
@Singleton
class FirestoreRepository @Inject constructor() {
    // Siempre la instancia vigente: al cerrar sesión la anterior se apaga para borrar sus datos del teléfono
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()
    private val usuarios get() = db.collection("usuarios")
    private val empresas get() = db.collection("empresas")
    private val codigos get() = db.collection("codigos")
    private val marcajes get() = db.collection("marcajes")
    private val justificaciones get() = db.collection("justificaciones")
    private val descuentos get() = db.collection("descuentos")
    private val pagos get() = db.collection("pagos")

    // ---------- Lecturas en vivo ----------
    /** Lecturas que fallaron y se están reintentando, y lecturas que solo tienen datos guardados en el teléfono. */
    private val fallidas = MutableStateFlow<Set<Any>>(emptySet())
    private val desdeCache = MutableStateFlow<Set<Any>>(emptySet())

    /** Aviso para las pantallas: nunca se muestra una lista vacía como si fuera el dato real cuando la lectura falla. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val avisoLectura: Flow<AvisoLectura> = combine(
        fallidas,
        // Al abrir siempre se pasa un instante por la caché: solo se avisa si el servidor sigue sin responder
        desdeCache.map { it.isNotEmpty() }.distinctUntilChanged()
            .transformLatest { if (it) delay(15_000); emit(it) }.onStart { emit(false) }
    ) { f, cache ->
        when {
            f.isNotEmpty() -> AvisoLectura.FALLO
            cache -> AvisoLectura.SIN_SERVIDOR
            else -> AvisoLectura.NINGUNO
        }
    }.distinctUntilChanged()

    /** Reintenta una lectura fallida (15 s, 30 s, 1 min… hasta 5 min) sin borrar lo que ya se ve en pantalla. */
    private fun <T> Flow<T>.conReintento(clave: Any): Flow<T> = retryWhen { e, intento ->
        if (e !is FirebaseFirestoreException) return@retryWhen false
        android.util.Log.w("Firestore", "Lectura fallida (${e.code}): ${e.message}")
        fallidas.update { it + clave }
        // Con algo de azar: si el servicio se cae, los teléfonos no vuelven a pedir todos en el mismo segundo
        val espera = (15_000L shl intento.coerceAtMost(5).toInt()).coerceAtMost(300_000L)
        delay(espera + Random.nextLong(espera / 2))
        true
    }.onCompletion {
        fallidas.update { it - clave }
        desdeCache.update { it - clave }
    }

    /** Para lecturas puntuales dentro de un flujo: reintenta y avisa igual que las lecturas en vivo. */
    fun <T> reintentar(flujo: Flow<T>): Flow<T> {
        val clave = Any()
        return flujo.onEach { fallidas.update { f -> f - clave } }.conReintento(clave)
    }

    private fun sinPermiso(e: FirebaseFirestoreException) =
        e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED || e.code == FirebaseFirestoreException.Code.UNAUTHENTICATED

    /**
     * Consulta en vivo. Si falla conserva lo último mostrado y reintenta; sin permiso (cerró sesión o fue
     * desvinculado) entrega [vacio]. Con [alSincronizar] también emite cuando pasa de la caché al servidor.
     */
    private fun <T> Query.enVivo(vacio: T, alSincronizar: Boolean = false, mapear: (QuerySnapshot) -> T): Flow<T> {
        val clave = Any()
        return callbackFlow {
            var cacheAntes: Boolean? = null
            val reg = addSnapshotListener(MetadataChanges.INCLUDE) { s, e ->
                if (e != null) {
                    if (sinPermiso(e)) trySend(vacio) else close(e)
                } else if (s != null) {
                    val cache = s.metadata.isFromCache
                    if (cache) desdeCache.update { it + clave }
                    else { desdeCache.update { it - clave }; fallidas.update { it - clave } }
                    if (cacheAntes == null || s.documentChanges.isNotEmpty() || (alSincronizar && cacheAntes != cache)) trySend(mapear(s))
                    cacheAntes = cache
                }
            }
            awaitClose { reg.remove() }
        }.conflate().conReintento(clave)
    }

    // ---------- Caché de meses cerrados (ver MesCerrado) ----------
    /** La copia del teléfono de esta consulta, o null si no hay nada guardado. */
    private suspend fun Query.guardados(): QuerySnapshot? = try {
        get(Source.CACHE).await().takeIf { !it.isEmpty }
    } catch (e: FirebaseFirestoreException) { null }

    /** Pregunta al servidor cuántos documentos hay, sin descargarlos. Si no responde, la copia no se da por buena. */
    private suspend fun Query.copiaCompleta(copia: QuerySnapshot): Boolean {
        val enServidor = try {
            withTimeoutOrNull(8_000) { count().get(AggregateSource.SERVER).await().count }
        } catch (e: FirebaseFirestoreException) { null }
        return MesCerrado.copiaCompleta(copia.size(), enServidor, copia.metadata.hasPendingWrites())
    }

    /** Escucha solo la copia del teléfono: sin lecturas del servidor, pero refleja al instante lo que se registre aquí. */
    private fun Query.enTelefono(): Flow<QuerySnapshot> = callbackFlow {
        val opciones = SnapshotListenOptions.Builder().setSource(ListenSource.CACHE).build()
        val reg = addSnapshotListener(opciones) { s, e -> if (e != null) close(e) else if (s != null) trySend(s) }
        awaitClose { reg.remove() }
    }.conflate()

    /**
     * Marcajes de un mes. El mes en curso se lee en vivo; uno cerrado sale de la copia del teléfono si el servidor
     * confirma que está completa y, si no (o sin conexión), se lee como siempre.
     */
    private fun Query.mesEnVivo(mes: String): Flow<MarcajesMes> {
        val vivo = enVivo(MarcajesMes(mes, emptyList(), false), alSincronizar = true) { MarcajesMes(mes, it.aMarcajes(), !it.metadata.isFromCache) }
        if (!MesCerrado.estaCerrado(mes)) return vivo
        return flow {
            val copia = guardados()
            if (copia != null) {
                emit(MarcajesMes(mes, copia.aMarcajes(), false))
                if (copiaCompleta(copia)) {
                    emitAll(enTelefono().map { MarcajesMes(mes, it.aMarcajes(), true) }.conReintento(Any()))
                    return@flow
                }
            }
            emitAll(vivo)
        }.distinctUntilChanged()
    }

    private suspend fun Query.mesUnaVez(mes: String): List<Marcaje> {
        if (MesCerrado.estaCerrado(mes)) guardados()?.let { if (copiaCompleta(it)) return it.aMarcajes() }
        return get().await().aMarcajes()
    }

    private fun <T> DocumentReference.enVivo(mapear: (DocumentSnapshot) -> T): Flow<T?> {
        val clave = Any()
        return callbackFlow {
            val reg = addSnapshotListener { s, e ->
                if (e != null) {
                    if (sinPermiso(e)) trySend(null) else close(e)
                } else {
                    fallidas.update { it - clave }
                    trySend(s?.takeIf { it.exists() }?.let(mapear))
                }
            }
            awaitClose { reg.remove() }
        }.conflate().conReintento(clave)
    }

    /** true si todo lo marcado ya llegó al servidor (sin conexión puede quedar un marcaje por enviar). */
    suspend fun sinPendientes(): Boolean = withTimeoutOrNull(4_000) { db.waitForPendingWrites().await(); true } ?: false

    /** Borra del teléfono la copia local de la empresa (nombres, DNI, sueldos, marcajes). Solo sin sesión iniciada. */
    suspend fun borrarDatosLocales() {
        val actual = db
        actual.terminate().await()
        actual.clearPersistence().await()
    }

    // ---------- Huella facial (reconocimiento 1:1) ----------
    private val rostros get() = db.collection("rostros")

    /** Huella facial registrada del colaborador (128 números, sin foto), en tiempo real. */
    fun observarHuella(uid: String): Flow<EstadoHuella> = callbackFlow {
        val reg = rostros.document(uid).addSnapshotListener { s, e ->
            if (e != null) { trySend(EstadoHuella.Error); return@addSnapshotListener }
            @Suppress("UNCHECKED_CAST")
            val v = (s?.get("vector") as? List<Number>)?.map { it.toFloat() }?.toFloatArray()
            trySend(if (v != null && v.size == 128) EstadoHuella.Registrada(v) else EstadoHuella.SinRegistro)
        }
        awaitClose { reg.remove() }
    }

    /** El colaborador registra su huella una sola vez, con consentimiento (las reglas impiden reemplazarla). */
    suspend fun registrarHuella(uid: String, vector: FloatArray) {
        rostros.document(uid).set(mapOf(
            "vector" to vector.map { it.toDouble() },
            "consentimiento" to true,
            "creado" to FieldValue.serverTimestamp()
        )).await()
    }

    suspend fun tieneHuella(uid: String): Boolean = rostros.document(uid).get().await().exists()

    /** El empleador borra la huella para que el colaborador la registre de nuevo (o al retirarlo del equipo). */
    suspend fun borrarHuella(uid: String) { rostros.document(uid).delete().await() }

    // ---------- Perfiles ----------
    suspend fun obtenerUsuario(uid: String): Usuario? =
        usuarios.document(uid).get().await().takeIf { it.exists() }?.aUsuario()

    /** true/false según exista el perfil en el servidor (ignora la caché local para no confundir "sin conexión" con "eliminado"). */
    fun observarExistePerfil(uid: String): Flow<Boolean> = callbackFlow {
        val reg = usuarios.document(uid).addSnapshotListener { s, _ ->
            if (s != null && !s.metadata.isFromCache) trySend(s.exists())
        }
        awaitClose { reg.remove() }
    }

    fun observarUsuario(uid: String): Flow<Usuario?> = usuarios.document(uid).enVivo { it.aUsuario() }

    /**
     * Datos básicos que el propio usuario puede editar (nombre y teléfono).
     * Rol, empresa, DNI y configuración de pago no se tocan aquí.
     */
    suspend fun actualizarDatosPerfil(uid: String, nombre: String, telefono: String) {
        usuarios.document(uid).update(mapOf("nombre" to nombre, "telefono" to telefono)).await()
    }

    /** Foto de perfil en Base64 (cadena vacía = quitar foto). */
    suspend fun actualizarFotoPerfil(uid: String, foto: String) {
        usuarios.document(uid).update("foto", foto).await()
    }

    /**
     * Registro del Administrador: perfil → código único → empresa (plan FREE).
     * [horario] es el horario predeterminado de su equipo: se guarda en la empresa y en el código,
     * para asignarlo a cada colaborador que se registre con ese código.
     */
    suspend fun registrarAdministrador(uid: String, correo: String, nombre: String, nombreComercial: String, horario: Horario, sshhHabilitado: Boolean): String {
        usuarios.document(uid).set(
            mapOf(
                "rol" to Rol.ADMINISTRADOR.name, "adminId" to uid, "nombre" to nombre,
                "correo" to correo, "activo" to true, "creado" to FieldValue.serverTimestamp()
            )
        ).await()
        val codigo = reservarCodigoUnico(uid, horario)
        empresas.document(uid).set(
            mapOf(
                "nombreComercial" to nombreComercial,
                "codigoAdministrador" to codigo,
                "plan" to "FREE",
                "fechaCreacion" to FieldValue.serverTimestamp(),
                "moneda" to "PEN",
                "modoPagoGlobal" to ModoPago.SIMPLE.name,
                "geocerca" to Geocerca().aMapa(),
                "horarioPredeterminado" to horario.aMapa(),
                "sshhHabilitado" to sshhHabilitado
            )
        ).await()
        return codigo
    }

    /** Cambia el horario predeterminado: lo reciben los colaboradores que se registren desde ahora. */
    suspend fun guardarHorarioPredeterminado(adminId: String, codigo: String, horario: Horario) {
        val b = db.batch()
        b.update(empresas.document(adminId), "horarioPredeterminado", horario.aMapa())
        if (codigo.isNotBlank()) b.update(codigos.document(codigo), "horario", horario.aMapa())
        b.commit().await()
    }

    /** Horario del código tal como está guardado (se copia sin transformar: las reglas lo comparan campo a campo). */
    private fun horarioDelCodigo(doc: com.google.firebase.firestore.DocumentSnapshot): Map<String, Any> =
        doc.get("horario")?.let { h -> mapOf("horario" to h, "horaIngresoEsperada" to horarioDeMapa(h).entrada) }.orEmpty()

    private suspend fun reservarCodigoUnico(uid: String, horario: Horario): String {
        repeat(10) {
            val codigo = CodigoEmpresa.generar()
            val ref = codigos.document(codigo)
            val ok = db.runTransaction { tx ->
                if (tx.get(ref).exists()) false
                else { tx.set(ref, mapOf("adminId" to uid, "horario" to horario.aMapa())); true }
            }.await()
            if (ok) return codigo
        }
        error(tr("No se pudo generar un código único, intenta de nuevo"))
    }

    /** Registro del Colaborador vinculado mediante el Código de Administrador. */
    suspend fun registrarColaborador(
        uid: String, correo: String, nombre: String, tipoDocumento: TipoDocumento, dni: String, telefono: String, codigo: String
    ) {
        require(tipoDocumento.esValido(dni)) { tr("El {0} debe tener {1} dígitos", tipoDocumento.etiqueta, tipoDocumento.digitos) }
        require(Celular.esValido(telefono)) { tr("El celular debe tener 9 dígitos y empezar con 9") }
        val cod = codigo.trim().uppercase()
        val doc = codigos.document(cod).get().await()
        val adminId = doc.getString("adminId") ?: error(tr("Código de Administrador no válido"))
        usuarios.document(uid).set(
            mapOf(
                "rol" to Rol.COLABORADOR.name, "adminId" to adminId, "codigoVinculo" to cod,
                "nombre" to nombre, "correo" to correo, "dni" to dni, "tipoDocumento" to tipoDocumento.name, "telefono" to telefono,
                "activo" to true, "horaIngresoEsperada" to Horario().entrada,
                "creado" to FieldValue.serverTimestamp()
            ) + horarioDelCodigo(doc) // horario predeterminado de la empresa (si el administrador lo definió)
        ).await()
    }

    fun observarColaboradores(adminId: String): Flow<List<Usuario>> =
        usuarios.whereEqualTo("adminId", adminId).whereEqualTo("rol", Rol.COLABORADOR.name)
            .enVivo(emptyList()) { s -> s.documents.map { it.aUsuario() }.sortedBy { it.nombre } }

    /** [tipoDocumento] y [dni] nulos = no se cambia el documento. */
    suspend fun actualizarColaborador(
        uid: String, config: ConfigPago, horario: Horario, activo: Boolean, tipoDocumento: TipoDocumento? = null, dni: String? = null
    ) {
        val documento = if (tipoDocumento != null && dni != null) {
            require(tipoDocumento.esValido(dni)) { tr("El {0} debe tener {1} dígitos", tipoDocumento.etiqueta, tipoDocumento.digitos) }
            mapOf("tipoDocumento" to tipoDocumento.name, "dni" to dni)
        } else emptyMap()
        usuarios.document(uid).update(
            documento + mapOf(
                "configPago" to config.aMapa(), "activo" to activo,
                "horario" to horario.aMapa(), "horaIngresoEsperada" to horario.entrada
            )
        ).await()
    }

    /** Aplica el mismo horario a varios colaboradores en un solo lote. */
    suspend fun aplicarHorario(uids: List<String>, horario: Horario) {
        if (uids.isEmpty()) return
        val lote = db.batch()
        uids.forEach { lote.update(usuarios.document(it), mapOf("horario" to horario.aMapa(), "horaIngresoEsperada" to horario.entrada)) }
        lote.commit().await()
    }

    // ---------- Empresa ----------
    fun observarEmpresa(adminId: String): Flow<Empresa?> = empresas.document(adminId).enVivo { it.aEmpresa() }

    suspend fun obtenerEmpresa(adminId: String): Empresa? =
        empresas.document(adminId).get().await().takeIf { it.exists() }?.aEmpresa()

    suspend fun guardarGeocerca(adminId: String, g: Geocerca) {
        empresas.document(adminId).update("geocerca", g.aMapa()).await()
    }

    /** RUC (11 dígitos) y razón social del empleador para boletas y reportes legales. */
    suspend fun guardarDatosEmpleador(adminId: String, ruc: String, razonSocial: String) {
        require(ruc.matches(Regex("(10|15|16|17|20)[0-9]{9}"))) { tr("El RUC debe tener 11 dígitos y empezar con 10, 15, 16, 17 o 20") }
        empresas.document(adminId).update(mapOf("ruc" to ruc, "razonSocial" to razonSocial.trim())).await()
    }

    /** Activa o desactiva el botón de SS.HH. (pausa sin pago) para todo el equipo. */
    suspend fun guardarSSHHHabilitado(adminId: String, habilitado: Boolean) {
        empresas.document(adminId).update("sshhHabilitado", habilitado).await()
    }

    suspend fun guardarModoGlobal(adminId: String, modo: ModoPago, moneda: String) {
        empresas.document(adminId).update(mapOf("modoPagoGlobal" to modo.name, "moneda" to moneda)).await()
    }

    // ---------- Marcajes ----------
    /**
     * Crea el marcaje con hora oficial del servidor y actualiza `ultimoMarcaje` en el mismo lote
     * (las reglas exigen ≥ 60 s entre marcajes).
     */
    suspend fun registrarMarcaje(
        usuario: Usuario, tipo: TipoMarcaje, lat: Double, lon: Double,
        distancia: Double, dentro: Boolean, validacionFacial: Boolean
    ) {
        val ref = marcajes.document()
        val batch = db.batch()
        batch.set(
            ref, mapOf(
                "colaboradorId" to usuario.uid,
                "colaboradorNombre" to usuario.nombre,
                "adminId" to usuario.adminId,
                "tipo" to tipo.name,
                "timestamp" to FieldValue.serverTimestamp(),
                "fecha" to Fechas.hoy(),
                "mes" to Fechas.mesActual(),
                "latitud" to lat,
                "longitud" to lon,
                "distanciaMetros" to distancia,
                "dentroGeocerca" to dentro,
                "validacionFacial" to validacionFacial
            )
        )
        batch.update(usuarios.document(usuario.uid), "ultimoMarcaje", FieldValue.serverTimestamp())
        batch.commit().await()
    }

    /**
     * El empleador registra la salida de un colaborador que olvidó marcarla, con la hora que elija.
     * Las reglas solo permiten tipo SALIDA, marcado como registradoPorAdmin y con hora no futura.
     */
    suspend fun registrarSalidaPorAdmin(adminUid: String, colaborador: Usuario, fecha: String, salidaMillis: Long) {
        marcajes.document().set(
            mapOf(
                "colaboradorId" to colaborador.uid,
                "colaboradorNombre" to colaborador.nombre,
                "adminId" to colaborador.adminId,
                "tipo" to TipoMarcaje.SALIDA.name,
                "timestamp" to Timestamp(java.util.Date(salidaMillis)),
                "fecha" to fecha,
                "mes" to fecha.take(7),
                "latitud" to 0.0,
                "longitud" to 0.0,
                "distanciaMetros" to 0.0,
                "dentroGeocerca" to true,
                "validacionFacial" to false,
                "registradoPorAdmin" to true,
                "registradoPor" to adminUid
            )
        ).await()
    }

    /**
     * El empleador marca la ida o el regreso de SS.HH. de un colaborador, con la hora oficial del servidor.
     * Las reglas solo permiten INICIO_SSHH / FIN_SSHH marcados como registradoPorAdmin.
     */
    suspend fun registrarSSHHPorAdmin(adminUid: String, colaborador: Usuario, tipo: TipoMarcaje) {
        require(tipo == TipoMarcaje.INICIO_SSHH || tipo == TipoMarcaje.FIN_SSHH)
        marcajes.document().set(
            mapOf(
                "colaboradorId" to colaborador.uid,
                "colaboradorNombre" to colaborador.nombre,
                "adminId" to colaborador.adminId,
                "tipo" to tipo.name,
                "timestamp" to FieldValue.serverTimestamp(),
                "fecha" to Fechas.hoy(),
                "mes" to Fechas.mesActual(),
                "latitud" to 0.0,
                "longitud" to 0.0,
                "distanciaMetros" to 0.0,
                "dentroGeocerca" to true,
                "validacionFacial" to false,
                "registradoPorAdmin" to true,
                "registradoPor" to adminUid
            )
        ).await()
    }

    fun observarMarcajesColaborador(uid: String, campo: String, valor: String): Flow<List<Marcaje>> =
        marcajes.whereEqualTo("colaboradorId", uid).whereEqualTo(campo, valor).let { q ->
            if (campo == "mes") q.mesEnVivo(valor).map { it.lista }.distinctUntilChanged() else q.enVivo(emptyList()) { it.aMarcajes() }
        }

    private fun QuerySnapshot.aMarcajes() = documents.map { it.aMarcaje() }.sortedBy { it.timestampMillis ?: Long.MAX_VALUE }

    /**
     * Marcajes de toda la empresa en un mes, en vivo. Panel, Incidencias, Reportes y Pagos usan esta misma
     * consulta: Firestore la lee una sola vez y después solo cobra los marcajes nuevos.
     */
    fun observarMarcajesEmpresaMes(adminId: String, mes: String): Flow<MarcajesMes> =
        marcajes.whereEqualTo("adminId", adminId).whereEqualTo("mes", mes).mesEnVivo(mes)

    suspend fun marcajesEmpresaMes(adminId: String, mes: String): List<Marcaje> =
        marcajes.whereEqualTo("adminId", adminId).whereEqualTo("mes", mes).mesUnaVez(mes)

    // ---------- Alertas antifraude / geocerca (visibles para el Administrador) ----------
    suspend fun registrarAlerta(usuario: Usuario, tipo: String, detalle: String) {
        db.collection("alertas").add(
            mapOf(
                "colaboradorId" to usuario.uid,
                "colaboradorNombre" to usuario.nombre,
                "adminId" to usuario.adminId,
                "tipo" to tipo,
                "detalle" to detalle,
                "fecha" to Fechas.hoy(),
                "creado" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    fun observarAlertasHoy(adminId: String): Flow<List<Alerta>> =
        db.collection("alertas").whereEqualTo("adminId", adminId).whereEqualTo("fecha", Fechas.hoy()).enVivo(emptyList()) { s ->
            s.documents.map {
                Alerta(
                    it.id, it.getString("colaboradorNombre").orEmpty(), it.getString("tipo").orEmpty(),
                    it.getString("detalle").orEmpty(),
                    it.getTimestamp("creado", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time, it.getString("colaboradorId").orEmpty()
                )
            }.sortedByDescending { it.creadoMillis ?: 0 }
        }

    // ---------- Justificaciones ----------
    suspend fun enviarJustificacion(usuario: Usuario, motivo: MotivoJustificacion, detalle: String, fecha: String, incidencia: TipoIncidencia?) {
        justificaciones.add(
            mapOf(
                "colaboradorId" to usuario.uid,
                "colaboradorNombre" to usuario.nombre,
                "adminId" to usuario.adminId,
                "motivo" to motivo.name,
                "detalle" to detalle,
                "fecha" to fecha,
                "estado" to EstadoJustificacion.PENDIENTE.name,
                "incidencia" to incidencia?.name,
                "creado" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    /** Marcajes de un colaborador en un mes (para detectar incidencias). */
    /** Marcajes de un colaborador en un día (consulta del administrador: filtra por su empresa). */
    suspend fun marcajesDelDia(adminId: String, uid: String, fecha: String): List<Marcaje> =
        marcajes.whereEqualTo("adminId", adminId).whereEqualTo("colaboradorId", uid).whereEqualTo("fecha", fecha)
            .get().await().documents.map { it.aMarcaje() }

    /** Cambia solo los días laborables del horario del colaborador. */
    suspend fun actualizarDiasLaborables(u: Usuario, dias: List<Int>) {
        usuarios.document(u.uid).update("horario", u.horario.copy(diasLaborables = dias).aMapa()).await()
    }

    suspend fun marcajesColaboradorMes(uid: String, mes: String): List<Marcaje> =
        marcajes.whereEqualTo("colaboradorId", uid).whereEqualTo("mes", mes).mesUnaVez(mes)

    private fun QuerySnapshot.aJustificaciones() = documents.map { it.aJustificacion() }.sortedByDescending { it.creadoMillis ?: 0 }

    fun observarJustificacionesColaborador(uid: String): Flow<List<Justificacion>> =
        justificaciones.whereEqualTo("colaboradorId", uid).enVivo(emptyList()) { it.aJustificaciones() }

    /** Las pendientes de revisar (de cualquier fecha) y todas las que son de [desde] en adelante. */
    fun observarJustificacionesEmpresa(adminId: String, desde: String): Flow<List<Justificacion>> = combine(
        justificaciones.whereEqualTo("adminId", adminId).whereEqualTo("estado", EstadoJustificacion.PENDIENTE.name)
            .enVivo(emptyList()) { it.aJustificaciones() },
        justificaciones.whereEqualTo("adminId", adminId).whereGreaterThanOrEqualTo("fecha", desde)
            .enVivo(emptyList()) { it.aJustificaciones() }
    ) { pendientes, recientes -> VentanaLectura.unir(pendientes, recientes) }

    /** Justificaciones de un mes cerrado: el reporte no debe descontar faltas ya justificadas. */
    suspend fun justificacionesEmpresaMes(adminId: String, mes: String): List<Justificacion> =
        justificaciones.whereEqualTo("adminId", adminId)
            .whereGreaterThanOrEqualTo("fecha", "${mes}-01").whereLessThanOrEqualTo("fecha", "${mes}-31")
            .get().await().aJustificaciones()

    suspend fun resolverJustificacion(id: String, estado: EstadoJustificacion) {
        justificaciones.document(id).update(
            mapOf("estado" to estado.name, "resuelto" to FieldValue.serverTimestamp())
        ).await()
    }

    // ---------- Descuentos aplicados por el empleador ----------
    /** El empleador aplica un descuento a un colaborador de su equipo en un día concreto. */
    suspend fun aplicarDescuento(adminUid: String, colaborador: Usuario, concepto: String, motivo: String, monto: Double, fecha: String) {
        require(concepto.isNotBlank()) { tr("Escribe el nombre del descuento") }
        require(motivo.isNotBlank()) { tr("Escribe el motivo del descuento") }
        require(monto > 0 && monto <= 100_000) { tr("El monto debe ser mayor a 0") }
        require(Regex("\\d{4}-\\d{2}-\\d{2}").matches(fecha)) { tr("Fecha no válida") }
        descuentos.add(
            mapOf(
                "colaboradorId" to colaborador.uid,
                "colaboradorNombre" to colaborador.nombre,
                "adminId" to colaborador.adminId,
                "concepto" to concepto.trim(),
                "motivo" to motivo.trim(),
                "monto" to java.math.BigDecimal.valueOf(monto).setScale(2, java.math.RoundingMode.HALF_UP).toDouble(),
                "fecha" to fecha,
                "mes" to fecha.take(7),
                "aplicadoPor" to adminUid,
                "creado" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private fun List<Descuento>.ordenados() =
        sortedWith(compareByDescending<Descuento> { it.fecha }.thenByDescending { it.creadoMillis ?: Long.MAX_VALUE })

    private fun QuerySnapshot.aDescuentos() = documents.map { it.aDescuento() }.ordenados()

    /** Todos los descuentos de un colaborador, del más reciente al más antiguo. */
    fun observarDescuentosColaborador(uid: String): Flow<List<Descuento>> =
        descuentos.whereEqualTo("colaboradorId", uid).enVivo(emptyList()) { it.aDescuentos() }

    /** Descuentos de toda la empresa en los [meses] indicados, del más reciente al más antiguo. */
    fun observarDescuentosEmpresa(adminId: String, meses: List<String>): Flow<List<Descuento>> =
        if (meses.isEmpty()) flowOf(emptyList())
        else combine(meses.map { mes ->
            descuentos.whereEqualTo("adminId", adminId).whereEqualTo("mes", mes).enVivo(emptyList<Descuento>()) { it.aDescuentos() }
        }) { it.toList().flatten().ordenados() }

    suspend fun descuentosEmpresaMes(adminId: String, mes: String): List<Descuento> =
        descuentos.whereEqualTo("adminId", adminId).whereEqualTo("mes", mes).get().await().documents.map { it.aDescuento() }

    /** El empleador anula (borra) un descuento aplicado por error. */
    suspend fun anularDescuento(id: String) {
        descuentos.document(id).delete().await()
    }

    // ---------- Prueba gratuita de Premium ----------
    /**
     * Concede la prueba Premium de [dias] días a la empresa si nunca la tuvo (empresas nuevas y las que ya existían).
     * Las reglas solo permiten fijarla una vez y como máximo 31 días hacia adelante.
     */
    suspend fun activarPruebaPremium(adminId: String, dias: Int) {
        if (dias <= 0) return
        val doc = empresas.document(adminId).get().await()
        if (!doc.exists() || doc.contains("pruebaPremiumHasta")) return
        empresas.document(adminId).update(
            "pruebaPremiumHasta", Timestamp(java.util.Date(System.currentTimeMillis() + dias.coerceAtMost(30) * 86_400_000L))
        ).await()
    }

    // ---------- Cierres de pago (Premium) ----------
    /** Frecuencia y día de pago de la empresa. */
    suspend fun guardarFrecuenciaPago(adminId: String, frecuencia: com.juanreyna.registrotiempo.domain.model.FrecuenciaPago, dia: Int) {
        empresas.document(adminId).update(mapOf("frecuenciaPago" to frecuencia.name, "diaPago" to dia)).await()
    }

    /**
     * El empleador registra que pagó al colaborador el periodo de la liquidación: desde el día siguiente
     * a [com.juanreyna.registrotiempo.domain.calc.Liquidacion.hasta] el contador por cobrar vuelve a cero.
     */
    suspend fun registrarPago(
        adminUid: String, colaborador: Usuario, liq: com.juanreyna.registrotiempo.domain.calc.Liquidacion,
        monto: Double, metodo: com.juanreyna.registrotiempo.domain.model.MetodoPago, referencia: String, nota: String
    ) {
        require(monto >= 0 && monto <= 1_000_000) { tr("Monto no válido") }
        require(liq.desde <= liq.hasta) { tr("El periodo no es válido") }
        require(referencia.length <= 60 && nota.length <= 300) { tr("Texto demasiado largo") }
        val r2 = { v: Double -> java.math.BigDecimal.valueOf(v).setScale(2, java.math.RoundingMode.HALF_UP).toDouble() }
        pagos.add(
            mapOf(
                "adminId" to colaborador.adminId,
                "colaboradorId" to colaborador.uid,
                "colaboradorNombre" to colaborador.nombre,
                "desde" to liq.desde,
                "hasta" to liq.hasta,
                "dias" to liq.diasTrabajados,
                "minutos" to liq.minutos,
                "bruto" to liq.bruto,
                "descuentos" to liq.totalDescuentos,
                "calculado" to liq.neto,
                "monto" to r2(monto),
                "metodo" to metodo.name,
                "referencia" to referencia.trim(),
                "nota" to nota.trim(),
                "estado" to com.juanreyna.registrotiempo.domain.model.EstadoPago.PENDIENTE.name,
                "registradoPor" to adminUid,
                "creado" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private fun QuerySnapshot.aPagos() = documents.map { it.aPago() }
        .sortedWith(compareByDescending<com.juanreyna.registrotiempo.domain.model.Pago> { it.hasta }.thenByDescending { it.creadoMillis ?: Long.MAX_VALUE })

    /** Todos los pagos que recibió un colaborador, del más reciente al más antiguo. */
    fun observarPagosColaborador(uid: String): Flow<List<com.juanreyna.registrotiempo.domain.model.Pago>> =
        pagos.whereEqualTo("colaboradorId", uid).enVivo(emptyList()) { it.aPagos() }

    /** Pagos de la empresa cuyo periodo termina en [desde] o después (null = todo el historial). */
    fun observarPagosEmpresa(adminId: String, desde: String?): Flow<List<com.juanreyna.registrotiempo.domain.model.Pago>> =
        pagos.whereEqualTo("adminId", adminId)
            .let { if (desde == null) it else it.whereGreaterThanOrEqualTo("hasta", desde) }
            .enVivo(emptyList()) { it.aPagos() }

    /** Último pago de un colaborador sin importar la fecha, y si la respuesta vino del servidor. */
    suspend fun ultimoPago(adminId: String, uid: String): Pair<com.juanreyna.registrotiempo.domain.model.Pago?, Boolean> =
        pagos.whereEqualTo("adminId", adminId).whereEqualTo("colaboradorId", uid)
            .orderBy("hasta", Query.Direction.DESCENDING).limit(1).get().await()
            .let { it.documents.firstOrNull()?.aPago() to !it.metadata.isFromCache }

    /** El colaborador confirma que recibió el pago, o lo observa explicando el problema. */
    suspend fun responderPago(id: String, recibido: Boolean, observacion: String = "") {
        require(recibido || observacion.isNotBlank()) { tr("Cuéntale a tu empleador cuál es el problema") }
        require(observacion.length <= 300) { tr("Texto demasiado largo") }
        pagos.document(id).update(
            mapOf(
                "estado" to (if (recibido) com.juanreyna.registrotiempo.domain.model.EstadoPago.CONFIRMADO else com.juanreyna.registrotiempo.domain.model.EstadoPago.OBSERVADO).name,
                "observacion" to observacion.trim(),
                "respondido" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    /** El empleador anula un pago registrado por error: ese periodo vuelve a quedar por cobrar. */
    suspend fun anularPago(id: String) {
        pagos.document(id).delete().await()
    }

    /**
     * Marcajes en vivo de varios meses de una empresa ("adminId") o de un colaborador ("colaboradorId").
     * Una consulta por mes, idéntica a la de las demás pantallas, para no leer dos veces el mismo mes.
     */
    fun observarMarcajesMeses(campo: String, valor: String, meses: List<String>): Flow<List<Marcaje>> =
        if (meses.isEmpty()) flowOf(emptyList())
        else combine(meses.map { mes ->
            marcajes.whereEqualTo(campo, valor).whereEqualTo("mes", mes).mesEnVivo(mes).map { it.lista }.distinctUntilChanged()
        }) { it.toList().flatten().sortedBy { m -> m.timestampMillis ?: Long.MAX_VALUE } }

    // ---------- Bajas, desvinculación y eliminación de cuentas ----------

    private fun exColaboradores(adminId: String) = empresas.document(adminId).collection("exColaboradores")

    private fun copiaExColaborador(u: Usuario, motivo: String) = mapOf(
        "nombre" to u.nombre, "dni" to u.dni, "correo" to u.correo,
        "configPago" to u.configPago.aMapa(), "horario" to u.horario.aMapa(),
        "motivo" to motivo, "fechaBaja" to FieldValue.serverTimestamp()
    )

    private val camposDesvinculo = mapOf(
        "adminId" to "", "codigoVinculo" to "", "activo" to false,
        "configPago" to FieldValue.delete(), "horario" to FieldValue.delete(), "horaIngresoEsperada" to FieldValue.delete()
    )

    /** Ex colaboradores de la empresa (para que sus marcajes sigan apareciendo en los reportes). */
    fun observarExColaboradores(adminId: String): Flow<List<Usuario>> =
        exColaboradores(adminId).enVivo(emptyList()) { s -> s.documents.map { it.aExColaborador(adminId) } }

    /** El administrador retira al colaborador del equipo: se guarda una copia y el colaborador queda libre para otra empresa. */
    suspend fun desvincularColaborador(u: Usuario) {
        val b = db.batch()
        b.set(exColaboradores(u.adminId).document(u.uid), copiaExColaborador(u, "DESVINCULADO"))
        b.delete(rostros.document(u.uid))
        b.update(usuarios.document(u.uid), camposDesvinculo)
        b.commit().await()
    }

    /** Un colaborador sin empresa se vincula a otra con un nuevo Código de Administrador. */
    suspend fun revincularColaborador(uid: String, codigo: String) {
        val cod = codigo.trim().uppercase()
        val doc = codigos.document(cod).get().await()
        val adminId = doc.getString("adminId") ?: error(tr("Código de Administrador no válido"))
        usuarios.document(uid).update(mapOf("adminId" to adminId, "codigoVinculo" to cod, "activo" to true) + horarioDelCodigo(doc)).await()
    }

    /**
     * El colaborador elimina su cuenta: se borra su perfil (datos personales y foto).
     * Sus marcajes y justificaciones se conservan para el empleador (registro de asistencia exigido por ley).
     */
    suspend fun eliminarPerfilColaborador(u: Usuario) {
        val b = db.batch()
        if (u.adminId.isNotBlank()) b.set(exColaboradores(u.adminId).document(u.uid), copiaExColaborador(u, "CUENTA_ELIMINADA"))
        b.delete(rostros.document(u.uid))
        b.delete(usuarios.document(u.uid))
        b.commit().await()
    }

    /**
     * El administrador elimina su empresa: desvincula a todo el equipo y borra marcajes, justificaciones,
     * alertas, ex colaboradores, el código, la empresa y su perfil.
     */
    suspend fun eliminarEmpresa(adminId: String, progreso: (String) -> Unit = {}) {
        // Las reglas solo permiten borrar asistencia de una empresa marcada en eliminación
        empresas.document(adminId).update("eliminando", true).await()
        progreso(tr("Desvinculando colaboradores…"))
        usuarios.whereEqualTo("adminId", adminId).whereEqualTo("rol", Rol.COLABORADOR.name).get().await()
            .documents.chunked(50).forEach { lote ->
                coroutineScope { lote.map { async { it.reference.update(camposDesvinculo).await() } }.awaitAll() }
            }
        progreso(tr("Borrando marcajes…")); borrarConsulta(marcajes.whereEqualTo("adminId", adminId))
        progreso(tr("Borrando justificaciones…")); borrarConsulta(justificaciones.whereEqualTo("adminId", adminId))
        progreso(tr("Borrando alertas…")); borrarConsulta(db.collection("alertas").whereEqualTo("adminId", adminId))
        progreso(tr("Borrando descuentos…")); borrarConsulta(descuentos.whereEqualTo("adminId", adminId))
        progreso(tr("Borrando pagos…")); borrarConsulta(pagos.whereEqualTo("adminId", adminId))
        borrarConsulta(exColaboradores(adminId))
        progreso(tr("Borrando empresa…"))
        val codigo = empresas.document(adminId).get().await().getString("codigoAdministrador")
        val b = db.batch()
        if (!codigo.isNullOrBlank()) b.delete(codigos.document(codigo))
        b.delete(empresas.document(adminId))
        b.delete(usuarios.document(adminId))
        b.commit().await()
    }

    /**
     * El administrador elimina la cuenta de un colaborador de su equipo.
     * Se borra su perfil (datos personales y foto); si vuelve a entrar con su cuenta de Google, deberá registrarse desde cero.
     * Sin [borrarHistorial] sus marcajes se conservan en los reportes (registro de asistencia exigido por ley);
     * con [borrarHistorial] también se borran sus marcajes, justificaciones y alertas.
     * El acceso de Google (Firebase Authentication) solo puede borrarlo el propio usuario en el plan gratuito.
     */
    suspend fun eliminarColaboradorPorAdmin(u: Usuario, borrarHistorial: Boolean) {
        val adminId = u.adminId
        val b = db.batch()
        b.set(exColaboradores(adminId).document(u.uid), copiaExColaborador(u, "ELIMINADO_POR_ADMIN"))
        b.delete(rostros.document(u.uid))
        b.delete(usuarios.document(u.uid))
        b.commit().await()
        if (!borrarHistorial) return
        borrarConsulta(marcajes.whereEqualTo("adminId", adminId).whereEqualTo("colaboradorId", u.uid))
        borrarConsulta(justificaciones.whereEqualTo("adminId", adminId).whereEqualTo("colaboradorId", u.uid))
        borrarConsulta(db.collection("alertas").whereEqualTo("adminId", adminId).whereEqualTo("colaboradorId", u.uid))
        borrarConsulta(descuentos.whereEqualTo("adminId", adminId).whereEqualTo("colaboradorId", u.uid))
        borrarConsulta(pagos.whereEqualTo("adminId", adminId).whereEqualTo("colaboradorId", u.uid))
        exColaboradores(adminId).document(u.uid).delete().await()
    }

    /** Borra todo lo que devuelve la consulta, un documento por escritura (las reglas consultan otros documentos y los lotes tienen tope). */
    private suspend fun borrarConsulta(q: com.google.firebase.firestore.Query) {
        while (true) {
            val docs = q.limit(100).get().await().documents
            if (docs.isEmpty()) return
            coroutineScope { docs.map { async { it.reference.delete().await() } }.awaitAll() }
        }
    }
}

/** Marcajes de una empresa en un mes; [delServidor] es false mientras solo se tenga lo guardado en el teléfono. */
data class MarcajesMes(val mes: String, val lista: List<Marcaje>, val delServidor: Boolean)

/** Estado de las lecturas en vivo, para avisar en pantalla. */
enum class AvisoLectura { NINGUNO, SIN_SERVIDOR, FALLO }

/** Estado de la huella facial del colaborador. */
sealed interface EstadoHuella {
    data object Cargando : EstadoHuella
    data object SinRegistro : EstadoHuella
    data object Error : EstadoHuella
    class Registrada(val vector: FloatArray) : EstadoHuella
}
