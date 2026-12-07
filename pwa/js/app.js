import {
  BANK_COLORS,
  BankAccountType,
  CARD_GRADIENTS,
  Category,
  PaymentMethod,
  RecurringFrequency,
  RecurringType,
  TransactionType,
  argbLongToCss,
  escapeHtml,
  formatDateShort,
  formatDateTime,
  formatMoney,
  fromDateInputValue,
  getTxCategoryDisplay,
  toDateInputValue
} from './models.js';
import { computeMaxId, createEmptyStoreData, loadStoreData, saveStoreData } from './db.js';
import {
  BudgetAlertHelper,
  BudgetStatusState,
  DateFilterType,
  DateRangeHelper,
  RecurringPaymentState,
  RecurringScheduleHelper,
  SmsTransactionParser,
  buildBackupJson,
  buildExcelCsv,
  computeDashboardState,
  parseBackupJson
} from './logic.js';
import { renderDonutChartSvg, renderTrendBarChartSvg } from './charts.js';
import {
  clearBiometricPasskey,
  hasCustomPin,
  hasRegisteredBiometricPasskey,
  isPlatformBiometricSupported,
  registerBiometricPasskey,
  setCustomPin,
  verifyBiometricPasskey,
  verifyCustomPin
} from './security.js';
import { buildDemoDataset } from './demo.js';

/* ---------------- Inline SVG Icons (Zero external font dependencies) ---------------- */
const ICONS = {
  overview: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M3 10.5L12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/></svg>',
  analytics: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M21.21 15.89A10 10 0 1 1 8 2.83"/><path d="M22 12A10 10 0 0 0 12 2v10z"/></svg>',
  accounts: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M3 21h18"/><path d="M3 10h18"/><path d="M5 6l7-3 7 3"/><path d="M4 10v11"/><path d="M20 10v11"/><path d="M8 14v3"/><path d="M12 14v3"/><path d="M16 14v3"/></svg>',
  budgets: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M20 12V8H6a2 2 0 0 1-2-2c0-1.1.9-2 2-2h12v4"/><path d="M4 6v12c0 1.1.9 2 2 2h14v-4"/><path d="M18 12a2 2 0 0 0 0 4h4v-4h-4z"/></svg>',
  recurring: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12a9 9 0 0 0-9-9 9.75 9.75 0 0 0-6.74 2.74L3 8"/><path d="M3 3v5h5"/><path d="M3 12a9 9 0 0 0 9 9 9.75 9.75 0 0 0 6.74-2.74L21 16"/><path d="M16 16h5v5"/></svg>',
  messages: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="4" width="20" height="16" rx="2"/><path d="m22 7-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 7"/></svg>',
  history: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M4 2v20l2-1 2 1 2-1 2 1 2-1 2 1 2-1 2 1V2l-2 1-2-1-2 1-2-1-2 1-2-1-2 1Z"/><path d="M8 7h8"/><path d="M8 11h8"/><path d="M8 15h5"/></svg>',
  settings: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9c.26.6.77 1.02 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>',
  download: '<svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>',
  plus: '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>',
  eye: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z"/><circle cx="12" cy="12" r="3"/></svg>',
  eyeOff: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9.88 9.88a3 3 0 1 0 4.24 4.24"/><path d="M10.73 5.08A10.43 10.43 0 0 1 12 5c7 0 10 7 10 7a13.16 13.16 0 0 1-1.67 2.68"/><path d="M6.61 6.61A13.526 13.526 0 0 0 2 12s3 7 10 7a9.74 9.74 0 0 0 5.39-1.61"/><line x1="2" y1="2" x2="22" y2="22"/></svg>',
  lock: '<svg width="38" height="38" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="11" width="18" height="11" rx="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>'
};

/* ---------------- App State ---------------- */
let store = createEmptyStoreData();

const ui = {
  tab: 'overview', // overview | analytics | accounts | budgets | recurring | messages | history | settings
  recurringTab: 0, // 0: Recurring, 1: Loans, 2: Lent & Splits
  selectedBankId: null,
  dateFilter: DateRangeHelper.monthRange(0),
  isBalanceRevealed: true,
  isLocked: false,
  lockError: '',
  platformBioSupported: false,
  selectedDonutIndex: -1,
  selectedCardFilterId: null,
  historySearch: '',
  historyType: 'ALL',
  historyCategory: 'ALL',
  historyMethod: 'ALL',
  deferredInstallPrompt: null,
  installDismissed: false,
  swWaiting: null,
  modal: null
};

const appRoot = document.getElementById('app');
const modalRoot = document.getElementById('modal-root');
const lockRoot = document.getElementById('lock-root');
const toastRoot = document.getElementById('toast-root');

/* ---------------- Toasts & Notifications ---------------- */
function showToast(message, variant = 'info', duration = 3400) {
  const el = document.createElement('div');
  el.className = `toast ${variant === 'error' ? 'error' : variant === 'warn' ? 'warn' : ''}`;
  el.innerHTML = `<span>${escapeHtml(message)}</span>`;
  toastRoot.appendChild(el);
  setTimeout(() => {
    el.remove();
  }, duration);
}

async function evaluateBudgetAlertsAndNotify() {
  const currency = store.appPreferences.currencySymbol || '₹';
  const alerts = BudgetAlertHelper.checkAndCollectNotifications(store.budgets, store.transactions, currency);
  if (alerts.length === 0) return;

  for (const alert of alerts) {
    const target = store.budgets.find((b) => b.id === alert.budgetId);
    if (target) target.lastNotifiedKey = alert.tierKey;
    showToast(`${alert.title} — ${alert.body}`, alert.isOver ? 'error' : 'warn', 5000);
    if (typeof Notification !== 'undefined' && Notification.permission === 'granted') {
      try {
        new Notification(alert.title, {
          body: alert.body,
          icon: './icons/icon-192.png'
        });
      } catch {
        // Safari/iOS standalone fallback handled by toast
      }
    }
  }
  await persist();
}

async function persist() {
  store = await saveStoreData(store);
}

function nextEntityId() {
  const id = Number(store.nextId) || 1;
  store.nextId = id + 1;
  return id;
}

function applyTheme() {
  const theme = store.appPreferences.theme === 'light' ? 'light' : 'dark';
  document.documentElement.setAttribute('data-theme', theme);
  const meta = document.getElementById('meta-theme-color');
  if (meta) meta.setAttribute('content', theme === 'light' ? '#F8FAFC' : '#0B0F14');
}

/* ---------------- Browser & PWA Install Detection ---------------- */
function isStandalonePwa() {
  return window.matchMedia('(display-mode: standalone)').matches ||
    window.navigator.standalone === true;
}

function detectBrowserPlatform() {
  const ua = navigator.userAgent || '';
  const isIos = /iphone|ipad|ipod/i.test(ua) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
  const isSafari = /safari/i.test(ua) && !/chrome|crios|fxios|edg|opr|samsungbrowser/i.test(ua);
  const isFirefox = /firefox|fxios/i.test(ua);
  return { isIos, isSafari, isFirefox };
}

function downloadTextFile(filename, content, mimeType) {
  const blob = new Blob([content], { type: mimeType });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  setTimeout(() => {
    a.remove();
    URL.revokeObjectURL(url);
  }, 500);
}

/* ---------------- Repository Operations ---------------- */
function addOrUpdateTransaction(payload, editingId = null) {
  let finalBankId = payload.bankAccountId || null;
  let finalBankName = payload.bankName || null;
  let finalCardId = payload.creditCardId || null;
  let finalMethod = payload.paymentMethod || 'UPI';

  if (payload.newAccountName && payload.newAccountName.trim()) {
    const accName = payload.newAccountName.trim();
    const last4 = (payload.newAccountLast4 || '').replace(/\D/g, '').slice(0, 4);
    if (payload.newAccountTypeChoice === 'BANK') {
      const bankId = nextEntityId();
      store.bankAccounts.push({
        id: bankId,
        bankName: accName,
        accountHolder: '',
        accountNumberLast4: last4,
        accountType: 'SAVINGS',
        initialBalance: 0,
        colorHex: BANK_COLORS[store.bankAccounts.length % BANK_COLORS.length],
        isPrimary: store.bankAccounts.length === 0,
        createdAtMillis: Date.now()
      });
      finalBankId = bankId;
      finalBankName = accName;
      finalCardId = null;
    } else if (payload.newAccountTypeChoice === 'CARD') {
      const cardId = nextEntityId();
      const grad = CARD_GRADIENTS[store.creditCards.length % CARD_GRADIENTS.length];
      store.creditCards.push({
        id: cardId,
        cardName: `${accName} Card`,
        bankName: accName,
        last4Digits: last4 || '0000',
        creditLimit: Math.max(10000, Number(payload.newCardLimit) || 100000),
        billingCycleDay: 15,
        paymentDueDay: 5,
        cardGradientStart: grad.startLong,
        cardGradientEnd: grad.endLong,
        network: 'VISA'
      });
      finalCardId = cardId;
      finalBankId = null;
      finalBankName = null;
      finalMethod = 'CREDIT_CARD';
    }
  }

  const isSelfTransfer = payload.type === 'TRANSFER' && payload.toBankAccountId != null;

  if (editingId != null) {
    const idx = store.transactions.findIndex((t) => t.id === editingId);
    if (idx >= 0) {
      const old = store.transactions[idx];
      const keepBank = isSelfTransfer || (finalMethod !== 'CREDIT_CARD' && finalMethod !== 'CASH');
      const updated = {
        ...old,
        title: payload.title,
        amount: Number(payload.amount),
        type: payload.type,
        category: isSelfTransfer ? 'OTHER' : payload.category,
        paymentMethod: isSelfTransfer && finalMethod === 'CREDIT_CARD' ? 'UPI' : finalMethod,
        creditCardId: !isSelfTransfer && finalMethod === 'CREDIT_CARD' ? finalCardId : null,
        bankAccountId: keepBank ? finalBankId : null,
        bankName: keepBank ? finalBankName : null,
        toBankAccountId: isSelfTransfer ? Number(payload.toBankAccountId) : null,
        toBankName: isSelfTransfer ? (payload.toBankName || null) : null,
        dateMillis: payload.dateMillis,
        note: payload.note || '',
        customCategoryName: isSelfTransfer ? null : (payload.customCategoryName || null),
        customCategoryEmoji: isSelfTransfer ? null : (payload.customCategoryEmoji || null)
      };
      store.transactions[idx] = updated;

      if (old.borrowedItemId != null && old.type === 'INCOME') {
        const b = store.borrowedItems.find((x) => x.id === old.borrowedItemId);
        if (b) {
          const newRec = Math.max(0, b.amountReceived - old.amount + (updated.type === 'INCOME' ? updated.amount : 0));
          b.amountReceived = newRec;
          b.isSettled = newRec >= b.totalAmount - 0.001;
        }
      }
    }
  } else {
    const newId = nextEntityId();
    const keepBank = isSelfTransfer || (finalMethod !== 'CREDIT_CARD' && finalMethod !== 'CASH');
    store.transactions.push({
      id: newId,
      title: payload.title,
      amount: Number(payload.amount),
      type: payload.type,
      category: isSelfTransfer ? 'OTHER' : payload.category,
      paymentMethod: isSelfTransfer && finalMethod === 'CREDIT_CARD' ? 'UPI' : finalMethod,
      creditCardId: !isSelfTransfer && finalMethod === 'CREDIT_CARD' ? finalCardId : null,
      bankAccountId: keepBank ? finalBankId : null,
      bankName: keepBank ? finalBankName : null,
      toBankAccountId: isSelfTransfer ? Number(payload.toBankAccountId) : null,
      toBankName: isSelfTransfer ? (payload.toBankName || null) : null,
      dateMillis: payload.dateMillis || Date.now(),
      note: payload.note || '',
      isRecurring: false,
      recurringItemId: null,
      borrowedItemId: null,
      smsHash: payload.smsHash || null,
      customCategoryName: isSelfTransfer ? null : (payload.customCategoryName || null),
      customCategoryEmoji: isSelfTransfer ? null : (payload.customCategoryEmoji || null)
    });

    if (payload.smsHash) {
      const sms = store.processedSms.find((s) => s.smsHash === payload.smsHash);
      if (sms) {
        sms.isAdded = true;
        sms.isDismissed = false;
        sms.linkedTransactionId = newId;
      }
    }
  }
}

function deleteTransaction(txId) {
  const idx = store.transactions.findIndex((t) => t.id === txId);
  if (idx < 0) return;
  const tx = store.transactions[idx];
  store.transactions.splice(idx, 1);

  if (tx.recurringItemId != null) {
    const rec = store.recurringItems.find((r) => r.id === tx.recurringItemId);
    if (rec) {
      rec.paidTenureMonths = Math.max(0, (rec.paidTenureMonths || 0) - 1);
      rec.nextDueDateMillis = RecurringScheduleHelper.rewindOneCycle(rec.nextDueDateMillis, rec.dueDayOfMonth, rec.frequency);
      const prev = store.transactions
        .filter((t) => t.recurringItemId === rec.id)
        .sort((a, b) => b.dateMillis - a.dateMillis)[0];
      rec.lastPaidMillis = prev ? prev.dateMillis : null;
      rec.isActive = true;
    }
  }

  if (tx.borrowedItemId != null && tx.type === 'INCOME') {
    const b = store.borrowedItems.find((x) => x.id === tx.borrowedItemId);
    if (b) {
      b.amountReceived = Math.max(0, b.amountReceived - tx.amount);
      b.isSettled = b.amountReceived >= b.totalAmount - 0.001;
    }
  }

  if (tx.smsHash) {
    const sms = store.processedSms.find((s) => s.smsHash === tx.smsHash);
    if (sms) {
      sms.isAdded = false;
      sms.linkedTransactionId = null;
    }
  }
}

function addCustomCategory(name, emoji, colorHex = 0xFF10B981, isExpenseCategory = true, isForRecurring = true) {
  const clean = (name || '').trim();
  if (!clean) return null;
  const existing = store.customCategories.find(
    (c) => c.name.toLowerCase() === clean.toLowerCase() && c.isExpenseCategory === isExpenseCategory
  );
  if (existing) {
    existing.emoji = emoji || existing.emoji;
    existing.colorHex = colorHex;
    existing.isForRecurring = existing.isForRecurring || isForRecurring;
    return existing;
  }
  const created = {
    id: nextEntityId(),
    name: clean,
    emoji: emoji || '🏷️',
    colorHex,
    isExpenseCategory,
    isForRecurring,
    createdAtMillis: Date.now()
  };
  store.customCategories.push(created);
  return created;
}

/* ---------------- Rendering Helpers ---------------- */
function renderDateFilterBar(state) {
  const df = state.dateFilter;
  const isCurrentMonth = df.type === DateFilterType.MONTH && df.monthOffset === 0;
  const isPrevMonth = df.type === DateFilterType.MONTH && df.monthOffset === 1;
  const isAllTime = df.type === DateFilterType.ALL_TIME;
  const isCustom = df.type === DateFilterType.CUSTOM_RANGE;

  return `
    <div class="filter-bar">
      <div class="row-gap" style="gap:6px;">
        <button type="button" class="btn btn-outline btn-sm" data-action="prev-month" title="Previous Month">◀</button>
        <span style="font-weight:800;font-size:13.5px;min-width:110px;text-align:center;">📅 ${escapeHtml(df.label)}</span>
        <button type="button" class="btn btn-outline btn-sm" data-action="next-month" ${isCurrentMonth ? 'disabled style="opacity:0.45;cursor:not-allowed;"' : ''} title="Next Month">▶</button>
      </div>
      <div class="row-gap" style="gap:6px;">
        <button type="button" class="chip ${isCurrentMonth ? 'active' : ''}" data-action="month-offset" data-offset="0">This Month</button>
        <button type="button" class="chip ${isPrevMonth ? 'active' : ''}" data-action="month-offset" data-offset="1">Last Month</button>
        <button type="button" class="chip ${isCustom ? 'active' : ''}" data-action="open-custom-range">Custom</button>
        <button type="button" class="chip ${isAllTime ? 'active' : ''}" data-action="all-time">All Time</button>
      </div>
    </div>
  `;
}

function renderTransactionRow(tx, state, currency, revealed) {
  const isSelfTransfer = tx.type === 'TRANSFER' && tx.toBankAccountId != null;
  const catDisp = isSelfTransfer ? { name: 'Self Transfer', emoji: '⇄' } : getTxCategoryDisplay(tx);
  const pm = PaymentMethod[tx.paymentMethod] || PaymentMethod.UPI;
  const sign = tx.type === 'INCOME' ? '+' : tx.type === 'TRANSFER' ? '⇄ ' : '-';
  const cls = tx.type === 'INCOME' ? 'income' : tx.type === 'TRANSFER' ? 'transfer' : 'expense';
  const card = tx.creditCardId ? state.creditCards.find((c) => c.id === tx.creditCardId) : null;
  const sourceLabel = isSelfTransfer
    ? `${tx.bankName || 'Bank'} → ${tx.toBankName || 'Bank'}`
    : (card ? `${card.cardName} ••${card.last4Digits}` : (tx.bankName || pm.displayName));

  return `
    <div class="tx-item">
      <div class="tx-emoji">${escapeHtml(catDisp.emoji)}</div>
      <div class="tx-body">
        <div class="tx-title">${escapeHtml(tx.title)}</div>
        <div class="tx-meta">
          <span>${escapeHtml(catDisp.name)}</span>
          <span>•</span>
          <span>${pm.icon} ${escapeHtml(sourceLabel)}</span>
          <span>•</span>
          <span>${formatDateTime(tx.dateMillis)}</span>
        </div>
        ${tx.note ? `<div class="tx-meta" style="color:var(--text-muted);">${escapeHtml(tx.note)}</div>` : ''}
      </div>
      <div class="tx-right">
        <div class="tx-amount ${cls}">${sign}${formatMoney(tx.amount, currency, revealed)}</div>
        <div class="tx-actions">
          <button type="button" class="mini-icon-btn" data-action="edit-tx" data-id="${tx.id}" title="Edit">✏️</button>
          <button type="button" class="mini-icon-btn del" data-action="delete-tx" data-id="${tx.id}" title="Delete">🗑️</button>
        </div>
      </div>
    </div>
  `;
}

/* ---------------- Screen Views ---------------- */
function renderOverview(state) {
  const currency = store.appPreferences.currencySymbol || '₹';
  const revealed = ui.isBalanceRevealed;
  const activeBank = state.bankAccounts.find((b) => b.id === state.selectedBankId);
  const canInstall = !isStandalonePwa() && !ui.installDismissed;

  let expDiffBadge = '';
  if (state.previousPeriodExpense > 0 && state.dateFilter.type !== DateFilterType.ALL_TIME) {
    const pctDiff = Math.round(((state.monthlyExpense - state.previousPeriodExpense) / state.previousPeriodExpense) * 100);
    const up = pctDiff > 0;
    expDiffBadge = `<span class="pill ${up ? 'pill-red' : 'pill-green'}" style="margin-top:4px;">${up ? '▲' : '▼'} ${Math.abs(pctDiff)}% vs prev</span>`;
  }

  return `
    <div class="stack-md">
      <div class="top-bar">
        <div>
          <div class="top-bar-subtitle">Total Wealth &amp; Tracking</div>
          <h1 class="top-bar-title">Financial Overview</h1>
        </div>
        <div class="icon-actions">
          <button type="button" class="icon-btn" data-action="nav" data-tab="history" title="Transaction History">${ICONS.history}</button>
          <button type="button" class="icon-btn primary-tint" data-action="nav" data-tab="messages" title="Smart SMS Messages">
            ${ICONS.messages}
            ${state.pendingSmsCount > 0 ? `<span class="badge-dot">${state.pendingSmsCount > 9 ? '9+' : state.pendingSmsCount}</span>` : ''}
          </button>
          <button type="button" class="icon-btn income-tint" data-action="export-csv" title="Export Excel CSV Report">${ICONS.download}</button>
          <button type="button" class="icon-btn" data-action="nav" data-tab="settings" title="Settings">${ICONS.settings}</button>
        </div>
      </div>

      ${canInstall ? `
        <div class="install-banner">
          <div>
            <div style="font-weight:800;font-size:13.5px;">Install MoneyTracker as an App</div>
            <div style="font-size:12px;color:var(--text-secondary);">Works offline across Chrome, Edge, Safari &amp; Firefox with instant launch.</div>
          </div>
          <div class="row-gap" style="gap:6px;flex-shrink:0;">
            <button type="button" class="btn btn-primary btn-sm" data-action="install-pwa">Install</button>
            <button type="button" class="btn btn-outline btn-sm" data-action="dismiss-install">Later</button>
          </div>
        </div>
      ` : ''}

      ${ui.swWaiting ? `
        <div class="install-banner">
          <div style="font-size:13px;font-weight:700;">A new version of MoneyTracker PWA is ready.</div>
          <button type="button" class="btn btn-primary btn-sm" data-action="apply-sw-update">Update Now</button>
        </div>
      ` : ''}

      ${renderDateFilterBar(state)}

      ${state.bankAccounts.length > 0 ? `
        <div class="h-scroll">
          <button type="button" class="chip ${state.selectedBankId == null ? 'active' : ''}" data-action="filter-bank" data-bank-id="">
            🏦 All Accounts
          </button>
          ${state.bankAccounts.map((b) => `
            <button type="button" class="chip ${state.selectedBankId === b.id ? 'active' : ''}" data-action="filter-bank" data-bank-id="${b.id}">
              ${escapeHtml(b.bankName)}${b.accountNumberLast4 ? ` ••${escapeHtml(b.accountNumberLast4)}` : ''}
            </button>
          `).join('')}
        </div>
      ` : ''}

      <div class="hero-card">
        <div class="row-between">
          <span class="hero-label">${activeBank ? `${escapeHtml(activeBank.bankName)} Balance` : 'Combined Net Balance'}</span>
          <button type="button" class="btn btn-sm" style="background:rgba(255,255,255,0.12);color:#fff;" data-action="toggle-reveal">
            ${revealed ? ICONS.eyeOff : ICONS.eye} ${revealed ? 'Hide' : 'Reveal'}
          </button>
        </div>
        <div class="hero-balance">
          <span>${formatMoney(state.totalBalance, currency, revealed)}</span>
          ${expDiffBadge}
        </div>
        <div class="hero-metrics">
          <div class="hero-metric-box">
            <div class="hero-metric-title">Period Income</div>
            <div class="hero-metric-val text-income">+${formatMoney(state.monthlyIncome, currency, revealed)}</div>
          </div>
          <div class="hero-metric-box">
            <div class="hero-metric-title">Period Expense</div>
            <div class="hero-metric-val text-expense">-${formatMoney(state.monthlyExpense, currency, revealed)}</div>
          </div>
          <div class="hero-metric-box">
            <div class="hero-metric-title">Card Spend (${escapeHtml(state.dateFilter.label)})</div>
            <div class="hero-metric-val" style="color:#FBBF24;">${formatMoney(state.monthlyCreditCardSpend, currency, revealed)}</div>
          </div>
        </div>
      </div>

      <div class="quick-actions">
        <button type="button" class="quick-action-btn expense" data-action="open-add-tx" data-type="EXPENSE">➖ Add Expense</button>
        <button type="button" class="quick-action-btn income" data-action="open-add-tx" data-type="INCOME">➕ Add Income</button>
        <button type="button" class="quick-action-btn" data-action="open-add-tx" data-type="TRANSFER">⇄ Self Transfer</button>
        <button type="button" class="quick-action-btn" data-action="open-add-borrowed">🤝 Split / Lend</button>
      </div>

      ${state.budgetAlertCount > 0 ? `
        <div class="card" style="border-color:rgba(245,158,11,0.5);background:var(--warning-muted);">
          <div class="row-between">
            <div>
              <div style="font-weight:800;font-size:14px;">⚠️ ${state.budgetAlertCount} Budget Threshold Alert${state.budgetAlertCount > 1 ? 's' : ''}</div>
              <div style="font-size:12.5px;color:var(--text-secondary);">One or more monthly budgets are near or over their spending limit.</div>
            </div>
            <button type="button" class="btn btn-warning btn-sm" data-action="nav" data-tab="budgets">Review</button>
          </div>
        </div>
      ` : ''}

      ${state.bankCashFlows.length > 0 ? `
        <div>
          <div class="section-header">
            <h2 class="section-title">Bank Accounts</h2>
            <button type="button" class="text-link" data-action="nav" data-tab="accounts">Manage →</button>
          </div>
          <div class="h-scroll">
            ${state.bankCashFlows.map((bf) => `
              <div class="card" style="min-width:220px;flex:0 0 auto;border-top:3px solid ${escapeHtml(bf.bank.colorHex || '#10B981')};">
                <div class="row-between">
                  <span style="font-weight:800;font-size:14px;">${escapeHtml(bf.bank.bankName)}</span>
                  <span class="pill pill-slate">${bf.bank.accountNumberLast4 ? `••${escapeHtml(bf.bank.accountNumberLast4)}` : escapeHtml(BankAccountType[bf.bank.accountType]?.displayName || 'Bank')}</span>
                </div>
                <div style="font-size:19px;font-weight:800;margin:8px 0 6px;">${formatMoney(bf.currentBalance, currency, revealed)}</div>
                <div style="font-size:11.5px;color:var(--text-secondary);display:flex;justify-content:space-between;">
                  <span class="text-income">+${formatMoney(bf.totalInflow, currency, revealed)}</span>
                  <span class="text-expense">-${formatMoney(bf.totalOutflow, currency, revealed)}</span>
                </div>
              </div>
            `).join('')}
          </div>
        </div>
      ` : ''}

      <div class="grid-2">
        <div class="card">
          <div class="section-header">
            <h2 class="section-title">🔄 Upcoming &amp; EMIs</h2>
            <button type="button" class="text-link" data-action="nav" data-tab="recurring">View All →</button>
          </div>
          ${state.upcomingRecurring.length === 0 ? `
            <div style="font-size:13px;color:var(--text-secondary);">No active recurring items or loans.</div>
          ` : `
            <div class="stack-sm">
              ${state.upcomingRecurring.slice(0, 3).map((rec) => {
                const st = RecurringScheduleHelper.getStatus(rec);
                const pillCls = st.state === 'OVERDUE' ? 'pill-red' : st.state === 'DUE_TODAY' || st.state === 'DUE_SOON' ? 'pill-amber' : st.state === 'PAID_THIS_MONTH' ? 'pill-green' : 'pill-slate';
                const isCredit = RecurringType[rec.recurringType]?.isCredit;
                return `
                  <div class="card-elevated row-between">
                    <div style="min-width:0;">
                      <div style="font-weight:700;font-size:13.5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${escapeHtml(rec.title)}</div>
                      <div style="font-size:11.5px;color:var(--text-secondary);">${escapeHtml(st.detailText)}</div>
                    </div>
                    <div style="text-align:right;flex-shrink:0;">
                      <div style="font-weight:800;font-size:13.5px;" class="${isCredit ? 'text-income' : ''}">${isCredit ? '+' : ''}${formatMoney(rec.amount, currency, revealed)}</div>
                      <span class="pill ${pillCls}">${escapeHtml(st.badgeText)}</span>
                    </div>
                  </div>
                `;
              }).join('')}
            </div>
          `}
        </div>

        <div class="card">
          <div class="section-header">
            <h2 class="section-title">🤝 Money Lent &amp; Splits</h2>
            <button type="button" class="text-link" data-action="open-lent-tab">Manage →</button>
          </div>
          <div class="row-between" style="margin-bottom:10px;">
            <div>
              <div style="font-size:12px;color:var(--text-secondary);">Pending Receivable</div>
              <div style="font-size:20px;font-weight:800;" class="text-income">${formatMoney(state.totalBorrowedPending, currency, revealed)}</div>
            </div>
            <div style="text-align:right;">
              <div style="font-size:12px;color:var(--text-secondary);">${state.pendingLentCount} pending</div>
              ${state.overdueLentCount > 0 ? `<span class="pill pill-red">${state.overdueLentCount} overdue</span>` : ''}
            </div>
          </div>
          <button type="button" class="btn btn-outline btn-sm" style="width:100%;" data-action="open-add-borrowed">+ Record Lent / Split Bill</button>
        </div>
      </div>

      ${state.allTransactions.length === 0 && state.bankAccounts.length === 0 ? `
        <div class="card" style="border-style:dashed;">
          <div class="row-between" style="flex-wrap:wrap;gap:12px;">
            <div>
              <div style="font-weight:800;font-size:15px;">👋 Welcome to MoneyTracker PWA</div>
              <div style="font-size:13px;color:var(--text-secondary);">Start adding transactions, restore an Android JSON backup in Settings, or load sample data to explore all charts.</div>
            </div>
            <button type="button" class="btn btn-primary btn-sm" data-action="load-demo">Load Sample Data</button>
          </div>
        </div>
      ` : ''}

      <div>
        <div class="section-header">
          <h2 class="section-title">Recent Transactions (${state.periodTransactions.length})</h2>
          <button type="button" class="text-link" data-action="nav" data-tab="history">See Full History →</button>
        </div>
        ${state.recentTransactions.length === 0 ? `
          <div class="card empty-state">
            <div class="empty-emoji">🧾</div>
            <div>No transactions in ${escapeHtml(state.dateFilter.label)}.</div>
          </div>
        ` : `
          <div class="stack-sm">
            ${state.recentTransactions.map((tx) => renderTransactionRow(tx, state, currency, revealed)).join('')}
          </div>
        `}
      </div>
    </div>
  `;
}

function renderAnalytics(state) {
  const currency = store.appPreferences.currencySymbol || '₹';
  const revealed = ui.isBalanceRevealed;
  const savings = state.monthlyIncome - state.monthlyExpense;
  const savingsRatio = state.monthlyIncome > 0 ? Math.round((savings / state.monthlyIncome) * 100) : 0;

  const daysInPeriod = state.dateFilter.type === DateFilterType.ALL_TIME
    ? 30
    : Math.max(1, Math.round((Math.min(Date.now(), state.dateFilter.endMillis) - state.dateFilter.startMillis) / 86400000) + 1);
  const dailyBurn = state.monthlyExpense / daysInPeriod;
  const projectedMonthly = dailyBurn * 30;
  const totalPaymentMethod = state.paymentBreakdown.reduce((s, p) => s + p.totalAmount, 0) || 1;

  return `
    <div class="stack-md">
      <div class="top-bar">
        <div>
          <div class="top-bar-subtitle">Insights &amp; Trends</div>
          <h1 class="top-bar-title">Visual Analytics</h1>
        </div>
      </div>

      ${renderDateFilterBar(state)}

      ${state.bankAccounts.length > 0 ? `
        <div class="h-scroll">
          <button type="button" class="chip ${state.selectedBankId == null ? 'active' : ''}" data-action="filter-bank" data-bank-id="">All Accounts</button>
          ${state.bankAccounts.map((b) => `
            <button type="button" class="chip ${state.selectedBankId === b.id ? 'active' : ''}" data-action="filter-bank" data-bank-id="${b.id}">${escapeHtml(b.bankName)}</button>
          `).join('')}
        </div>
      ` : ''}

      <div class="grid-3">
        <div class="card">
          <div style="font-size:12px;color:var(--text-secondary);font-weight:700;">Savings Ratio</div>
          <div style="font-size:24px;font-weight:800;margin:4px 0;" class="${savings >= 0 ? 'text-income' : 'text-expense'}">${savingsRatio}%</div>
          <div class="progress-track">
            <div class="progress-fill" style="width:${Math.min(100, Math.max(0, savingsRatio))}%;background:${savings >= 0 ? 'var(--income)' : 'var(--expense)'};"></div>
          </div>
          <div style="font-size:12px;color:var(--text-secondary);margin-top:6px;">Surplus: ${formatMoney(savings, currency, revealed)}</div>
        </div>
        <div class="card">
          <div style="font-size:12px;color:var(--text-secondary);font-weight:700;">Avg Daily Burn Rate</div>
          <div style="font-size:24px;font-weight:800;margin:4px 0;">${formatMoney(dailyBurn, currency, revealed)}</div>
          <div style="font-size:12px;color:var(--text-secondary);">Across ${daysInPeriod} day${daysInPeriod > 1 ? 's' : ''}</div>
        </div>
        <div class="card">
          <div style="font-size:12px;color:var(--text-secondary);font-weight:700;">Projected 30-Day Spend</div>
          <div style="font-size:24px;font-weight:800;margin:4px 0;color:var(--warning);">${formatMoney(projectedMonthly, currency, revealed)}</div>
          <div style="font-size:12px;color:var(--text-secondary);">At current burn pace</div>
        </div>
      </div>

      <div class="grid-2">
        <div class="card">
          <div class="section-header">
            <h2 class="section-title">Category Breakdown</h2>
            ${ui.selectedDonutIndex >= 0 ? `<button type="button" class="text-link" data-action="clear-donut">Reset</button>` : ''}
          </div>
          ${renderDonutChartSvg(state.categoryAnalytics, state.monthlyExpense, currency, revealed, ui.selectedDonutIndex)}
        </div>

        <div class="stack-md">
          <div class="card">
            <div class="section-header">
              <h2 class="section-title">6-Month Income vs Expense</h2>
            </div>
            ${renderTrendBarChartSvg(state.trendData, currency, revealed)}
          </div>

          <div class="card">
            <div class="section-header">
              <h2 class="section-title">Payment Rail Breakdown</h2>
            </div>
            ${state.paymentBreakdown.length === 0 ? `
              <div style="font-size:13px;color:var(--text-secondary);">No expenses recorded in this period.</div>
            ` : `
              <div class="stack-sm">
                ${state.paymentBreakdown.map((pm) => {
                  const pct = Math.round((pm.totalAmount / totalPaymentMethod) * 100);
                  return `
                    <div>
                      <div class="row-between" style="font-size:13px;font-weight:700;margin-bottom:4px;">
                        <span>${pm.info.icon} ${escapeHtml(pm.info.displayName)}</span>
                        <span>${formatMoney(pm.totalAmount, currency, revealed)} (${pct}%)</span>
                      </div>
                      <div class="progress-track">
                        <div class="progress-fill" style="width:${pct}%;background:var(--primary);"></div>
                      </div>
                    </div>
                  `;
                }).join('')}
              </div>
            `}
          </div>
        </div>
      </div>
    </div>
  `;
}

function renderAccounts(state) {
  const currency = store.appPreferences.currencySymbol || '₹';
  const revealed = ui.isBalanceRevealed;
  const totalOutstanding = Object.values(state.cardOutstandingMap).reduce((s, v) => s + v, 0);
  const totalLimit = state.creditCards.reduce((s, c) => s + (Number(c.creditLimit) || 0), 0);
  const totalUtil = totalLimit > 0 ? Math.round((totalOutstanding / totalLimit) * 100) : 0;

  const filteredCardTx = ui.selectedCardFilterId
    ? state.periodTransactions.filter((t) => t.creditCardId === ui.selectedCardFilterId)
    : [];

  return `
    <div class="stack-md">
      <div class="top-bar">
        <div>
          <div class="top-bar-subtitle">Banks &amp; Credit Cards</div>
          <h1 class="top-bar-title">Accounts Hub</h1>
        </div>
        <div class="row-gap" style="gap:8px;">
          <button type="button" class="btn btn-outline btn-sm" data-action="open-add-bank">+ Bank</button>
          <button type="button" class="btn btn-primary btn-sm" data-action="open-add-card">+ Card</button>
        </div>
      </div>

      ${renderDateFilterBar(state)}

      <div>
        <div class="section-header">
          <h2 class="section-title">🏦 Bank Accounts (${state.bankCashFlows.length})</h2>
          ${state.bankCashFlows.length >= 2 ? `<button type="button" class="btn btn-outline btn-sm" data-action="open-add-tx" data-type="TRANSFER">⇄ Self Transfer</button>` : ''}
        </div>
        ${state.bankCashFlows.length === 0 ? `
          <div class="card empty-state">
            <div class="empty-emoji">🏦</div>
            <div>No bank accounts added yet. Add your primary savings, salary, or cash wallet.</div>
            <button type="button" class="btn btn-primary btn-sm" style="margin-top:12px;" data-action="open-add-bank">+ Add Bank Account</button>
          </div>
        ` : `
          <div class="grid-2">
            ${state.bankCashFlows.map((bf) => `
              <div class="card" style="border-left:4px solid ${escapeHtml(bf.bank.colorHex || '#10B981')};">
                <div class="row-between">
                  <div>
                    <div style="font-weight:800;font-size:16px;">${escapeHtml(bf.bank.bankName)}</div>
                    <div style="font-size:12px;color:var(--text-secondary);">
                      ${escapeHtml(BankAccountType[bf.bank.accountType]?.displayName || 'Savings')}
                      ${bf.bank.accountNumberLast4 ? ` • ••${escapeHtml(bf.bank.accountNumberLast4)}` : ''}
                    </div>
                  </div>
                  <div class="row-gap" style="gap:4px;">
                    <button type="button" class="mini-icon-btn" data-action="edit-bank" data-id="${bf.bank.id}" title="Edit Bank">✏️</button>
                    <button type="button" class="mini-icon-btn del" data-action="delete-bank" data-id="${bf.bank.id}" title="Delete Bank">🗑️</button>
                  </div>
                </div>
                <div style="font-size:24px;font-weight:800;margin:10px 0 8px;">${formatMoney(bf.currentBalance, currency, revealed)}</div>
                <div class="row-between" style="font-size:12px;color:var(--text-secondary);">
                  <span>Inflow: <strong class="text-income">+${formatMoney(bf.totalInflow, currency, revealed)}</strong></span>
                  <span>Outflow: <strong class="text-expense">-${formatMoney(bf.totalOutflow, currency, revealed)}</strong></span>
                </div>
              </div>
            `).join('')}
          </div>
        `}
      </div>

      <div>
        <div class="section-header">
          <h2 class="section-title">💳 Credit Cards (${state.creditCards.length})</h2>
          ${state.creditCards.length > 0 ? `
            <span class="pill ${totalUtil > 60 ? 'pill-red' : totalUtil >= 30 ? 'pill-amber' : 'pill-green'}">
              Total Unpaid: ${formatMoney(totalOutstanding, currency, revealed)} (${totalUtil}%)
            </span>
          ` : ''}
        </div>
        ${state.creditCards.length === 0 ? `
          <div class="card empty-state">
            <div class="empty-emoji">💳</div>
            <div>No credit cards added yet. Track billing cycles, limits, utilization &amp; bill settlements.</div>
            <button type="button" class="btn btn-primary btn-sm" style="margin-top:12px;" data-action="open-add-card">+ Add Credit Card</button>
          </div>
        ` : `
          <div class="grid-2">
            ${state.creditCards.map((card) => {
              const unpaid = state.cardOutstandingMap[card.id] || 0;
              const periodSpend = state.cardSpendMap[card.id] || 0;
              const limit = Math.max(1, card.creditLimit || 50000);
              const util = Math.min(100, Math.round((unpaid / limit) * 100));
              const utilColor = util > 60 ? 'var(--expense)' : util >= 30 ? 'var(--warning)' : 'var(--income)';
              const startC = argbLongToCss(card.cardGradientStart, '#064E3B');
              const endC = argbLongToCss(card.cardGradientEnd, '#10B981');
              const isSelected = ui.selectedCardFilterId === card.id;
              return `
                <div class="stack-sm">
                  <div class="cc-visual" style="background:linear-gradient(135deg, ${startC}, ${endC});">
                    <div class="row-between">
                      <div>
                        <div style="font-size:12px;opacity:0.85;font-weight:600;">${escapeHtml(card.bankName || 'Bank')}</div>
                        <div style="font-size:17px;font-weight:800;">${escapeHtml(card.cardName)}</div>
                      </div>
                      <span class="cc-network">${escapeHtml(card.network || 'VISA')}</span>
                    </div>
                    <div style="font-size:17px;letter-spacing:0.18em;font-weight:700;margin:18px 0 14px;">•••• •••• •••• ${escapeHtml(card.last4Digits || '0000')}</div>
                    <div class="row-between" style="font-size:12px;opacity:0.9;">
                      <span>Unpaid: <strong>${formatMoney(unpaid, currency, revealed)}</strong></span>
                      <span>Limit: ${formatMoney(limit, currency, revealed)}</span>
                    </div>
                    <div class="progress-track" style="margin-top:8px;background:rgba(255,255,255,0.18);">
                      <div class="progress-fill" style="width:${util}%;background:${utilColor};"></div>
                    </div>
                    <div class="row-between" style="font-size:11px;opacity:0.85;margin-top:8px;">
                      <span>Cycle: ${card.billingCycleDay}th • Due: ${card.paymentDueDay}th</span>
                      <span>Period Spend: ${formatMoney(periodSpend, currency, revealed)} (${util}% used)</span>
                    </div>
                  </div>
                  <div class="row-between">
                    <button type="button" class="btn btn-primary btn-sm" data-action="open-settle-card" data-id="${card.id}">💸 Pay / Settle Bill</button>
                    <div class="row-gap" style="gap:6px;">
                      <button type="button" class="btn btn-outline btn-sm" data-action="toggle-card-tx" data-id="${card.id}">${isSelected ? 'Hide Txns' : 'View Txns'}</button>
                      <button type="button" class="btn btn-outline btn-sm" data-action="delete-card" data-id="${card.id}">🗑️</button>
                    </div>
                  </div>
                </div>
              `;
            }).join('')}
          </div>
        `}
      </div>

      ${ui.selectedCardFilterId ? `
        <div class="card">
          <div class="section-header">
            <h2 class="section-title">Card Transactions (${filteredCardTx.length})</h2>
            <button type="button" class="text-link" data-action="toggle-card-tx" data-id="${ui.selectedCardFilterId}">Close</button>
          </div>
          ${filteredCardTx.length === 0 ? '<div class="text-muted" style="font-size:13px;">No transactions on this card in the selected period.</div>' : `
            <div class="stack-sm">
              ${filteredCardTx.map((tx) => renderTransactionRow(tx, state, currency, revealed)).join('')}
            </div>
          `}
        </div>
      ` : ''}
    </div>
  `;
}

function renderBudgets(state) {
  const currency = store.appPreferences.currencySymbol || '₹';
  const revealed = ui.isBalanceRevealed;
  const notifSupported = typeof Notification !== 'undefined';
  const notifPerm = notifSupported ? Notification.permission : 'unsupported';

  return `
    <div class="stack-md">
      <div class="top-bar">
        <div>
          <div class="top-bar-subtitle">Limits &amp; Threshold Alerts</div>
          <h1 class="top-bar-title">Monthly Budgets</h1>
        </div>
        <button type="button" class="btn btn-primary btn-sm" data-action="open-add-budget">+ Set Budget</button>
      </div>

      ${renderDateFilterBar(state)}

      ${notifSupported && notifPerm !== 'granted' ? `
        <div class="card row-between" style="flex-wrap:wrap;gap:10px;">
          <div>
            <div style="font-weight:700;font-size:13.5px;">🔔 Enable Browser Budget Alerts</div>
            <div style="font-size:12px;color:var(--text-secondary);">Receive desktop/mobile notifications when spending hits your threshold.</div>
          </div>
          <button type="button" class="btn btn-outline btn-sm" data-action="request-notif">Enable Alerts</button>
        </div>
      ` : ''}

      ${state.budgetProgressList.length === 0 ? `
        <div class="card empty-state">
          <div class="empty-emoji">🎯</div>
          <div>No budgets configured yet. Create an Overall Monthly Budget or per-category limits.</div>
          <button type="button" class="btn btn-primary btn-sm" style="margin-top:12px;" data-action="open-add-budget">+ Create First Budget</button>
        </div>
      ` : `
        <div class="grid-2">
          ${state.budgetProgressList.map((bp) => {
            const color = bp.state === BudgetStatusState.EXCEEDED
              ? 'var(--expense)'
              : bp.state === BudgetStatusState.ALMOST_COMPLETE
                ? 'var(--warning)'
                : 'var(--income)';
            const pillCls = bp.state === BudgetStatusState.EXCEEDED
              ? 'pill-red'
              : bp.state === BudgetStatusState.ALMOST_COMPLETE
                ? 'pill-amber'
                : 'pill-green';
            const statusText = bp.state === BudgetStatusState.EXCEEDED
              ? 'EXCEEDED'
              : bp.state === BudgetStatusState.ALMOST_COMPLETE
                ? 'NEAR LIMIT'
                : 'ON TRACK';
            return `
              <div class="card">
                <div class="row-between">
                  <div class="row-gap" style="gap:8px;">
                    <span style="font-size:22px;">${escapeHtml(bp.display.emoji)}</span>
                    <div>
                      <div style="font-weight:800;font-size:15px;">${escapeHtml(bp.display.name)}</div>
                      <div style="font-size:11.5px;color:var(--text-secondary);">Alert at ${bp.budget.alertThresholdPercent}%</div>
                    </div>
                  </div>
                  <div class="row-gap" style="gap:6px;">
                    <span class="pill ${pillCls}">${statusText} (${bp.percentUsed}%)</span>
                    <button type="button" class="mini-icon-btn del" data-action="delete-budget" data-id="${bp.budget.id}" title="Delete Budget">🗑️</button>
                  </div>
                </div>
                <div style="margin:12px 0 8px;" class="row-between">
                  <span style="font-weight:800;font-size:16px;">${formatMoney(bp.spentAmount, currency, revealed)} <span style="font-weight:500;font-size:12.5px;color:var(--text-secondary);">of ${formatMoney(bp.budget.monthlyLimit, currency, revealed)}</span></span>
                  <span style="font-size:12px;color:var(--text-secondary);">Left: ${formatMoney(bp.remainingAmount, currency, revealed)}</span>
                </div>
                <div class="progress-track">
                  <div class="progress-fill" style="width:${Math.round(bp.progressRatio * 100)}%;background:${color};"></div>
                </div>
              </div>
            `;
          }).join('')}
        </div>
      `}
    </div>
  `;
}

function renderRecurring(state) {
  const currency = store.appPreferences.currencySymbol || '₹';
  const revealed = ui.isBalanceRevealed;
  const sub = ui.recurringTab;

  const renderRecCard = (rec) => {
    const st = RecurringScheduleHelper.getStatus(rec);
    const typeInfo = RecurringType[rec.recurringType] || RecurringType.SUBSCRIPTION;
    const isCredit = typeInfo.isCredit;
    const pillCls = st.state === 'OVERDUE'
      ? 'pill-red'
      : st.state === 'DUE_TODAY' || st.state === 'DUE_SOON'
        ? 'pill-amber'
        : st.state === 'PAID_THIS_MONTH' || st.state === 'COMPLETED'
          ? 'pill-green'
          : 'pill-slate';
    const tenurePct = rec.hasEndDuration && rec.totalTenureMonths > 0
      ? Math.min(100, Math.round((rec.paidTenureMonths / rec.totalTenureMonths) * 100))
      : 0;
    const monthsLeft = rec.hasEndDuration && rec.totalTenureMonths > 0
      ? Math.max(0, rec.totalTenureMonths - rec.paidTenureMonths)
      : null;

    return `
      <div class="card">
        <div class="row-between">
          <div style="min-width:0;">
            <div class="row-gap" style="gap:6px;">
              <span style="font-size:18px;">${escapeHtml(rec.customCategoryEmoji || (isCredit ? '💰' : rec.isLoan ? '🏦' : '🔄'))}</span>
              <span style="font-weight:800;font-size:15px;">${escapeHtml(rec.title)}</span>
            </div>
            <div style="font-size:12px;color:var(--text-secondary);margin-top:2px;">
              ${escapeHtml(rec.customCategoryName || typeInfo.displayName)} • ${escapeHtml(RecurringFrequency[rec.frequency]?.displayName || 'Monthly')} • Due ${rec.dueDayOfMonth}th
            </div>
          </div>
          <div style="text-align:right;flex-shrink:0;">
            <div style="font-weight:800;font-size:17px;" class="${isCredit ? 'text-income' : ''}">${isCredit ? '+' : ''}${formatMoney(rec.amount, currency, revealed)}</div>
            <span class="pill ${pillCls}">${escapeHtml(st.badgeText)}</span>
          </div>
        </div>

        <div style="font-size:12px;color:var(--text-secondary);margin:8px 0;">
          ${escapeHtml(st.detailText)} • Next Due: ${formatDateShort(rec.nextDueDateMillis)}
        </div>

        ${rec.hasEndDuration && rec.totalTenureMonths > 0 ? `
          <div style="margin:8px 0 10px;">
            <div class="row-between" style="font-size:11.5px;color:var(--text-secondary);margin-bottom:4px;">
              <span>Tenure: ${rec.paidTenureMonths}/${rec.totalTenureMonths} paid (${monthsLeft} left)</span>
              ${rec.isLoan && rec.interestRatePercent > 0 ? `<span>${rec.interestRatePercent}% p.a.</span>` : ''}
            </div>
            <div class="progress-track">
              <div class="progress-fill" style="width:${tenurePct}%;background:var(--primary);"></div>
            </div>
          </div>
        ` : ''}

        <div class="row-between" style="margin-top:10px;">
          ${st.state !== 'COMPLETED' ? `
            <button type="button" class="btn btn-primary btn-sm" data-action="mark-recurring-paid" data-id="${rec.id}">
              ✓ ${isCredit ? 'Mark Received' : 'Mark Paid'}
            </button>
          ` : '<span class="pill pill-green">✓ Completed</span>'}
          <div class="row-gap" style="gap:6px;">
            <button type="button" class="btn btn-outline btn-sm" data-action="edit-recurring" data-id="${rec.id}">✏️ Edit</button>
            <button type="button" class="btn btn-outline btn-sm" data-action="delete-recurring" data-id="${rec.id}">🗑️</button>
          </div>
        </div>
      </div>
    `;
  };

  return `
    <div class="stack-md">
      <div class="top-bar">
        <div>
          <div class="top-bar-subtitle">Credits, Loans &amp; Money Lent</div>
          <h1 class="top-bar-title">Recurring &amp; Splits</h1>
        </div>
        ${sub === 2 ? `
          <button type="button" class="btn btn-primary btn-sm" data-action="open-add-borrowed">+ Lend / Split</button>
        ` : `
          <button type="button" class="btn btn-primary btn-sm" data-action="open-add-recurring" data-loan="${sub === 1 ? '1' : '0'}">+ Add ${sub === 1 ? 'Loan EMI' : 'Recurring'}</button>
        `}
      </div>

      <div class="segmented">
        <button type="button" class="${sub === 0 ? 'active' : ''}" data-action="rec-tab" data-sub="0">Bills &amp; Credits (${state.nonLoanRecurring.length})</button>
        <button type="button" class="${sub === 1 ? 'active' : ''}" data-action="rec-tab" data-sub="1">Loan EMIs (${state.activeLoans.length})</button>
        <button type="button" class="${sub === 2 ? 'active' : ''}" data-action="rec-tab" data-sub="2">Lent &amp; Splits (${state.pendingLentCount})</button>
      </div>

      ${sub === 0 ? (
        state.nonLoanRecurring.length === 0
          ? `<div class="card empty-state"><div class="empty-emoji">🔄</div><div>No recurring salary credits, rent, SIPs, or subscriptions yet.</div></div>`
          : `<div class="grid-2">${state.nonLoanRecurring.map(renderRecCard).join('')}</div>`
      ) : sub === 1 ? (
        state.activeLoans.length === 0
          ? `<div class="card empty-state"><div class="empty-emoji">🏦</div><div>No active loan EMIs tracked. Add a Home, Car, or Personal loan to track tenure.</div></div>`
          : `<div class="grid-2">${state.activeLoans.map(renderRecCard).join('')}</div>`
      ) : `
        <div class="grid-3">
          <div class="card">
            <div style="font-size:12px;color:var(--text-secondary);">Total Lent</div>
            <div style="font-size:20px;font-weight:800;">${formatMoney(state.totalLentAmount, currency, revealed)}</div>
          </div>
          <div class="card">
            <div style="font-size:12px;color:var(--text-secondary);">Received Back</div>
            <div style="font-size:20px;font-weight:800;" class="text-income">${formatMoney(state.totalLentReceived, currency, revealed)}</div>
          </div>
          <div class="card">
            <div style="font-size:12px;color:var(--text-secondary);">Pending Receivable</div>
            <div style="font-size:20px;font-weight:800;" class="text-warning">${formatMoney(state.totalBorrowedPending, currency, revealed)}</div>
          </div>
        </div>
        ${state.borrowedItems.length === 0 ? `
          <div class="card empty-state"><div class="empty-emoji">🤝</div><div>No money lent or split bills recorded yet.</div></div>
        ` : `
          <div class="grid-2">
            ${state.borrowedItems.map((b) => {
              const rem = Math.max(0, b.totalAmount - b.amountReceived);
              const pct = b.totalAmount > 0 ? Math.min(100, Math.round((b.amountReceived / b.totalAmount) * 100)) : 0;
              const isOverdue = !b.isSettled && b.dueDateMillis < new Date().setHours(0, 0, 0, 0);
              const txs = state.lentTransactionsMap[b.id] || [];
              return `
                <div class="card">
                  <div class="row-between">
                    <div>
                      <div style="font-weight:800;font-size:15.5px;">${escapeHtml(b.personName)}</div>
                      <div style="font-size:12px;color:var(--text-secondary);">
                        Lent ${formatDateShort(b.dateMillis)} via ${escapeHtml(b.lentMethod)}${b.lentBankName ? ` (${escapeHtml(b.lentBankName)})` : ''}
                      </div>
                    </div>
                    <span class="pill ${b.isSettled ? 'pill-green' : isOverdue ? 'pill-red' : 'pill-amber'}">
                      ${b.isSettled ? 'SETTLED' : isOverdue ? 'OVERDUE' : 'PENDING'}
                    </span>
                  </div>
                  <div class="row-between" style="margin:10px 0 6px;font-size:13px;">
                    <span>Received: <strong class="text-income">${formatMoney(b.amountReceived, currency, revealed)}</strong> / ${formatMoney(b.totalAmount, currency, revealed)}</span>
                    <span>Pending: <strong>${formatMoney(rem, currency, revealed)}</strong></span>
                  </div>
                  <div class="progress-track">
                    <div class="progress-fill" style="width:${pct}%;background:${b.isSettled ? 'var(--income)' : 'var(--warning)'};"></div>
                  </div>
                  <div style="font-size:11.5px;color:var(--text-secondary);margin-top:6px;">
                    Due: ${formatDateShort(b.dueDateMillis)} ${b.splitDetails ? `• ${escapeHtml(b.splitDetails)}` : ''} ${b.notes ? `• ${escapeHtml(b.notes)}` : ''}
                  </div>
                  ${txs.length > 0 ? `<div style="font-size:11px;color:var(--text-muted);margin-top:4px;">${txs.length} linked ledger entry(s)</div>` : ''}
                  <div class="row-between" style="margin-top:10px;">
                    ${!b.isSettled ? `<button type="button" class="btn btn-primary btn-sm" data-action="open-repayment" data-id="${b.id}">💰 Record Repayment</button>` : '<span></span>'}
                    <button type="button" class="btn btn-outline btn-sm" data-action="delete-borrowed" data-id="${b.id}">🗑️</button>
                  </div>
                </div>
              `;
            }).join('')}
          </div>
        `}
      `}
    </div>
  `;
}

function renderMessages(state) {
  const currency = store.appPreferences.currencySymbol || '₹';
  const revealed = ui.isBalanceRevealed;
  const pending = state.visibleSmsMessages.filter((s) => !s.isAdded && !s.isDismissed);
  const added = state.visibleSmsMessages.filter((s) => s.isAdded);

  return `
    <div class="stack-md">
      <div class="top-bar">
        <div>
          <div class="top-bar-subtitle">Bank Alert Parser</div>
          <h1 class="top-bar-title">Smart Messages</h1>
        </div>
        <button type="button" class="btn btn-outline btn-sm" data-action="load-sample-sms">Load Sample Alerts</button>
      </div>

      <div class="card">
        <div class="section-header">
          <h2 class="section-title">Paste Bank / UPI / Card SMS Alert(s)</h2>
        </div>
        <p style="font-size:12.5px;color:var(--text-secondary);margin-top:0;">
          Browsers cannot read your device SMS inbox directly. Paste one or multiple bank alerts below (separate multiple alerts with a blank line or <code>---</code>) to extract Amount, Type, Merchant, Bank &amp; Last 4 digits locally.
        </p>
        <form id="sms-parse-form">
          <div class="field">
            <label for="sms-sender">Sender ID (Optional)</label>
            <input id="sms-sender" name="sender" class="input" placeholder="e.g. AD-HDFCBK or BANK-SMS" />
          </div>
          <div class="field">
            <label for="sms-body">SMS Body</label>
            <textarea id="sms-body" name="body" class="textarea" placeholder="e.g. Rs.1,250.00 debited from a/c **4821 on 02-12-26 to Zomato UPI Ref 419283712." required></textarea>
          </div>
          <button type="submit" class="btn btn-primary">🔍 Parse &amp; Queue Alert</button>
        </form>
      </div>

      <div>
        <div class="section-header">
          <h2 class="section-title">Pending Review (${pending.length})</h2>
        </div>
        ${pending.length === 0 ? `
          <div class="card empty-state"><div class="empty-emoji">📩</div><div>No pending SMS alerts to review.</div></div>
        ` : `
          <div class="stack-sm">
            ${pending.map((sms) => {
              const pm = PaymentMethod[sms.detectedMethod] || PaymentMethod.UPI;
              const isInc = sms.detectedType === 'INCOME';
              return `
                <div class="card">
                  <div class="row-between">
                    <div>
                      <div style="font-weight:800;font-size:15px;">${escapeHtml(sms.detectedMerchant)}</div>
                      <div style="font-size:12px;color:var(--text-secondary);">
                        ${escapeHtml(sms.sender)} • ${pm.icon} ${escapeHtml(pm.displayName)}
                        ${sms.detectedBankName ? ` • 🏦 ${escapeHtml(sms.detectedBankName)}` : ''}
                        ${sms.detectedCardLast4 ? ` • ••${escapeHtml(sms.detectedCardLast4)}` : ''}
                      </div>
                    </div>
                    <div style="font-weight:800;font-size:17px;" class="${isInc ? 'text-income' : 'text-expense'}">
                      ${isInc ? '+' : '-'}${formatMoney(sms.parsedAmount, currency, revealed)}
                    </div>
                  </div>
                  <div style="font-size:12px;color:var(--text-muted);margin:8px 0;background:var(--surface-elevated);padding:8px 10px;border-radius:10px;">
                    ${escapeHtml(sms.body)}
                  </div>
                  <div class="row-gap" style="gap:8px;">
                    <button type="button" class="btn btn-primary btn-sm" data-action="add-from-sms" data-hash="${escapeHtml(sms.smsHash)}">✓ Review &amp; Add</button>
                    <button type="button" class="btn btn-outline btn-sm" data-action="dismiss-sms" data-hash="${escapeHtml(sms.smsHash)}">Dismiss</button>
                  </div>
                </div>
              `;
            }).join('')}
          </div>
        `}
      </div>

      ${added.length > 0 ? `
        <div class="card">
          <div class="section-header"><h2 class="section-title">Already Imported (${added.length})</h2></div>
          <div class="stack-sm">
            ${added.slice(0, 10).map((s) => `
              <div class="row-between" style="font-size:12.5px;color:var(--text-secondary);">
                <span>✓ ${escapeHtml(s.detectedMerchant)} (${escapeHtml(s.sender)})</span>
                <strong>${formatMoney(s.parsedAmount, currency, revealed)}</strong>
              </div>
            `).join('')}
          </div>
        </div>
      ` : ''}
    </div>
  `;
}

function renderHistory(state) {
  const currency = store.appPreferences.currencySymbol || '₹';
  const revealed = ui.isBalanceRevealed;
  const q = ui.historySearch.trim().toLowerCase();

  const filtered = state.periodTransactions.filter((tx) => {
    if (ui.historyType !== 'ALL' && tx.type !== ui.historyType) return false;
    if (ui.historyMethod !== 'ALL' && tx.paymentMethod !== ui.historyMethod) return false;
    if (ui.historyCategory !== 'ALL') {
      const disp = getTxCategoryDisplay(tx);
      if (tx.category !== ui.historyCategory && disp.name !== ui.historyCategory) return false;
    }
    if (q) {
      const disp = getTxCategoryDisplay(tx);
      const hay = `${tx.title} ${tx.note} ${tx.bankName || ''} ${tx.toBankName || ''} ${disp.name}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  });

  return `
    <div class="stack-md">
      <div class="top-bar">
        <div>
          <div class="top-bar-subtitle">Complete Ledger</div>
          <h1 class="top-bar-title">Transaction History</h1>
        </div>
        <button type="button" class="btn btn-outline btn-sm" data-action="export-csv">📥 CSV</button>
      </div>

      ${renderDateFilterBar(state)}

      <div class="card">
        <div class="grid-3">
          <div class="field" style="margin-bottom:0;">
            <label for="hist-search">Search Merchant / Note / Bank</label>
            <input id="hist-search" class="input" value="${escapeHtml(ui.historySearch)}" placeholder="Search..." />
          </div>
          <div class="field" style="margin-bottom:0;">
            <label for="hist-type">Type</label>
            <select id="hist-type" class="select">
              <option value="ALL" ${ui.historyType === 'ALL' ? 'selected' : ''}>All Types</option>
              <option value="EXPENSE" ${ui.historyType === 'EXPENSE' ? 'selected' : ''}>Expenses</option>
              <option value="INCOME" ${ui.historyType === 'INCOME' ? 'selected' : ''}>Income</option>
              <option value="TRANSFER" ${ui.historyType === 'TRANSFER' ? 'selected' : ''}>Transfers / Settlements</option>
            </select>
          </div>
          <div class="field" style="margin-bottom:0;">
            <label for="hist-method">Payment Rail</label>
            <select id="hist-method" class="select">
              <option value="ALL" ${ui.historyMethod === 'ALL' ? 'selected' : ''}>All Methods</option>
              ${Object.values(PaymentMethod).map((pm) => `<option value="${pm.key}" ${ui.historyMethod === pm.key ? 'selected' : ''}>${pm.icon} ${escapeHtml(pm.displayName)}</option>`).join('')}
            </select>
          </div>
        </div>
      </div>

      <div class="section-header">
        <h2 class="section-title">Showing ${filtered.length} Transaction${filtered.length === 1 ? '' : 's'}</h2>
      </div>

      ${filtered.length === 0 ? `
        <div class="card empty-state"><div class="empty-emoji">🔎</div><div>No matching transactions found.</div></div>
      ` : `
        <div class="stack-sm">
          ${filtered.map((tx) => renderTransactionRow(tx, state, currency, revealed)).join('')}
        </div>
      `}
    </div>
  `;
}

function renderSettings() {
  const prefs = store.appPreferences;
  const hasPin = hasCustomPin();
  const hasBio = hasRegisteredBiometricPasskey();
  const currencies = ['₹', '$', '€', '£', '¥', 'AED'];

  return `
    <div class="stack-md">
      <div class="top-bar">
        <div>
          <div class="top-bar-subtitle">Preferences, Privacy &amp; Backup</div>
          <h1 class="top-bar-title">Settings</h1>
        </div>
      </div>

      <div class="card">
        <h2 class="section-title" style="margin-bottom:10px;">🎨 Appearance &amp; Currency</h2>
        <div class="field">
          <label>Currency Symbol</label>
          <div class="row-gap">
            ${currencies.map((c) => `
              <button type="button" class="chip ${prefs.currencySymbol === c ? 'active' : ''}" data-action="set-currency" data-currency="${escapeHtml(c)}">${escapeHtml(c)}</button>
            `).join('')}
          </div>
        </div>
        <div class="switch-row">
          <div>
            <div style="font-weight:700;font-size:14px;">Light Theme</div>
            <div style="font-size:12px;color:var(--text-secondary);">Switch between Obsidian Dark and Crisp Light mode</div>
          </div>
          <label class="switch">
            <input type="checkbox" data-toggle="theme-light" ${prefs.theme === 'light' ? 'checked' : ''} />
            <span class="switch-slider"></span>
          </label>
        </div>
      </div>

      <div class="card">
        <h2 class="section-title" style="margin-bottom:10px;">🔐 Privacy &amp; App Lock</h2>
        <div class="switch-row">
          <div>
            <div style="font-weight:700;font-size:14px;">Mask Balances by Default</div>
            <div style="font-size:12px;color:var(--text-secondary);">Show ${escapeHtml(prefs.currencySymbol)}•••••• until toggled open</div>
          </div>
          <label class="switch">
            <input type="checkbox" data-toggle="mask-balances" ${prefs.maskBalancesEnabled ? 'checked' : ''} />
            <span class="switch-slider"></span>
          </label>
        </div>

        <div class="switch-row">
          <div>
            <div style="font-weight:700;font-size:14px;">App Lock (${hasPin ? 'PIN Configured' : 'Set 4-Digit PIN first'})</div>
            <div style="font-size:12px;color:var(--text-secondary);">Protect your financial records on startup</div>
          </div>
          <label class="switch">
            <input type="checkbox" data-toggle="app-lock" ${prefs.appLockEnabled ? 'checked' : ''} />
            <span class="switch-slider"></span>
          </label>
        </div>

        <div class="switch-row">
          <div>
            <div style="font-weight:700;font-size:14px;">Lock When Switching Tabs / Minimizing</div>
            <div style="font-size:12px;color:var(--text-secondary);">Automatically re-lock when page goes into background</div>
          </div>
          <label class="switch">
            <input type="checkbox" data-toggle="lock-bg" ${prefs.lockOnBackgroundEnabled ? 'checked' : ''} />
            <span class="switch-slider"></span>
          </label>
        </div>

        <div class="row-gap" style="margin-top:10px;">
          <button type="button" class="btn btn-outline btn-sm" data-action="open-set-pin">${hasPin ? 'Change 4-Digit PIN' : 'Set 4-Digit PIN'}</button>
          ${ui.platformBioSupported ? (
            hasBio
              ? `<button type="button" class="btn btn-outline btn-sm" data-action="clear-bio">Remove Biometric Passkey</button>`
              : `<button type="button" class="btn btn-primary btn-sm" data-action="enroll-bio">Enable Touch ID / Face ID / Hello</button>`
          ) : ''}
          ${prefs.appLockEnabled && (hasPin || hasBio) ? `<button type="button" class="btn btn-outline btn-sm" data-action="lock-now">🔒 Lock Now</button>` : ''}
        </div>
      </div>

      <div class="card">
        <h2 class="section-title" style="margin-bottom:10px;">💾 Backup, Restore &amp; Export (Android APK v7 Compatible)</h2>
        <p style="font-size:12.5px;color:var(--text-secondary);margin-top:0;">
          All data stays 100% offline inside your browser (IndexedDB). Export JSON backups compatible with the MoneyTracker Android APK, or download an Excel-ready CSV report.
        </p>
        <div class="row-gap">
          <button type="button" class="btn btn-primary btn-sm" data-action="download-json">⬇️ Download JSON Backup</button>
          <button type="button" class="btn btn-outline btn-sm" data-action="trigger-restore-json">⬆️ Restore JSON Backup</button>
          <button type="button" class="btn btn-outline btn-sm" data-action="export-csv">📊 Export Excel CSV</button>
          <input id="restore-json-input" type="file" accept=".json,application/json" style="display:none;" />
        </div>
      </div>

      <div class="card">
        <h2 class="section-title" style="margin-bottom:10px;">🔄 App Updates &amp; Install</h2>
        <p style="font-size:12.5px;color:var(--text-secondary);margin-top:0;">
          Updates preserve all existing IndexedDB transactions, banks, cards, budgets &amp; loans automatically. Install as a standalone app across Android, iPhone/iPad, or Desktop.
        </p>
        <div class="row-gap">
          <button type="button" class="btn btn-primary btn-sm" data-action="check-pwa-update">Check for Updates</button>
          ${ui.swWaiting ? `<button type="button" class="btn btn-primary btn-sm" data-action="apply-sw-update">Apply Ready Update</button>` : ''}
          <button type="button" class="btn btn-outline btn-sm" data-action="install-pwa">${isStandalonePwa() ? '✓ Running as Installed App' : '📲 Install / Add to Home Screen'}</button>
        </div>
      </div>

      <div class="card" style="border-color:rgba(239,68,68,0.35);">
        <h2 class="section-title" style="margin-bottom:10px;color:var(--expense);">⚠️ Data Management</h2>
        <div class="row-gap">
          <button type="button" class="btn btn-outline btn-sm" data-action="load-demo">Load Sample Demo Data</button>
          <button type="button" class="btn btn-danger btn-sm" data-action="clear-all-data">Clear All Local Data</button>
        </div>
      </div>
    </div>
  `;
}

/* ---------------- Main Shell Renderer ---------------- */
function renderApp() {
  applyTheme();
  const state = computeDashboardState(store, ui.selectedBankId, ui.dateFilter);

  const navItems = [
    { id: 'overview', label: 'Overview', icon: ICONS.overview, badge: 0, warn: false },
    { id: 'analytics', label: 'Analytics', icon: ICONS.analytics, badge: 0, warn: false },
    { id: 'accounts', label: 'Accounts', icon: ICONS.accounts, badge: 0, warn: false },
    { id: 'budgets', label: 'Budgets', icon: ICONS.budgets, badge: state.budgetAlertCount, warn: true },
    { id: 'recurring', label: 'Recurring', icon: ICONS.recurring, badge: state.overdueRecurringCount + state.overdueLentCount, warn: false },
    { id: 'messages', label: 'Messages', icon: ICONS.messages, badge: state.pendingSmsCount, warn: false }
  ];

  const desktopExtras = [
    { id: 'history', label: 'History', icon: ICONS.history, badge: 0 },
    { id: 'settings', label: 'Settings', icon: ICONS.settings, badge: 0 }
  ];

  let pageHtml = '';
  switch (ui.tab) {
    case 'analytics': pageHtml = renderAnalytics(state); break;
    case 'accounts': pageHtml = renderAccounts(state); break;
    case 'budgets': pageHtml = renderBudgets(state); break;
    case 'recurring': pageHtml = renderRecurring(state); break;
    case 'messages': pageHtml = renderMessages(state); break;
    case 'history': pageHtml = renderHistory(state); break;
    case 'settings': pageHtml = renderSettings(); break;
    default: pageHtml = renderOverview(state); break;
  }

  const showFab = !['budgets', 'messages', 'settings'].includes(ui.tab);

  appRoot.innerHTML = `
    <aside class="sidebar" aria-label="Main Navigation">
      <div class="sidebar-brand">
        <img src="./icons/icon-192.png" alt="MoneyTracker Logo" />
        <div>
          <div class="sidebar-brand-title">MoneyTracker</div>
          <div class="sidebar-brand-sub">Offline-First PWA</div>
        </div>
      </div>

      ${[...navItems, ...desktopExtras].map((item) => `
        <button type="button" class="sidebar-nav-item ${ui.tab === item.id ? 'active' : ''}" data-action="nav" data-tab="${item.id}">
          ${item.icon}
          <span>${escapeHtml(item.label)}</span>
          ${item.badge > 0 ? `<span class="sidebar-nav-badge ${item.warn ? 'warn' : ''}">${item.badge > 9 ? '9+' : item.badge}</span>` : ''}
        </button>
      `).join('')}

      <div class="sidebar-footer">
        <button type="button" class="btn btn-primary" style="width:100%;" data-action="open-add-tx" data-type="EXPENSE">+ Quick Transaction</button>
        ${!isStandalonePwa() ? `<button type="button" class="btn btn-outline btn-sm" style="width:100%;" data-action="install-pwa">📲 Install App</button>` : ''}
      </div>
    </aside>

    <main class="main-area">
      <div class="page-container">
        ${pageHtml}
      </div>
    </main>

    <nav class="bottom-nav" aria-label="Bottom Navigation">
      ${navItems.map((item) => `
        <button type="button" class="bottom-nav-item ${ui.tab === item.id ? 'active' : ''}" data-action="nav" data-tab="${item.id}">
          <span class="nav-pill">
            ${item.icon}
            ${item.badge > 0 ? `<span class="badge-dot ${item.warn ? 'warn' : ''}">${item.badge > 9 ? '9+' : item.badge}</span>` : ''}
          </span>
          <span class="nav-label">${escapeHtml(item.label)}</span>
        </button>
      `).join('')}
    </nav>

    ${showFab ? `<button type="button" class="fab" data-action="open-add-tx" data-type="EXPENSE" title="Quick Add Transaction" aria-label="Add Transaction">${ICONS.plus}</button>` : ''}
  `;

  renderLockOverlay();
  renderModal();
}

function renderLockOverlay() {
  if (!ui.isLocked) {
    lockRoot.innerHTML = '';
    return;
  }
  const hasBio = ui.platformBioSupported && hasRegisteredBiometricPasskey();
  const hasPin = hasCustomPin();

  lockRoot.innerHTML = `
    <div class="lock-overlay" role="dialog" aria-modal="true" aria-label="MoneyTracker Locked">
      <div class="lock-card">
        <div class="lock-icon-ring">${ICONS.lock}</div>
        <h2 style="margin:0 0 8px;font-size:22px;font-weight:800;">MoneyTracker Locked</h2>
        <p style="margin:0 0 18px;font-size:13px;color:var(--text-secondary);">
          Verify your identity to access your personal finance records.
        </p>
        ${ui.lockError ? `<div style="color:var(--expense);font-size:12.5px;margin-bottom:12px;font-weight:600;">${escapeHtml(ui.lockError)}</div>` : ''}
        ${hasBio ? `
          <button type="button" class="btn btn-primary" style="width:100%;margin-bottom:12px;" data-action="unlock-bio">
            🔓 Unlock with Biometrics
          </button>
        ` : ''}
        ${hasPin ? `
          <form id="unlock-pin-form" class="stack-sm">
            <input id="unlock-pin-input" type="password" inputmode="numeric" maxlength="4" pattern="[0-9]*" autocomplete="off" class="input" placeholder="Enter 4-Digit PIN" style="text-align:center;font-size:20px;letter-spacing:0.35em;" autofocus />
            <button type="submit" class="btn btn-primary" style="width:100%;">Unlock with PIN</button>
          </form>
        ` : (!hasBio ? `<button type="button" class="btn btn-primary" style="width:100%;" data-action="force-unlock">Continue</button>` : '')}
      </div>
    </div>
  `;
}

/* ---------------- Modals ---------------- */
function openModal(modalObj) {
  ui.modal = modalObj;
  renderModal();
}

function closeModal() {
  ui.modal = null;
  renderModal();
}

function renderModal() {
  if (!ui.modal) {
    modalRoot.innerHTML = '';
    return;
  }
  const m = ui.modal;
  let body = '';

  if (m.type === 'tx') {
    const editing = m.editingId != null ? store.transactions.find((t) => t.id === m.editingId) : null;
    const sms = m.prefillSms || null;
    const initType = editing ? editing.type : (sms ? sms.detectedType : (m.defaultType || 'EXPENSE'));
    const initTitle = editing ? editing.title : (sms ? sms.detectedMerchant : '');
    const initAmount = editing ? editing.amount : (sms ? sms.parsedAmount : '');
    const initCat = editing ? editing.category : (sms ? SmsTransactionParser.guessCategory(sms.detectedMerchant, sms.body, initType) : (initType === 'INCOME' ? 'SALARY' : 'FOOD'));
    const initMethod = editing ? editing.paymentMethod : (sms ? sms.detectedMethod : 'UPI');
    const initDate = toDateInputValue(editing ? editing.dateMillis : (sms ? sms.dateMillis : Date.now()));
    const initNote = editing ? editing.note : '';

    let matchedBank = editing ? store.bankAccounts.find((b) => b.id === editing.bankAccountId) : (initType === 'TRANSFER' ? store.bankAccounts[0] || null : null);
    const matchedToBank = editing
      ? store.bankAccounts.find((b) => b.id === editing.toBankAccountId) || null
      : (initType === 'TRANSFER' ? store.bankAccounts.find((b) => b.id !== matchedBank?.id) || null : null);
    let matchedCard = editing ? store.creditCards.find((c) => c.id === editing.creditCardId) : null;
    if (sms) {
      if (initMethod === 'CREDIT_CARD') {
        matchedCard = SmsTransactionParser.findMatchingCard(sms.detectedBankName, sms.detectedCardLast4, store.creditCards);
      } else {
        matchedBank = SmsTransactionParser.findMatchingBank(sms.detectedBankName, sms.detectedCardLast4, store.bankAccounts);
      }
    }
    const unmatchedSmsIssuer = sms && !matchedBank && !matchedCard && (sms.detectedBankName || sms.detectedCardLast4);
    const isInitTransfer = initType === 'TRANSFER';

    body = `
      <div class="row-between" style="margin-bottom:14px;">
        <h2 id="tx-modal-heading" style="margin:0;font-size:18px;font-weight:800;">${editing ? 'Edit Transaction' : isInitTransfer ? 'Bank Self Transfer' : 'Add Transaction'}</h2>
        <button type="button" class="btn btn-outline btn-sm" data-action="close-modal">✕</button>
      </div>
      <form id="tx-form">
        <input type="hidden" name="editingId" value="${editing ? editing.id : ''}" />
        <input type="hidden" name="smsHash" value="${sms ? escapeHtml(sms.smsHash) : ''}" />

        <div class="field">
          <label>Transaction Type</label>
          <div class="row-gap">
            <select name="type" id="tx-type-select" class="select">
              <option value="EXPENSE" ${initType === 'EXPENSE' ? 'selected' : ''}>➖ Expense</option>
              <option value="INCOME" ${initType === 'INCOME' ? 'selected' : ''}>➕ Income</option>
              <option value="TRANSFER" ${initType === 'TRANSFER' ? 'selected' : ''}>⇄ Bank Self Transfer</option>
            </select>
            ${!editing ? `<button type="button" class="btn btn-outline btn-sm" data-action="switch-to-lent">🤝 Lend / Split</button>` : ''}
          </div>
        </div>

        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label for="tx-title" id="tx-title-label">${isInitTransfer ? 'Transfer Label (optional)' : 'Title / Merchant'}</label>
            <input id="tx-title" name="title" class="input" ${isInitTransfer ? '' : 'required'} value="${escapeHtml(initTitle)}" placeholder="${isInitTransfer ? 'Auto-fills From → To' : 'e.g. Swiggy, Salary, Rent'}" />
          </div>
          <div class="field">
            <label for="tx-amount">Amount (${escapeHtml(store.appPreferences.currencySymbol)})</label>
            <input id="tx-amount" name="amount" type="number" step="0.01" min="0.01" class="input" required value="${escapeHtml(initAmount)}" placeholder="0.00" />
          </div>
        </div>

        <div class="grid-2" style="gap:10px;">
          <div class="field" id="tx-category-wrap" style="${isInitTransfer ? 'display:none;' : ''}">
            <label for="tx-category">Category</label>
            <select id="tx-category" name="categorySelection" class="select">
              ${Object.values(Category).map((c) => `
                <option value="ENUM:${c.key}" ${!editing?.customCategoryName && initCat === c.key ? 'selected' : ''}>${c.emoji} ${escapeHtml(c.displayName)}</option>
              `).join('')}
              ${store.customCategories.map((cc) => `
                <option value="CUSTOM:${escapeHtml(cc.emoji)}|${escapeHtml(cc.name)}" ${editing?.customCategoryName === cc.name ? 'selected' : ''}>${escapeHtml(cc.emoji)} ${escapeHtml(cc.name)} (Custom)</option>
              `).join('')}
            </select>
          </div>
          <div class="field">
            <label for="tx-method">${isInitTransfer ? 'Transfer Mode' : 'Payment Method'}</label>
            <select id="tx-method" name="paymentMethod" class="select">
              ${Object.values(PaymentMethod).map((pm) => `
                <option value="${pm.key}" ${initMethod === pm.key ? 'selected' : ''}>${pm.icon} ${escapeHtml(pm.displayName)}</option>
              `).join('')}
            </select>
          </div>
        </div>

        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label for="tx-bank" id="tx-bank-label">${isInitTransfer ? 'From Bank Account *' : 'Bank Account (for UPI/Bank/Debit)'}</label>
            <select id="tx-bank" name="bankAccountId" class="select">
              <option value="">None / Unlinked</option>
              ${store.bankAccounts.map((b) => `<option value="${b.id}" ${matchedBank?.id === b.id ? 'selected' : ''}>🏦 ${escapeHtml(b.bankName)}${b.accountNumberLast4 ? ` ••${escapeHtml(b.accountNumberLast4)}` : ''}</option>`).join('')}
            </select>
          </div>
          <div class="field" id="tx-to-bank-wrap" style="${isInitTransfer ? '' : 'display:none;'}">
            <label for="tx-to-bank">To Bank Account *</label>
            <select id="tx-to-bank" name="toBankAccountId" class="select">
              <option value="">None / Card Settlement</option>
              ${store.bankAccounts.map((b) => `<option value="${b.id}" ${matchedToBank?.id === b.id ? 'selected' : ''}>🏦 ${escapeHtml(b.bankName)}${b.accountNumberLast4 ? ` ••${escapeHtml(b.accountNumberLast4)}` : ''}</option>`).join('')}
            </select>
          </div>
          <div class="field" id="tx-card-wrap" style="${isInitTransfer ? 'display:none;' : ''}">
            <label for="tx-card">Credit Card (if Card)</label>
            <select id="tx-card" name="creditCardId" class="select">
              <option value="">None / Unlinked</option>
              ${store.creditCards.map((c) => `<option value="${c.id}" ${matchedCard?.id === c.id ? 'selected' : ''}>💳 ${escapeHtml(c.cardName)} ••${escapeHtml(c.last4Digits)}</option>`).join('')}
            </select>
          </div>
        </div>

        ${unmatchedSmsIssuer ? `
          <div class="card-elevated" style="margin-bottom:12px;border-color:rgba(16,185,129,0.45);">
            <div style="font-weight:700;font-size:13px;margin-bottom:6px;">🆕 Detected New Account from SMS: ${escapeHtml(sms.detectedBankName || 'Issuer')} ${sms.detectedCardLast4 ? `(••${escapeHtml(sms.detectedCardLast4)})` : ''}</div>
            <div class="grid-2" style="gap:8px;">
              <select name="newAccountTypeChoice" class="select">
                <option value="">Don't auto-create</option>
                <option value="BANK" ${initMethod !== 'CREDIT_CARD' ? 'selected' : ''}>Create as Bank Account</option>
                <option value="CARD" ${initMethod === 'CREDIT_CARD' ? 'selected' : ''}>Create as Credit Card</option>
              </select>
              <input name="newAccountName" class="input" value="${escapeHtml(sms.detectedBankName || '')}" placeholder="Bank/Card Name" />
            </div>
            <div class="grid-2" style="gap:8px;margin-top:8px;">
              <input name="newAccountLast4" class="input" maxlength="4" value="${escapeHtml(sms.detectedCardLast4 || '')}" placeholder="Last 4 digits" />
              <input name="newCardLimit" type="number" class="input" value="100000" placeholder="Card limit (if card)" />
            </div>
          </div>
        ` : ''}

        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label for="tx-date">Date</label>
            <input id="tx-date" name="date" type="date" class="input" value="${initDate}" required />
          </div>
          <div class="field">
            <label for="tx-note">Note (Optional)</label>
            <input id="tx-note" name="note" class="input" value="${escapeHtml(initNote)}" placeholder="Details..." />
          </div>
        </div>

        <details style="margin-bottom:14px;">
          <summary style="font-size:12.5px;font-weight:700;color:var(--primary);cursor:pointer;">+ Create a Custom Category inline</summary>
          <div class="row-gap" style="margin-top:8px;">
            <input id="inline-cat-emoji" class="input" style="width:70px;" value="🏷️" maxlength="4" />
            <input id="inline-cat-name" class="input" style="flex:1;" placeholder="Category name (e.g. Pets, Coffee)" />
            <button type="button" class="btn btn-outline btn-sm" data-action="inline-add-cat">Add</button>
          </div>
        </details>

        <div class="row-gap" style="justify-content:flex-end;">
          <button type="button" class="btn btn-outline" data-action="close-modal">Cancel</button>
          <button type="submit" class="btn btn-primary">${editing ? 'Save Changes' : 'Save Transaction'}</button>
        </div>
      </form>
    `;
  } else if (m.type === 'bank') {
    const editing = m.editingId != null ? store.bankAccounts.find((b) => b.id === m.editingId) : null;
    body = `
      <div class="row-between" style="margin-bottom:14px;">
        <h2 style="margin:0;font-size:18px;font-weight:800;">${editing ? 'Edit Bank Account' : 'Add Bank Account'}</h2>
        <button type="button" class="btn btn-outline btn-sm" data-action="close-modal">✕</button>
      </div>
      <form id="bank-form">
        <input type="hidden" name="editingId" value="${editing ? editing.id : ''}" />
        <div class="field">
          <label>Bank / Wallet Name</label>
          <input name="bankName" class="input" required value="${editing ? escapeHtml(editing.bankName) : ''}" placeholder="e.g. HDFC Bank, Cash Wallet" />
        </div>
        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label>Account Type</label>
            <select name="accountType" class="select">
              ${Object.values(BankAccountType).map((t) => `<option value="${t.key}" ${editing?.accountType === t.key ? 'selected' : ''}>${escapeHtml(t.displayName)}</option>`).join('')}
            </select>
          </div>
          <div class="field">
            <label>Last 4 Digits (Optional)</label>
            <input name="last4" class="input" maxlength="4" value="${editing ? escapeHtml(editing.accountNumberLast4) : ''}" placeholder="e.g. 4821" />
          </div>
        </div>
        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label>Opening / Initial Balance</label>
            <input name="initialBalance" type="number" step="0.01" class="input" value="${editing ? editing.initialBalance : 0}" required />
          </div>
          <div class="field">
            <label>Accent Color</label>
            <select name="colorHex" class="select">
              ${BANK_COLORS.map((hex) => `<option value="${hex}" ${editing?.colorHex === hex ? 'selected' : ''}>${hex}</option>`).join('')}
            </select>
          </div>
        </div>
        <div class="row-gap" style="justify-content:flex-end;">
          <button type="button" class="btn btn-outline" data-action="close-modal">Cancel</button>
          <button type="submit" class="btn btn-primary">${editing ? 'Save Account' : 'Add Account'}</button>
        </div>
      </form>
    `;
  } else if (m.type === 'card') {
    body = `
      <div class="row-between" style="margin-bottom:14px;">
        <h2 style="margin:0;font-size:18px;font-weight:800;">Add Credit Card</h2>
        <button type="button" class="btn btn-outline btn-sm" data-action="close-modal">✕</button>
      </div>
      <form id="card-form">
        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label>Card Name</label>
            <input name="cardName" class="input" required placeholder="e.g. HDFC Millennia" />
          </div>
          <div class="field">
            <label>Bank / Issuer</label>
            <input name="bankName" class="input" required placeholder="e.g. HDFC Bank" />
          </div>
        </div>
        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label>Last 4 Digits</label>
            <input name="last4Digits" class="input" maxlength="4" required placeholder="7742" />
          </div>
          <div class="field">
            <label>Credit Limit</label>
            <input name="creditLimit" type="number" min="1000" step="100" class="input" required value="100000" />
          </div>
        </div>
        <div class="grid-3" style="gap:10px;">
          <div class="field">
            <label>Network</label>
            <select name="network" class="select">
              <option value="VISA">VISA</option>
              <option value="MASTERCARD">MASTERCARD</option>
              <option value="RUPAY">RUPAY</option>
              <option value="AMEX">AMEX</option>
            </select>
          </div>
          <div class="field">
            <label>Billing Day</label>
            <input name="billingCycleDay" type="number" min="1" max="31" class="input" value="15" />
          </div>
          <div class="field">
            <label>Due Day</label>
            <input name="paymentDueDay" type="number" min="1" max="31" class="input" value="5" />
          </div>
        </div>
        <div class="field">
          <label>Card Theme</label>
          <select name="gradientIndex" class="select">
            ${CARD_GRADIENTS.map((g, i) => `<option value="${i}">${escapeHtml(g.name)}</option>`).join('')}
          </select>
        </div>
        <div class="row-gap" style="justify-content:flex-end;">
          <button type="button" class="btn btn-outline" data-action="close-modal">Cancel</button>
          <button type="submit" class="btn btn-primary">Save Card</button>
        </div>
      </form>
    `;
  } else if (m.type === 'settle-card') {
    const card = store.creditCards.find((c) => c.id === m.cardId);
    const state = computeDashboardState(store, ui.selectedBankId, ui.dateFilter);
    const unpaid = card ? (state.cardOutstandingMap[card.id] || 0) : 0;
    body = `
      <div class="row-between" style="margin-bottom:14px;">
        <h2 style="margin:0;font-size:18px;font-weight:800;">Settle ${escapeHtml(card?.cardName || 'Card')} Bill</h2>
        <button type="button" class="btn btn-outline btn-sm" data-action="close-modal">✕</button>
      </div>
      <form id="settle-card-form">
        <input type="hidden" name="cardId" value="${m.cardId}" />
        <div class="field">
          <label>Payment Amount (Current Unpaid: ${formatMoney(unpaid, store.appPreferences.currencySymbol, true)})</label>
          <input name="amount" type="number" step="0.01" min="1" class="input" required value="${unpaid > 0 ? unpaid.toFixed(2) : ''}" />
        </div>
        <div class="field">
          <label>Pay From Bank Account</label>
          <select name="bankAccountId" class="select">
            <option value="">External / Unlinked</option>
            ${store.bankAccounts.map((b) => `<option value="${b.id}">🏦 ${escapeHtml(b.bankName)}${b.accountNumberLast4 ? ` ••${escapeHtml(b.accountNumberLast4)}` : ''}</option>`).join('')}
          </select>
        </div>
        <div class="row-gap" style="justify-content:flex-end;">
          <button type="button" class="btn btn-outline" data-action="close-modal">Cancel</button>
          <button type="submit" class="btn btn-primary">Record Bill Payment</button>
        </div>
      </form>
    `;
  } else if (m.type === 'budget') {
    body = `
      <div class="row-between" style="margin-bottom:14px;">
        <h2 style="margin:0;font-size:18px;font-weight:800;">Set Monthly Budget</h2>
        <button type="button" class="btn btn-outline btn-sm" data-action="close-modal">✕</button>
      </div>
      <form id="budget-form">
        <div class="field">
          <label>Budget Scope</label>
          <select name="categoryName" class="select">
            <option value="OVERALL">🎯 Overall Monthly Budget</option>
            ${Object.values(Category).filter((c) => c.isExpenseCategory).map((c) => `<option value="${c.key}">${c.emoji} ${escapeHtml(c.displayName)}</option>`).join('')}
            ${store.customCategories.filter((c) => c.isExpenseCategory).map((c) => `<option value="CUSTOM:${escapeHtml(c.emoji)}|${escapeHtml(c.name)}">${escapeHtml(c.emoji)} ${escapeHtml(c.name)}</option>`).join('')}
          </select>
        </div>
        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label>Monthly Limit</label>
            <input name="monthlyLimit" type="number" min="100" step="100" class="input" required placeholder="e.g. 15000" />
          </div>
          <div class="field">
            <label>Alert Threshold (%)</label>
            <input name="alertThresholdPercent" type="number" min="50" max="99" class="input" required value="80" />
          </div>
        </div>
        <div class="row-gap" style="justify-content:flex-end;">
          <button type="button" class="btn btn-outline" data-action="close-modal">Cancel</button>
          <button type="submit" class="btn btn-primary">Save Budget</button>
        </div>
      </form>
    `;
  } else if (m.type === 'recurring') {
    const editing = m.editingId != null ? store.recurringItems.find((r) => r.id === m.editingId) : null;
    const isLoanDefault = editing ? editing.isLoan : !!m.isLoan;
    body = `
      <div class="row-between" style="margin-bottom:14px;">
        <h2 style="margin:0;font-size:18px;font-weight:800;">${editing ? 'Edit Recurring / Loan' : (isLoanDefault ? 'Add Loan EMI' : 'Add Recurring Item')}</h2>
        <button type="button" class="btn btn-outline btn-sm" data-action="close-modal">✕</button>
      </div>
      <form id="recurring-form">
        <input type="hidden" name="editingId" value="${editing ? editing.id : ''}" />
        <div class="field">
          <label>Title</label>
          <input name="title" class="input" required value="${editing ? escapeHtml(editing.title) : ''}" placeholder="e.g. Home Loan EMI, Salary, Netflix" />
        </div>
        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label>Type</label>
            <select name="recurringType" class="select">
              ${Object.values(RecurringType).map((rt) => `<option value="${rt.key}" ${(editing ? editing.recurringType === rt.key : (isLoanDefault ? rt.key === 'HOME_LOAN_EMI' : rt.key === 'SUBSCRIPTION')) ? 'selected' : ''}>${rt.isCredit ? '➕' : '➖'} ${escapeHtml(rt.displayName)}</option>`).join('')}
            </select>
          </div>
          <div class="field">
            <label>Amount</label>
            <input name="amount" type="number" min="1" step="0.01" class="input" required value="${editing ? editing.amount : ''}" />
          </div>
        </div>
        <div class="grid-3" style="gap:10px;">
          <div class="field">
            <label>Frequency</label>
            <select name="frequency" class="select">
              ${Object.values(RecurringFrequency).map((f) => `<option value="${f.key}" ${editing?.frequency === f.key ? 'selected' : ''}>${escapeHtml(f.displayName)}</option>`).join('')}
            </select>
          </div>
          <div class="field">
            <label>Due Day (1-31)</label>
            <input name="dueDayOfMonth" type="number" min="1" max="31" class="input" required value="${editing ? editing.dueDayOfMonth : 5}" />
          </div>
          <div class="field">
            <label>Payment Method</label>
            <select name="defaultPaymentMethod" class="select">
              ${Object.values(PaymentMethod).map((pm) => `<option value="${pm.key}" ${editing?.defaultPaymentMethod === pm.key ? 'selected' : ''}>${pm.icon} ${escapeHtml(pm.displayName)}</option>`).join('')}
            </select>
          </div>
        </div>
        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label>Linked Bank (Optional)</label>
            <select name="linkedBankAccountId" class="select">
              <option value="">None</option>
              ${store.bankAccounts.map((b) => `<option value="${b.id}" ${editing?.linkedBankAccountId === b.id ? 'selected' : ''}>🏦 ${escapeHtml(b.bankName)}</option>`).join('')}
            </select>
          </div>
          <div class="field">
            <label>Linked Card (Optional)</label>
            <select name="linkedCreditCardId" class="select">
              <option value="">None</option>
              ${store.creditCards.map((c) => `<option value="${c.id}" ${editing?.linkedCreditCardId === c.id ? 'selected' : ''}>💳 ${escapeHtml(c.cardName)}</option>`).join('')}
            </select>
          </div>
        </div>

        <div class="switch-row">
          <span style="font-size:13px;font-weight:700;">Has End Duration / Loan Tenure</span>
          <label class="switch">
            <input type="checkbox" name="hasEndDuration" ${editing ? (editing.hasEndDuration ? 'checked' : '') : (isLoanDefault ? 'checked' : '')} />
            <span class="switch-slider"></span>
          </label>
        </div>

        <div class="grid-3" style="gap:10px;">
          <div class="field">
            <label>Total Months</label>
            <input name="totalTenureMonths" type="number" min="0" class="input" value="${editing ? editing.totalTenureMonths : (isLoanDefault ? 24 : 0)}" />
          </div>
          <div class="field">
            <label>Paid Months</label>
            <input name="paidTenureMonths" type="number" min="0" class="input" value="${editing ? editing.paidTenureMonths : 0}" />
          </div>
          <div class="field">
            <label>Interest % p.a.</label>
            <input name="interestRatePercent" type="number" min="0" step="0.05" class="input" value="${editing ? editing.interestRatePercent : 0}" />
          </div>
        </div>

        ${!editing ? `
          <div class="switch-row">
            <span style="font-size:13px;font-weight:700;">Already paid/received for this month?</span>
            <label class="switch">
              <input type="checkbox" name="alreadyPaidThisMonth" />
              <span class="switch-slider"></span>
            </label>
          </div>
        ` : ''}

        <div class="row-gap" style="justify-content:flex-end;margin-top:10px;">
          <button type="button" class="btn btn-outline" data-action="close-modal">Cancel</button>
          <button type="submit" class="btn btn-primary">${editing ? 'Save Changes' : 'Create Recurring'}</button>
        </div>
      </form>
    `;
  } else if (m.type === 'mark-rec-paid') {
    const rec = store.recurringItems.find((r) => r.id === m.recId);
    const isCredit = RecurringType[rec?.recurringType]?.isCredit;
    body = `
      <div class="row-between" style="margin-bottom:14px;">
        <h2 style="margin:0;font-size:18px;font-weight:800;">${isCredit ? 'Confirm Credit Received' : 'Confirm Payment'}</h2>
        <button type="button" class="btn btn-outline btn-sm" data-action="close-modal">✕</button>
      </div>
      <form id="mark-rec-paid-form">
        <input type="hidden" name="recId" value="${m.recId}" />
        <p style="font-size:13.5px;margin-top:0;">
          Record <strong>${escapeHtml(rec?.title || '')}</strong> for <strong>${formatMoney(rec?.amount || 0, store.appPreferences.currencySymbol, true)}</strong>?
        </p>
        <div class="field">
          <label>Bank Account</label>
          <select name="bankAccountId" class="select">
            <option value="">None / Cash / Card</option>
            ${store.bankAccounts.map((b) => `<option value="${b.id}" ${rec?.linkedBankAccountId === b.id ? 'selected' : ''}>🏦 ${escapeHtml(b.bankName)}</option>`).join('')}
          </select>
        </div>
        <div class="row-gap" style="justify-content:flex-end;">
          <button type="button" class="btn btn-outline" data-action="close-modal">Cancel</button>
          <button type="submit" class="btn btn-primary">Confirm &amp; Advance Cycle</button>
        </div>
      </form>
    `;
  } else if (m.type === 'borrowed') {
    const today = toDateInputValue(Date.now());
    const nextWeek = toDateInputValue(Date.now() + 7 * 86400000);
    body = `
      <div class="row-between" style="margin-bottom:14px;">
        <h2 style="margin:0;font-size:18px;font-weight:800;">Lend Money / Split Bill</h2>
        <button type="button" class="btn btn-outline btn-sm" data-action="close-modal">✕</button>
      </div>
      <form id="borrowed-form">
        <div class="field">
          <label>Friend(s) — Comma-separated for a split bill</label>
          <input name="people" class="input" required placeholder="e.g. Aarav or Aarav, Neha, Kabir" />
        </div>
        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label>Total Bill / Lent Amount</label>
            <input name="totalBill" type="number" step="0.01" min="1" class="input" required placeholder="e.g. 3000" />
          </div>
          <div class="field">
            <label>My Share (Optional, 0 if full lent)</label>
            <input name="myShare" type="number" step="0.01" min="0" class="input" value="0" />
          </div>
        </div>
        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label>Paid / Lent Via</label>
            <select name="lentMethod" class="select">
              <option value="UPI">📱 UPI</option>
              <option value="Bank Transfer">🌐 Bank Transfer</option>
              <option value="Cash">💵 Cash</option>
            </select>
          </div>
          <div class="field">
            <label>From Bank Account</label>
            <select name="lentBankAccountId" class="select">
              <option value="">Unlinked / Cash</option>
              ${store.bankAccounts.map((b) => `<option value="${b.id}">🏦 ${escapeHtml(b.bankName)}</option>`).join('')}
            </select>
          </div>
        </div>
        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label>Lent Date</label>
            <input name="lentDate" type="date" class="input" value="${today}" required />
          </div>
          <div class="field">
            <label>Expected Due Date</label>
            <input name="dueDate" type="date" class="input" value="${nextWeek}" required />
          </div>
        </div>
        <div class="field">
          <label>Split Details / Notes</label>
          <input name="notes" class="input" placeholder="e.g. Weekend dinner split" />
        </div>
        <div class="switch-row">
          <span style="font-size:13px;font-weight:700;">Also record outgoing transaction(s) in Ledger</span>
          <label class="switch">
            <input type="checkbox" name="recordOutgoing" checked />
            <span class="switch-slider"></span>
          </label>
        </div>
        <div class="row-gap" style="justify-content:flex-end;margin-top:8px;">
          <button type="button" class="btn btn-outline" data-action="close-modal">Cancel</button>
          <button type="submit" class="btn btn-primary">Save Split / Lent Record</button>
        </div>
      </form>
    `;
  } else if (m.type === 'repayment') {
    const item = store.borrowedItems.find((b) => b.id === m.itemId);
    const rem = item ? Math.max(0, item.totalAmount - item.amountReceived) : 0;
    body = `
      <div class="row-between" style="margin-bottom:14px;">
        <h2 style="margin:0;font-size:18px;font-weight:800;">Repayment from ${escapeHtml(item?.personName || '')}</h2>
        <button type="button" class="btn btn-outline btn-sm" data-action="close-modal">✕</button>
      </div>
      <form id="repayment-form">
        <input type="hidden" name="itemId" value="${m.itemId}" />
        <div class="field">
          <label>Amount Received (Pending: ${formatMoney(rem, store.appPreferences.currencySymbol, true)})</label>
          <input name="amount" type="number" step="0.01" min="0.01" class="input" required value="${rem.toFixed(2)}" />
        </div>
        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label>Received Via</label>
            <select name="paymentMethod" class="select">
              ${Object.values(PaymentMethod).map((pm) => `<option value="${pm.key}">${pm.icon} ${escapeHtml(pm.displayName)}</option>`).join('')}
            </select>
          </div>
          <div class="field">
            <label>Deposit to Bank</label>
            <select name="bankAccountId" class="select">
              <option value="">None / Cash</option>
              ${store.bankAccounts.map((b) => `<option value="${b.id}">🏦 ${escapeHtml(b.bankName)}</option>`).join('')}
            </select>
          </div>
        </div>
        <div class="field">
          <label>Note (Optional)</label>
          <input name="note" class="input" placeholder="e.g. GPay settlement" />
        </div>
        <div class="row-gap" style="justify-content:flex-end;">
          <button type="button" class="btn btn-outline" data-action="close-modal">Cancel</button>
          <button type="submit" class="btn btn-primary">Record Repayment</button>
        </div>
      </form>
    `;
  } else if (m.type === 'custom-range') {
    body = `
      <div class="row-between" style="margin-bottom:14px;">
        <h2 style="margin:0;font-size:18px;font-weight:800;">Custom Date Range</h2>
        <button type="button" class="btn btn-outline btn-sm" data-action="close-modal">✕</button>
      </div>
      <form id="custom-range-form">
        <div class="grid-2" style="gap:10px;">
          <div class="field">
            <label>From</label>
            <input name="from" type="date" class="input" required value="${toDateInputValue(Date.now() - 30 * 86400000)}" />
          </div>
          <div class="field">
            <label>To</label>
            <input name="to" type="date" class="input" required value="${toDateInputValue(Date.now())}" />
          </div>
        </div>
        <div class="row-gap" style="justify-content:flex-end;">
          <button type="button" class="btn btn-outline" data-action="close-modal">Cancel</button>
          <button type="submit" class="btn btn-primary">Apply Range</button>
        </div>
      </form>
    `;
  } else if (m.type === 'set-pin') {
    body = `
      <div class="row-between" style="margin-bottom:14px;">
        <h2 style="margin:0;font-size:18px;font-weight:800;">Set 4-Digit Privacy PIN</h2>
        <button type="button" class="btn btn-outline btn-sm" data-action="close-modal">✕</button>
      </div>
      <form id="set-pin-form">
        <div class="field">
          <label>New 4-Digit PIN</label>
          <input name="pin" type="password" inputmode="numeric" maxlength="4" minlength="4" pattern="[0-9]{4}" class="input" required placeholder="••••" />
        </div>
        <div class="field">
          <label>Confirm 4-Digit PIN</label>
          <input name="confirmPin" type="password" inputmode="numeric" maxlength="4" minlength="4" pattern="[0-9]{4}" class="input" required placeholder="••••" />
        </div>
        <div class="row-gap" style="justify-content:space-between;">
          ${hasCustomPin() ? `<button type="button" class="btn btn-outline btn-sm" data-action="remove-pin">Remove PIN</button>` : '<span></span>'}
          <div class="row-gap">
            <button type="button" class="btn btn-outline" data-action="close-modal">Cancel</button>
            <button type="submit" class="btn btn-primary">Save PIN</button>
          </div>
        </div>
      </form>
    `;
  } else if (m.type === 'install-guide') {
    const plat = detectBrowserPlatform();
    body = `
      <div class="row-between" style="margin-bottom:14px;">
        <h2 style="margin:0;font-size:18px;font-weight:800;">Install MoneyTracker PWA</h2>
        <button type="button" class="btn btn-outline btn-sm" data-action="close-modal">✕</button>
      </div>
      <div class="stack-sm" style="font-size:13.5px;">
        ${plat.isIos ? `
          <div class="card-elevated">
            <strong>iPhone / iPad (Safari):</strong>
            <ol style="margin:6px 0 0;padding-left:18px;">
              <li>Tap the <strong>Share</strong> button (square with upward arrow) in Safari's toolbar.</li>
              <li>Scroll down and tap <strong>Add to Home Screen</strong>.</li>
              <li>Tap <strong>Add</strong> — MoneyTracker launches full-screen offline!</li>
            </ol>
          </div>
        ` : plat.isSafari ? `
          <div class="card-elevated">
            <strong>macOS Safari:</strong>
            <ol style="margin:6px 0 0;padding-left:18px;">
              <li>Click <strong>File</strong> in the top menu bar → <strong>Add to Dock...</strong></li>
              <li>Or click the Share icon in the address bar → <strong>Add to Dock</strong>.</li>
            </ol>
          </div>
        ` : plat.isFirefox ? `
          <div class="card-elevated">
            <strong>Firefox:</strong>
            <p style="margin:6px 0 0;">On Android Firefox, tap the <strong>⋮ menu → Install</strong> (or <strong>Add to Home screen</strong>). On desktop Firefox, bookmark or use the PWA site-app extension, or open in Chrome/Edge to install as a desktop window.</p>
          </div>
        ` : `
          <div class="card-elevated">
            <strong>Chrome / Edge / Brave / Samsung Internet:</strong>
            <p style="margin:6px 0 0;">Look for the <strong>Install icon</strong> in your browser's address bar (top right) or open the browser menu (<strong>⋮</strong>) and choose <strong>Install MoneyTracker</strong> / <strong>Add to Home Screen</strong>.</p>
          </div>
        `}
        <div style="font-size:12px;color:var(--text-secondary);">
          Note: Browsers require serving the PWA over <code>https://</code> or <code>http://localhost</code> for Service Worker offline caching &amp; installation.
        </div>
        <button type="button" class="btn btn-primary" data-action="close-modal">Got It</button>
      </div>
    `;
  }

  modalRoot.innerHTML = `
    <div class="modal-backdrop" data-action="backdrop-close">
      <div class="modal-sheet" role="dialog" aria-modal="true">
        ${body}
      </div>
    </div>
  `;
}

/* ---------------- Global Event Delegation ---------------- */
document.addEventListener('click', async (e) => {
  const sliceEl = e.target.closest('[data-slice-idx]');
  if (sliceEl) {
    const idx = Number(sliceEl.dataset.sliceIdx);
    ui.selectedDonutIndex = ui.selectedDonutIndex === idx ? -1 : idx;
    renderApp();
    return;
  }

  const target = e.target.closest('[data-action]');
  if (!target) return;
  const action = target.dataset.action;

  if (action === 'backdrop-close') {
    if (e.target === target) closeModal();
    return;
  }
  if (action === 'close-modal') {
    closeModal();
    return;
  }

  switch (action) {
    case 'nav':
      ui.tab = target.dataset.tab || 'overview';
      renderApp();
      window.scrollTo({ top: 0, behavior: 'smooth' });
      break;

    case 'open-lent-tab':
      ui.tab = 'recurring';
      ui.recurringTab = 2;
      renderApp();
      break;

    case 'rec-tab':
      ui.recurringTab = Number(target.dataset.sub) || 0;
      renderApp();
      break;

    case 'prev-month':
      ui.dateFilter = DateRangeHelper.monthRange(
        ui.dateFilter.type === DateFilterType.MONTH ? ui.dateFilter.monthOffset + 1 : 1
      );
      renderApp();
      break;

    case 'next-month':
      if (ui.dateFilter.type === DateFilterType.MONTH && ui.dateFilter.monthOffset > 0) {
        ui.dateFilter = DateRangeHelper.monthRange(ui.dateFilter.monthOffset - 1);
      } else {
        ui.dateFilter = DateRangeHelper.monthRange(0);
      }
      renderApp();
      break;

    case 'month-offset':
      ui.dateFilter = DateRangeHelper.monthRange(Number(target.dataset.offset) || 0);
      renderApp();
      break;

    case 'all-time':
      ui.dateFilter = DateRangeHelper.allTimeRange();
      renderApp();
      break;

    case 'open-custom-range':
      openModal({ type: 'custom-range' });
      break;

    case 'filter-bank':
      ui.selectedBankId = target.dataset.bankId ? Number(target.dataset.bankId) : null;
      renderApp();
      break;

    case 'toggle-reveal':
      ui.isBalanceRevealed = !ui.isBalanceRevealed;
      renderApp();
      break;

    case 'clear-donut':
      ui.selectedDonutIndex = -1;
      renderApp();
      break;

    case 'open-add-tx':
      openModal({ type: 'tx', defaultType: target.dataset.type || 'EXPENSE' });
      break;

    case 'edit-tx':
      openModal({ type: 'tx', editingId: Number(target.dataset.id) });
      break;

    case 'delete-tx': {
      const id = Number(target.dataset.id);
      if (confirm('Delete this transaction? Linked recurring/lent/SMS statuses will revert automatically.')) {
        deleteTransaction(id);
        await persist();
        showToast('Transaction deleted');
        renderApp();
      }
      break;
    }

    case 'switch-to-lent':
      openModal({ type: 'borrowed' });
      break;

    case 'inline-add-cat': {
      const nameEl = document.getElementById('inline-cat-name');
      const emojiEl = document.getElementById('inline-cat-emoji');
      const typeEl = document.getElementById('tx-type-select');
      const name = nameEl?.value?.trim();
      if (!name) {
        showToast('Enter a category name', 'warn');
        return;
      }
      const isExp = (typeEl?.value || 'EXPENSE') !== 'INCOME';
      const created = addCustomCategory(name, emojiEl?.value?.trim() || '🏷️', 0xFF10B981, isExp, false);
      await persist();
      const catSel = document.getElementById('tx-category');
      if (catSel && created) {
        const opt = document.createElement('option');
        opt.value = `CUSTOM:${created.emoji}|${created.name}`;
        opt.textContent = `${created.emoji} ${created.name} (Custom)`;
        opt.selected = true;
        catSel.appendChild(opt);
      }
      if (nameEl) nameEl.value = '';
      showToast(`Added category "${name}"`);
      break;
    }

    case 'open-add-bank':
      openModal({ type: 'bank' });
      break;

    case 'edit-bank':
      openModal({ type: 'bank', editingId: Number(target.dataset.id) });
      break;

    case 'delete-bank': {
      const id = Number(target.dataset.id);
      if (confirm('Delete this bank account? Transactions will be preserved as unlinked.')) {
        store.bankAccounts = store.bankAccounts.filter((b) => b.id !== id);
        store.transactions.forEach((t) => {
          if (t.bankAccountId === id) { t.bankAccountId = null; t.bankName = null; }
          if (t.toBankAccountId === id) { t.toBankAccountId = null; t.toBankName = null; }
        });
        store.recurringItems.forEach((r) => { if (r.linkedBankAccountId === id) r.linkedBankAccountId = null; });
        store.borrowedItems.forEach((b) => { if (b.lentBankAccountId === id) { b.lentBankAccountId = null; b.lentBankName = null; } });
        if (ui.selectedBankId === id) ui.selectedBankId = null;
        await persist();
        showToast('Bank account removed');
        renderApp();
      }
      break;
    }

    case 'open-add-card':
      openModal({ type: 'card' });
      break;

    case 'delete-card': {
      const id = Number(target.dataset.id);
      if (confirm('Delete this credit card?')) {
        store.creditCards = store.creditCards.filter((c) => c.id !== id);
        store.transactions.forEach((t) => { if (t.creditCardId === id) t.creditCardId = null; });
        store.recurringItems.forEach((r) => { if (r.linkedCreditCardId === id) r.linkedCreditCardId = null; });
        if (ui.selectedCardFilterId === id) ui.selectedCardFilterId = null;
        await persist();
        showToast('Credit card deleted');
        renderApp();
      }
      break;
    }

    case 'open-settle-card':
      openModal({ type: 'settle-card', cardId: Number(target.dataset.id) });
      break;

    case 'toggle-card-tx': {
      const id = Number(target.dataset.id);
      ui.selectedCardFilterId = ui.selectedCardFilterId === id ? null : id;
      renderApp();
      break;
    }

    case 'open-add-budget':
      openModal({ type: 'budget' });
      break;

    case 'delete-budget': {
      const id = Number(target.dataset.id);
      store.budgets = store.budgets.filter((b) => b.id !== id);
      await persist();
      showToast('Budget deleted');
      renderApp();
      break;
    }

    case 'request-notif':
      if (typeof Notification !== 'undefined') {
        const res = await Notification.requestPermission();
        showToast(res === 'granted' ? 'Budget alerts enabled!' : 'Notification permission not granted', res === 'granted' ? 'info' : 'warn');
        renderApp();
      }
      break;

    case 'open-add-recurring':
      openModal({ type: 'recurring', isLoan: target.dataset.loan === '1' });
      break;

    case 'edit-recurring':
      openModal({ type: 'recurring', editingId: Number(target.dataset.id) });
      break;

    case 'delete-recurring': {
      const id = Number(target.dataset.id);
      if (confirm('Delete this recurring item?')) {
        store.recurringItems = store.recurringItems.filter((r) => r.id !== id);
        store.transactions.forEach((t) => { if (t.recurringItemId === id) t.recurringItemId = null; });
        await persist();
        showToast('Recurring item deleted');
        renderApp();
      }
      break;
    }

    case 'mark-recurring-paid':
      openModal({ type: 'mark-rec-paid', recId: Number(target.dataset.id) });
      break;

    case 'open-add-borrowed':
      openModal({ type: 'borrowed' });
      break;

    case 'open-repayment':
      openModal({ type: 'repayment', itemId: Number(target.dataset.id) });
      break;

    case 'delete-borrowed': {
      const id = Number(target.dataset.id);
      if (confirm('Delete this lent/split record?')) {
        store.borrowedItems = store.borrowedItems.filter((b) => b.id !== id);
        store.transactions.forEach((t) => { if (t.borrowedItemId === id) t.borrowedItemId = null; });
        await persist();
        showToast('Record deleted');
        renderApp();
      }
      break;
    }

    case 'load-sample-sms': {
      const samples = [
        { sender: 'AD-HDFCBK', body: 'Rs.1,250.00 debited from a/c **4821 on 02-12-26 to Zomato UPI Ref 419283712.' },
        { sender: 'JM-AXISBK', body: 'INR 3,499.00 spent on Axis Bank Credit Card ending 3319 at AMAZON PAY INDIA on 02-12-26.' },
        { sender: 'VK-ICICIB', body: 'Acct XX9104 credited with Rs.4,500.00 on 01-12-26 from RAHUL VERMA via UPI.' }
      ];
      let addedCount = 0;
      samples.forEach((s, i) => {
        const parsed = SmsTransactionParser.parseSmsBody(s.sender, s.body, Date.now() - i * 60000);
        if (parsed && !store.processedSms.some((x) => x.smsHash === parsed.smsHash)) {
          store.processedSms.unshift(parsed);
          addedCount++;
        }
      });
      await persist();
      showToast(addedCount > 0 ? `Added ${addedCount} sample SMS alerts` : 'Sample SMS alerts already loaded');
      renderApp();
      break;
    }

    case 'add-from-sms': {
      const sms = store.processedSms.find((s) => s.smsHash === target.dataset.hash);
      if (sms) openModal({ type: 'tx', prefillSms: sms });
      break;
    }

    case 'dismiss-sms': {
      const sms = store.processedSms.find((s) => s.smsHash === target.dataset.hash);
      if (sms) {
        sms.isDismissed = true;
        await persist();
        renderApp();
      }
      break;
    }

    case 'set-currency':
      store.appPreferences.currencySymbol = target.dataset.currency || '₹';
      await persist();
      renderApp();
      break;

    case 'open-set-pin':
      openModal({ type: 'set-pin' });
      break;

    case 'remove-pin':
      setCustomPin(null);
      if (!hasRegisteredBiometricPasskey()) store.appPreferences.appLockEnabled = false;
      await persist();
      closeModal();
      showToast('4-digit PIN removed');
      renderApp();
      break;

    case 'enroll-bio':
      try {
        await registerBiometricPasskey();
        store.appPreferences.appLockEnabled = true;
        await persist();
        showToast('Biometric passkey enabled!');
        renderApp();
      } catch (err) {
        showToast(err.message || 'Biometric setup cancelled', 'warn');
      }
      break;

    case 'clear-bio':
      clearBiometricPasskey();
      if (!hasCustomPin()) store.appPreferences.appLockEnabled = false;
      await persist();
      showToast('Biometric passkey removed');
      renderApp();
      break;

    case 'lock-now':
      ui.isLocked = true;
      ui.lockError = '';
      renderLockOverlay();
      break;

    case 'unlock-bio':
      try {
        await verifyBiometricPasskey();
        ui.isLocked = false;
        ui.lockError = '';
        renderLockOverlay();
      } catch (err) {
        ui.lockError = err.message || 'Biometric verification failed';
        renderLockOverlay();
      }
      break;

    case 'force-unlock':
      ui.isLocked = false;
      ui.lockError = '';
      renderLockOverlay();
      break;

    case 'export-csv': {
      const csv = buildExcelCsv(store);
      const stamp = new Date().toISOString().replace(/[:T-]/g, '').slice(0, 14);
      downloadTextFile(`MoneyTracker_Report_${stamp}.csv`, csv, 'text/csv;charset=utf-8');
      showToast('Excel CSV report downloaded');
      break;
    }

    case 'download-json': {
      const json = buildBackupJson(store);
      const stamp = new Date().toISOString().replace(/[:T-]/g, '').slice(0, 14);
      downloadTextFile(`MoneyTracker_Backup_${stamp}.json`, json, 'application/json;charset=utf-8');
      showToast('JSON backup downloaded (APK v7 compatible)');
      break;
    }

    case 'trigger-restore-json':
      document.getElementById('restore-json-input')?.click();
      break;

    case 'load-demo': {
      if (store.transactions.length > 0 && !confirm('Replace current data with sample demo data?')) return;
      const demo = buildDemoDataset();
      store = {
        ...store,
        ...demo,
        appPreferences: { ...store.appPreferences }
      };
      await persist();
      showToast('Sample demo data loaded!');
      renderApp();
      break;
    }

    case 'clear-all-data':
      if (confirm('Permanently delete ALL local MoneyTracker data in this browser?')) {
        const prefs = { ...store.appPreferences };
        store = createEmptyStoreData();
        store.appPreferences = prefs;
        ui.selectedBankId = null;
        ui.selectedCardFilterId = null;
        await persist();
        showToast('All local data cleared');
        renderApp();
      }
      break;

    case 'install-pwa':
      if (ui.deferredInstallPrompt) {
        ui.deferredInstallPrompt.prompt();
        const choice = await ui.deferredInstallPrompt.userChoice;
        if (choice?.outcome === 'accepted') {
          showToast('MoneyTracker installed!');
        }
        ui.deferredInstallPrompt = null;
        renderApp();
      } else {
        openModal({ type: 'install-guide' });
      }
      break;

    case 'dismiss-install':
      ui.installDismissed = true;
      renderApp();
      break;

    case 'check-pwa-update':
      if ('serviceWorker' in navigator) {
        try {
          const reg = await navigator.serviceWorker.getRegistration();
          if (reg) {
            await reg.update();
            if (reg.waiting) {
              ui.swWaiting = reg.waiting;
              renderApp();
              showToast('New version ready — tap Apply Update!');
            } else {
              showToast('MoneyTracker PWA is up to date');
            }
          } else {
            showToast('Service Worker active on HTTPS/localhost deployments');
          }
        } catch {
          showToast('Could not check for updates right now', 'warn');
        }
      } else {
        showToast('Offline updates not supported in this browser', 'warn');
      }
      break;

    case 'apply-sw-update':
      if (ui.swWaiting) {
        ui.swWaiting.postMessage({ type: 'SKIP_WAITING' });
        ui.swWaiting = null;
      }
      break;
  }
});

/* ---------------- Input / Change / Form Listeners ---------------- */
document.addEventListener('change', async (e) => {
  const toggle = e.target.dataset?.toggle;
  if (toggle) {
    if (toggle === 'theme-light') {
      store.appPreferences.theme = e.target.checked ? 'light' : 'dark';
      await persist();
      renderApp();
    } else if (toggle === 'mask-balances') {
      store.appPreferences.maskBalancesEnabled = e.target.checked;
      ui.isBalanceRevealed = !e.target.checked;
      await persist();
      renderApp();
    } else if (toggle === 'app-lock') {
      if (e.target.checked && !hasCustomPin() && !hasRegisteredBiometricPasskey()) {
        e.target.checked = false;
        showToast('Please set a 4-digit PIN or biometric passkey first', 'warn');
        openModal({ type: 'set-pin' });
        return;
      }
      store.appPreferences.appLockEnabled = e.target.checked;
      await persist();
      renderApp();
    } else if (toggle === 'lock-bg') {
      store.appPreferences.lockOnBackgroundEnabled = e.target.checked;
      await persist();
      renderApp();
    }
    return;
  }

  if (e.target.id === 'restore-json-input') {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const text = await file.text();
      const snap = parseBackupJson(text);
      store = {
        ...store,
        transactions: snap.transactions,
        bankAccounts: snap.bankAccounts,
        creditCards: snap.creditCards,
        recurringItems: snap.recurringItems,
        borrowedItems: snap.borrowedItems,
        budgets: snap.budgets,
        customCategories: snap.customCategories,
        processedSms: snap.processedSms,
        appPreferences: snap.appPreferences
          ? { ...store.appPreferences, ...snap.appPreferences }
          : store.appPreferences
      };
      store.nextId = computeMaxId(store) + 1;
      ui.isBalanceRevealed = !store.appPreferences.maskBalancesEnabled;
      await persist();
      showToast(`Restored ${snap.transactions.length} transactions, ${snap.bankAccounts.length} banks, ${snap.creditCards.length} cards!`);
      renderApp();
    } catch {
      showToast('Invalid or corrupted backup JSON file', 'error');
    }
    e.target.value = '';
    return;
  }

  if (e.target.id === 'tx-type-select') {
    const isTransfer = e.target.value === 'TRANSFER';
    const catWrap = document.getElementById('tx-category-wrap');
    const cardWrap = document.getElementById('tx-card-wrap');
    const toBankWrap = document.getElementById('tx-to-bank-wrap');
    const bankLabel = document.getElementById('tx-bank-label');
    const titleLabel = document.getElementById('tx-title-label');
    const titleInput = document.getElementById('tx-title');
    if (catWrap) catWrap.style.display = isTransfer ? 'none' : '';
    if (cardWrap) cardWrap.style.display = isTransfer ? 'none' : '';
    if (toBankWrap) toBankWrap.style.display = isTransfer ? '' : 'none';
    if (bankLabel) bankLabel.textContent = isTransfer ? 'From Bank Account *' : 'Bank Account (for UPI/Bank/Debit)';
    if (titleLabel) titleLabel.textContent = isTransfer ? 'Transfer Label (optional)' : 'Title / Merchant';
    if (titleInput) {
      titleInput.required = !isTransfer;
      titleInput.placeholder = isTransfer ? 'Auto-fills From → To' : 'e.g. Swiggy, Salary, Rent';
    }
    return;
  }

  if (e.target.id === 'hist-type') {
    ui.historyType = e.target.value;
    renderApp();
  } else if (e.target.id === 'hist-method') {
    ui.historyMethod = e.target.value;
    renderApp();
  }
});

document.addEventListener('input', (e) => {
  if (e.target.id === 'hist-search') {
    ui.historySearch = e.target.value;
    const pos = e.target.selectionStart;
    renderApp();
    const el = document.getElementById('hist-search');
    if (el) {
      el.focus();
      if (pos != null) el.setSelectionRange(pos, pos);
    }
  }
});

document.addEventListener('submit', async (e) => {
  const form = e.target;
  e.preventDefault();
  const fd = new FormData(form);

  if (form.id === 'tx-form') {
    const editingId = fd.get('editingId') ? Number(fd.get('editingId')) : null;
    const catSel = String(fd.get('categorySelection') || 'ENUM:OTHER');
    let category = 'OTHER';
    let customCategoryName = null;
    let customCategoryEmoji = null;
    if (catSel.startsWith('CUSTOM:')) {
      const raw = catSel.slice('CUSTOM:'.length);
      const bar = raw.indexOf('|');
      customCategoryEmoji = bar > 0 ? raw.slice(0, bar) : '🏷️';
      customCategoryName = bar >= 0 ? raw.slice(bar + 1) : raw;
    } else if (catSel.startsWith('ENUM:')) {
      category = catSel.slice('ENUM:'.length);
    }

    const txType = String(fd.get('type') || 'EXPENSE');
    const bankId = fd.get('bankAccountId') ? Number(fd.get('bankAccountId')) : null;
    const bankObj = bankId ? store.bankAccounts.find((b) => b.id === bankId) : null;
    const toBankId = txType === 'TRANSFER' && fd.get('toBankAccountId') ? Number(fd.get('toBankAccountId')) : null;
    const toBankObj = toBankId ? store.bankAccounts.find((b) => b.id === toBankId) : null;
    const cardId = fd.get('creditCardId') ? Number(fd.get('creditCardId')) : null;

    if (txType === 'TRANSFER' && toBankId != null) {
      if (!bankObj) {
        showToast('Select From Bank account', 'warn');
        return;
      }
      if (!toBankObj || bankObj.id === toBankObj.id) {
        showToast('From Bank and To Bank must be different', 'warn');
        return;
      }
    }

    const rawTitle = String(fd.get('title') || '').trim();
    const resolvedTitle = (txType === 'TRANSFER' && toBankObj && !rawTitle)
      ? `Transfer: ${bankObj.bankName} → ${toBankObj.bankName}`
      : rawTitle;
    if (!resolvedTitle) {
      showToast('Enter a transaction title', 'warn');
      return;
    }

    addOrUpdateTransaction({
      title: resolvedTitle,
      amount: parseFloat(fd.get('amount')) || 0,
      type: txType,
      category,
      customCategoryName,
      customCategoryEmoji,
      paymentMethod: String(fd.get('paymentMethod') || 'UPI'),
      bankAccountId: bankId,
      bankName: bankObj ? bankObj.bankName : null,
      toBankAccountId: toBankId,
      toBankName: toBankObj ? toBankObj.bankName : null,
      creditCardId: cardId,
      dateMillis: fromDateInputValue(String(fd.get('date') || '')),
      note: String(fd.get('note') || '').trim(),
      smsHash: fd.get('smsHash') ? String(fd.get('smsHash')) : null,
      newAccountTypeChoice: fd.get('newAccountTypeChoice') ? String(fd.get('newAccountTypeChoice')) : null,
      newAccountName: fd.get('newAccountName') ? String(fd.get('newAccountName')) : null,
      newAccountLast4: fd.get('newAccountLast4') ? String(fd.get('newAccountLast4')) : null,
      newCardLimit: fd.get('newCardLimit') ? parseFloat(fd.get('newCardLimit')) : 100000
    }, editingId);

    await persist();
    closeModal();
    await evaluateBudgetAlertsAndNotify();
    showToast(editingId ? 'Transaction updated' : 'Transaction saved');
    renderApp();
  } else if (form.id === 'bank-form') {
    const editingId = fd.get('editingId') ? Number(fd.get('editingId')) : null;
    const bankName = String(fd.get('bankName') || '').trim();
    const accountType = String(fd.get('accountType') || 'SAVINGS');
    const last4 = String(fd.get('last4') || '').replace(/\D/g, '').slice(0, 4);
    const initialBalance = parseFloat(fd.get('initialBalance')) || 0;
    const colorHex = String(fd.get('colorHex') || '#10B981');

    if (editingId) {
      const b = store.bankAccounts.find((x) => x.id === editingId);
      if (b) {
        b.bankName = bankName;
        b.accountType = accountType;
        b.accountNumberLast4 = last4;
        b.initialBalance = initialBalance;
        b.colorHex = colorHex;
        store.transactions.forEach((t) => {
          if (t.bankAccountId === editingId) t.bankName = bankName;
          if (t.toBankAccountId === editingId) t.toBankName = bankName;
        });
        store.borrowedItems.forEach((x) => { if (x.lentBankAccountId === editingId) x.lentBankName = bankName; });
      }
    } else {
      store.bankAccounts.push({
        id: nextEntityId(),
        bankName,
        accountHolder: '',
        accountNumberLast4: last4,
        accountType,
        initialBalance,
        colorHex,
        isPrimary: store.bankAccounts.length === 0,
        createdAtMillis: Date.now()
      });
    }
    await persist();
    closeModal();
    showToast(editingId ? 'Bank account updated' : 'Bank account added');
    renderApp();
  } else if (form.id === 'card-form') {
    const grad = CARD_GRADIENTS[Number(fd.get('gradientIndex')) || 0] || CARD_GRADIENTS[0];
    store.creditCards.push({
      id: nextEntityId(),
      cardName: String(fd.get('cardName') || '').trim(),
      bankName: String(fd.get('bankName') || '').trim(),
      last4Digits: String(fd.get('last4Digits') || '0000').replace(/\D/g, '').slice(0, 4) || '0000',
      creditLimit: Math.max(1000, parseFloat(fd.get('creditLimit')) || 50000),
      billingCycleDay: Math.min(31, Math.max(1, Number(fd.get('billingCycleDay')) || 15)),
      paymentDueDay: Math.min(31, Math.max(1, Number(fd.get('paymentDueDay')) || 5)),
      cardGradientStart: grad.startLong,
      cardGradientEnd: grad.endLong,
      network: String(fd.get('network') || 'VISA')
    });
    await persist();
    closeModal();
    showToast('Credit card added');
    renderApp();
  } else if (form.id === 'settle-card-form') {
    const cardId = Number(fd.get('cardId'));
    const card = store.creditCards.find((c) => c.id === cardId);
    const amount = parseFloat(fd.get('amount')) || 0;
    const bankId = fd.get('bankAccountId') ? Number(fd.get('bankAccountId')) : null;
    const bank = bankId ? store.bankAccounts.find((b) => b.id === bankId) : null;
    if (card && amount > 0) {
      store.transactions.push({
        id: nextEntityId(),
        title: `Credit Card Bill Payment (${card.cardName})`,
        amount,
        type: 'TRANSFER',
        category: 'BILLS',
        paymentMethod: 'NET_BANKING',
        creditCardId: card.id,
        bankAccountId: bank ? bank.id : null,
        bankName: bank ? bank.bankName : null,
        dateMillis: Date.now(),
        note: `Statement settlement for ending in ${card.last4Digits}`,
        isRecurring: false,
        recurringItemId: null,
        borrowedItemId: null,
        smsHash: null
      });
      await persist();
      closeModal();
      showToast('Card bill settlement recorded');
      renderApp();
    }
  } else if (form.id === 'budget-form') {
    const categoryName = String(fd.get('categoryName') || 'OVERALL');
    const monthlyLimit = Math.max(100, parseFloat(fd.get('monthlyLimit')) || 0);
    const alertThresholdPercent = Math.min(99, Math.max(50, Number(fd.get('alertThresholdPercent')) || 80));
    const existing = store.budgets.find((b) => b.categoryName === categoryName);
    if (existing) {
      existing.monthlyLimit = monthlyLimit;
      existing.alertThresholdPercent = alertThresholdPercent;
      existing.isActive = true;
    } else {
      store.budgets.push({
        id: nextEntityId(),
        categoryName,
        monthlyLimit,
        alertThresholdPercent,
        lastNotifiedKey: null,
        isActive: true
      });
    }
    await persist();
    closeModal();
    await evaluateBudgetAlertsAndNotify();
    showToast('Budget saved');
    renderApp();
  } else if (form.id === 'recurring-form') {
    const editingId = fd.get('editingId') ? Number(fd.get('editingId')) : null;
    const recType = String(fd.get('recurringType') || 'SUBSCRIPTION');
    const rtInfo = RecurringType[recType] || RecurringType.SUBSCRIPTION;
    const dueDay = Math.min(31, Math.max(1, Number(fd.get('dueDayOfMonth')) || 1));
    const hasEndDuration = fd.get('hasEndDuration') === 'on';
    const totalTenureMonths = Number(fd.get('totalTenureMonths')) || 0;
    const paidTenureMonths = Number(fd.get('paidTenureMonths')) || 0;
    const alreadyPaid = fd.get('alreadyPaidThisMonth') === 'on';

    const common = {
      title: String(fd.get('title') || '').trim(),
      amount: parseFloat(fd.get('amount')) || 0,
      recurringType: recType,
      frequency: String(fd.get('frequency') || 'MONTHLY'),
      dueDayOfMonth: dueDay,
      defaultPaymentMethod: String(fd.get('defaultPaymentMethod') || 'UPI'),
      linkedBankAccountId: fd.get('linkedBankAccountId') ? Number(fd.get('linkedBankAccountId')) : null,
      linkedCreditCardId: fd.get('linkedCreditCardId') ? Number(fd.get('linkedCreditCardId')) : null,
      isLoan: rtInfo.isLoan,
      hasEndDuration,
      totalTenureMonths,
      paidTenureMonths,
      originalLoanAmount: 0,
      interestRatePercent: parseFloat(fd.get('interestRatePercent')) || 0,
      isActive: !(hasEndDuration && totalTenureMonths > 0 && paidTenureMonths >= totalTenureMonths)
    };

    if (editingId) {
      const item = store.recurringItems.find((r) => r.id === editingId);
      if (item) Object.assign(item, common);
    } else {
      store.recurringItems.push({
        id: nextEntityId(),
        ...common,
        nextDueDateMillis: RecurringScheduleHelper.computeInitialNextDueDate(dueDay, Date.now(), alreadyPaid),
        lastPaidMillis: alreadyPaid ? Date.now() : null
      });
    }
    await persist();
    closeModal();
    showToast(editingId ? 'Recurring item updated' : 'Recurring item created');
    renderApp();
  } else if (form.id === 'mark-rec-paid-form') {
    const rec = store.recurringItems.find((r) => r.id === Number(fd.get('recId')));
    if (rec) {
      const bankId = fd.get('bankAccountId') ? Number(fd.get('bankAccountId')) : null;
      const bank = bankId ? store.bankAccounts.find((b) => b.id === bankId) : null;
      const isCredit = RecurringType[rec.recurringType]?.isCredit;
      const now = Date.now();
      rec.paidTenureMonths = (rec.paidTenureMonths || 0) + 1;
      const finished = rec.hasEndDuration && rec.totalTenureMonths > 0 && rec.paidTenureMonths >= rec.totalTenureMonths;
      rec.nextDueDateMillis = RecurringScheduleHelper.advanceOneCycle(rec.nextDueDateMillis, rec.dueDayOfMonth, rec.frequency);
      rec.lastPaidMillis = now;
      rec.isActive = !finished;

      const catMap = {
        SALARY: 'SALARY',
        RENTAL_INCOME: 'SALARY',
        FREELANCE_RETAINER: 'FREELANCE',
        SIP_INVESTMENT: 'INVESTMENT',
        SUBSCRIPTION: 'ENTERTAINMENT',
        HOUSE_RENT: 'BILLS',
        UTILITY_BILL: 'BILLS'
      };
      const txCategory = rec.isLoan ? 'LOAN_EMI' : (catMap[rec.recurringType] || 'OTHER');
      const tenureLabel = rec.hasEndDuration && rec.totalTenureMonths > 0 ? ` (${rec.paidTenureMonths}/${rec.totalTenureMonths})` : '';

      store.transactions.push({
        id: nextEntityId(),
        title: `${rec.title}${tenureLabel}`,
        amount: rec.amount,
        type: isCredit ? 'INCOME' : 'EXPENSE',
        category: txCategory,
        paymentMethod: rec.defaultPaymentMethod || 'UPI',
        creditCardId: rec.defaultPaymentMethod === 'CREDIT_CARD' ? rec.linkedCreditCardId : null,
        bankAccountId: rec.defaultPaymentMethod !== 'CREDIT_CARD' ? bankId : null,
        bankName: rec.defaultPaymentMethod !== 'CREDIT_CARD' ? (bank?.bankName || null) : null,
        dateMillis: now,
        note: isCredit ? 'Recurring credit received' : 'Recurring payment settled',
        isRecurring: true,
        recurringItemId: rec.id,
        borrowedItemId: null,
        smsHash: null,
        customCategoryName: rec.customCategoryName || null,
        customCategoryEmoji: rec.customCategoryEmoji || null
      });

      await persist();
      closeModal();
      if (!isCredit) await evaluateBudgetAlertsAndNotify();
      showToast(`${rec.title} marked ${isCredit ? 'received' : 'paid'}`);
      renderApp();
    }
  } else if (form.id === 'borrowed-form') {
    const names = String(fd.get('people') || '')
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);
    const totalBill = parseFloat(fd.get('totalBill')) || 0;
    const myShare = Math.min(totalBill, Math.max(0, parseFloat(fd.get('myShare')) || 0));
    const lentMethod = String(fd.get('lentMethod') || 'UPI');
    const bankId = fd.get('lentBankAccountId') ? Number(fd.get('lentBankAccountId')) : null;
    const bank = bankId ? store.bankAccounts.find((b) => b.id === bankId) : null;
    const lentDateMillis = fromDateInputValue(String(fd.get('lentDate') || ''));
    const dueDateMillis = fromDateInputValue(String(fd.get('dueDate') || ''));
    const notes = String(fd.get('notes') || '').trim();
    const recordOutgoing = fd.get('recordOutgoing') === 'on';

    if (names.length > 0 && totalBill > 0) {
      const pm = lentMethod === 'Cash' ? 'CASH' : lentMethod === 'Bank Transfer' ? 'NET_BANKING' : 'UPI';
      const effectiveBankId = pm !== 'CASH' ? bankId : null;
      const effectiveBankName = pm !== 'CASH' ? (bank?.bankName || null) : null;

      if (recordOutgoing && myShare > 0) {
        store.transactions.push({
          id: nextEntityId(),
          title: notes ? `My Share: ${notes}` : 'My Share (Split Bill)',
          amount: myShare,
          type: 'EXPENSE',
          category: 'OTHER',
          paymentMethod: pm,
          bankAccountId: effectiveBankId,
          bankName: effectiveBankName,
          creditCardId: null,
          dateMillis: lentDateMillis,
          note: 'Personal share from split bill',
          isRecurring: false,
          recurringItemId: null,
          borrowedItemId: null,
          smsHash: null
        });
      }

      const sharePerPerson = Math.round(((totalBill - myShare) / names.length) * 100) / 100;
      for (const personName of names) {
        const bId = nextEntityId();
        store.borrowedItems.push({
          id: bId,
          personName,
          totalAmount: sharePerPerson,
          amountReceived: 0,
          receiveMethod: lentMethod,
          dueDateMillis,
          dateMillis: lentDateMillis,
          isSplit: names.length > 1 || myShare > 0,
          splitCount: names.length + (myShare > 0 ? 1 : 0),
          splitDetails: names.length > 1 ? `Split with ${names.join(', ')}` : '',
          isSettled: false,
          notes,
          lentMethod,
          lentBankAccountId: effectiveBankId,
          lentBankName: effectiveBankName,
          splitMode: myShare > 0 ? 'SPLIT_INCLUDE_ME' : 'FULL_PAID',
          myShareAmount: myShare
        });
        if (recordOutgoing && sharePerPerson > 0) {
          store.transactions.push({
            id: nextEntityId(),
            title: `Lent to ${personName}`,
            amount: sharePerPerson,
            type: 'TRANSFER',
            category: 'OTHER',
            paymentMethod: pm,
            bankAccountId: effectiveBankId,
            bankName: effectiveBankName,
            creditCardId: null,
            dateMillis: lentDateMillis,
            note: notes ? `Money lent: ${notes}` : `Money lent (${lentMethod})`,
            isRecurring: false,
            recurringItemId: null,
            borrowedItemId: bId,
            smsHash: null
          });
        }
      }
      await persist();
      closeModal();
      showToast(`Recorded ${names.length} split/lent entry(s)`);
      renderApp();
    }
  } else if (form.id === 'repayment-form') {
    const item = store.borrowedItems.find((b) => b.id === Number(fd.get('itemId')));
    const amt = parseFloat(fd.get('amount')) || 0;
    const pm = String(fd.get('paymentMethod') || 'UPI');
    const bankId = fd.get('bankAccountId') ? Number(fd.get('bankAccountId')) : null;
    const bank = bankId ? store.bankAccounts.find((b) => b.id === bankId) : null;
    const note = String(fd.get('note') || '').trim();
    if (item && amt > 0) {
      item.amountReceived = (item.amountReceived || 0) + amt;
      item.isSettled = item.amountReceived >= item.totalAmount - 0.001;
      store.transactions.push({
        id: nextEntityId(),
        title: `Repayment from ${item.personName}`,
        amount: amt,
        type: 'INCOME',
        category: 'CASHBACK',
        paymentMethod: pm,
        bankAccountId: pm !== 'CASH' ? bankId : null,
        bankName: pm !== 'CASH' ? (bank?.bankName || null) : null,
        creditCardId: null,
        dateMillis: Date.now(),
        note: note || `Received repayment (${PaymentMethod[pm]?.displayName || pm})`,
        isRecurring: false,
        recurringItemId: null,
        borrowedItemId: item.id,
        smsHash: null
      });
      await persist();
      closeModal();
      showToast(`Recorded repayment from ${item.personName}`);
      renderApp();
    }
  } else if (form.id === 'sms-parse-form') {
    const sender = String(fd.get('sender') || 'BANK-SMS').trim() || 'BANK-SMS';
    const bodyText = String(fd.get('body') || '').trim();
    const parsedList = SmsTransactionParser.parseBulkSmsText(sender, bodyText);
    if (parsedList.length === 0) {
      showToast('Could not detect transaction amount/keywords in that message', 'warn');
      return;
    }
    let added = 0;
    for (const item of parsedList) {
      if (!store.processedSms.some((s) => s.smsHash === item.smsHash)) {
        store.processedSms.unshift(item);
        added++;
      }
    }
    await persist();
    showToast(`Parsed ${added} new SMS alert(s)`);
    renderApp();
  } else if (form.id === 'custom-range-form') {
    const from = fromDateInputValue(String(fd.get('from') || ''));
    const to = fromDateInputValue(String(fd.get('to') || ''));
    ui.dateFilter = DateRangeHelper.customRange(from, to);
    closeModal();
    renderApp();
  } else if (form.id === 'set-pin-form') {
    const pin = String(fd.get('pin') || '');
    const confirmPin = String(fd.get('confirmPin') || '');
    if (!/^\d{4}$/.test(pin) || pin !== confirmPin) {
      showToast('PINs must be 4 digits and match', 'error');
      return;
    }
    setCustomPin(pin);
    store.appPreferences.appLockEnabled = true;
    await persist();
    closeModal();
    showToast('4-digit PIN saved & App Lock enabled');
    renderApp();
  } else if (form.id === 'unlock-pin-form') {
    const pin = document.getElementById('unlock-pin-input')?.value || '';
    if (verifyCustomPin(pin)) {
      ui.isLocked = false;
      ui.lockError = '';
      renderLockOverlay();
    } else {
      ui.lockError = 'Incorrect PIN, try again';
      renderLockOverlay();
    }
  }
});

/* ---------------- Lifecycle, Shortcuts & PWA Setup ---------------- */
window.addEventListener('beforeinstallprompt', (e) => {
  e.preventDefault();
  ui.deferredInstallPrompt = e;
  renderApp();
});

window.addEventListener('appinstalled', () => {
  ui.deferredInstallPrompt = null;
  showToast('MoneyTracker installed on your device!');
  renderApp();
});

document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'hidden' &&
    store.appPreferences.appLockEnabled &&
    store.appPreferences.lockOnBackgroundEnabled &&
    (hasCustomPin() || hasRegisteredBiometricPasskey())) {
    ui.isLocked = true;
    ui.lockError = '';
    renderLockOverlay();
  }
});

document.addEventListener('keydown', (e) => {
  if (e.key === 'Escape' && ui.modal) {
    closeModal();
  }
});

async function registerServiceWorker() {
  if (!('serviceWorker' in navigator)) return;
  if (location.protocol !== 'https:' && location.hostname !== 'localhost' && location.hostname !== '127.0.0.1') {
    return;
  }
  try {
    const reg = await navigator.serviceWorker.register('./sw.js', { scope: './' });
    reg.addEventListener('updatefound', () => {
      const installing = reg.installing;
      if (!installing) return;
      installing.addEventListener('statechange', () => {
        if (installing.state === 'installed' && navigator.serviceWorker.controller) {
          ui.swWaiting = installing;
          renderApp();
        }
      });
    });
    navigator.serviceWorker.addEventListener('controllerchange', () => {
      window.location.reload();
    });
  } catch {
    // Non-fatal in private browsing or file://
  }
}

async function init() {
  store = await loadStoreData();
  ui.platformBioSupported = await isPlatformBiometricSupported();
  ui.isBalanceRevealed = !store.appPreferences.maskBalancesEnabled;
  ui.isLocked = !!(store.appPreferences.appLockEnabled && (hasCustomPin() || hasRegisteredBiometricPasskey()));

  // Handle manifest shortcuts (?tab=analytics or ?action=add-expense)
  const params = new URLSearchParams(window.location.search);
  const tabParam = params.get('tab');
  const actionParam = params.get('action');
  if (tabParam && ['overview', 'analytics', 'accounts', 'budgets', 'recurring', 'messages', 'history', 'settings'].includes(tabParam)) {
    ui.tab = tabParam;
  }
  if (actionParam === 'add-expense') {
    ui.modal = { type: 'tx', defaultType: 'EXPENSE' };
  } else if (actionParam === 'add-income') {
    ui.modal = { type: 'tx', defaultType: 'INCOME' };
  }

  renderApp();
  registerServiceWorker();
}

init();
