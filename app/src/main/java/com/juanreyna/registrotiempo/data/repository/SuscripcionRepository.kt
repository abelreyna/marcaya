package com.juanreyna.registrotiempo.data.repository

import com.juanreyna.registrotiempo.util.tr

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** Un periodo de la suscripción Premium tal como lo vende Google Play (precio ya formateado en la moneda del usuario). */
data class PlanPremium(
    val basePlanId: String, val nombre: String, val precio: String, val meses: Int, val offerToken: String,
    /** Oferta de bienvenida de Google Play (p. ej. "S/ 14.90" el primer mes); null si no hay o no aplica a esta cuenta. */
    val precioIntro: String? = null,
    /** Cuántos periodos dura el precio de bienvenida (1 = primer mes/periodo). */
    val ciclosIntro: Int = 0
)

sealed interface EstadoCompra {
    data object Inactivo : EstadoCompra
    data object Procesando : EstadoCompra
    data object Exito : EstadoCompra
    data class Error(val mensaje: String) : EstadoCompra
}

/**
 * Suscripción Premium con Google Play Billing (mensual, trimestral, semestral y anual).
 * Sin servidor (plan Spark): la app del administrador comprueba en Google Play que la suscripción sigue activa
 * y renueva `empresas/{adminId}.premiumHasta` por 3 días; las reglas no permiten fijarla más allá de 4 días.
 * Si cancela en Google Play, deja de renovarse y el Premium vence solo.
 */
@Singleton
class SuscripcionRepository @Inject constructor(@ApplicationContext context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val db by lazy { FirebaseFirestore.getInstance() }
    private var adminActual: String? = null

    private val _planes = MutableStateFlow<List<PlanPremium>>(emptyList())
    val planes: StateFlow<List<PlanPremium>> = _planes
    private val _compra = MutableStateFlow<EstadoCompra>(EstadoCompra.Inactivo)
    val compra: StateFlow<EstadoCompra> = _compra
    private var detalles: ProductDetails? = null

    private val alActualizar = PurchasesUpdatedListener { r, compras ->
        when (r.responseCode) {
            BillingClient.BillingResponseCode.OK -> scope.launch { procesar(compras.orEmpty()) }
            BillingClient.BillingResponseCode.USER_CANCELED -> _compra.value = EstadoCompra.Inactivo
            else -> _compra.value = EstadoCompra.Error(r.debugMessage.ifBlank { tr("No se completó el pago (código {0})", r.responseCode) })
        }
    }

    private val cliente: BillingClient = BillingClient.newBuilder(context)
        .setListener(alActualizar)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    private suspend fun conectar(): Boolean {
        if (cliente.isReady) return true
        return suspendCancellableCoroutine { c ->
            cliente.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(r: BillingResult) { if (c.isActive) c.resume(r.responseCode == BillingClient.BillingResponseCode.OK) }
                override fun onBillingServiceDisconnected() { if (c.isActive) c.resume(false) }
            })
        }
    }

    /** Carga los periodos y precios publicados en Google Play. */
    suspend fun cargarPlanes() {
        if (!conectar()) return
        val params = QueryProductDetailsParams.newBuilder().setProductList(listOf(
            QueryProductDetailsParams.Product.newBuilder().setProductId(PRODUCTO).setProductType(BillingClient.ProductType.SUBS).build()
        )).build()
        val d = suspendCancellableCoroutine<ProductDetails?> { c ->
            cliente.queryProductDetailsAsync(params) { _, res -> if (c.isActive) c.resume(res.productDetailsList.firstOrNull()) }
        } ?: return
        detalles = d
        val ofertas = d.subscriptionOfferDetails.orEmpty()
        _planes.value = ofertas
            .filter { it.offerId == null } // planes base
            .mapNotNull { base ->
                val info = PERIODOS[base.basePlanId] ?: return@mapNotNull null
                val fase = base.pricingPhases.pricingPhaseList.lastOrNull() ?: return@mapNotNull null
                // Oferta de bienvenida configurada en Play Console: primera fase más barata pero no gratis.
                // Google Play solo la devuelve si esta cuenta es elegible (nunca se suscribió).
                val intro = ofertas.filter { it.basePlanId == base.basePlanId && it.offerId != null }
                    .mapNotNull { o ->
                        val f = o.pricingPhases.pricingPhaseList
                        val primera = f.firstOrNull() ?: return@mapNotNull null
                        if (f.size < 2 || primera.priceAmountMicros <= 0 || primera.priceAmountMicros >= fase.priceAmountMicros) null
                        else Triple(o, primera, primera.priceAmountMicros)
                    }
                    .minByOrNull { it.third }
                if (intro != null) PlanPremium(
                    base.basePlanId, info.first, fase.formattedPrice, info.second, intro.first.offerToken,
                    precioIntro = intro.second.formattedPrice, ciclosIntro = intro.second.billingCycleCount.coerceAtLeast(1)
                ) else PlanPremium(base.basePlanId, info.first, fase.formattedPrice, info.second, base.offerToken)
            }
            .sortedBy { it.meses }
    }

    /** Abre la hoja de pago de Google Play para el plan elegido. */
    fun comprar(activity: Activity, adminId: String, plan: PlanPremium) {
        val d = detalles ?: run { _compra.value = EstadoCompra.Error(tr("Los planes aún no están disponibles")); return }
        adminActual = adminId
        _compra.value = EstadoCompra.Procesando
        val flujo = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(
                BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).setOfferToken(plan.offerToken).build()
            ))
            .setObfuscatedAccountId(adminId)
            .build()
        val r = cliente.launchBillingFlow(activity, flujo)
        if (r.responseCode != BillingClient.BillingResponseCode.OK) _compra.value = EstadoCompra.Error(tr("No se pudo abrir el pago (código {0})", r.responseCode))
    }

    /**
     * Comprueba en Google Play si la empresa tiene la suscripción activa y, si es así, renueva su vigencia.
     * Se llama al abrir el panel del administrador y la pantalla Premium.
     */
    suspend fun verificar(adminId: String) {
        adminActual = adminId
        if (!conectar()) return
        val compras = suspendCancellableCoroutine { c ->
            cliente.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()) { _, lista ->
                if (c.isActive) c.resume(lista)
            }
        }
        procesar(compras, silencioso = true)
    }

    private suspend fun procesar(compras: List<Purchase>, silencioso: Boolean = false) {
        val adminId = adminActual ?: return
        val activa = compras.firstOrNull {
            PRODUCTO in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED &&
                (it.accountIdentifiers?.obfuscatedAccountId ?: adminId) == adminId
        }
        if (activa == null) {
            if (!silencioso) _compra.value = if (compras.any { it.purchaseState == Purchase.PurchaseState.PENDING })
                EstadoCompra.Error(tr("Pago pendiente: se activará cuando Google Play lo confirme")) else EstadoCompra.Inactivo
            return
        }
        runCatching {
            if (!activa.isAcknowledged) {
                suspendCancellableCoroutine { c ->
                    cliente.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(activa.purchaseToken).build()) { if (c.isActive) c.resume(Unit) }
                }
            }
            db.collection("empresas").document(adminId).update(mapOf(
                "premiumHasta" to Timestamp(Date(System.currentTimeMillis() + RENOVACION_MS)),
                "suscripcion" to mapOf(
                    "producto" to PRODUCTO,
                    "token" to activa.purchaseToken,
                    "pedido" to (activa.orderId ?: ""),
                    "renovacionAutomatica" to activa.isAutoRenewing,
                    "verificado" to FieldValue.serverTimestamp()
                )
            )).await()
        }.onSuccess { if (!silencioso) _compra.value = EstadoCompra.Exito }
            .onFailure { if (!silencioso) _compra.value = EstadoCompra.Error(tr("Pago recibido, pero no se pudo activar: {0}", it.message)) }
    }

    fun limpiarEstado() { _compra.value = EstadoCompra.Inactivo }

    companion object {
        /** Id de la suscripción en Play Console y de sus planes base. */
        const val PRODUCTO = "marcaya_premium"
        private const val RENOVACION_MS = 3L * 24 * 60 * 60 * 1000
        val PERIODOS = mapOf(
            "mensual" to (tr("Mensual") to 1),
            "trimestral" to (tr("Trimestral") to 3),
            "semestral" to (tr("Semestral") to 6),
            "anual" to (tr("Anual") to 12)
        )
    }
}
