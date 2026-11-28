package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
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
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BillingConnectionState {
    IDLE,
    CONNECTING,
    CONNECTED,
    UNAVAILABLE
}

data class BillingUiState(
    val connectionState: BillingConnectionState = BillingConnectionState.IDLE,
    val offerings: List<PlanOffering> = SubscriptionTier.purchasablePlans.map { PlanOffering(it) },
    val activeTier: SubscriptionTier = SubscriptionTier.FREE,
    val isStoreCatalogLoaded: Boolean = false,
    val isProcessingPurchase: Boolean = false,
    val isRestoring: Boolean = false,
    val pendingPurchaseMessage: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val isPro: Boolean
        get() = activeTier.isPro
}

/**
 * Gerenciador oficial do Google Play Billing Library (v8) para assinaturas (SUBS)
 * e passe vitalício (INAPP) do GUTFlow Pro.
 */
class BillingManager(
    context: Context,
    private val onEntitlementUpdated: suspend (VerifiedPurchaseRecord) -> Unit
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _uiState = MutableStateFlow(BillingUiState())
    val uiState: StateFlow<BillingUiState> = _uiState.asStateFlow()

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        handlePurchasesUpdated(billingResult, purchases)
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            scope.launch {
                refreshCatalogAndPurchases()
            }
            return
        }

        _uiState.update { it.copy(connectionState = BillingConnectionState.CONNECTING) }

        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    _uiState.update {
                        it.copy(
                            connectionState = BillingConnectionState.CONNECTED,
                            errorMessage = null
                        )
                    }
                    scope.launch {
                        refreshCatalogAndPurchases()
                    }
                } else {
                    Log.w(TAG, "Play Billing setup unavailable: code=${billingResult.responseCode}")
                    _uiState.update {
                        it.copy(
                            connectionState = BillingConnectionState.UNAVAILABLE,
                            isStoreCatalogLoaded = false
                        )
                    }
                }
            }

            override fun onBillingServiceDisconnected() {
                // Automatic service reconnection is enabled; update connection state for UI awareness.
                _uiState.update { it.copy(connectionState = BillingConnectionState.IDLE) }
            }
        })
    }

    suspend fun refreshCatalogAndPurchases() {
        queryAllProductDetails()
        queryActivePurchases(userInitiated = false)
    }

    private suspend fun queryAllProductDetails() {
        val loadedDetails = mutableMapOf<String, ProductDetails>()

        // 1. Query Subscriptions (Mensal e Anual)
        val subsParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                BillingProducts.SUBSCRIPTION_SKUS.map { sku ->
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(sku)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                }
            )
            .build()

        val subsResult = billingClient.queryProductDetails(subsParams)
        if (subsResult.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            subsResult.productDetailsList?.forEach { details ->
                loadedDetails[details.productId] = details
            }
        }

        // 2. Query One-Time In-App Products (Vitalício)
        val inAppParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                BillingProducts.INAPP_SKUS.map { sku ->
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(sku)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                }
            )
            .build()

        val inAppResult = billingClient.queryProductDetails(inAppParams)
        if (inAppResult.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            inAppResult.productDetailsList?.forEach { details ->
                loadedDetails[details.productId] = details
            }
        }

        val updatedOfferings = SubscriptionTier.purchasablePlans.map { tier ->
            val details = loadedDetails[tier.productId]
            if (details != null) {
                val livePrice = extractFormattedPrice(tier, details) ?: tier.fallbackPrice
                val hasFreeTrial = tier.isSubscription && (details.subscriptionOfferDetails
                    ?.firstOrNull()
                    ?.pricingPhases
                    ?.pricingPhaseList
                    ?.any { it.priceAmountMicros == 0L } == true)

                PlanOffering(
                    tier = tier,
                    formattedPrice = livePrice,
                    hasFreeTrial = hasFreeTrial,
                    isLiveFromPlayStore = true,
                    productDetails = details
                )
            } else {
                PlanOffering(tier = tier)
            }
        }

        _uiState.update {
            it.copy(
                offerings = updatedOfferings,
                isStoreCatalogLoaded = loadedDetails.isNotEmpty()
            )
        }
    }

    private fun extractFormattedPrice(tier: SubscriptionTier, details: ProductDetails): String? {
        return if (tier.isSubscription) {
            details.subscriptionOfferDetails
                ?.firstOrNull()
                ?.pricingPhases
                ?.pricingPhaseList
                ?.lastOrNull()
                ?.formattedPrice
        } else {
            details.oneTimePurchaseOfferDetails?.formattedPrice
        }
    }

    fun launchPurchaseFlow(activity: Activity, tier: SubscriptionTier) {
        if (!tier.isPro) return

        val offering = _uiState.value.offerings.firstOrNull { it.tier == tier }
        val productDetails = offering?.productDetails

        if (productDetails == null) {
            // Re-try querying Play Store products and guide setup if not published in Play Console yet.
            scope.launch {
                _uiState.update { it.copy(isProcessingPurchase = true, errorMessage = null, statusMessage = null) }
                if (billingClient.isReady) {
                    queryAllProductDetails()
                }
                val refreshedDetails = _uiState.value.offerings.firstOrNull { it.tier == tier }?.productDetails
                if (refreshedDetails != null) {
                    launchBillingFlowInternal(activity, tier, refreshedDetails)
                } else {
                    _uiState.update {
                        it.copy(
                            isProcessingPurchase = false,
                            errorMessage = "Produto '${tier.productId}' ainda não está ativo na Google Play Console. Publique o app em Teste Fechado e cadastre os IDs de produto para ativar cobranças reais."
                        )
                    }
                }
            }
            return
        }

        launchBillingFlowInternal(activity, tier, productDetails)
    }

    private fun launchBillingFlowInternal(
        activity: Activity,
        tier: SubscriptionTier,
        productDetails: ProductDetails
    ) {
        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(productDetails)

        if (tier.isSubscription) {
            val offerToken = productDetails.subscriptionOfferDetails?.firstOrNull()?.offerToken
            if (offerToken.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        isProcessingPurchase = false,
                        errorMessage = "Nenhuma oferta de assinatura ativa encontrada para ${tier.displayName}."
                    )
                }
                return
            }
            productParamsBuilder.setOfferToken(offerToken)
        }

        val billingFlowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()

        _uiState.update { it.copy(isProcessingPurchase = true, errorMessage = null, statusMessage = null) }

        val result = billingClient.launchBillingFlow(activity, billingFlowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _uiState.update {
                it.copy(
                    isProcessingPurchase = false,
                    errorMessage = "Não foi possível abrir o pagamento do Google Play (código ${result.responseCode})."
                )
            }
        }
    }

    fun restorePurchases() {
        scope.launch {
            _uiState.update { it.copy(isRestoring = true, errorMessage = null, statusMessage = null) }
            if (!billingClient.isReady) {
                startConnection()
                _uiState.update {
                    it.copy(
                        isRestoring = false,
                        statusMessage = "Conectando ao Google Play para verificar suas compras..."
                    )
                }
                return@launch
            }
            queryActivePurchases(userInitiated = true)
        }
    }

    private suspend fun queryActivePurchases(userInitiated: Boolean) {
        val subsPurchases = billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )
        val inAppPurchases = billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        )

        val allPurchases = buildList {
            if (subsPurchases.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                addAll(subsPurchases.purchasesList)
            }
            if (inAppPurchases.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                addAll(inAppPurchases.purchasesList)
            }
        }

        val validActivePurchases = allPurchases.filter { purchase ->
            purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
                purchase.products.any { it in BillingProducts.ALL_VALID_SKUS }
        }

        if (validActivePurchases.isNotEmpty()) {
            var highestTier = SubscriptionTier.FREE
            for (purchase in validActivePurchases) {
                val tier = resolveTierFromPurchase(purchase)
                processVerifiedPurchase(purchase, tier)
                if (tierPriority(tier) > tierPriority(highestTier)) {
                    highestTier = tier
                }
            }
            _uiState.update {
                it.copy(
                    activeTier = highestTier,
                    isRestoring = false,
                    isProcessingPurchase = false,
                    pendingPurchaseMessage = null,
                    statusMessage = if (userInitiated) "Assinatura ${highestTier.displayName} restaurada com sucesso!" else it.statusMessage
                )
            }
        } else {
            val hasPending = allPurchases.any { it.purchaseState == Purchase.PurchaseState.PENDING }
            _uiState.update {
                it.copy(
                    isRestoring = false,
                    isProcessingPurchase = false,
                    pendingPurchaseMessage = if (hasPending) {
                        "Pagamento pendente de confirmação pelo Google Play. O acesso Pro será liberado automaticamente."
                    } else null,
                    statusMessage = if (userInitiated) {
                        "Nenhuma assinatura ativa encontrada nesta Conta Google."
                    } else it.statusMessage
                )
            }
        }
    }

    private fun handlePurchasesUpdated(billingResult: BillingResult, purchases: List<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (purchases.isNullOrEmpty()) {
                    _uiState.update { it.copy(isProcessingPurchase = false) }
                    return
                }
                scope.launch {
                    for (purchase in purchases) {
                        val tier = resolveTierFromPurchase(purchase)
                        if (!tier.isPro) continue

                        when (purchase.purchaseState) {
                            Purchase.PurchaseState.PURCHASED -> {
                                processVerifiedPurchase(purchase, tier)
                                _uiState.update {
                                    it.copy(
                                        activeTier = tier,
                                        isProcessingPurchase = false,
                                        pendingPurchaseMessage = null,
                                        errorMessage = null,
                                        statusMessage = "Bem-vindo ao ${tier.displayName}! Todos os recursos foram desbloqueados."
                                    )
                                }
                            }
                            Purchase.PurchaseState.PENDING -> {
                                _uiState.update {
                                    it.copy(
                                        isProcessingPurchase = false,
                                        pendingPurchaseMessage = "Pagamento pendente (Pix/Boleto). Assim que o Google Play confirmar, seu plano Pro será ativado."
                                    )
                                }
                            }
                            else -> {
                                _uiState.update { it.copy(isProcessingPurchase = false) }
                            }
                        }
                    }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _uiState.update {
                    it.copy(
                        isProcessingPurchase = false,
                        statusMessage = "Compra cancelada."
                    )
                }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                scope.launch {
                    queryActivePurchases(userInitiated = true)
                }
            }
            else -> {
                Log.w(TAG, "Purchase update failed: code=${billingResult.responseCode}")
                _uiState.update {
                    it.copy(
                        isProcessingPurchase = false,
                        errorMessage = "Erro no Google Play Billing (código ${billingResult.responseCode}). Tente novamente."
                    )
                }
            }
        }
    }

    private suspend fun processVerifiedPurchase(purchase: Purchase, tier: SubscriptionTier) {
        var acknowledged = purchase.isAcknowledged
        if (!acknowledged) {
            val ackParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            val ackResult = billingClient.acknowledgePurchase(ackParams)
            acknowledged = ackResult.responseCode == BillingClient.BillingResponseCode.OK
        }

        val record = VerifiedPurchaseRecord(
            tier = tier,
            productId = tier.productId,
            orderId = purchase.orderId.orEmpty().take(128),
            purchaseType = if (tier.isSubscription) "subs" else "inapp",
            status = if (acknowledged) "acknowledged" else "purchased",
            acknowledged = acknowledged
        )

        try {
            onEntitlementUpdated(record)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync verified purchase to Firestore: ${e.message}")
        }
    }

    fun applyCloudEntitlement(tier: SubscriptionTier) {
        if (tierPriority(tier) > tierPriority(_uiState.value.activeTier)) {
            _uiState.update { it.copy(activeTier = tier) }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private fun resolveTierFromPurchase(purchase: Purchase): SubscriptionTier {
        val matchedSku = purchase.products.firstOrNull { it in BillingProducts.ALL_VALID_SKUS }
        return SubscriptionTier.fromProductId(matchedSku)
    }

    private fun tierPriority(tier: SubscriptionTier): Int = when (tier) {
        SubscriptionTier.FREE -> 0
        SubscriptionTier.PRO_MONTHLY -> 1
        SubscriptionTier.PRO_ANNUAL -> 2
        SubscriptionTier.PRO_LIFETIME -> 3
    }

    fun destroy() {
        scope.cancel()
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }

    companion object {
        private const val TAG = "GUTFlowBilling"
    }
}
