package com.example.billing

import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.ProductDetails

/**
 * Planos oficiais de monetização do GUTFlow configurados para a Google Play Console.
 */
enum class SubscriptionTier(
    val firestoreKey: String,
    val productId: String,
    val productType: String,
    val displayName: String,
    val shortLabel: String,
    val fallbackPrice: String,
    val billingPeriodLabel: String,
    val badgeText: String?,
    val subtitle: String,
    val isPro: Boolean
) {
    FREE(
        firestoreKey = "free",
        productId = "",
        productType = "",
        displayName = "Plano Gratuito",
        shortLabel = "Gratuito",
        fallbackPrice = "R$ 0",
        billingPeriodLabel = "para sempre",
        badgeText = null,
        subtitle = "Até 10 tarefas ativas e Pomodoro padrão (25m)",
        isPro = false
    ),
    PRO_ANNUAL(
        firestoreKey = "pro_annual",
        productId = BillingProducts.SKU_PRO_ANNUAL,
        productType = BillingClient.ProductType.SUBS,
        displayName = "GUTFlow Pro Anual",
        shortLabel = "Anual",
        fallbackPrice = "R$ 119,90",
        billingPeriodLabel = "/ano (R$ 9,99/mês)",
        badgeText = "MAIS POPULAR • -41%",
        subtitle = "7 dias grátis • Cancele quando quiser no Google Play",
        isPro = true
    ),
    PRO_MONTHLY(
        firestoreKey = "pro_monthly",
        productId = BillingProducts.SKU_PRO_MONTHLY,
        productType = BillingClient.ProductType.SUBS,
        displayName = "GUTFlow Pro Mensal",
        shortLabel = "Mensal",
        fallbackPrice = "R$ 16,90",
        billingPeriodLabel = "/mês",
        badgeText = null,
        subtitle = "Flexibilidade total com renovação mensal",
        isPro = true
    ),
    PRO_LIFETIME(
        firestoreKey = "pro_lifetime",
        productId = BillingProducts.SKU_PRO_LIFETIME,
        productType = BillingClient.ProductType.INAPP,
        displayName = "Passe Vitalício Pro",
        shortLabel = "Vitalício",
        fallbackPrice = "R$ 199,90",
        billingPeriodLabel = "pagamento único",
        badgeText = "SEM MENSALIDADE",
        subtitle = "Pague uma única vez e tenha acesso Pro para sempre",
        isPro = true
    );

    val isSubscription: Boolean
        get() = productType == BillingClient.ProductType.SUBS

    companion object {
        fun fromFirestoreKey(key: String?): SubscriptionTier =
            entries.firstOrNull { it.firestoreKey == key } ?: FREE

        fun fromProductId(productId: String?): SubscriptionTier =
            entries.firstOrNull { it.productId.isNotEmpty() && it.productId == productId } ?: FREE

        val purchasablePlans: List<SubscriptionTier> = listOf(
            PRO_ANNUAL,
            PRO_MONTHLY,
            PRO_LIFETIME
        )
    }
}

object BillingProducts {
    const val SKU_PRO_MONTHLY = "gutflow_pro_monthly"
    const val SKU_PRO_ANNUAL = "gutflow_pro_annual"
    const val SKU_PRO_LIFETIME = "gutflow_pro_lifetime"

    const val FREE_ACTIVE_TASKS_LIMIT = 10
    const val DEFAULT_STREAK_SHIELDS_PRO = 3

    val SUBSCRIPTION_SKUS = listOf(SKU_PRO_MONTHLY, SKU_PRO_ANNUAL)
    val INAPP_SKUS = listOf(SKU_PRO_LIFETIME)
    val ALL_VALID_SKUS = setOf(SKU_PRO_MONTHLY, SKU_PRO_ANNUAL, SKU_PRO_LIFETIME)
}

/**
 * Representa uma oferta exibível no Paywall, combinando o catálogo do app com
 * os preços dinâmicos oficiais retornados pelo Google Play Billing.
 */
data class PlanOffering(
    val tier: SubscriptionTier,
    val formattedPrice: String = tier.fallbackPrice,
    val hasFreeTrial: Boolean = tier == SubscriptionTier.PRO_ANNUAL,
    val isLiveFromPlayStore: Boolean = false,
    val productDetails: ProductDetails? = null
)

data class VerifiedPurchaseRecord(
    val tier: SubscriptionTier,
    val productId: String,
    val orderId: String,
    val purchaseType: String,
    val status: String,
    val acknowledged: Boolean
)
