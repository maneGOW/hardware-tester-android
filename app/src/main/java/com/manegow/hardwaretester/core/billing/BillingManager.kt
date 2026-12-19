package com.manegow.hardwaretester.core.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.manegow.hardwaretester.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BillingManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _entitlements = MutableStateFlow(UserEntitlements())
    val entitlements: StateFlow<UserEntitlements> = _entitlements.asStateFlow()

    private val _billingMessage = MutableStateFlow<String?>(null)
    val billingMessage: StateFlow<String?> = _billingMessage.asStateFlow()

    private val productDetailsCache = mutableMapOf<String, ProductDetails>()

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                scope.launch {
                    handlePurchases(purchases.orEmpty())
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _billingMessage.value = context.getString(R.string.billing_purchase_canceled)
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                scope.launch {
                    refreshPurchases()
                }
            }
            else -> {
                _billingMessage.value = billingResult.debugMessage.ifBlank {
                    context.getString(R.string.billing_purchase_failed)
                }
            }
        }
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases()
        .build()

    fun startConnectionIfNeeded() {
        if (billingClient.isReady) {
            scope.launch { refreshPurchases() }
            return
        }

        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    scope.launch {
                        queryRemoveAdsProductDetails()
                        refreshPurchases()
                    }
                }
            }

            override fun onBillingServiceDisconnected() {
            }
        })
    }

    suspend fun queryRemoveAdsProductDetails(): ProductDetails? {
        productDetailsCache[ProductIds.REMOVE_ADS_LIFETIME]?.let { return it }
        if (!billingClient.isReady) return null

        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(ProductIds.REMOVE_ADS_LIFETIME)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )
            )
            .build()

        val result = withContext(Dispatchers.IO) {
            billingClient.queryProductDetails(params)
        }

        val details = result.productDetailsList
            ?.firstOrNull { it.productId == ProductIds.REMOVE_ADS_LIFETIME }

        if (details != null) {
            productDetailsCache[ProductIds.REMOVE_ADS_LIFETIME] = details
        }
        return details
    }

    fun launchRemoveAdsPurchase(activity: Activity) {
        scope.launch {
            if (!billingClient.isReady) {
                startConnectionIfNeeded()
                _billingMessage.value = context.getString(R.string.billing_connecting_play)
                return@launch
            }

            val productDetails = queryRemoveAdsProductDetails()
            if (productDetails == null) {
                _billingMessage.value = context.getString(R.string.billing_product_unavailable)
                return@launch
            }

            val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(productDetails)
                .build()

            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(productParams))
                .build()

            billingClient.launchBillingFlow(activity, flowParams)
        }
    }

    suspend fun refreshPurchases() {
        if (!billingClient.isReady) return

        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        val result = withContext(Dispatchers.IO) {
            billingClient.queryPurchasesAsync(params)
        }

        if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            handlePurchases(result.purchasesList)
        }
    }

    private suspend fun handlePurchases(purchases: List<Purchase>) {
        var ownsRemoveAds = false

        for (purchase in purchases) {
            val hasRemoveAdsProduct = purchase.products.contains(ProductIds.REMOVE_ADS_LIFETIME)
            if (!hasRemoveAdsProduct) continue

            if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                if (!purchase.isAcknowledged) {
                    val ackParams = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    val ackResult = withContext(Dispatchers.IO) {
                        billingClient.acknowledgePurchase(ackParams)
                    }
                    if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        ownsRemoveAds = true
                    }
                } else {
                    ownsRemoveAds = true
                }
            }
        }

        if (ownsRemoveAds) {
            _entitlements.update { current ->
                current.copy(adsRemoved = true)
            }
        }
    }

    fun clearMessage() {
        _billingMessage.value = null
    }

    fun endConnection() {
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }
}
