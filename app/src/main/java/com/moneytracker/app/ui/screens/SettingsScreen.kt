package com.moneytracker.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.moneytracker.app.model.BankAccountEntity
import com.moneytracker.app.notification.RecurringReminderWorker
import com.moneytracker.app.security.BiometricAuthHelper
import com.moneytracker.app.sync.GoogleAuthDriveHelper
import com.moneytracker.app.sync.UserProfile
import com.moneytracker.app.ui.BankCashFlow
import com.moneytracker.app.ui.MainViewModel
import com.moneytracker.app.ui.components.AddAccountDialog
import com.moneytracker.app.ui.theme.BorderDark
import com.moneytracker.app.ui.theme.ExpenseRed
import com.moneytracker.app.ui.theme.IncomeGreen
import com.moneytracker.app.ui.theme.PrimaryNeon
import com.moneytracker.app.ui.theme.SurfaceDark
import com.moneytracker.app.ui.theme.SurfaceElevated
import com.moneytracker.app.update.AppUpdateHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    isBalanceRevealed: Boolean = true,
    onRequestRevealBalance: () -> Unit = {},
    onNavigateToAccounts: () -> Unit = {},
    onMaskSettingChanged: (Boolean) -> Unit = {},
    onBeforeExternalActivity: () -> Unit = {}
) {
    val context = LocalContext.current
    val dashboardState by viewModel.dashboardState.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()
    val updateState by viewModel.updateState.collectAsState()

    val currentVerName = remember { AppUpdateHelper.getCurrentVersionName(context) }
    val currentVerCode = remember { AppUpdateHelper.getCurrentVersionCode(context) }

    var showAddAccountDialog by remember { mutableStateOf(false) }
    var editingBank by remember { mutableStateOf<BankAccountEntity?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var reminderNotificationEnabled by remember { mutableStateOf(true) }
    var appLockEnabled by remember { mutableStateOf(BiometricAuthHelper.isAppLockEnabled(context)) }
    var lockOnBackgroundEnabled by remember { mutableStateOf(BiometricAuthHelper.isLockOnBackgroundEnabled(context)) }
    var maskBalancesEnabled by remember { mutableStateOf(BiometricAuthHelper.isMaskBalancesEnabled(context)) }
    var hasCustomPin by remember { mutableStateOf(BiometricAuthHelper.getCustomPin(context) != null) }
    var statusFeedbackMessage by remember { mutableStateOf<String?>(null) }

    val installPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (AppUpdateHelper.canInstallPackages(context)) {
            onBeforeExternalActivity()
            val launched = viewModel.installDownloadedUpdateIfReady(context)
            if (!launched) {
                statusFeedbackMessage = "Tap 'Install Downloaded Update' to start installing the update APK."
            }
        } else {
            statusFeedbackMessage = "Install permission is needed so MoneyTracker can apply downloaded updates."
        }
    }

    // Google Sign-In launcher
    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.result
                if (account != null) {
                    GoogleAuthDriveHelper.saveUserAccount(context, account)
                    val profile = UserProfile(
                        isSignedIn = true,
                        displayName = account.displayName ?: "Google User",
                        email = account.email ?: "",
                        photoUrl = account.photoUrl?.toString() ?: ""
                    )
                    viewModel.setUserProfile(profile)
                    statusFeedbackMessage = "Signed in as ${profile.email}. You can now backup & restore via Google Drive."
                }
            } catch (e: Exception) {
                e.printStackTrace()
                statusFeedbackMessage = "Google Sign-In could not complete (${e.localizedMessage ?: "error"}). Google Drive file backup/restore below still works directly!"
            }
        }
    }

    // Google Drive / Files JSON Save launcher (CreateDocument saves straight into Drive or Storage)
    val saveDriveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.saveBackupToUri(context, uri) { _, msg ->
                statusFeedbackMessage = msg
            }
        }
    }

    // Google Drive / JSON Import launcher
    val driveImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreFromDriveBackup(context, uri) { success, msg ->
                if (success) {
                    appLockEnabled = BiometricAuthHelper.isAppLockEnabled(context)
                    lockOnBackgroundEnabled = BiometricAuthHelper.isLockOnBackgroundEnabled(context)
                    maskBalancesEnabled = BiometricAuthHelper.isMaskBalancesEnabled(context)
                    onMaskSettingChanged(maskBalancesEnabled)
                }
                statusFeedbackMessage = msg
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceDark)
            .padding(contentPadding)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Preferences, Security & Backup",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PrimaryNeon
                    )
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                IconButton(
                    onClick = { showHelpDialog = true },
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(SurfaceElevated)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Help,
                        contentDescription = "Help & FAQ",
                        tint = PrimaryNeon
                    )
                }
            }
        }

        // -------------------------------------------------------------
        // 0. App Updates (Data-Safe In-App Updater)
        // -------------------------------------------------------------
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                border = BorderStroke(
                    1.dp,
                    if (updateState.availableRelease != null) PrimaryNeon.copy(alpha = 0.6f) else BorderDark
                )
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "APP UPDATES & DATA-SAFE UPGRADE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9CA3AF),
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(PrimaryNeon.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SystemUpdate,
                                    contentDescription = null,
                                    tint = PrimaryNeon,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Installed: v$currentVerName (Build $currentVerCode)",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Upgrades keep all existing transactions, cards, banks & loans",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { viewModel.checkForUpdates(context, silent = false) },
                        enabled = !updateState.isChecking && !updateState.isDownloading,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (updateState.availableRelease == null) PrimaryNeon else SurfaceDark
                        )
                    ) {
                        if (updateState.isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Checking GitHub Releases...", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Text(
                                text = "Check for Updates",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (updateState.availableRelease == null) Color.White else PrimaryNeon
                            )
                        }
                    }

                    if (updateState.isUpToDate) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = IncomeGreen,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "MoneyTracker v$currentVerName is up to date.",
                                color = IncomeGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    val rel = updateState.availableRelease
                    if (rel != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurfaceDark)
                                .border(1.dp, PrimaryNeon.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            val sizeMb = if (rel.apkSizeBytes > 0L) {
                                " • %.1f MB".format(Locale.US, rel.apkSizeBytes / (1024.0 * 1024.0))
                            } else ""
                            Text(
                                text = "Update Available: ${rel.tagName}$sizeMb",
                                color = PrimaryNeon,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (rel.releaseNotes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = rel.releaseNotes.take(400),
                                    color = Color(0xFFCBD5E1),
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Automatic pre-update JSON safety backup will be created before installing.",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp
                            )

                            if (updateState.isDownloading) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { (updateState.downloadProgress / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = PrimaryNeon,
                                    trackColor = BorderDark
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Saving safety backup & downloading APK (${updateState.downloadProgress}%)...",
                                    color = PrimaryNeon,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                Spacer(modifier = Modifier.height(10.dp))
                                val readyApk = updateState.downloadedApkFile?.takeIf { it.exists() }
                                Button(
                                    onClick = {
                                        if (readyApk != null && AppUpdateHelper.canInstallPackages(context)) {
                                            onBeforeExternalActivity()
                                            AppUpdateHelper.installApk(context, readyApk)
                                        } else {
                                            viewModel.downloadAndPrepareUpdate(
                                                context = context,
                                                release = rel,
                                                onNeedInstallPermission = {
                                                    onBeforeExternalActivity()
                                                    installPermissionLauncher.launch(AppUpdateHelper.buildInstallPermissionIntent(context))
                                                },
                                                onReadyToInstall = { file ->
                                                    onBeforeExternalActivity()
                                                    AppUpdateHelper.installApk(context, file)
                                                }
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
                                ) {
                                    Text(
                                        text = if (readyApk != null) "Install Downloaded ${rel.tagName} APK" else "Update Now (${rel.tagName})",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            val backupPath = updateState.preUpdateBackupPath
                            if (!backupPath.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Safety backup created: $backupPath",
                                    color = IncomeGreen,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    val err = updateState.errorMessage
                    if (!err.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(err, color = ExpenseRed, fontSize = 11.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = {
                                onBeforeExternalActivity()
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdateHelper.RELEASES_PAGE_URL))
                                context.startActivity(intent)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Open GitHub Releases", color = PrimaryNeon, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // -------------------------------------------------------------
        // 1. Thumb / Biometric Security Card
        // -------------------------------------------------------------
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                border = BorderStroke(1.dp, BorderDark)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "SECURITY & BALANCE PRIVACY",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9CA3AF),
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(PrimaryNeon.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = null,
                                    tint = PrimaryNeon,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Thumb / Biometric App Lock",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Require fingerprint or device lock when opening app",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Switch(
                            checked = appLockEnabled,
                            onCheckedChange = {
                                appLockEnabled = it
                                BiometricAuthHelper.setAppLockEnabled(context, it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PrimaryNeon,
                                checkedTrackColor = PrimaryNeon.copy(alpha = 0.28f)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mask Balances Until Thumb / PIN",
                                color = Color.White,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "Keep balances hidden as ₹•••••• until verified",
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = maskBalancesEnabled,
                            onCheckedChange = {
                                maskBalancesEnabled = it
                                BiometricAuthHelper.setMaskBalancesEnabled(context, it)
                                onMaskSettingChanged(it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PrimaryNeon,
                                checkedTrackColor = PrimaryNeon.copy(alpha = 0.28f)
                            )
                        )
                    }

                    if (appLockEnabled) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Re-lock on App Switch",
                                    color = Color.White,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "Automatically lock when returning from background",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp
                                )
                            }
                            Switch(
                                checked = lockOnBackgroundEnabled,
                                onCheckedChange = {
                                    lockOnBackgroundEnabled = it
                                    BiometricAuthHelper.setLockOnBackgroundEnabled(context, it)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = PrimaryNeon,
                                    checkedTrackColor = PrimaryNeon.copy(alpha = 0.28f)
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showSetPinDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (hasCustomPin) "Change / Remove 4-Digit Privacy PIN" else "Set 4-Digit Privacy / Backup PIN",
                            fontSize = 12.sp,
                            color = PrimaryNeon,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // -------------------------------------------------------------
        // 2. Google Drive Backup & Account (MongoDB Removed!)
        // -------------------------------------------------------------
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1F2937))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "GOOGLE DRIVE BACKUP & RESTORE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9CA3AF),
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    if (userProfile.isSignedIn) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF10B981), Color(0xFF047857))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = userProfile.displayName.take(1).uppercase(),
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userProfile.displayName.ifBlank { "Google User" },
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = userProfile.email,
                                    color = Color(0xFF9CA3AF),
                                    fontSize = 12.sp
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Google Account Linked",
                                        color = Color(0xFF10B981),
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    GoogleAuthDriveHelper.signOut(context) {
                                        viewModel.setUserProfile(UserProfile())
                                    }
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Sign Out", fontSize = 12.sp, color = Color(0xFFEF4444))
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    } else {
                        Button(
                            onClick = {
                                onBeforeExternalActivity()
                                val client = GoogleAuthDriveHelper.getGoogleSignInClient(context)
                                googleSignInLauncher.launch(client.signInIntent)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign in with Google", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    // Google Drive Backup Card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceDark)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PrimaryNeon.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDone,
                                contentDescription = "Google Drive",
                                tint = PrimaryNeon,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Google Drive Backup",
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                fontSize = 14.sp
                            )
                            val lastBackup = GoogleAuthDriveHelper.getLastDriveBackupTime(context)
                            val backupText = if (lastBackup > 0) {
                                "Last backup: " + SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(lastBackup))
                            } else {
                                "100% local & private backup to your Google Drive"
                            }
                            Text(
                                text = backupText,
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onBeforeExternalActivity()
                                viewModel.backupToGoogleDrive(context) { _, msg ->
                                    statusFeedbackMessage = msg
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SurfaceDark)
                        ) {
                            Icon(Icons.Default.FileUpload, contentDescription = null, tint = PrimaryNeon, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share to Drive", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }

                        Button(
                            onClick = {
                                onBeforeExternalActivity()
                                val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                                saveDriveDocumentLauncher.launch("MoneyTracker_Backup_$ts.json")
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
                        ) {
                            Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save to Drive", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            onBeforeExternalActivity()
                            driveImportLauncher.launch("*/*")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, tint = PrimaryNeon, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore from Google Drive Backup (.json)", fontSize = 12.sp, color = PrimaryNeon, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // -------------------------------------------------------------
        // 3. Export to Excel Button & Dashboard Report
        // -------------------------------------------------------------
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1F2937))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "DATA EXPORT & SPREADSHEETS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9CA3AF),
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Export your entire financial diary with executive KPI summaries, bank cash flows, category spending, loans, and borrowed money registers into Excel or Google Sheets.",
                        color = Color(0xFF9CA3AF),
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            onBeforeExternalActivity()
                            viewModel.exportToExcel(context)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857))
                    ) {
                        Icon(imageVector = Icons.Default.FileDownload, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Export to Excel (.csv)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }

        // -------------------------------------------------------------
        // 4. Bank Accounts & Cash Flow Management (Unified with Accounts)
        // -------------------------------------------------------------
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                border = BorderStroke(1.dp, BorderDark)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ACCOUNTS & BANK CASH FLOW",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF9CA3AF),
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "${dashboardState.bankAccounts.size} banks • ${dashboardState.creditCards.size} cards",
                                color = PrimaryNeon,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Button(
                            onClick = { showAddAccountDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Account", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Open Unified Accounts Hub →",
                        color = PrimaryNeon,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onNavigateToAccounts() }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    if (dashboardState.bankCashFlows.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceDark)
                                .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "No bank accounts added yet",
                                    color = Color.White,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Add your bank accounts or credit cards to track inflows, outflows, and utilization.",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        dashboardState.bankCashFlows.forEach { flow ->
                            BankCashFlowCard(
                                flow = flow,
                                isBalanceRevealed = isBalanceRevealed,
                                onRequestRevealBalance = onRequestRevealBalance,
                                onEdit = { editingBank = flow.bank },
                                onDelete = { viewModel.deleteBankAccount(flow.bank) }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }
            }
        }

        // -------------------------------------------------------------
        // 5. Notifications & Reminders
        // -------------------------------------------------------------
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                border = BorderStroke(1.dp, BorderDark)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "NOTIFICATIONS & REMINDERS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9CA3AF),
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(PrimaryNeon.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = PrimaryNeon,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Bill & Budget Alerts",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Alerts 24h before bills and when budgets near limit",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Switch(
                            checked = reminderNotificationEnabled,
                            onCheckedChange = {
                                reminderNotificationEnabled = it
                                if (it) {
                                    RecurringReminderWorker.schedule(context)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PrimaryNeon,
                                checkedTrackColor = PrimaryNeon.copy(alpha = 0.28f)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            RecurringReminderWorker.checkAndTriggerDirectly(
                                context,
                                dashboardState.upcomingRecurring
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Trigger Test Bill Notification", fontSize = 13.sp, color = PrimaryNeon)
                    }
                }
            }
        }

        // -------------------------------------------------------------
        // 6. Data Reset & Safety
        // -------------------------------------------------------------
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1F2937))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "DATA RESET & SAFETY",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9CA3AF),
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF271317))
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Reset All App Data",
                                color = Color(0xFFF87171),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Erase all transactions, banks, cards & loans to start fresh",
                                color = Color(0xFFFCA5A5),
                                fontSize = 11.sp
                            )
                        }
                        Button(
                            onClick = { showResetDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                        ) {
                            Text("Reset", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // App Version Footer
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Money Tracker v1.9.0 (Build 10)",
                    color = Color(0xFF6B7280),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "100% Offline-First • Google Drive Backup Supported",
                    color = Color(0xFF4B5563),
                    fontSize = 11.sp
                )
            }
            Spacer(modifier = Modifier.height(84.dp))
        }
    }

    // Set / Change 4-Digit Backup PIN Dialog
    if (showSetPinDialog) {
        var newPin by remember { mutableStateOf("") }
        var pinErr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSetPinDialog = false },
            containerColor = Color(0xFF1E293B),
            title = { Text("4-Digit Backup PIN", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Enter a 4-digit backup PIN in case thumb authentication is unavailable.",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) { newPin = it; pinErr = "" } },
                        label = { Text("4-Digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinErr.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(pinErr, color = Color(0xFFEF4444), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPin.length == 4) {
                            BiometricAuthHelper.setCustomPin(context, newPin)
                            hasCustomPin = true
                            showSetPinDialog = false
                            statusFeedbackMessage = "4-digit backup PIN saved."
                        } else {
                            pinErr = "Please enter exactly 4 digits"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                ) {
                    Text("Save PIN")
                }
            },
            dismissButton = {
                Row {
                    if (hasCustomPin) {
                        TextButton(onClick = {
                            BiometricAuthHelper.setCustomPin(context, null)
                            hasCustomPin = false
                            showSetPinDialog = false
                        }) {
                            Text("Remove PIN", color = Color(0xFFEF4444))
                        }
                    }
                    TextButton(onClick = { showSetPinDialog = false }) {
                        Text("Cancel", color = Color(0xFF94A3B8))
                    }
                }
            }
        )
    }

    // Unified Add Account (Bank or Credit Card) Dialog
    if (showAddAccountDialog) {
        AddAccountDialog(
            initialMode = 0,
            onDismiss = { showAddAccountDialog = false },
            onSaveBank = { name, last4, type, balance ->
                viewModel.addBankAccount(
                    bankName = name,
                    accountNumberLast4 = last4,
                    accountType = type,
                    initialBalance = balance
                )
                showAddAccountDialog = false
            },
            onSaveCard = { card ->
                viewModel.addCreditCard(card)
                showAddAccountDialog = false
            }
        )
    }

    // Edit Bank Account Dialog
    editingBank?.let { bank ->
        AddAccountDialog(
            initialMode = 0,
            editingBank = bank,
            onDismiss = { editingBank = null },
            onSaveBank = { _, _, _, _ -> },
            onUpdateBank = { updated ->
                viewModel.updateBankAccount(updated)
                editingBank = null
            },
            onSaveCard = {}
        )
    }

    // Reset Data Confirmation Dialog
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = Color(0xFF1E293B),
            title = {
                Text("Reset All Data?", color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Are you sure you want to clear all data? This will permanently remove all transactions, bank accounts, credit cards, and borrowed money records.",
                    color = Color(0xFFCBD5E1)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllData()
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("Yes, Reset Everything", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    // Help & FAQ Dialog
    if (showHelpDialog) {
        HelpDialog(onDismiss = { showHelpDialog = false })
    }

    // Status Feedback Alert
    statusFeedbackMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { statusFeedbackMessage = null },
            containerColor = Color(0xFF1E293B),
            title = { Text("Backup & Status", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text(msg, color = Color(0xFFCBD5E1), fontSize = 13.sp) },
            confirmButton = {
                Button(
                    onClick = { statusFeedbackMessage = null },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                ) {
                    Text("OK", color = Color.White)
                }
            }
        )
    }
}

@Composable
fun BankCashFlowCard(
    flow: BankCashFlow,
    isBalanceRevealed: Boolean = true,
    onRequestRevealBalance: () -> Unit = {},
    onEdit: () -> Unit = {},
    onDelete: () -> Unit
) {
    val bank = flow.bank

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { if (!isBalanceRevealed) onRequestRevealBalance() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        border = BorderStroke(1.dp, BorderDark)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(SurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = PrimaryNeon,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = bank.bankName,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "${bank.accountType.displayName} ${if (bank.accountNumberLast4.isNotBlank()) "• xx" + bank.accountNumberLast4 else ""}",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Bank",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Bank",
                            tint = ExpenseRed,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = BorderDark, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Period Inflow", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    Text(
                        if (isBalanceRevealed) "+₹%,.0f".format(flow.totalInflow) else "+₹••••",
                        color = IncomeGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                Column {
                    Text("Period Outflow", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    Text(
                        if (isBalanceRevealed) "-₹%,.0f".format(flow.totalOutflow) else "-₹••••",
                        color = ExpenseRed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                Column {
                    Text("Period Net", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    val netColor = if (flow.netCashFlow >= 0) IncomeGreen else ExpenseRed
                    val sign = if (flow.netCashFlow >= 0) "+" else ""
                    Text(
                        if (isBalanceRevealed) "$sign₹%,.0f".format(flow.netCashFlow) else "₹••••",
                        color = netColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                Column {
                    Text("Current Bal", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    Text(
                        if (isBalanceRevealed) "₹%,.0f".format(flow.currentBalance) else "₹••••••",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
fun HelpDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E293B),
        title = {
            Text("Help & User Guide", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            LazyColumn(modifier = Modifier.height(350.dp)) {
                item {
                    HelpSectionItem(
                        title = "Thumb / Biometric Security",
                        body = "MoneyTracker protects your data with your thumbprint or device lock when opened. You can also configure a 4-digit backup PIN in Settings."
                    )
                    HelpSectionItem(
                        title = "New Messages (SMS Reader)",
                        body = "Tap Messages to read bank debit/credit alerts in 1 click. Tap Add on any message to review the fetched amount and Debit/Credit selection before saving."
                    )
                    HelpSectionItem(
                        title = "Recurring Loans & Overdue Tracking",
                        body = "Set how many months remain including the current month. Tap Mark Paid each cycle—if a due month passes unpaid, it turns red as OVERDUE automatically."
                    )
                    HelpSectionItem(
                        title = "Linked Auto-Updates",
                        body = "Editing or deleting any transaction, card settlement, loan EMI, or repayment automatically updates all linked bank balances, card limits, and schedules."
                    )
                    HelpSectionItem(
                        title = "Google Drive Backup & Restore",
                        body = "Backup your financial data securely to Google Drive (.json) and restore it anytime on any Android device. All financial records stay 100% private."
                    )
                    HelpSectionItem(
                        title = "Export to Excel & Sheets",
                        body = "Generates a comprehensive CSV financial report formatted for Excel and Google Sheets."
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
            ) {
                Text("Got it")
            }
        }
    )
}

@Composable
fun HelpSectionItem(title: String, body: String) {
    Column(modifier = Modifier.padding(bottom = 12.dp)) {
        Text(title, color = PrimaryNeon, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(2.dp))
        Text(body, color = Color(0xFFCBD5E1), fontSize = 12.sp, lineHeight = 16.sp)
    }
}
