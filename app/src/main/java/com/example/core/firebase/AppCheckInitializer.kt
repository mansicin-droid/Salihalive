package com.example.core.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val GOOGLE_APP_ID_RES = "google_app_id"

/**
 * APK içinde google-services.json kaynaklarının (google_app_id) derlenmiş olup olmadığını kontrol edip
 * varsayılan FirebaseApp örneğini güvenle başlatır.
 */
fun ensureFirebaseInitialized(context: Context): Boolean {
    val appContext = context.applicationContext ?: context
    if (FirebaseApp.getApps(appContext).isNotEmpty()) {
        return true
    }

    val appIdResId = appContext.resources.getIdentifier(
        GOOGLE_APP_ID_RES,
        "string",
        appContext.packageName
    )
    if (appIdResId == 0) {
        Log.e(
            TAG,
            "Missing google_app_id string resource in ${appContext.packageName}. " +
                "Ensure app/google-services.json was present when building this APK."
        )
        return false
    }

    val initialized = FirebaseApp.initializeApp(appContext)
    if (initialized == null) {
        Log.e(TAG, "FirebaseApp.initializeApp returned null despite google_app_id resource.")
        return false
    }
    return true
}

/**
 * Sadece debug derlemelerinde, bu cihazda DebugAppCheckProviderFactory tarafından üretilen
 * yerel debug token'ını (SharedPreferences'tan) okur; ADB/Logcat olmadan Firebase Console'a
 * eklenebilmesini sağlar. Release derlemelerinde her zaman null döner.
 */
fun getLocalDebugAppCheckToken(context: Context): String? {
    if (!BuildConfig.DEBUG) return null
    return runCatching {
        val appContext = context.applicationContext ?: context
        if (FirebaseApp.getApps(appContext).isEmpty()) return@runCatching null
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = appContext.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        prefs.getString(DEBUG_SECRET_KEY, null)?.takeIf { it.isNotBlank() }
    }.getOrNull()
}

/**
 * APK'nın çalışma zamanındaki gerçek SHA-256 imza parmak izini okur.
 * Release APK'larda reCAPTCHA Enterprise / Firebase App Check 403 hatasını teşhis etmek için kullanılır.
 */
fun getAppSigningSha256(context: Context): String? {
    return runCatching {
        val pm = context.packageManager
        val sig = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(
                context.packageName,
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
            )
            val signingInfo = info.signingInfo ?: return@runCatching null
            if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners.firstOrNull()
            else signingInfo.signingCertificateHistory.firstOrNull()
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(
                context.packageName,
                android.content.pm.PackageManager.GET_SIGNATURES
            )
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()
        } ?: return@runCatching null

        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
        digest.joinToString(":") { byte -> "%02X".format(byte) }
    }.getOrNull()
}

/**
 * HTTP 403 App Check hatalarında derleme türüne göre net, uygulanabilir Türkçe açıklama üretir.
 */
fun buildAppCheckErrorHint(context: Context): String {
    return if (BuildConfig.DEBUG) {
        val token = getLocalDebugAppCheckToken(context)
        if (!token.isNullOrBlank()) {
            "\n\nBu cihazın App Check Debug Token'ı:\n$token\n\nFirebase Console → App Check → Apps → Manage debug tokens bölümüne ekleyip tekrar deneyin."
        } else {
            "\n\nDebug App Check belirteci bulunamadı. Uygulamayı AI Studio önizlemesinden veya yeniden başlatarak açmayı deneyin."
        }
    } else {
        val sha256 = getAppSigningSha256(context)
        val shaLine = sha256?.let { "\n\nBu APK'nın SHA-256 imzası:\n$it" }.orEmpty()
        "\n\nRelease APK'larda App Check (reCAPTCHA Enterprise), APK'nın imza sertifikasının Google Cloud/Firebase'de kayıtlı olmasını ister. " +
            "GitHub'da kalıcı keystore (RELEASE_KEYSTORE_BASE64) tanımlı değilse her derlemede geçici imza üretilir ve 403 hatası alınır.$shaLine"
    }
}

/**
 * Firebase AI Logic (Gemini & Gemini Live) isteklerinin yetkilendirilmesi için
 * App Check sağlayıcısını yapılandırır. MainActivity.onCreate() içinde setContent'ten
 * önce ve launch intent ile çağrılmalıdır.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    val appContext = context.applicationContext ?: context
    try {
        if (!ensureFirebaseInitialized(appContext)) {
            return
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = appContext.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Debug token senkron yazılmalıdır; apply() race condition'a yol açar.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val resId = appContext.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                appContext.packageName
            )
            if (resId != 0) {
                val siteKey = appContext.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
