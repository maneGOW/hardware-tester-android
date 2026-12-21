package com.manegow.hardwaretester.core.billing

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
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.manegow.hardwaretester.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Singleton
class BillingManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val refreshMutex = Mutex()
    private val connectionMutex = Mutex()

    private val _entitlements = MutableStateFlow(UserEntitlements())
    val entitlements: StateFlow<UserEntitlements> = _entitlements.asStateFlow()

    private val _billingMessage = MutableStateFlow<String?>(null)
    val billingMessage: StateFlow<String?> = _billingMessage.asStateFlow()

    private var productDetailsCache: ProductDetails? = null
    private var reconnectJob: Job? = null
    private var reconnectAttempt = 0
    private var isConnecting = false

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

    private val pendingPurchasesParams = PendingPurchasesParams.newBuilder()
        .enableOneTimeProducts()
        .build()

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(pendingPurchasesParams)
        .build()

    fun startConnectionIfNeeded() {
        if (billingClient.isReady) {
            scope.launch { refreshPurchases() }
            return
        }

        scope.launch {
            ensureConnected()
        }
    }

    private suspend fun ensureConnected(): Boolean {
        if (billingClient.isReady) return true

        return connectionMutex.withLock {
            if (billingClient.isReady) return@withLock true
            if (isConnecting) return@withLock false
            isConnecting = true

            val result = suspendCoroutine { continuation ->
                billingClient.startConnection(object : BillingClientStateListener {
                    override fun onBillingSetupFinished(billingResult: BillingResult) {
                        isConnecting = false
                        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                            reconnectAttempt = 0
                            continuation.resume(true)
                        } else {
                            continuation.resume(false)
                        }
                    }

                    override fun onBillingServiceDisconnected() {
                        isConnecting = false
                        scheduleReconnect()
                    }
                })
            }

            if (result) {
                queryRemoveAdsProductDetails(forceRefresh = false)
                refreshPurchases()
            }
            result
        }
    }

    private fun scheduleReconnect() {
        if (reconnectJob?.isActive == true) return
        val delayMs = (1000L shl reconnectAttempt.coerceAtMost(4)).coerceAtMost(16_000L)
        reconnectAttempt++
        reconnectJob = scope.launch {
            delay(delayMs)
            if (!billingClient.isReady) {
                ensureConnected()
            }
        }
    }

    suspend fun queryRemoveAdsProductDetails(forceRefresh: Boolean = false): ProductDetails? {
        if (!forceRefresh) {
            productDetailsCache?.let { return it }
        }
        if (!billingClient.isReady && !ensureConnected()) return null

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
            productDetailsCache = details
        }
        return details
    }

    fun launchRemoveAdsPurchase(activity: Activity) {
        scope.launch {
            if (!ensureConnected()) {
                _billingMessage.value = context.getString(R.string.billing_connecting_play)
                return@launch
            }

            val productDetails = queryRemoveAdsProductDetails(forceRefresh = false)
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

            val launchResult = withContext(Dispatchers.Main.immediate) {
                billingClient.launchBillingFlow(activity, flowParams)
            }

            if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
                _billingMessage.value = launchResult.debugMessage.ifBlank {
                    context.getString(R.string.billing_purchase_failed)
                }
            }
        }
    }

    suspend fun refreshPurchases() {
        if (!billingClient.isReady) return

        refreshMutex.withLock {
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
    }

    private suspend fun handlePurchases(purchases: List<Purchase>) {
        var ownsRemoveAds = false
        var hasPendingRemoveAds = false

        for (purchase in purchases) {
            if (!purchase.products.contains(ProductIds.REMOVE_ADS_LIFETIME)) continue

            when (purchase.purchaseState) {
                Purchase.PurchaseState.PURCHASED -> {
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
                Purchase.PurchaseState.PENDING -> {
                    hasPendingRemoveAds = true
                }
            }
        }

        if (ownsRemoveAds) {
            _entitlements.update { current -> current.copy(adsRemoved = true) }
        } else if (hasPendingRemoveAds) {
            _billingMessage.value = context.getString(R.string.billing_purchase_pending)
        }
    }

    fun clearMessage() {
        _billingMessage.value = null
    }

    fun endConnection() {
        reconnectJob?.cancel()
        reconnectJob = null
        isConnecting = false
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }
}
