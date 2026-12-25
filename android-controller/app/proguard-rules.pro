# This file previously did not exist at all, even though build.gradle.kts
# already referenced it via proguardFiles(...) with isMinifyEnabled = true —
# that reference alone would fail assembleRelease outright (missing file).
# Beyond just existing, a release build with R8 minification/obfuscation
# turned on but no library-specific keep rules tends to compile fine and
# then break at RUNTIME in ways debug builds never show, because debug
# builds skip minification entirely. The rules below cover every
# reflection-sensitive dependency this app actually uses.

# ─── kotlinx.serialization ───────────────────────────────────────────────────
# @Serializable data classes — Protocol.kt's wire messages (InputMessage,
# PairMessage, RumbleMessage, BatteryMessage, etc.) AND PreferencesRepository's
# RecentHost (persisted to DataStore as JSON) — are (de)serialized via
# reflection over their generated .serializer() companions. Without these
# rules, R8 can strip or rename the generated serializer classes/fields, and
# (de)serialization would either fail silently (wrapped in runCatching in
# most call sites) or produce field names the PC's C# side — or a future
# app launch reading back its own saved RecentHost list — can't read. A
# "the app works but nothing actually happens over the wire / saved recents
# vanish" class of bug that's easy to miss testing only a debug build.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keep,includedescriptorclasses class com.wifigamepad.controller.network.**$$serializer { *; }
-keep,includedescriptorclasses class com.wifigamepad.controller.data.**$$serializer { *; }
-keepclassmembers class com.wifigamepad.controller.network.** {
    *** Companion;
}
-keepclassmembers class com.wifigamepad.controller.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.wifigamepad.controller.network.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.wifigamepad.controller.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ─── Hilt / Dagger ────────────────────────────────────────────────────────────
# The Hilt Gradle plugin (already applied via libs.plugins.hilt) generates
# most of its own consumer ProGuard rules automatically, so this is mostly a
# defensive backstop. Kept explicitly for @HiltAndroidApp (PlayLinkApplication),
# @AndroidEntryPoint (MainActivity), and @HiltViewModel (every ViewModel in
# ui/*/), since these annotations' generated companions are referenced by
# name/reflection at app startup and DI-graph construction time.
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class * extends dagger.hilt.android.lifecycle.HiltViewModel
-keepclasseswithmembers class * {
    @dagger.hilt.android.AndroidEntryPoint <methods>;
}
-keep @dagger.hilt.android.HiltAndroidApp class * { *; }

# ─── ML Kit barcode scanning ──────────────────────────────────────────────────
# ML Kit loads its model-handling classes reflectively; Google ships a
# consumer-proguard-rules.txt inside the barcode-scanning AAR itself which
# Gradle picks up automatically, but this keep is a defensive backstop for
# the public API surface this app directly calls (QrScannerView).
-keep class com.google.mlkit.vision.barcode.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_barcode.** { *; }

# ─── OkHttp / WebSocket ───────────────────────────────────────────────────────
# OkHttp ships its own consumer rules too, but WebSocketListener callback
# methods (onOpen/onMessage/onClosed/onFailure in GamepadWebSocketClient) are
# invoked by OkHttp via an anonymous object, which R8 can otherwise treat as
# unused/dead code since nothing in our own code calls them directly.
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# ─── General Compose / Kotlin coroutines (standard safe defaults) ─────────────
-keepattributes Signature, Exceptions, *Annotation*, SourceFile, LineNumberTable
-keepclassmembers class kotlin.Metadata {
    public <methods>;
}
-dontwarn kotlinx.coroutines.**
