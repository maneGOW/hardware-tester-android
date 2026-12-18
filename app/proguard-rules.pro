# Google Mobile Ads SDK
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.ads.** { *; }

# Google Play Billing Library
-keep class com.android.billingclient.api.** { *; }
-keep class com.android.vending.billing.** { *; }

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keepclassmembers class * {
@kotlinx.serialization.Serializable <fields>;
}

# Modelos y componentes de negocio
-keep class com.manegow.hardwaretester.core.model.** { *; }
-keep class com.manegow.hardwaretester.core.billing.** { *; }
-keep class com.manegow.hardwaretester.core.ads.** { *; }

# WorkManager (traído por Google Mobile Ads) y Room
-keep class androidx.work.** { *; }
-keep class * extends androidx.work.Worker
-keep class * extends androidx.work.ListenableWorker
-keep class androidx.room.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.work.**
-dontwarn androidx.room.**
