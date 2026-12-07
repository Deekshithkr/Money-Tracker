package com.moneytracker.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.moneytracker.app.notification.BudgetAlertHelper
import com.moneytracker.app.notification.RecurringReminderWorker
import com.moneytracker.app.security.BiometricAuthHelper
import com.moneytracker.app.sync.GoogleAuthDriveHelper
import com.moneytracker.app.ui.MainScreen
import com.moneytracker.app.ui.MainViewModel
import com.moneytracker.app.ui.screens.AppLockScreen
import com.moneytracker.app.ui.theme.ExpenseRed
import com.moneytracker.app.ui.theme.MoneyTrackerTheme
import com.moneytracker.app.ui.theme.PrimaryNeon
import com.moneytracker.app.ui.theme.SurfaceElevated
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels {
        MainViewModel.Factory((application as MoneyTrackerApp).repository)
    }

    private var isUnlocked by mutableStateOf(false)
    private var isBalanceRevealed by mutableStateOf(false)
    private var lockErrorMessage by mutableStateOf<String?>(null)
    private var showBalancePinDialog by mutableStateOf(false)
    private var showCreatePinForBalanceDialog by mutableStateOf(false)
    private var balancePinError by mutableStateOf<String?>(null)
    private var sharedMailPayload by mutableStateOf<Pair<String, String>?>(null)
    private var suppressNextBackgroundLock = false
    private var hasPromptedOnLaunch = false
    private var deviceCredRequestMode = 0 // 0 = unlock app, 1 = reveal balance

    private val requestNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Permission result handled
    }

    private val deviceCredentialLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            if (deviceCredRequestMode == 1) {
                isBalanceRevealed = true
                balancePinError = null
            } else {
                isUnlocked = true
                lockErrorMessage = null
            }
        } else {
            if (deviceCredRequestMode == 1) {
                balancePinError = "Verification canceled."
            } else {
                lockErrorMessage = "Authentication canceled. Tap below to unlock."
            }
        }
        suppressNextBackgroundLock = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val lockEnabled = BiometricAuthHelper.isAppLockEnabled(this)
        isUnlocked = !lockEnabled
        isBalanceRevealed = !BiometricAuthHelper.isMaskBalancesEnabled(this)
        handleIncomingShareIntent(intent)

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

        // Schedule recurring payment reminders & ensure budget alert channel exists
        BudgetAlertHelper.createNotificationChannel(applicationContext)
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
                        isBalanceRevealed = isBalanceRevealed,
                        onToggleRevealBalance = {
                            if (isBalanceRevealed) {
                                isBalanceRevealed = false
                            } else {
                                requestBalanceReveal()
                            }
                        },
                        onRequestRevealBalance = {
                            if (!isBalanceRevealed) {
                                requestBalanceReveal()
                            }
                        },
                        onMaskSettingChanged = { maskEnabled ->
                            isBalanceRevealed = !maskEnabled
                        },
                        sharedMailPayload = sharedMailPayload,
                        onConsumeSharedMail = { sharedMailPayload = null },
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

                if (showBalancePinDialog) {
                    VerifyBalancePinDialog(
                        errorText = balancePinError,
                        canUseBiometric = BiometricAuthHelper.isDeviceBiometricOrLockAvailable(this),
                        onUseBiometric = {
                            showBalancePinDialog = false
                            triggerBalanceBiometricPrompt()
                        },
                        onVerifyPin = { entered ->
                            val saved = BiometricAuthHelper.getCustomPin(this)
                            if (saved != null && entered == saved) {
                                isBalanceRevealed = true
                                balancePinError = null
                                showBalancePinDialog = false
                            } else {
                                balancePinError = "Incorrect 4-digit PIN"
                            }
                        },
                        onDismiss = {
                            showBalancePinDialog = false
                            balancePinError = null
                        }
                    )
                }

                if (showCreatePinForBalanceDialog) {
                    CreatePrivacyPinDialog(
                        onPinCreated = { newPin ->
                            BiometricAuthHelper.setCustomPin(this, newPin)
                            isBalanceRevealed = true
                            showCreatePinForBalanceDialog = false
                        },
                        onDismiss = { showCreatePinForBalanceDialog = false }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(incoming: Intent?) {
        if (incoming?.action == Intent.ACTION_SEND && incoming.type == "text/plain") {
            val sharedText = incoming.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            val sharedSubject = incoming.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
            if (sharedText.isNotBlank()) {
                sharedMailPayload = sharedSubject to sharedText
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
        if (!isChangingConfigurations && !suppressNextBackgroundLock) {
            if (BiometricAuthHelper.isAppLockEnabled(this) &&
                BiometricAuthHelper.isLockOnBackgroundEnabled(this)
            ) {
                isUnlocked = false
                hasPromptedOnLaunch = false
                lockErrorMessage = null
            }
            if (BiometricAuthHelper.isMaskBalancesEnabled(this)) {
                isBalanceRevealed = false
            }
        }
    }

    private fun requestBalanceReveal() {
        val hasBiometric = BiometricAuthHelper.isDeviceBiometricOrLockAvailable(this)
        val hasCustomPin = BiometricAuthHelper.getCustomPin(this) != null
        balancePinError = null
        when {
            hasBiometric -> triggerBalanceBiometricPrompt()
            hasCustomPin -> showBalancePinDialog = true
            else -> showCreatePinForBalanceDialog = true
        }
    }

    private fun triggerBiometricPrompt() {
        lockErrorMessage = null
        deviceCredRequestMode = 0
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

    private fun triggerBalanceBiometricPrompt() {
        balancePinError = null
        deviceCredRequestMode = 1
        suppressNextBackgroundLock = true
        BiometricAuthHelper.authenticate(
            activity = this,
            onSuccess = {
                isBalanceRevealed = true
                balancePinError = null
                suppressNextBackgroundLock = false
            },
            onFallbackCredentialNeeded = { intent ->
                suppressNextBackgroundLock = true
                deviceCredentialLauncher.launch(intent)
            },
            onError = { msg ->
                suppressNextBackgroundLock = false
                if (BiometricAuthHelper.getCustomPin(this) != null) {
                    balancePinError = msg
                    showBalancePinDialog = true
                }
            }
        )
    }
}

@Composable
private fun VerifyBalancePinDialog(
    errorText: String?,
    canUseBiometric: Boolean,
    onUseBiometric: () -> Unit,
    onVerifyPin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = {
            Text("Reveal Masked Balances", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                Text(
                    text = "Enter your 4-digit privacy PIN or verify with Thumb to view hidden balances.",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                    label = { Text("4-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(errorText, color = ExpenseRed, fontSize = 12.sp)
                }
                if (canUseBiometric) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(onClick = onUseBiometric) {
                        Text("Use Thumb / Device Lock Instead", color = PrimaryNeon, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onVerifyPin(pinInput) },
                enabled = pinInput.length == 4,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
            ) {
                Text("Unlock Balances")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFF94A3B8))
            }
        }
    )
}

@Composable
private fun CreatePrivacyPinDialog(
    onPinCreated: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = {
            Text("Set 4-Digit Privacy PIN", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                Text(
                    text = "No thumbprint or device lock is configured. Set a 4-digit PIN to protect and reveal your hidden balances.",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) { pin = it; error = null } },
                    label = { Text("Enter 4-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) { confirmPin = it; error = null } },
                    label = { Text("Confirm 4-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!error.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(error!!, color = ExpenseRed, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        pin.length != 4 -> error = "Enter exactly 4 digits"
                        pin != confirmPin -> error = "PINs do not match"
                        else -> onPinCreated(pin)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
            ) {
                Text("Save & Reveal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFF94A3B8))
            }
        }
    )
}
