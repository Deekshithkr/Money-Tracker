package com.moneytracker.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneytracker.app.model.ProcessedSmsEntity
import com.moneytracker.app.model.TransactionEntity
import com.moneytracker.app.model.TransactionType
import com.moneytracker.app.sync.GoogleAuthDriveHelper
import com.moneytracker.app.ui.screens.AddBorrowedSheet
import com.moneytracker.app.ui.screens.AddTransactionSheet
import com.moneytracker.app.ui.screens.AnalyticsScreen
import com.moneytracker.app.ui.screens.BudgetsScreen
import com.moneytracker.app.ui.screens.CreditCardScreen
import com.moneytracker.app.ui.screens.DashboardScreen
import com.moneytracker.app.ui.screens.MessagesScreen
import com.moneytracker.app.ui.screens.RecurringScreen
import com.moneytracker.app.ui.screens.SettingsScreen
import com.moneytracker.app.ui.screens.TransactionsScreen
import com.moneytracker.app.ui.theme.BgDark
import com.moneytracker.app.ui.theme.ExpenseRed
import com.moneytracker.app.ui.theme.PrimaryNeon
import com.moneytracker.app.ui.theme.SurfaceDark
import com.moneytracker.app.ui.theme.WarningAmber

sealed class Screen(val title: String, val icon: ImageVector, val index: Int) {
    object Dashboard : Screen("Overview", Icons.Default.Home, 0)
    object Analytics : Screen("Analytics", Icons.Default.PieChart, 1)
    object CreditCards : Screen("Accounts", Icons.Default.AccountBalance, 2)
    object Budgets : Screen("Budgets", Icons.Default.AccountBalanceWallet, 3)
    object Recurring : Screen("Recurring", Icons.Default.Sync, 4)
    object Messages : Screen("Messages", Icons.Default.MarkEmailUnread, 5)
    object History : Screen("History", Icons.AutoMirrored.Filled.ReceiptLong, 6)
    object Settings : Screen("Settings", Icons.Default.Settings, 7)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    isBalanceRevealed: Boolean = true,
    onToggleRevealBalance: () -> Unit = {},
    onRequestRevealBalance: () -> Unit = {},
    onMaskSettingChanged: (Boolean) -> Unit = {},
    sharedMailPayload: Pair<String, String>? = null,
    onConsumeSharedMail: () -> Unit = {},
    onBeforeExternalActivity: () -> Unit = {}
) {
    val context = LocalContext.current
    val dashboardState by viewModel.dashboardState.collectAsState()
    val allTransactions by viewModel.allTransactions.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    val isScanningSms by viewModel.isScanningSms.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val mailState by viewModel.mailState.collectAsState()

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var recurringInitialTab by remember { mutableIntStateOf(0) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showAddBorrowedSheet by remember { mutableStateOf(false) }
    var defaultSheetType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var prefillSmsForAdd by remember { mutableStateOf<ProcessedSmsEntity?>(null) }

    LaunchedEffect(Unit) {
        val saved = GoogleAuthDriveHelper.getUserProfile(context)
        if (saved.isSignedIn) {
            viewModel.setUserProfile(saved)
        }
        viewModel.initMailState(context)
        viewModel.checkForUpdates(context, silent = true)
    }

    LaunchedEffect(sharedMailPayload) {
        if (sharedMailPayload != null) {
            viewModel.parseAndSaveSharedEmailText(sharedMailPayload.first, sharedMailPayload.second) {
                selectedTabIndex = 5
            }
            onConsumeSharedMail()
        }
    }

    val bottomTabs = listOf(
        Screen.Dashboard,
        Screen.Analytics,
        Screen.CreditCards,
        Screen.Budgets,
        Screen.Recurring,
        Screen.Messages
    )

    Scaffold(
        containerColor = BgDark,
        bottomBar = {
            NavigationBar(
                containerColor = SurfaceDark,
                tonalElevation = 8.dp
            ) {
                bottomTabs.forEach { screen ->
                    val isSelected = selectedTabIndex == screen.index
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = {
                            if (screen == Screen.Recurring && selectedTabIndex != screen.index) {
                                recurringInitialTab = 0
                            }
                            selectedTabIndex = screen.index
                        },
                        icon = {
                            val badgeCount = when (screen) {
                                Screen.Messages -> dashboardState.pendingSmsCount
                                Screen.Recurring -> dashboardState.overdueRecurringCount + dashboardState.overdueLentCount
                                Screen.Budgets -> dashboardState.budgetAlertCount
                                else -> 0
                            }
                            if (badgeCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(
                                            containerColor = if (screen == Screen.Budgets) WarningAmber else ExpenseRed
                                        ) {
                                            Text(
                                                text = if (badgeCount > 9) "9+" else "$badgeCount",
                                                color = Color.White,
                                                fontSize = 9.sp
                                            )
                                        }
                                    }
                                ) {
                                    Icon(imageVector = screen.icon, contentDescription = screen.title)
                                }
                            } else {
                                Icon(imageVector = screen.icon, contentDescription = screen.title)
                            }
                        },
                        label = {
                            Text(
                                text = screen.title,
                                fontSize = 9.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            selectedTextColor = Color.White,
                            indicatorColor = PrimaryNeon,
                            unselectedIconColor = Color(0xFF64748B),
                            unselectedTextColor = Color(0xFF64748B)
                        )
                    )
                }
            }
        },
        floatingActionButton = {
            if (selectedTabIndex !in listOf(3, 5, 7)) {
                FloatingActionButton(
                    onClick = {
                        editingTransaction = null
                        prefillSmsForAdd = null
                        defaultSheetType = TransactionType.EXPENSE
                        showAddSheet = true
                    },
                    containerColor = PrimaryNeon,
                    contentColor = Color.White,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Quick Add Transaction"
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(BgDark)
        ) {
            AnimatedContent(
                targetState = selectedTabIndex,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "screen_transition"
            ) { targetIndex ->
                when (targetIndex) {
                    0 -> DashboardScreen(
                        state = dashboardState,
                        currencySymbol = currencySymbol,
                        onNavigateToCards = { selectedTabIndex = 2 },
                        onNavigateToBudgets = { selectedTabIndex = 3 },
                        onNavigateToRecurring = {
                            recurringInitialTab = 0
                            selectedTabIndex = 4
                        },
                        onNavigateToLent = {
                            recurringInitialTab = 2
                            selectedTabIndex = 4
                        },
                        onNavigateToMessages = { selectedTabIndex = 5 },
                        onNavigateToHistory = { selectedTabIndex = 6 },
                        isBalanceRevealed = isBalanceRevealed,
                        onToggleRevealBalance = onToggleRevealBalance,
                        onQuickAddExpense = {
                            editingTransaction = null
                            prefillSmsForAdd = null
                            defaultSheetType = TransactionType.EXPENSE
                            showAddSheet = true
                        },
                        onQuickAddIncome = {
                            editingTransaction = null
                            prefillSmsForAdd = null
                            defaultSheetType = TransactionType.INCOME
                            showAddSheet = true
                        },
                        onQuickAddTransfer = {
                            editingTransaction = null
                            prefillSmsForAdd = null
                            defaultSheetType = TransactionType.TRANSFER
                            showAddSheet = true
                        },
                        onAddBorrowed = {
                            showAddBorrowedSheet = true
                        },
                        onOpenSettings = { selectedTabIndex = 7 },
                        onExportExcel = {
                            onBeforeExternalActivity()
                            viewModel.exportToExcel(context)
                        },
                        onSelectBankFilter = { bankId -> viewModel.selectBankFilter(bankId) },
                        onPreviousMonth = { viewModel.goToPreviousMonth() },
                        onNextMonth = { viewModel.goToNextMonth() },
                        onSelectMonthOffset = { offset -> viewModel.selectMonthOffset(offset) },
                        onSelectCustomRange = { from, to -> viewModel.selectCustomDateRange(from, to) },
                        onSelectAllTime = { viewModel.selectAllTime() },
                        onEditTransaction = { tx ->
                            prefillSmsForAdd = null
                            editingTransaction = tx
                            showAddSheet = true
                        },
                        onDeleteTransaction = { tx -> viewModel.deleteTransaction(tx) },
                        availableUpdateTag = updateState.availableRelease?.tagName
                    )
                    1 -> AnalyticsScreen(
                        state = dashboardState,
                        currencySymbol = currencySymbol,
                        isBalanceRevealed = isBalanceRevealed,
                        onPreviousMonth = { viewModel.goToPreviousMonth() },
                        onNextMonth = { viewModel.goToNextMonth() },
                        onSelectMonthOffset = { offset -> viewModel.selectMonthOffset(offset) },
                        onSelectCustomRange = { from, to -> viewModel.selectCustomDateRange(from, to) },
                        onSelectAllTime = { viewModel.selectAllTime() },
                        onSelectBankFilter = { bankId -> viewModel.selectBankFilter(bankId) },
                        onEditTransaction = { tx ->
                            prefillSmsForAdd = null
                            editingTransaction = tx
                            showAddSheet = true
                        }
                    )
                    2 -> CreditCardScreen(
                        state = dashboardState,
                        currencySymbol = currencySymbol,
                        isBalanceRevealed = isBalanceRevealed,
                        onToggleRevealBalance = onToggleRevealBalance,
                        onSettleCard = { card, amt, bank ->
                            viewModel.settleCreditCard(card, amt, bank?.id, bank?.bankName)
                        },
                        onAddNewCard = { card ->
                            viewModel.addCreditCard(card)
                        },
                        onAddNewBank = { name, last4, type, balance ->
                            viewModel.addBankAccount(
                                bankName = name,
                                accountNumberLast4 = last4,
                                accountType = type,
                                initialBalance = balance
                            )
                        },
                        onUpdateBank = { bank ->
                            viewModel.updateBankAccount(bank)
                        },
                        onDeleteBank = { bank ->
                            viewModel.deleteBankAccount(bank)
                        },
                        onDeleteCard = { card ->
                            viewModel.deleteCreditCard(card)
                        },
                        onSelfTransfer = {
                            editingTransaction = null
                            prefillSmsForAdd = null
                            defaultSheetType = TransactionType.TRANSFER
                            showAddSheet = true
                        },
                        onEditTransaction = { tx ->
                            prefillSmsForAdd = null
                            editingTransaction = tx
                            showAddSheet = true
                        },
                        onDeleteTransaction = { tx ->
                            viewModel.deleteTransaction(tx)
                        },
                        onPreviousMonth = { viewModel.goToPreviousMonth() },
                        onNextMonth = { viewModel.goToNextMonth() },
                        onSelectMonthOffset = { offset -> viewModel.selectMonthOffset(offset) },
                        onSelectCustomRange = { from, to -> viewModel.selectCustomDateRange(from, to) },
                        onSelectAllTime = { viewModel.selectAllTime() }
                    )
                    3 -> BudgetsScreen(
                        state = dashboardState,
                        currencySymbol = currencySymbol,
                        isBalanceRevealed = isBalanceRevealed,
                        onRequestRevealBalance = onRequestRevealBalance,
                        onSaveBudget = { category, customKey, limit, threshold ->
                            viewModel.addBudget(
                                category = category,
                                monthlyLimit = limit,
                                alertThresholdPercent = threshold,
                                appContext = context,
                                customCategoryKey = customKey
                            )
                        },
                        onAddCustomCategory = { name, emoji, colorHex ->
                            viewModel.addCustomCategory(
                                name = name,
                                emoji = emoji,
                                colorHex = colorHex,
                                isExpenseCategory = true,
                                isForRecurring = false
                            )
                        },
                        onDeleteBudget = { budget -> viewModel.deleteBudget(budget) },
                        onPreviousMonth = { viewModel.goToPreviousMonth() },
                        onNextMonth = { viewModel.goToNextMonth() },
                        onSelectMonthOffset = { offset -> viewModel.selectMonthOffset(offset) },
                        onSelectCustomRange = { from, to -> viewModel.selectCustomDateRange(from, to) },
                        onSelectAllTime = { viewModel.selectAllTime() }
                    )
                    4 -> RecurringScreen(
                        state = dashboardState,
                        currencySymbol = currencySymbol,
                        initialTab = recurringInitialTab,
                        isBalanceRevealed = isBalanceRevealed,
                        onRecordLoanPayment = { item, bank ->
                            viewModel.markRecurringPaid(
                                item = item,
                                bankAccountId = bank?.id ?: item.linkedBankAccountId,
                                bankName = bank?.bankName,
                                appContext = context
                            )
                        },
                        onAddRecurringItem = { item ->
                            viewModel.addRecurringItem(item)
                        },
                        onUpdateRecurringItem = { item ->
                            viewModel.updateRecurringItem(item)
                        },
                        onDeleteRecurringItem = { item ->
                            viewModel.deleteRecurringItem(item)
                        },
                        onAddLendMoney = {
                            showAddBorrowedSheet = true
                        },
                        onReceiveRepayment = { item, amt, method, bank, note ->
                            viewModel.recordBorrowedRepayment(
                                item = item,
                                amountReceived = amt,
                                paymentMethod = method,
                                bankAccountId = bank?.id,
                                bankName = bank?.bankName,
                                note = note
                            )
                        },
                        onEditBorrowedItem = { item -> viewModel.updateBorrowedItem(item) },
                        onDeleteBorrowedItem = { item -> viewModel.deleteBorrowedItem(item) },
                        onAddCustomCategory = { name, emoji, colorHex, isExpense ->
                            viewModel.addCustomCategory(
                                name = name,
                                emoji = emoji,
                                colorHex = colorHex,
                                isExpenseCategory = isExpense,
                                isForRecurring = true
                            )
                        }
                    )
                    5 -> MessagesScreen(
                        smsMessages = dashboardState.visibleSmsMessages,
                        isScanning = isScanningSms,
                        currencySymbol = currencySymbol,
                        mailState = mailState,
                        onInitMailState = { viewModel.initMailState(context) },
                        onScanInbox = { viewModel.scanSmsMessages(context) },
                        onScanMail = { viewModel.scanConnectedMail(context) },
                        onConnectImapMail = { providerLabel, host, port, email, appPassword ->
                            viewModel.connectAndScanImapMail(context, providerLabel, host, port, email, appPassword)
                        },
                        onConnectGmailOAuth = { email ->
                            viewModel.connectAndScanGmailOAuth(context, email)
                        },
                        onDisconnectMail = { viewModel.disconnectMail(context) },
                        onClearMailStatus = { viewModel.clearMailStatus() },
                        onAddFromSms = { sms ->
                            editingTransaction = null
                            prefillSmsForAdd = sms
                            showAddSheet = true
                        },
                        onDismissSms = { sms ->
                            viewModel.dismissSms(sms)
                        },
                        onParseManualSms = { sender, body, onDone ->
                            viewModel.parseAndSaveManualSms(sender, body, onDone)
                        },
                        onBeforeSystemPrompt = onBeforeExternalActivity
                    )
                    6 -> TransactionsScreen(
                        transactions = allTransactions,
                        dateFilter = dashboardState.dateFilter,
                        currencySymbol = currencySymbol,
                        onPreviousMonth = { viewModel.goToPreviousMonth() },
                        onNextMonth = { viewModel.goToNextMonth() },
                        onSelectMonthOffset = { offset -> viewModel.selectMonthOffset(offset) },
                        onSelectCustomRange = { from, to -> viewModel.selectCustomDateRange(from, to) },
                        onSelectAllTime = { viewModel.selectAllTime() },
                        onDeleteTransaction = { tx ->
                            viewModel.deleteTransaction(tx)
                        },
                        onEditTransaction = { tx ->
                            prefillSmsForAdd = null
                            editingTransaction = tx
                            showAddSheet = true
                        }
                    )
                    7 -> SettingsScreen(
                        viewModel = viewModel,
                        isBalanceRevealed = isBalanceRevealed,
                        onRequestRevealBalance = onRequestRevealBalance,
                        onNavigateToAccounts = { selectedTabIndex = 2 },
                        onMaskSettingChanged = onMaskSettingChanged,
                        onBeforeExternalActivity = onBeforeExternalActivity
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        AddTransactionSheet(
            creditCards = dashboardState.creditCards,
            bankAccounts = dashboardState.bankAccounts,
            customCategories = dashboardState.customCategories,
            currencySymbol = currencySymbol,
            defaultType = defaultSheetType,
            editingTransaction = editingTransaction,
            prefillSms = prefillSmsForAdd,
            onLendMoneySelected = {
                showAddSheet = false
                editingTransaction = null
                prefillSmsForAdd = null
                showAddBorrowedSheet = true
            },
            onAddCustomCategory = { name, emoji, colorHex, isExpense ->
                viewModel.addCustomCategory(
                    name = name,
                    emoji = emoji,
                    colorHex = colorHex,
                    isExpenseCategory = isExpense,
                    isForRecurring = false
                )
            },
            onDismiss = {
                showAddSheet = false
                editingTransaction = null
                prefillSmsForAdd = null
            },
            onSave = { title, amount, type, category, paymentMethod, cardId, bankId, bankName, note, dateMillis, smsHash, newAccountTypeChoice, newAccountName, newAccountLast4, newCardLimit, customCategoryName, customCategoryEmoji, toBankId, toBankName ->
                val existing = editingTransaction
                if (existing != null) {
                    viewModel.updateTransaction(
                        transaction = existing.copy(
                            title = title,
                            amount = amount,
                            type = type,
                            category = category,
                            paymentMethod = paymentMethod,
                            creditCardId = cardId,
                            bankAccountId = bankId,
                            bankName = bankName,
                            toBankAccountId = toBankId,
                            toBankName = toBankName,
                            note = note,
                            dateMillis = dateMillis,
                            customCategoryName = customCategoryName,
                            customCategoryEmoji = customCategoryEmoji
                        ),
                        appContext = context
                    )
                } else {
                    viewModel.addTransaction(
                        title = title,
                        amount = amount,
                        type = type,
                        category = category,
                        paymentMethod = paymentMethod,
                        creditCardId = cardId,
                        bankAccountId = bankId,
                        bankName = bankName,
                        note = note,
                        dateMillis = dateMillis,
                        smsHash = smsHash,
                        newAccountTypeChoice = newAccountTypeChoice,
                        newAccountName = newAccountName,
                        newAccountLast4 = newAccountLast4,
                        newCardLimit = newCardLimit,
                        appContext = context,
                        customCategoryName = customCategoryName,
                        customCategoryEmoji = customCategoryEmoji,
                        toBankAccountId = toBankId,
                        toBankName = toBankName
                    )
                }
            }
        )
    }

    if (showAddBorrowedSheet) {
        AddBorrowedSheet(
            bankAccounts = dashboardState.bankAccounts,
            currencySymbol = currencySymbol,
            onDismiss = { showAddBorrowedSheet = false },
            onSave = { items, myShareAmount, lentMethod, lentBankId, lentBankName, lentDateMillis, recordOutgoing, splitNote ->
                viewModel.addSplitLendRecords(
                    items = items,
                    myShareAmount = myShareAmount,
                    lentMethod = lentMethod,
                    lentBankAccountId = lentBankId,
                    lentBankName = lentBankName,
                    lentDateMillis = lentDateMillis,
                    recordOutgoingTransaction = recordOutgoing,
                    splitNote = splitNote
                )
            }
        )
    }
}
