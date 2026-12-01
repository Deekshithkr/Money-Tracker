package com.moneytracker.app.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

object BiometricAuthHelper {
    private const val PREFS_NAME = "money_tracker_security_prefs"
    private const val KEY_LOCK_ENABLED = "thumb_lock_enabled"
    private const val KEY_LOCK_ON_BACKGROUND = "lock_on_background"
    private const val KEY_MASK_BALANCES = "mask_balances_enabled"
    private const val KEY_CUSTOM_PIN = "custom_backup_pin"

    fun isAppLockEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_LOCK_ENABLED, true)
    }

    fun setAppLockEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LOCK_ENABLED, enabled)
            .apply()
    }

    fun isMaskBalancesEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_MASK_BALANCES, true)
    }

    fun setMaskBalancesEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_MASK_BALANCES, enabled)
            .apply()
    }

    fun isLockOnBackgroundEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_LOCK_ON_BACKGROUND, true)
    }

    fun setLockOnBackgroundEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LOCK_ON_BACKGROUND, enabled)
            .apply()
    }

    fun getCustomPin(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_PIN, null)
            ?.takeIf { it.length == 4 }
    }

    fun setCustomPin(context: Context, pin: String?) {
        val edit = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        if (pin.isNullOrBlank()) {
            edit.remove(KEY_CUSTOM_PIN)
        } else {
            edit.putString(KEY_CUSTOM_PIN, pin.take(4))
        }
        edit.apply()
    }

    fun isDeviceBiometricOrLockAvailable(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = context.getSystemService(Context.BIOMETRIC_SERVICE) as? BiometricManager
            if (bm != null) {
                val res = bm.canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                if (res == BiometricManager.BIOMETRIC_SUCCESS) return true
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val bm = context.getSystemService(Context.BIOMETRIC_SERVICE) as? BiometricManager
            if (bm != null && bm.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS) {
                return true
            }
        }
        return km?.isDeviceSecure == true
    }

    fun authenticate(
        activity: Activity,
        onSuccess: () -> Unit,
        onFallbackCredentialNeeded: (Intent) -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val km = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = activity.getSystemService(Context.BIOMETRIC_SERVICE) as? BiometricManager
            val canAuth = bm?.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            ) ?: BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE

            if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
                onError("No fingerprint or device screen lock is set up on this device.")
                return
            }

            try {
                val prompt = BiometricPrompt.Builder(activity)
                    .setTitle("Unlock MoneyTracker")
                    .setSubtitle("Verify your thumbprint or device lock to view finances")
                    .setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                    .build()

                val cancellationSignal = CancellationSignal()
                prompt.authenticate(
                    cancellationSignal,
                    executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                            onSuccess()
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                            if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                                errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                            ) {
                                onError(errString?.toString() ?: "Authentication error")
                            } else {
                                onError("Authentication canceled. Tap below to unlock.")
                            }
                        }

                        override fun onAuthenticationFailed() {
                            // Biometric prompt keeps open for retry
                        }
                    }
                )
            } catch (e: Exception) {
                onError(e.message ?: "Biometric prompt unavailable")
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val bm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                activity.getSystemService(Context.BIOMETRIC_SERVICE) as? BiometricManager
            } else null

            val canBiometric = bm == null || bm.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
            if (canBiometric) {
                try {
                    val prompt = BiometricPrompt.Builder(activity)
                        .setTitle("Unlock MoneyTracker")
                        .setSubtitle("Verify your thumbprint to continue")
                        .setNegativeButton(
                            if (km?.isDeviceSecure == true) "Use Device PIN" else "Cancel",
                            executor
                        ) { _, _ ->
                            if (km?.isDeviceSecure == true) {
                                @Suppress("DEPRECATION")
                                val intent = km.createConfirmDeviceCredentialIntent(
                                    "Unlock MoneyTracker",
                                    "Confirm device PIN, pattern, or password"
                                )
                                if (intent != null) {
                                    onFallbackCredentialNeeded(intent)
                                } else {
                                    onError("Authentication canceled")
                                }
                            } else {
                                onError("Authentication canceled")
                            }
                        }
                        .build()

                    val cancellationSignal = CancellationSignal()
                    prompt.authenticate(
                        cancellationSignal,
                        executor,
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                                onSuccess()
                            }

                            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                                onError(errString?.toString() ?: "Authentication failed")
                            }
                        }
                    )
                } catch (e: Exception) {
                    launchDeviceCredentialFallback(km, onFallbackCredentialNeeded, onError)
                }
            } else {
                launchDeviceCredentialFallback(km, onFallbackCredentialNeeded, onError)
            }
        } else {
            launchDeviceCredentialFallback(km, onFallbackCredentialNeeded, onError)
        }
    }

    @Suppress("DEPRECATION")
    private fun launchDeviceCredentialFallback(
        km: KeyguardManager?,
        onFallbackCredentialNeeded: (Intent) -> Unit,
        onError: (String) -> Unit
    ) {
        if (km?.isDeviceSecure == true) {
            val intent = km.createConfirmDeviceCredentialIntent(
                "Unlock MoneyTracker",
                "Verify screen lock to open MoneyTracker"
            )
            if (intent != null) {
                onFallbackCredentialNeeded(intent)
                return
            }
        }
        onError("No fingerprint or device lock configured.")
    }
}
