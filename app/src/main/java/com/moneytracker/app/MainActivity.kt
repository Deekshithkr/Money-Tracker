package com.moneytracker.app

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.moneytracker.app.notification.RecurringReminderWorker
import com.moneytracker.app.security.BiometricAuthHelper
import com.moneytracker.app.sync.GoogleAuthDriveHelper
import com.moneytracker.app.ui.MainScreen
import com.moneytracker.app.ui.MainViewModel
import com.moneytracker.app.ui.screens.AppLockScreen
import com.moneytracker.app.ui.theme.MoneyTrackerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels {
        MainViewModel.Factory((application as MoneyTrackerApp).repository)
    }

    private var isUnlocked by mutableStateOf(false)
    private var lockErrorMessage by mutableStateOf<String?>(null)
    private var suppressNextBackgroundLock = false
    private var hasPromptedOnLaunch = false

    private val requestNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Permission result handled
    }

    private val deviceCredentialLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            isUnlocked = true
            lockErrorMessage = null
        } else {
            lockErrorMessage = "Authentication canceled. Tap below to unlock."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val lockEnabled = BiometricAuthHelper.isAppLockEnabled(this)
        isUnlocked = !lockEnabled

        // Request Notification permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                suppressNextBackgroundLock = true
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Schedule recurring payment reminders (1 day before) in background
        RecurringReminderWorker.schedule(applicationContext)

        // Load cached Google user profile asynchronously off main thread
        lifecycleScope.launch(Dispatchers.IO) {
            val profile = GoogleAuthDriveHelper.getUserProfile(applicationContext)
            if (profile.isSignedIn) {
                mainViewModel.setUserProfile(profile)
            }
        }

        setContent {
            MoneyTrackerTheme(darkTheme = true) {
                if (isUnlocked) {
                    MainScreen(
                        viewModel = mainViewModel,
                        onBeforeExternalActivity = {
                            suppressNextBackgroundLock = true
                        }
                    )
                } else {
                    val hasBiometric = BiometricAuthHelper.isDeviceBiometricOrLockAvailable(this)
                    val customPin = BiometricAuthHelper.getCustomPin(this)
                    AppLockScreen(
                        errorMessage = lockErrorMessage,
                        hasCustomPin = customPin != null,
                        isBiometricAvailable = hasBiometric,
                        onUnlockWithBiometric = { triggerBiometricPrompt() },
                        onVerifyCustomPin = { enteredPin ->
                            val saved = BiometricAuthHelper.getCustomPin(this)
                            if (saved != null && enteredPin == saved) {
                                isUnlocked = true
                                lockErrorMessage = null
                                true
                            } else {
                                false
                            }
                        },
                        onUnlockWithoutBiometricAvailable = {
                            isUnlocked = true
                            lockErrorMessage = null
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isUnlocked && !hasPromptedOnLaunch && BiometricAuthHelper.isAppLockEnabled(this)) {
            hasPromptedOnLaunch = true
            if (BiometricAuthHelper.isDeviceBiometricOrLockAvailable(this)) {
                triggerBiometricPrompt()
            }
        }
        suppressNextBackgroundLock = false
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations &&
            !suppressNextBackgroundLock &&
            BiometricAuthHelper.isAppLockEnabled(this) &&
            BiometricAuthHelper.isLockOnBackgroundEnabled(this)
        ) {
            isUnlocked = false
            hasPromptedOnLaunch = false
            lockErrorMessage = null
        }
    }

    private fun triggerBiometricPrompt() {
        lockErrorMessage = null
        suppressNextBackgroundLock = true
        BiometricAuthHelper.authenticate(
            activity = this,
            onSuccess = {
                isUnlocked = true
                lockErrorMessage = null
                suppressNextBackgroundLock = false
            },
            onFallbackCredentialNeeded = { intent ->
                suppressNextBackgroundLock = true
                deviceCredentialLauncher.launch(intent)
            },
            onError = { msg ->
                lockErrorMessage = msg
                suppressNextBackgroundLock = false
            }
        )
    }
}
