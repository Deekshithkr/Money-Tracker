package com.moneytracker.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import com.moneytracker.app.email.GmailApiHelper
import com.moneytracker.app.email.MailProviderPreset
import com.moneytracker.app.model.ProcessedSmsEntity
import com.moneytracker.app.model.TransactionType
import com.moneytracker.app.ui.MailUiState
import com.moneytracker.app.ui.theme.BorderDark
import com.moneytracker.app.ui.theme.ExpenseRed
import com.moneytracker.app.ui.theme.IncomeGreen
import com.moneytracker.app.ui.theme.PrimaryNeon
import com.moneytracker.app.ui.theme.SurfaceDark
import com.moneytracker.app.ui.theme.SurfaceElevated
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MessagesScreen(
    smsMessages: List<ProcessedSmsEntity>,
    isScanning: Boolean,
    currencySymbol: String,
    mailState: MailUiState = MailUiState(),
    onInitMailState: () -> Unit = {},
    onScanInbox: () -> Unit,
    onScanMail: () -> Unit = {},
    onConnectImapMail: (providerLabel: String, host: String, port: Int, email: String, appPassword: String) -> Unit = { _, _, _, _, _ -> },
    onConnectGmailOAuth: (email: String) -> Unit = {},
    onDisconnectMail: () -> Unit = {},
    onClearMailStatus: () -> Unit = {},
    onAddFromSms: (ProcessedSmsEntity) -> Unit,
    onDismissSms: (ProcessedSmsEntity) -> Unit,
    onParseManualSms: (sender: String, body: String, onDone: (Boolean) -> Unit) -> Unit,
    onBeforeSystemPrompt: () -> Unit = {}
) {
    val context = LocalContext.current
    val formatter = remember { NumberFormat.getNumberInstance(Locale("en", "IN")) }
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    LaunchedEffect(Unit) {
        onInitMailState()
    }

    var hasSmsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = New Messages, 1 = Added
    var sourceFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Mail, 2 = SMS
    var showPasteBox by remember { mutableStateOf(false) }
    var showConnectMailDialog by remember { mutableStateOf(false) }
    var mailConnectDialogError by remember { mutableStateOf<String?>(null) }
    var manualSmsText by remember { mutableStateOf("") }
    var pasteFeedback by remember { mutableStateOf<String?>(null) }

    val gmailSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            try {
                val account = GoogleSignIn.getSignedInAccountFromIntent(result.data).getResult(ApiException::class.java)
                val email = account?.email
                if (!email.isNullOrBlank()) {
                    mailConnectDialogError = null
                    showConnectMailDialog = false
                    onConnectGmailOAuth(email)
                } else {
                    mailConnectDialogError = "Google account did not return an email address. Try IMAP App Password below."
                }
            } catch (e: ApiException) {
                mailConnectDialogError = "Google OAuth unavailable (Code ${e.statusCode}). Use Gmail / Outlook App Password (IMAP) below instead."
            } catch (e: Exception) {
                mailConnectDialogError = "Google Sign-In failed (${e.localizedMessage ?: "error"}). Use IMAP App Password below."
            }
        }
    }

    val gmailRecoverLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            onScanMail()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSmsPermission = granted
        if (granted) {
            onScanInbox()
        }
    }

    LaunchedEffect(hasSmsPermission) {
        if (hasSmsPermission && smsMessages.isEmpty()) {
            onScanInbox()
        }
    }

    val newMessages = remember(smsMessages, sourceFilter) {
        smsMessages.filter {
            !it.isAdded && !it.isDismissed && when (sourceFilter) {
                1 -> it.isEmail
                2 -> !it.isEmail
                else -> true
            }
        }
    }
    val addedMessages = remember(smsMessages, sourceFilter) {
        smsMessages.filter {
            it.isAdded && when (sourceFilter) {
                1 -> it.isEmail
                2 -> !it.isEmail
                else -> true
            }
        }
    }
    val displayList = if (selectedTab == 0) newMessages else addedMessages

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceDark),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SMS & Mail Transaction Reader",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "New Alerts",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = { showPasteBox = !showPasteBox },
                        modifier = Modifier
                            .size(38.dp)
                            .background(SurfaceElevated, CircleShape)
                            .border(1.dp, BorderDark, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentPaste,
                            contentDescription = "Paste SMS or Mail",
                            tint = PrimaryNeon,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            if (mailState.config.isConfigured) {
                                onScanMail()
                            } else {
                                mailConnectDialogError = null
                                showConnectMailDialog = true
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        enabled = !mailState.isScanning
                    ) {
                        if (mailState.isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = PrimaryNeon
                            )
                        } else {
                            Icon(Icons.Default.Email, contentDescription = null, tint = PrimaryNeon, modifier = Modifier.size(15.dp))
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (mailState.config.isConfigured) "Mail" else "Link Mail",
                            color = PrimaryNeon,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    ElevatedButton(
                        onClick = {
                            if (hasSmsPermission) {
                                onScanInbox()
                            } else {
                                onBeforeSystemPrompt()
                                permissionLauncher.launch(Manifest.permission.READ_SMS)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.elevatedButtonColors(
                            containerColor = PrimaryNeon,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        enabled = !isScanning
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (hasSmsPermission) "SMS" else "Read SMS", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Mail Connection Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(SurfaceElevated)
                    .border(
                        1.dp,
                        if (mailState.config.isConfigured) PrimaryNeon.copy(alpha = 0.45f) else BorderDark,
                        RoundedCornerShape(18.dp)
                    )
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(PrimaryNeon.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, tint = PrimaryNeon, modifier = Modifier.size(18.dp))
                        }
                        Column {
                            Text(
                                text = if (mailState.config.isConfigured) mailState.config.email else "Connect Mail for Transaction Alerts",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (mailState.config.isConfigured) {
                                    val syncStr = if (mailState.config.lastSyncMillis > 0L) {
                                        "Synced ${dateFormat.format(Date(mailState.config.lastSyncMillis))}"
                                    } else "Ready to scan"
                                    "${mailState.config.providerLabel} • $syncStr"
                                } else {
                                    "Connect Gmail, Outlook, Yahoo, or IMAP to detect bank/card/UPI transaction emails"
                                },
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp
                            )
                        }
                    }

                    if (!mailState.config.isConfigured) {
                        Button(
                            onClick = {
                                mailConnectDialogError = null
                                showConnectMailDialog = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Connect", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (mailState.config.isConfigured) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onScanMail,
                            enabled = !mailState.isScanning,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(if (mailState.isScanning) "Scanning Mail..." else "Scan Mail Now", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                mailConnectDialogError = null
                                showConnectMailDialog = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Settings", fontSize = 11.sp, color = Color.White)
                        }
                        TextButton(
                            onClick = onDisconnectMail,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text("Disconnect", fontSize = 11.sp, color = ExpenseRed)
                        }
                    }
                }

                val mailMsg = mailState.statusMessage
                if (!mailMsg.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceDark)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = mailMsg,
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f)
                        )
                        val recIntent = mailState.recoverableIntent
                        if (recIntent != null) {
                            TextButton(onClick = {
                                onBeforeSystemPrompt()
                                gmailRecoverLauncher.launch(recIntent)
                            }) {
                                Text("Authorize", color = PrimaryNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            IconButton(onClick = onClearMailStatus, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Color(0xFF94A3B8), modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }

        // Permission Card if READ_SMS not granted
        if (!hasSmsPermission) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 14.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, PrimaryNeon.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .padding(18.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Sms,
                            contentDescription = null,
                            tint = PrimaryNeon,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Detect Expenses from Bank SMS",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Grant SMS permission to automatically detect bank debit/credit alerts in 1 click. All scanning stays 100% private on your phone.",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                onBeforeSystemPrompt()
                                permissionLauncher.launch(Manifest.permission.READ_SMS)
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
                        ) {
                            Text("Allow SMS Access & Scan", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Optional Manual / Paste SMS Tester Card
        if (showPasteBox) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 14.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, PrimaryNeon.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            text = "Paste / Forward Bank SMS",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Paste any bank/UPI alert text to extract amount and debit/credit details:",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = manualSmsText,
                            onValueChange = { manualSmsText = it; pasteFeedback = null },
                            placeholder = { Text("e.g. Rs. 1,450 debited from A/c xx4892 via UPI to Swiggy") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp)
                        )
                        if (pasteFeedback != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(pasteFeedback!!, color = Color(0xFFFCA5A5), fontSize = 11.sp)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { showPasteBox = false }) {
                                Text("Close", color = Color(0xFF94A3B8))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = {
                                    onParseManualSms("BANK-SMS", manualSmsText) { ok ->
                                        if (ok) {
                                            manualSmsText = ""
                                            showPasteBox = false
                                            selectedTab = 0
                                        } else {
                                            pasteFeedback = "Could not detect an amount & debit/credit keyword in this text."
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
                            ) {
                                Text("Extract Message")
                            }
                        }
                    }
                }
            }
        }

        // Filter Chips: New Messages vs Added + Source filter (All / Mail / SMS)
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("New (${newMessages.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryNeon,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                item {
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("Added ✓ (${addedMessages.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IncomeGreen,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                item {
                    listOf(0 to "All Sources", 1 to "Mail Only", 2 to "SMS Only").forEach { (idx, lbl) ->
                        FilterChip(
                            selected = sourceFilter == idx,
                            onClick = { sourceFilter = idx },
                            label = { Text(lbl, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SurfaceElevated,
                                selectedLabelColor = PrimaryNeon
                            ),
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (displayList.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, BorderDark, RoundedCornerShape(18.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.MarkEmailRead,
                            contentDescription = null,
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (selectedTab == 0) "No new bank messages found" else "No messages added yet",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (hasSmsPermission) {
                                "Tap 'Scan' to refresh your inbox or use the paste icon above to import any bank message."
                            } else {
                                "Tap 'Read SMS' to scan bank messages or use the paste icon above."
                            },
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(displayList, key = { it.smsHash }) { sms ->
                val isDebit = sms.detectedType == TransactionType.EXPENSE
                val typeColor = if (isDebit) ExpenseRed else IncomeGreen

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, if (sms.isAdded) IncomeGreen.copy(alpha = 0.5f) else BorderDark, RoundedCornerShape(18.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(typeColor.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (isDebit) "DEBIT" else "CREDIT",
                                    color = typeColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (sms.isEmail) PrimaryNeon.copy(alpha = 0.15f) else SurfaceDark,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (sms.isEmail) PrimaryNeon.copy(alpha = 0.45f) else BorderDark,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = sms.sourceLabel,
                                    color = if (sms.isEmail) PrimaryNeon else Color(0xFF94A3B8),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = sms.displaySender,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        Text(
                            text = dateFormat.format(Date(sms.dateMillis)),
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = sms.body,
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 3
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$currencySymbol${formatter.format(sms.parsedAmount.toLong())} • ${sms.detectedMerchant}",
                                color = typeColor,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${sms.detectedMethod.icon} ${sms.detectedMethod.displayName}" +
                                    (sms.detectedBankName?.let { " • $it" } ?: "") +
                                    (sms.detectedCardLast4?.let { " (••$it)" } ?: ""),
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp
                            )
                        }

                        if (sms.isAdded) {
                            Box(
                                modifier = Modifier
                                    .background(IncomeGreen.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = IncomeGreen, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Added", color = IncomeGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = { onDismissSms(sms) },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(Color(0xFF1E293B), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Ignore",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Button(
                                    onClick = { onAddFromSms(sms) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConnectMailDialog) {
        ConnectMailDialog(
            initialConfig = mailState.config,
            externalError = mailConnectDialogError,
            onGoogleSignIn = {
                mailConnectDialogError = null
                onBeforeSystemPrompt()
                val client = GmailApiHelper.getGmailSignInClient(context)
                gmailSignInLauncher.launch(client.signInIntent)
            },
            onSaveAndScanImap = { presetLabel, host, port, email, appPassword ->
                showConnectMailDialog = false
                onConnectImapMail(presetLabel, host, port, email, appPassword)
            },
            onDismiss = {
                mailConnectDialogError = null
                showConnectMailDialog = false
            }
        )
    }
}

@Composable
private fun ConnectMailDialog(
    initialConfig: com.moneytracker.app.email.MailAccountConfig,
    externalError: String?,
    onGoogleSignIn: () -> Unit,
    onSaveAndScanImap: (providerLabel: String, host: String, port: Int, email: String, appPassword: String) -> Unit,
    onDismiss: () -> Unit
) {
    val initialPreset = MailProviderPreset.values().find { it.label == initialConfig.providerLabel }
        ?: MailProviderPreset.GMAIL
    var selectedPreset by remember { mutableStateOf(initialPreset) }
    var host by remember { mutableStateOf(initialConfig.host.ifBlank { initialPreset.host }) }
    var portText by remember { mutableStateOf(initialConfig.port.toString()) }
    var email by remember { mutableStateOf(initialConfig.email) }
    var appPassword by remember { mutableStateOf(initialConfig.appPassword) }
    var passwordVisible by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = {
            Text("Connect Email Inbox", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Scan transaction alerts directly from your mailbox (read-only) and review before adding.",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )

                Text(
                    text = "Option 1: IMAP App Password (Gmail, Outlook, Yahoo, iCloud)",
                    color = PrimaryNeon,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MailProviderPreset.values()) { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            onClick = {
                                selectedPreset = preset
                                if (preset != MailProviderPreset.CUSTOM) {
                                    host = preset.host
                                    portText = preset.port.toString()
                                }
                            },
                            label = { Text(preset.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryNeon,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Text(
                    text = selectedPreset.helpHint,
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; localError = null },
                    label = { Text("Email Address *") },
                    placeholder = { Text("you@gmail.com") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = appPassword,
                    onValueChange = { appPassword = it; localError = null },
                    label = { Text("App Password *") },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password"
                            )
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedPreset == MailProviderPreset.CUSTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = host,
                            onValueChange = { host = it; localError = null },
                            label = { Text("IMAP Host *") },
                            placeholder = { Text("imap.domain.com") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.5f)
                        )
                        OutlinedTextField(
                            value = portText,
                            onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                            label = { Text("Port") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                }

                val err = localError ?: externalError
                if (!err.isNullOrBlank()) {
                    Text(err, color = ExpenseRed, fontSize = 11.sp)
                }

                HorizontalDivider(color = BorderDark, thickness = 0.5.dp)

                Text(
                    text = "Option 2: Google Account (Gmail API)",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(
                    onClick = onGoogleSignIn,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Email, contentDescription = null, tint = PrimaryNeon, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Connect with Google Sign-In", color = Color.White, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedEmail = email.trim()
                    val trimmedHost = host.trim()
                    val port = portText.toIntOrNull() ?: 993
                    when {
                        trimmedEmail.isBlank() || !trimmedEmail.contains("@") ->
                            localError = "Enter a valid email address"
                        appPassword.isBlank() ->
                            localError = "Enter your email App Password"
                        trimmedHost.isBlank() ->
                            localError = "Enter your IMAP host"
                        else -> onSaveAndScanImap(selectedPreset.label, trimmedHost, port, trimmedEmail, appPassword)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeon)
            ) {
                Text("Connect & Scan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFF94A3B8))
            }
        }
    )
}
