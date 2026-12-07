import {
  BankAccountType,
  Category,
  PaymentMethod,
  RecurringFrequency,
  RecurringType,
  TransactionType,
  argbLongToCss,
  getBudgetDisplay,
  getTxCategoryDisplay
} from './models.js';

/* ---------------- DateRangeHelper ---------------- */
export const DateFilterType = {
  MONTH: 'MONTH',
  CUSTOM_RANGE: 'CUSTOM_RANGE',
  ALL_TIME: 'ALL_TIME'
};

export const DateRangeHelper = {
  monthRange(monthsBack = 0, referenceMillis = Date.now()) {
    const safeOffset = Math.max(0, Number(monthsBack) || 0);
    const d = new Date(referenceMillis);
    const start = new Date(d.getFullYear(), d.getMonth() - safeOffset, 1, 0, 0, 0, 0);
    const end = new Date(start.getFullYear(), start.getMonth() + 1, 0, 23, 59, 59, 999);
    const label = start.toLocaleDateString('en-US', { month: 'short', year: 'numeric' });
    return {
      type: DateFilterType.MONTH,
      monthOffset: safeOffset,
      startMillis: start.getTime(),
      endMillis: end.getTime(),
      label
    };
  },

  customRange(fromMillis, toMillis) {
    const rawStart = Math.min(fromMillis, toMillis);
    const rawEnd = Math.max(fromMillis, toMillis);
    const s = new Date(rawStart);
    const e = new Date(rawEnd);
    const start = new Date(s.getFullYear(), s.getMonth(), s.getDate(), 0, 0, 0, 0);
    const end = new Date(e.getFullYear(), e.getMonth(), e.getDate(), 23, 59, 59, 999);
    const fmt = (dt) => dt.toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: '2-digit' });
    return {
      type: DateFilterType.CUSTOM_RANGE,
      monthOffset: 0,
      startMillis: start.getTime(),
      endMillis: end.getTime(),
      label: `${fmt(start)} - ${fmt(end)}`
    };
  },

  allTimeRange() {
    return {
      type: DateFilterType.ALL_TIME,
      monthOffset: 0,
      startMillis: 0,
      endMillis: Number.MAX_SAFE_INTEGER,
      label: 'All Time'
    };
  },

  previousMonthWindow(filter) {
    if (filter.type === DateFilterType.MONTH) {
      const prev = this.monthRange(filter.monthOffset + 1);
      return [prev.startMillis, prev.endMillis];
    }
    if (filter.type === DateFilterType.CUSTOM_RANGE) {
      const span = Math.max(86400000, filter.endMillis - filter.startMillis);
      const prevEnd = filter.startMillis - 1;
      const prevStart = prevEnd - span;
      return [prevStart, prevEnd];
    }
    return null;
  }
};

/* ---------------- RecurringScheduleHelper ---------------- */
export const RecurringPaymentState = {
  OVERDUE: 'OVERDUE',
  DUE_TODAY: 'DUE_TODAY',
  DUE_SOON: 'DUE_SOON',
  UPCOMING: 'UPCOMING',
  PAID_THIS_MONTH: 'PAID_THIS_MONTH',
  COMPLETED: 'COMPLETED'
};

function daysInMonth(year, monthIdx) {
  return new Date(year, monthIdx + 1, 0).getDate();
}

export const RecurringScheduleHelper = {
  computeInitialNextDueDate(dueDayOfMonth, nowMillis = Date.now(), alreadyPaidThisMonth = false) {
    const d = new Date(nowMillis);
    const year = d.getFullYear();
    const month = d.getMonth() + (alreadyPaidThisMonth ? 1 : 0);
    const probe = new Date(year, month, 1);
    const maxDay = daysInMonth(probe.getFullYear(), probe.getMonth());
    const clampedDay = Math.min(Math.max(1, Number(dueDayOfMonth) || 1), maxDay);
    return new Date(probe.getFullYear(), probe.getMonth(), clampedDay, 23, 59, 59, 999).getTime();
  },

  advanceOneCycle(currentDueMillis, dueDayOfMonth, frequency = 'MONTHLY') {
    const d = new Date(currentDueMillis);
    if (frequency === 'WEEKLY') {
      return new Date(d.getFullYear(), d.getMonth(), d.getDate() + 7, 23, 59, 59, 999).getTime();
    }
    if (frequency === 'YEARLY') {
      const targetYear = d.getFullYear() + 1;
      const maxDay = daysInMonth(targetYear, d.getMonth());
      const day = Math.min(Math.max(1, Number(dueDayOfMonth) || 1), maxDay);
      return new Date(targetYear, d.getMonth(), day, 23, 59, 59, 999).getTime();
    }
    // MONTHLY
    const probe = new Date(d.getFullYear(), d.getMonth() + 1, 1);
    const maxDay = daysInMonth(probe.getFullYear(), probe.getMonth());
    const day = Math.min(Math.max(1, Number(dueDayOfMonth) || 1), maxDay);
    return new Date(probe.getFullYear(), probe.getMonth(), day, 23, 59, 59, 999).getTime();
  },

  rewindOneCycle(currentDueMillis, dueDayOfMonth, frequency = 'MONTHLY') {
    const d = new Date(currentDueMillis);
    if (frequency === 'WEEKLY') {
      return new Date(d.getFullYear(), d.getMonth(), d.getDate() - 7, 23, 59, 59, 999).getTime();
    }
    if (frequency === 'YEARLY') {
      const targetYear = d.getFullYear() - 1;
      const maxDay = daysInMonth(targetYear, d.getMonth());
      const day = Math.min(Math.max(1, Number(dueDayOfMonth) || 1), maxDay);
      return new Date(targetYear, d.getMonth(), day, 23, 59, 59, 999).getTime();
    }
    const probe = new Date(d.getFullYear(), d.getMonth() - 1, 1);
    const maxDay = daysInMonth(probe.getFullYear(), probe.getMonth());
    const day = Math.min(Math.max(1, Number(dueDayOfMonth) || 1), maxDay);
    return new Date(probe.getFullYear(), probe.getMonth(), day, 23, 59, 59, 999).getTime();
  },

  getStatus(item, nowMillis = Date.now()) {
    if (!item.isActive || (item.hasEndDuration && item.totalTenureMonths > 0 && item.paidTenureMonths >= item.totalTenureMonths)) {
      return {
        state: RecurringPaymentState.COMPLETED,
        badgeText: 'COMPLETED',
        detailText: `All ${item.totalTenureMonths} payments settled`,
        monthsOverdue: 0,
        daysOverdue: 0
      };
    }

    const nowCal = new Date(nowMillis);
    const dueCal = new Date(item.nextDueDateMillis);

    const nowYearMonth = nowCal.getFullYear() * 12 + nowCal.getMonth();
    const dueYearMonth = dueCal.getFullYear() * 12 + dueCal.getMonth();

    const nowDayStart = new Date(nowCal.getFullYear(), nowCal.getMonth(), nowCal.getDate(), 0, 0, 0, 0).getTime();
    const dueDayStart = new Date(dueCal.getFullYear(), dueCal.getMonth(), dueCal.getDate(), 0, 0, 0, 0).getTime();

    const diffDays = Math.round((dueDayStart - nowDayStart) / 86400000);
    const monthDiff = nowYearMonth - dueYearMonth;

    if (monthDiff > 0) {
      const overdueDays = Math.max(1, Math.abs(diffDays));
      return {
        state: RecurringPaymentState.OVERDUE,
        badgeText: 'OVERDUE',
        detailText: monthDiff === 1 ? 'OVERDUE • Missed last month' : `OVERDUE • ${monthDiff} months unpaid`,
        monthsOverdue: monthDiff,
        daysOverdue: overdueDays
      };
    }
    if (diffDays < 0) {
      const lateDays = Math.abs(diffDays);
      return {
        state: RecurringPaymentState.OVERDUE,
        badgeText: 'OVERDUE',
        detailText: lateDays === 1 ? 'OVERDUE • 1 day past due' : `OVERDUE • ${lateDays} days past due`,
        monthsOverdue: 0,
        daysOverdue: lateDays
      };
    }
    if (diffDays === 0) {
      return {
        state: RecurringPaymentState.DUE_TODAY,
        badgeText: 'DUE TODAY',
        detailText: `Due today (${item.dueDayOfMonth}th)`,
        monthsOverdue: 0,
        daysOverdue: 0
      };
    }
    if (dueYearMonth > nowYearMonth) {
      return {
        state: RecurringPaymentState.PAID_THIS_MONTH,
        badgeText: 'PAID',
        detailText: 'Paid for this month',
        monthsOverdue: 0,
        daysOverdue: 0
      };
    }
    if (diffDays <= 3) {
      return {
        state: RecurringPaymentState.DUE_SOON,
        badgeText: `DUE IN ${diffDays}D`,
        detailText: `Due in ${diffDays} day${diffDays > 1 ? 's' : ''}`,
        monthsOverdue: 0,
        daysOverdue: 0
      };
    }
    return {
      state: RecurringPaymentState.UPCOMING,
      badgeText: 'UPCOMING',
      detailText: `Due in ${diffDays} days`,
      monthsOverdue: 0,
      daysOverdue: 0
    };
  }
};

/* ---------------- BudgetAlertHelper ---------------- */
export const BudgetStatusState = {
  SAFE: 'SAFE',
  ALMOST_COMPLETE: 'ALMOST_COMPLETE',
  EXCEEDED: 'EXCEEDED'
};

export const BudgetAlertHelper = {
  evaluateBudget(budget, currentMonthExpenses) {
    const info = getBudgetDisplay(budget);
    let spent = 0;
    if (info.isOverall) {
      spent = currentMonthExpenses
        .filter((tx) => tx.type === TransactionType.EXPENSE)
        .reduce((s, tx) => s + Number(tx.amount || 0), 0);
    } else if (info.isCustom) {
      const target = (info.customLabel || '').toLowerCase();
      spent = currentMonthExpenses
        .filter((tx) => tx.type === TransactionType.EXPENSE && tx.customCategoryName && tx.customCategoryName.trim().toLowerCase() === target)
        .reduce((s, tx) => s + Number(tx.amount || 0), 0);
    } else {
      spent = currentMonthExpenses
        .filter((tx) => tx.type === TransactionType.EXPENSE && (!tx.customCategoryName || !tx.customCategoryName.trim()) && tx.category === info.categoryEnum)
        .reduce((s, tx) => s + Number(tx.amount || 0), 0);
    }

    const limit = Math.max(1, Number(budget.monthlyLimit) || 1);
    const ratio = Math.max(0, spent / limit);
    const percentUsed = Math.floor(ratio * 100);
    const remainingAmount = Math.max(0, Number(budget.monthlyLimit) - spent);
    const threshold = Number(budget.alertThresholdPercent) || 80;

    let state = BudgetStatusState.SAFE;
    if (percentUsed >= 100) state = BudgetStatusState.EXCEEDED;
    else if (percentUsed >= threshold) state = BudgetStatusState.ALMOST_COMPLETE;

    return {
      budget,
      display: info,
      spentAmount: spent,
      progressRatio: Math.min(1, Math.max(0, ratio)),
      percentUsed,
      remainingAmount,
      state
    };
  },

  currentMonthKey(nowMillis = Date.now()) {
    const d = new Date(nowMillis);
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
  },

  checkAndCollectNotifications(budgets, allTransactions, currencySymbol = '₹') {
    const cur = DateRangeHelper.monthRange(0);
    const monthExpenses = allTransactions.filter(
      (tx) => tx.type === TransactionType.EXPENSE && tx.dateMillis >= cur.startMillis && tx.dateMillis <= cur.endMillis
    );
    const mKey = this.currentMonthKey();
    const alerts = [];

    for (const budget of budgets) {
      if (!budget.isActive || !(budget.monthlyLimit > 0)) continue;
      const info = this.evaluateBudget(budget, monthExpenses);
      let tierKey = null;
      if (info.state === BudgetStatusState.EXCEEDED) tierKey = `${mKey}:OVER`;
      else if (info.state === BudgetStatusState.ALMOST_COMPLETE) tierKey = `${mKey}:NEAR`;

      if (tierKey && budget.lastNotifiedKey !== tierKey) {
        if (budget.lastNotifiedKey !== `${mKey}:OVER`) {
          const isOver = info.state === BudgetStatusState.EXCEEDED;
          const title = isOver
            ? `Budget Exceeded: ${info.display.name}`
            : `Budget Almost Complete: ${info.display.name}`;
          const body = isOver
            ? `You have spent ${currencySymbol}${Math.round(info.spentAmount).toLocaleString()} (${info.percentUsed}%) against your ${currencySymbol}${Math.round(budget.monthlyLimit).toLocaleString()} limit.`
            : `You have used ${info.percentUsed}% (${currencySymbol}${Math.round(info.spentAmount).toLocaleString()}) of your ${currencySymbol}${Math.round(budget.monthlyLimit).toLocaleString()} budget.`;
          alerts.push({ budgetId: budget.id, tierKey, title, body, isOver });
        }
      }
    }
    return alerts;
  }
};

/* ---------------- SmsTransactionParser ---------------- */
const IGNORE_KEYWORDS = [
  'otp', 'one time password', 'verification code', 'login code',
  'pre-approved', 'preapproved', 'apply now', 'loan offer',
  'eligible for', 'congratulations', 'click here', 'will be debited',
  'requesting', 'has requested', 'mandate', 'reminder:', 'is due on',
  'statement is generated', 'minimum due', 'min due'
];

const DEBIT_KEYWORDS = [
  'debited', 'spent', 'paid', 'withdrawn', 'sent', 'deducted',
  'charged', 'purchase', 'purchased', 'dr.', 'dr ', 'transferred to',
  'auto-debit', 'autopay', 'emi paid', 'txn of', 'payment of'
];

const CREDIT_KEYWORDS = [
  'credited', 'received', 'deposited', 'refund', 'cashback',
  'reversed', 'cr.', 'cr ', 'salary', 'transferred from', 'added to'
];

const BANK_PATTERNS = [
  ['HDFC', 'HDFC Bank'],
  ['ICICI', 'ICICI Bank'],
  ['SBI', 'State Bank of India'],
  ['AXIS', 'Axis Bank'],
  ['KOTAK', 'Kotak Mahindra'],
  ['PNB', 'Punjab National Bank'],
  ['BANK OF BARODA', 'Bank of Baroda'],
  ['BOB', 'Bank of Baroda'],
  ['IDFC', 'IDFC First Bank'],
  ['YES BANK', 'Yes Bank'],
  ['YESBK', 'Yes Bank'],
  ['INDUS', 'IndusInd Bank'],
  ['FEDERAL', 'Federal Bank'],
  ['FEDBK', 'Federal Bank'],
  ['CANARA', 'Canara Bank'],
  ['UNION BANK', 'Union Bank'],
  ['BANK OF INDIA', 'Bank of India'],
  ['BOI', 'Bank of India'],
  ['INDIAN BANK', 'Indian Bank'],
  ['IOB', 'Indian Overseas Bank'],
  ['UCO', 'UCO Bank'],
  ['IDBI', 'IDBI Bank'],
  ['BANDHAN', 'Bandhan Bank'],
  ['DBS', 'DBS Bank'],
  ['AU BANK', 'AU Small Finance Bank'],
  ['AUBANK', 'AU Small Finance Bank'],
  ['ONECARD', 'OneCard'],
  ['SLICE', 'Slice'],
  ['JUPITER', 'Jupiter Bank'],
  ['SCB', 'Standard Chartered'],
  ['STANDARD CHARTERED', 'Standard Chartered'],
  ['AMEX', 'American Express'],
  ['AMERICAN EXPRESS', 'American Express'],
  ['RBL', 'RBL Bank'],
  ['CITI', 'Citibank'],
  ['HSBC', 'HSBC'],
  ['CHASE', 'Chase'],
  ['PAYTM', 'Paytm Payments Bank'],
  ['AIRTEL', 'Airtel Payments Bank']
];

const GENERIC_BANK_REGEX = /(?:from|on|via|using|your)\s+([A-Z][A-Za-z0-9&\- ]{2,28}\s+(?:Bank|Credit Card|Card))/i;
const AMOUNT_REGEX_CURRENCY = /(?:rs\.?|inr|₹|\$|usd)\s*([0-9,]+(?:\.[0-9]{1,2})?)/i;
const AMOUNT_REGEX_ACTION = /(?:debited|credited|spent|paid|received|withdrawn|amt|amount)\s*(?:by|with|of|for|:)?\s*(?:rs\.?|inr|₹|\$)?\s*([0-9,]+(?:\.[0-9]{1,2})?)/i;
const LAST4_REGEX = /(?:xx+|\*{2,}|ending\s*(?:with|in)?\s*|card\s*(?:no\.?)?\s*|a\/c\s*(?:no\.?)?\s*)([0-9]{4})\b/i;
const MERCHANT_REGEX = /(?:to|at|towards|for|info[:\s]+|vpa\s+|from)\s+([A-Za-z0-9&._@\- ]{3,36})(?=\s+(?:on|via|ref|upi|avl|bal|not|if|using|through|\d{2}[/-]\d{2})|[.,;\n]|$)/i;

function fnvHash(str) {
  let h1 = 0x811c9dc5;
  let h2 = 0x01000193;
  for (let i = 0; i < str.length; i++) {
    const c = str.charCodeAt(i);
    h1 ^= c;
    h1 = Math.imul(h1, 0x01000193);
    h2 ^= c + (i & 255);
    h2 = Math.imul(h2, 0x85ebca6b);
  }
  return ('00000000' + (h1 >>> 0).toString(16)).slice(-8) + ('00000000' + (h2 >>> 0).toString(16)).slice(-8);
}

export const SmsTransactionParser = {
  parseSmsBody(sender, body, dateMillis = Date.now()) {
    if (!body || body.trim().length < 12) return null;
    const lower = body.toLowerCase();

    const hasDebit = DEBIT_KEYWORDS.some((k) => lower.includes(k));
    const hasCredit = CREDIT_KEYWORDS.some((k) => lower.includes(k));
    if (!hasDebit && !hasCredit) return null;

    if (IGNORE_KEYWORDS.some((k) => lower.includes(k)) &&
      !(lower.includes('debited') || lower.includes('credited') || lower.includes('spent'))) {
      return null;
    }

    const amount = this.extractAmount(body);
    if (!amount || amount <= 0 || amount > 100000000) return null;

    let type = TransactionType.EXPENSE;
    if (hasCredit && !hasDebit) {
      type = TransactionType.INCOME;
    } else if (hasDebit && !hasCredit) {
      type = TransactionType.EXPENSE;
    } else {
      const crIdx = lower.indexOf('credited');
      const drIdx = lower.indexOf('debited');
      if (crIdx >= 0 && (drIdx < 0 || crIdx <= drIdx)) type = TransactionType.INCOME;
    }

    const method = this.detectPaymentMethod(lower);
    const bankName = this.detectBankName(sender, body);
    const last4Match = LAST4_REGEX.exec(body);
    const last4 = last4Match ? last4Match[1] : null;
    const merchant = this.extractMerchant(body, sender, bankName, type);
    const smsHash = fnvHash(`${sender}|${body.trim()}`);

    return {
      smsHash,
      sender: sender || 'BANK-SMS',
      body: body.trim(),
      dateMillis,
      parsedAmount: amount,
      detectedType: type,
      detectedMethod: method,
      detectedMerchant: merchant,
      detectedBankName: bankName,
      detectedCardLast4: last4,
      isAdded: false,
      isDismissed: false,
      linkedTransactionId: null
    };
  },

  parseBulkSmsText(defaultSender, bulkText) {
    const blocks = bulkText
      .split(/\n\s*---+\s*\n|\n\s*\n+/)
      .map((b) => b.trim())
      .filter((b) => b.length > 0);
    const parsed = [];
    const baseTime = Date.now();
    blocks.forEach((block, idx) => {
      let sender = defaultSender || 'BANK-SMS';
      let body = block;
      const prefixMatch = /^([A-Za-z0-9\-]{2,15}):\s+(.+)$/s.exec(block);
      if (prefixMatch && !/^(rs|inr|amt|amount|info|ref)/i.test(prefixMatch[1])) {
        sender = prefixMatch[1];
        body = prefixMatch[2];
      }
      const item = this.parseSmsBody(sender, body, baseTime - idx * 1000);
      if (item) parsed.push(item);
    });
    return parsed;
  },

  extractAmount(body) {
    const m1 = AMOUNT_REGEX_CURRENCY.exec(body);
    if (m1 && m1[1]) {
      const n = parseFloat(m1[1].replace(/,/g, ''));
      if (!Number.isNaN(n)) return n;
    }
    const m2 = AMOUNT_REGEX_ACTION.exec(body);
    if (m2 && m2[1]) {
      const n = parseFloat(m2[1].replace(/,/g, ''));
      if (!Number.isNaN(n)) return n;
    }
    return null;
  },

  detectPaymentMethod(lower) {
    if (lower.includes('credit card') || lower.includes('cc ') ||
      (lower.includes('card') && !lower.includes('debit card') && !lower.includes('atm')) ||
      lower.includes('visa') || lower.includes('mastercard') || lower.includes('amex')) {
      return 'CREDIT_CARD';
    }
    if (lower.includes('upi') || lower.includes('vpa') || lower.includes('gpay') ||
      lower.includes('phonepe') || lower.includes('paytm') || lower.includes('@')) {
      return 'UPI';
    }
    if (lower.includes('debit card') || lower.includes('atm') || lower.includes('pos ')) {
      return 'DEBIT_CARD';
    }
    if (lower.includes('neft') || lower.includes('imps') || lower.includes('rtgs') ||
      lower.includes('netbanking') || lower.includes('a/c') || lower.includes('acct')) {
      return 'NET_BANKING';
    }
    return 'UPI';
  },

  detectBankName(sender, body) {
    const combined = `${(sender || '').toUpperCase()} ${(body || '').toUpperCase()}`;
    for (const [key, name] of BANK_PATTERNS) {
      if (combined.includes(key)) return name;
    }
    const bodyMatch = GENERIC_BANK_REGEX.exec(body);
    if (bodyMatch && bodyMatch[1]) {
      return bodyMatch[1].replace(/\s+(?:Credit Card|Card)$/i, '').trim();
    }
    const dltMatch = /^[A-Za-z]{2}-([A-Za-z]{3,12})$/.exec((sender || '').trim());
    const code = dltMatch ? dltMatch[1].toUpperCase() : null;
    const nonBankSenders = new Set(['TXN', 'INFO', 'ALERT', 'ALERTS', 'MSG', 'OTP', 'VERIFY', 'PROMO', 'NOTICE', 'UPDATE']);
    if (code && !nonBankSenders.has(code)) return code;
    return null;
  },

  extractMerchant(body, sender, bankName, type) {
    const match = MERCHANT_REGEX.exec(body);
    if (match && match[1]) {
      const cleaned = match[1].replace(/^(a\/c|acct|account|rs\.?|inr)\s*/i, '').trim();
      if (cleaned.length >= 3 && !/^[0-9xX]+$/.test(cleaned)) {
        return cleaned.slice(0, 32);
      }
    }
    const cleanBank = bankName || (sender || '').replace(/^[A-Z]{2}-/, '').slice(0, 12);
    return `${cleanBank} ${type === TransactionType.INCOME ? 'Credit' : 'Payment'}`.trim();
  },

  guessCategory(merchant, body, type) {
    const text = `${merchant || ''} ${body || ''}`.toLowerCase();
    if (type === TransactionType.INCOME) {
      if (text.includes('salary') || text.includes('payroll')) return 'SALARY';
      if (text.includes('cashback') || text.includes('reward') || text.includes('refund')) return 'CASHBACK';
      return 'FREELANCE';
    }
    if (/swiggy|zomato|starbucks|mcdonald|kfc|domino|cafe|restaurant|food/.test(text)) return 'FOOD';
    if (/bigbasket|blinkit|zepto|instamart|dmart|grocery|supermarket/.test(text)) return 'GROCERIES';
    if (/amazon|flipkart|myntra|ajio|nykaa|mall/.test(text)) return 'SHOPPING';
    if (/uber|ola|rapido|petrol|fuel|hpcl|bpcl|indianoil|irctc|indigo|metro|fastag/.test(text)) return 'TRANSPORT';
    if (/emi|loan/.test(text)) return 'LOAN_EMI';
    if (/sip|mutual fund|zerodha|groww|upstox/.test(text)) return 'INVESTMENT';
    if (/netflix|spotify|prime|hotstar|bookmyshow|pvr/.test(text)) return 'ENTERTAINMENT';
    if (/pharmacy|apollo|pharmeasy|1mg|hospital|clinic/.test(text)) return 'HEALTH';
    if (/electricity|bescom|airtel|jio|vi |bill|recharge|broadband|rent/.test(text)) return 'BILLS';
    return 'OTHER';
  },

  findMatchingBank(detectedBankName, detectedLast4, bankAccounts) {
    if (detectedLast4) {
      const byLast4 = bankAccounts.find((b) => b.accountNumberLast4 === detectedLast4);
      if (byLast4) return byLast4;
    }
    if (detectedBankName) {
      const token = (detectedBankName.split(' ')[0] || '').trim().toLowerCase();
      return bankAccounts.find((b) => {
        const bName = (b.bankName || '').toLowerCase();
        const bToken = (bName.split(' ')[0] || '').trim();
        return bName === detectedBankName.toLowerCase() ||
          (token.length >= 3 && bName.includes(token)) ||
          (bToken.length >= 3 && detectedBankName.toLowerCase().includes(bToken));
      }) || null;
    }
    return null;
  },

  findMatchingCard(detectedBankName, detectedLast4, creditCards) {
    if (detectedLast4) {
      const byLast4 = creditCards.find((c) => c.last4Digits === detectedLast4);
      if (byLast4) return byLast4;
    }
    if (detectedBankName) {
      const token = (detectedBankName.split(' ')[0] || '').trim().toLowerCase();
      return creditCards.find((c) => {
        const bName = (c.bankName || '').toLowerCase();
        const cName = (c.cardName || '').toLowerCase();
        const bToken = (bName.split(' ')[0] || '').trim();
        return bName === detectedBankName.toLowerCase() ||
          cName === detectedBankName.toLowerCase() ||
          (token.length >= 3 && (bName.includes(token) || cName.includes(token))) ||
          (bToken.length >= 3 && detectedBankName.toLowerCase().includes(bToken));
      }) || null;
    }
    return null;
  }
};

/* ---------------- Dashboard State Computation ---------------- */
export function computeDashboardState(store, selectedBankId, dateFilter) {
  const allTx = [...store.transactions].sort((a, b) => b.dateMillis - a.dateMillis);
  const banks = store.bankAccounts;
  const cards = store.creditCards;
  const allRecurring = store.recurringItems;
  const activeRecurring = allRecurring.filter((r) => r.isActive);
  const loans = activeRecurring.filter((r) => r.isLoan);
  const nonLoanRecurring = activeRecurring.filter((r) => !r.isLoan);
  const borrowedItems = store.borrowedItems;
  const smsList = store.processedSms.filter((s) => !s.isDismissed);
  const budgets = store.budgets;
  const customCategories = store.customCategories;

  const combinedIncomeAll = allTx.filter((t) => t.type === TransactionType.INCOME).reduce((s, t) => s + t.amount, 0);
  const combinedExpenseAll = allTx
    .filter((t) => t.type === TransactionType.EXPENSE || t.type === TransactionType.TRANSFER)
    .reduce((s, t) => s + t.amount, 0);

  const combinedBalance = banks.length > 0
    ? banks.reduce((sum, bank) => {
        const inflow = allTx.filter((t) => t.bankAccountId === bank.id && t.type === TransactionType.INCOME).reduce((s, t) => s + t.amount, 0);
        const outflow = allTx.filter((t) => t.bankAccountId === bank.id && (t.type === TransactionType.EXPENSE || t.type === TransactionType.TRANSFER)).reduce((s, t) => s + t.amount, 0);
        return sum + (Number(bank.initialBalance) || 0) + inflow - outflow;
      }, 0)
    : combinedIncomeAll - combinedExpenseAll;

  const periodAllTx = allTx.filter((t) => t.dateMillis >= dateFilter.startMillis && t.dateMillis <= dateFilter.endMillis);

  const bankCashFlows = banks.map((bank) => {
    const allInflow = allTx.filter((t) => t.bankAccountId === bank.id && t.type === TransactionType.INCOME).reduce((s, t) => s + t.amount, 0);
    const allOutflow = allTx.filter((t) => t.bankAccountId === bank.id && (t.type === TransactionType.EXPENSE || t.type === TransactionType.TRANSFER)).reduce((s, t) => s + t.amount, 0);

    const periodInflow = periodAllTx.filter((t) => t.bankAccountId === bank.id && t.type === TransactionType.INCOME).reduce((s, t) => s + t.amount, 0);
    const periodOutflow = periodAllTx.filter((t) => t.bankAccountId === bank.id && (t.type === TransactionType.EXPENSE || t.type === TransactionType.TRANSFER)).reduce((s, t) => s + t.amount, 0);

    return {
      bank,
      totalInflow: periodInflow,
      totalOutflow: periodOutflow,
      netCashFlow: periodInflow - periodOutflow,
      currentBalance: (Number(bank.initialBalance) || 0) + allInflow - allOutflow
    };
  });

  const scopedPeriodTx = selectedBankId == null
    ? periodAllTx
    : periodAllTx.filter((t) => t.bankAccountId === selectedBankId);

  const displayBalance = selectedBankId == null
    ? combinedBalance
    : (bankCashFlows.find((b) => b.bank.id === selectedBankId)?.currentBalance ?? 0);

  const periodIncome = scopedPeriodTx.filter((t) => t.type === TransactionType.INCOME).reduce((s, t) => s + t.amount, 0);
  const periodExpense = scopedPeriodTx.filter((t) => t.type === TransactionType.EXPENSE).reduce((s, t) => s + t.amount, 0);
  const periodCCSpend = periodAllTx
    .filter((t) => t.paymentMethod === 'CREDIT_CARD' && t.type === TransactionType.EXPENSE)
    .reduce((s, t) => s + t.amount, 0);

  const prevWindow = DateRangeHelper.previousMonthWindow(dateFilter);
  const prevExpense = prevWindow
    ? allTx
        .filter((t) =>
          t.type === TransactionType.EXPENSE &&
          t.dateMillis >= prevWindow[0] &&
          t.dateMillis <= prevWindow[1] &&
          (selectedBankId == null || t.bankAccountId === selectedBankId)
        )
        .reduce((s, t) => s + t.amount, 0)
    : 0;

  const expenseTx = scopedPeriodTx.filter((t) => t.type === TransactionType.EXPENSE);
  const customColorMap = {};
  customCategories.forEach((c) => {
    customColorMap[(c.name || '').toLowerCase()] = argbLongToCss(c.colorHex, '#10B981');
  });

  const catGroup = new Map();
  for (const tx of expenseTx) {
    const customName = tx.customCategoryName && tx.customCategoryName.trim();
    const key = customName ? `CUSTOM:${customName.toLowerCase()}` : `ENUM:${tx.category}`;
    if (!catGroup.has(key)) catGroup.set(key, []);
    catGroup.get(key).push(tx);
  }

  const categoryAnalytics = Array.from(catGroup.entries()).map(([key, list]) => {
    const sample = list[0];
    const disp = getTxCategoryDisplay(sample);
    const totalAmount = list.reduce((s, t) => s + t.amount, 0);
    const customName = sample.customCategoryName && sample.customCategoryName.trim();
    const color = customName
      ? (customColorMap[customName.toLowerCase()] || '#10B981')
      : (Category[sample.category]?.color || '#78909C');
    return {
      key,
      displayName: disp.name,
      emoji: disp.emoji,
      color,
      totalAmount,
      transactions: [...list].sort((a, b) => b.dateMillis - a.dateMillis)
    };
  }).sort((a, b) => b.totalAmount - a.totalAmount);

  const pmGroup = new Map();
  for (const tx of expenseTx) {
    const k = tx.paymentMethod || 'UPI';
    pmGroup.set(k, (pmGroup.get(k) || 0) + tx.amount);
  }
  const paymentBreakdown = Array.from(pmGroup.entries())
    .map(([method, totalAmount]) => ({
      method,
      info: PaymentMethod[method] || PaymentMethod.UPI,
      totalAmount
    }))
    .sort((a, b) => b.totalAmount - a.totalAmount);

  const cardSpendMap = {};
  const cardOutstandingMap = {};
  for (const card of cards) {
    const pSpend = periodAllTx
      .filter((t) => t.creditCardId === card.id && t.type === TransactionType.EXPENSE)
      .reduce((s, t) => s + t.amount, 0);
    const allCharged = allTx
      .filter((t) => t.creditCardId === card.id && t.type === TransactionType.EXPENSE)
      .reduce((s, t) => s + t.amount, 0);
    const allSettled = allTx
      .filter((t) => t.creditCardId === card.id && t.type === TransactionType.TRANSFER)
      .reduce((s, t) => s + t.amount, 0);
    cardSpendMap[card.id] = pSpend;
    cardOutstandingMap[card.id] = Math.max(0, allCharged - allSettled);
  }

  // 6-Month Trend
  const monthNames = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
  const baseOffset = dateFilter.type === DateFilterType.MONTH ? dateFilter.monthOffset : 0;
  const nowRef = new Date();
  const trendData = [];
  for (let i = 5; i >= 0; i--) {
    const mStart = new Date(nowRef.getFullYear(), nowRef.getMonth() - (baseOffset + i), 1, 0, 0, 0, 0);
    const mEnd = new Date(mStart.getFullYear(), mStart.getMonth() + 1, 0, 23, 59, 59, 999);
    const scoped = allTx.filter(
      (t) => t.dateMillis >= mStart.getTime() && t.dateMillis <= mEnd.getTime() && (selectedBankId == null || t.bankAccountId === selectedBankId)
    );
    trendData.push({
      monthLabel: monthNames[mStart.getMonth()],
      income: scoped.filter((t) => t.type === TransactionType.INCOME).reduce((s, t) => s + t.amount, 0),
      expense: scoped.filter((t) => t.type === TransactionType.EXPENSE).reduce((s, t) => s + t.amount, 0)
    });
  }

  const today = new Date();
  const todayStart = new Date(today.getFullYear(), today.getMonth(), today.getDate(), 0, 0, 0, 0).getTime();

  const totalBorrowedPending = borrowedItems
    .filter((b) => !b.isSettled)
    .reduce((s, b) => s + Math.max(0, b.totalAmount - b.amountReceived), 0);
  const totalLentAmount = borrowedItems.reduce((s, b) => s + b.totalAmount, 0);
  const totalLentReceived = borrowedItems.reduce((s, b) => s + b.amountReceived, 0);
  const pendingLentCount = borrowedItems.filter((b) => !b.isSettled).length;
  const overdueLentCount = borrowedItems.filter((b) => !b.isSettled && b.dueDateMillis < todayStart).length;

  const lentTransactionsMap = {};
  for (const tx of allTx) {
    if (tx.borrowedItemId != null) {
      if (!lentTransactionsMap[tx.borrowedItemId]) lentTransactionsMap[tx.borrowedItemId] = [];
      lentTransactionsMap[tx.borrowedItemId].push(tx);
    }
  }

  const overdueRecurringCount = activeRecurring.filter(
    (r) => RecurringScheduleHelper.getStatus(r).state === RecurringPaymentState.OVERDUE
  ).length;

  const pendingSmsCount = smsList.filter((s) => !s.isAdded && !s.isDismissed).length;

  const budgetPeriodExpenses = dateFilter.type === DateFilterType.ALL_TIME
    ? (() => {
        const cur = DateRangeHelper.monthRange(0);
        return allTx.filter((t) => t.type === TransactionType.EXPENSE && t.dateMillis >= cur.startMillis && t.dateMillis <= cur.endMillis);
      })()
    : periodAllTx.filter((t) => t.type === TransactionType.EXPENSE);

  const budgetProgressList = budgets
    .filter((b) => b.isActive)
    .map((b) => BudgetAlertHelper.evaluateBudget(b, budgetPeriodExpenses));

  const budgetAlertCount = budgetProgressList.filter(
    (b) => b.state === BudgetStatusState.ALMOST_COMPLETE || b.state === BudgetStatusState.EXCEEDED
  ).length;

  return {
    allTransactions: allTx,
    selectedBankId,
    dateFilter,
    totalBalance: displayBalance,
    combinedBalance,
    monthlyIncome: periodIncome,
    monthlyExpense: periodExpense,
    previousPeriodExpense: prevExpense,
    monthlyCreditCardSpend: periodCCSpend,
    periodTransactions: scopedPeriodTx,
    recentTransactions: scopedPeriodTx.slice(0, 25),
    creditCards: cards,
    bankAccounts: banks,
    bankCashFlows,
    cardSpendMap,
    cardOutstandingMap,
    upcomingRecurring: activeRecurring,
    allRecurringItems: allRecurring,
    activeLoans: loans,
    nonLoanRecurring,
    overdueRecurringCount,
    categoryAnalytics,
    customCategories,
    paymentBreakdown,
    trendData,
    borrowedItems,
    totalBorrowedPending,
    totalLentAmount,
    totalLentReceived,
    pendingLentCount,
    overdueLentCount,
    lentTransactionsMap,
    visibleSmsMessages: smsList,
    pendingSmsCount,
    budgetProgressList,
    budgetAlertCount
  };
}

/* ---------------- JSON Backup & Restore (APK v7 compatible) ---------------- */
export function buildBackupJson(store) {
  const now = Date.now();
  const d = new Date(now);
  const pad = (n) => String(n).padStart(2, '0');
  const backupDate = `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;

  const payload = {
    version: 7,
    app: 'MoneyTracker',
    backupDate,
    timestamp: now,
    transactions: store.transactions,
    bankAccounts: store.bankAccounts,
    creditCards: store.creditCards,
    recurringItems: store.recurringItems,
    borrowedItems: store.borrowedItems,
    budgets: store.budgets,
    customCategories: store.customCategories,
    processedSms: store.processedSms,
    appPreferences: {
      currencySymbol: store.appPreferences.currencySymbol || '₹',
      appLockEnabled: !!store.appPreferences.appLockEnabled,
      lockOnBackgroundEnabled: store.appPreferences.lockOnBackgroundEnabled !== false,
      maskBalancesEnabled: !!store.appPreferences.maskBalancesEnabled
    }
  };
  return JSON.stringify(payload, null, 2);
}

export function parseBackupJson(jsonString) {
  const root = JSON.parse(jsonString);
  if (!root || typeof root !== 'object') throw new Error('Invalid JSON structure');

  const validTypes = new Set(['EXPENSE', 'INCOME', 'TRANSFER']);
  const validCats = new Set(Object.keys(Category));
  const validPM = new Set(Object.keys(PaymentMethod));
  const validBankTypes = new Set(Object.keys(BankAccountType));
  const validRecTypes = new Set(Object.keys(RecurringType));
  const validFreqs = new Set(Object.keys(RecurringFrequency));

  const transactions = (Array.isArray(root.transactions) ? root.transactions : []).map((o, idx) => ({
    id: Number(o.id) || (idx + 1),
    title: String(o.title || 'Transaction'),
    amount: Number(o.amount) || 0,
    type: validTypes.has(o.type) ? o.type : 'EXPENSE',
    category: validCats.has(o.category) ? o.category : 'OTHER',
    customCategoryName: o.customCategoryName || null,
    customCategoryEmoji: o.customCategoryEmoji || null,
    paymentMethod: validPM.has(o.paymentMethod) ? o.paymentMethod : 'UPI',
    bankAccountId: o.bankAccountId != null ? Number(o.bankAccountId) : null,
    bankName: o.bankName || null,
    creditCardId: o.creditCardId != null ? Number(o.creditCardId) : null,
    dateMillis: Number(o.dateMillis) || Date.now(),
    note: String(o.note || ''),
    isRecurring: !!o.isRecurring,
    recurringItemId: o.recurringItemId != null ? Number(o.recurringItemId) : null,
    borrowedItemId: o.borrowedItemId != null ? Number(o.borrowedItemId) : null,
    smsHash: o.smsHash || null
  }));

  const bankAccounts = (Array.isArray(root.bankAccounts) ? root.bankAccounts : []).map((o, idx) => ({
    id: Number(o.id) || (idx + 1),
    bankName: String(o.bankName || 'Bank'),
    accountHolder: String(o.accountHolder || ''),
    accountNumberLast4: String(o.accountNumberLast4 || ''),
    accountType: validBankTypes.has(o.accountType) ? o.accountType : 'SAVINGS',
    initialBalance: Number(o.initialBalance) || 0,
    colorHex: String(o.colorHex || '#10B981'),
    isPrimary: !!o.isPrimary,
    createdAtMillis: Number(o.createdAtMillis) || Date.now()
  }));

  const creditCards = (Array.isArray(root.creditCards) ? root.creditCards : []).map((o, idx) => ({
    id: Number(o.id) || (idx + 1),
    cardName: String(o.cardName || 'Card'),
    bankName: String(o.bankName || ''),
    last4Digits: String(o.last4Digits || '0000'),
    creditLimit: Number(o.creditLimit) || 50000,
    billingCycleDay: Number(o.billingCycleDay) || 1,
    paymentDueDay: Number(o.paymentDueDay) || 20,
    cardGradientStart: o.cardGradientStart ?? 0xFF161E29,
    cardGradientEnd: o.cardGradientEnd ?? 0xFF1F2A3A,
    network: String(o.network || 'VISA')
  }));

  const recurringItems = (Array.isArray(root.recurringItems) ? root.recurringItems : []).map((o, idx) => ({
    id: Number(o.id) || (idx + 1),
    title: String(o.title || 'Recurring'),
    amount: Number(o.amount) || 0,
    recurringType: validRecTypes.has(o.recurringType) ? o.recurringType : 'SUBSCRIPTION',
    customCategoryName: o.customCategoryName || null,
    customCategoryEmoji: o.customCategoryEmoji || null,
    frequency: validFreqs.has(o.frequency) ? o.frequency : 'MONTHLY',
    dueDayOfMonth: Number(o.dueDayOfMonth) || 1,
    defaultPaymentMethod: validPM.has(o.defaultPaymentMethod) ? o.defaultPaymentMethod : 'UPI',
    isActive: o.isActive !== false,
    isLoan: !!o.isLoan,
    hasEndDuration: o.hasEndDuration !== false,
    totalTenureMonths: Number(o.totalTenureMonths) || 0,
    paidTenureMonths: Number(o.paidTenureMonths) || 0,
    originalLoanAmount: Number(o.originalLoanAmount) || 0,
    interestRatePercent: Number(o.interestRatePercent) || 0,
    nextDueDateMillis: Number(o.nextDueDateMillis) || Date.now(),
    lastPaidMillis: o.lastPaidMillis != null ? Number(o.lastPaidMillis) : null,
    linkedBankAccountId: o.linkedBankAccountId != null ? Number(o.linkedBankAccountId) : null,
    linkedCreditCardId: o.linkedCreditCardId != null ? Number(o.linkedCreditCardId) : null
  }));

  const borrowedItems = (Array.isArray(root.borrowedItems) ? root.borrowedItems : []).map((o, idx) => ({
    id: Number(o.id) || (idx + 1),
    personName: String(o.personName || 'Friend'),
    totalAmount: Number(o.totalAmount) || 0,
    amountReceived: Number(o.amountReceived) || 0,
    receiveMethod: String(o.receiveMethod || 'UPI'),
    dueDateMillis: Number(o.dueDateMillis) || Date.now(),
    dateMillis: Number(o.dateMillis) || Date.now(),
    isSplit: !!o.isSplit,
    splitCount: Number(o.splitCount) || 1,
    splitDetails: String(o.splitDetails || ''),
    isSettled: !!o.isSettled,
    notes: String(o.notes || ''),
    lentMethod: String(o.lentMethod || 'UPI'),
    lentBankAccountId: o.lentBankAccountId != null ? Number(o.lentBankAccountId) : null,
    lentBankName: o.lentBankName || null,
    splitMode: String(o.splitMode || 'FULL_PAID'),
    myShareAmount: Number(o.myShareAmount) || 0
  }));

  const budgets = (Array.isArray(root.budgets) ? root.budgets : []).map((o, idx) => ({
    id: Number(o.id) || (idx + 1),
    categoryName: String(o.categoryName || 'OVERALL'),
    monthlyLimit: Number(o.monthlyLimit) || 0,
    alertThresholdPercent: Number(o.alertThresholdPercent) || 80,
    lastNotifiedKey: o.lastNotifiedKey || null,
    isActive: o.isActive !== false
  }));

  const customCategories = (Array.isArray(root.customCategories) ? root.customCategories : []).map((o, idx) => ({
    id: Number(o.id) || (idx + 1),
    name: String(o.name || 'Custom'),
    emoji: String(o.emoji || '🏷️'),
    colorHex: o.colorHex ?? 0xFF10B981,
    isExpenseCategory: o.isExpenseCategory !== false,
    isForRecurring: o.isForRecurring !== false,
    createdAtMillis: Number(o.createdAtMillis) || Date.now()
  }));

  const processedSms = (Array.isArray(root.processedSms) ? root.processedSms : [])
    .filter((o) => o && o.smsHash)
    .map((o) => ({
      smsHash: String(o.smsHash),
      sender: String(o.sender || 'BANK-SMS'),
      body: String(o.body || ''),
      dateMillis: Number(o.dateMillis) || Date.now(),
      parsedAmount: Number(o.parsedAmount) || 0,
      detectedType: validTypes.has(o.detectedType) ? o.detectedType : 'EXPENSE',
      detectedMethod: validPM.has(o.detectedMethod) ? o.detectedMethod : 'UPI',
      detectedMerchant: String(o.detectedMerchant || ''),
      detectedBankName: o.detectedBankName || null,
      detectedCardLast4: o.detectedCardLast4 || null,
      isAdded: !!o.isAdded,
      isDismissed: !!o.isDismissed,
      linkedTransactionId: o.linkedTransactionId != null ? Number(o.linkedTransactionId) : null
    }));

  const appPreferences = root.appPreferences ? {
    currencySymbol: root.appPreferences.currencySymbol || '₹',
    appLockEnabled: !!root.appPreferences.appLockEnabled,
    lockOnBackgroundEnabled: root.appPreferences.lockOnBackgroundEnabled !== false,
    maskBalancesEnabled: !!root.appPreferences.maskBalancesEnabled
  } : null;

  return {
    transactions,
    bankAccounts,
    creditCards,
    recurringItems,
    borrowedItems,
    budgets,
    customCategories,
    processedSms,
    appPreferences
  };
}

/* ---------------- Excel CSV Export ---------------- */
function escapeCsv(val) {
  const s = String(val ?? '');
  if (s.includes(',') || s.includes('"') || s.includes('\n')) {
    return '"' + s.replace(/"/g, '""') + '"';
  }
  return s;
}

export function buildExcelCsv(store) {
  const transactions = [...store.transactions].sort((a, b) => b.dateMillis - a.dateMillis);
  const bankAccounts = store.bankAccounts;
  const creditCards = store.creditCards;
  const recurringItems = store.recurringItems;
  const borrowedItems = store.borrowedItems;

  const fmtDt = (ms) => new Date(ms).toISOString().slice(0, 16).replace('T', ' ');
  const fmtDate = (ms) => new Date(ms).toISOString().slice(0, 10);

  let csv = '\uFEFF';
  csv += '========================================================================\n';
  csv += 'MONEY TRACKER - EXECUTIVE FINANCIAL DASHBOARD REPORT\n';
  csv += `Generated on: ${fmtDt(Date.now())}\n`;
  csv += '========================================================================\n\n';

  const totalIncome = transactions.filter((t) => t.type === 'INCOME').reduce((s, t) => s + t.amount, 0);
  const totalExpense = transactions.filter((t) => t.type === 'EXPENSE').reduce((s, t) => s + t.amount, 0);
  const netCashFlow = totalIncome - totalExpense;
  const totalBankBalance = bankAccounts.reduce((sum, b) => {
    const inf = transactions.filter((t) => t.bankAccountId === b.id && t.type === 'INCOME').reduce((s, t) => s + t.amount, 0);
    const out = transactions.filter((t) => t.bankAccountId === b.id && (t.type === 'EXPENSE' || t.type === 'TRANSFER')).reduce((s, t) => s + t.amount, 0);
    return sum + (Number(b.initialBalance) || 0) + inf - out;
  }, 0);
  const totalCardDebt = creditCards.reduce((sum, c) => {
    const ch = transactions.filter((t) => t.creditCardId === c.id && t.type === 'EXPENSE').reduce((s, t) => s + t.amount, 0);
    const st = transactions.filter((t) => t.creditCardId === c.id && t.type === 'TRANSFER').reduce((s, t) => s + t.amount, 0);
    return sum + Math.max(0, ch - st);
  }, 0);
  const totalLentPending = borrowedItems.filter((b) => !b.isSettled).reduce((s, b) => s + Math.max(0, b.totalAmount - b.amountReceived), 0);
  const totalMonthlyRecurring = recurringItems.filter((r) => r.isActive).reduce((s, r) => s + r.amount, 0);

  csv += 'EXECUTIVE SUMMARY METRICS,VALUE\n';
  csv += `Total Income Logged,${totalIncome.toFixed(2)}\n`;
  csv += `Total Expenses Logged,${totalExpense.toFixed(2)}\n`;
  csv += `Net Cash Flow (Savings),${netCashFlow.toFixed(2)}\n`;
  csv += `Total Bank & Liquid Wealth,${totalBankBalance.toFixed(2)}\n`;
  csv += `Active Credit Card Spend,${totalCardDebt.toFixed(2)}\n`;
  csv += `Money Lent (Pending Receivables),${totalLentPending.toFixed(2)}\n`;
  csv += `Active Monthly Recurring / EMIs,${totalMonthlyRecurring.toFixed(2)}\n\n`;

  csv += '========================================================================\n';
  csv += 'BANK ACCOUNTS & CASH FLOW BREAKDOWN\n';
  csv += '========================================================================\n';
  csv += 'Bank Name,Account Type,Last 4 Digits,Opening Balance,Total Inflow (+),Total Outflow (-),Net Flow,Current Balance\n';
  if (bankAccounts.length === 0) {
    csv += `Default Wallet,Liquid Cash,-,0.00,${totalIncome.toFixed(2)},${totalExpense.toFixed(2)},${netCashFlow.toFixed(2)},${netCashFlow.toFixed(2)}\n`;
  } else {
    for (const b of bankAccounts) {
      const inf = transactions.filter((t) => t.bankAccountId === b.id && t.type === 'INCOME').reduce((s, t) => s + t.amount, 0);
      const out = transactions.filter((t) => t.bankAccountId === b.id && (t.type === 'EXPENSE' || t.type === 'TRANSFER')).reduce((s, t) => s + t.amount, 0);
      const net = inf - out;
      const cur = (Number(b.initialBalance) || 0) + net;
      const typeName = BankAccountType[b.accountType]?.displayName || b.accountType;
      csv += `${escapeCsv(b.bankName)},${escapeCsv(typeName)},${b.accountNumberLast4 ? 'xx' + b.accountNumberLast4 : '-'},${Number(b.initialBalance).toFixed(2)},${inf.toFixed(2)},${out.toFixed(2)},${net.toFixed(2)},${cur.toFixed(2)}\n`;
    }
  }
  csv += '\n';

  csv += '========================================================================\n';
  csv += 'CATEGORY SPENDING BREAKDOWN\n';
  csv += '========================================================================\n';
  csv += 'Category,Transactions Count,Total Amount Spent,Percentage of Total Expense\n';
  const catMap = new Map();
  transactions.filter((t) => t.type === 'EXPENSE').forEach((t) => {
    const name = getTxCategoryDisplay(t).name;
    if (!catMap.has(name)) catMap.set(name, []);
    catMap.get(name).push(t);
  });
  for (const [catName, list] of catMap.entries()) {
    const sum = list.reduce((s, t) => s + t.amount, 0);
    const pct = totalExpense > 0 ? (sum / totalExpense) * 100 : 0;
    csv += `${escapeCsv(catName)},${list.length},${sum.toFixed(2)},${pct.toFixed(1)}%\n`;
  }
  csv += '\n';

  csv += '========================================================================\n';
  csv += 'DETAILED TRANSACTIONS REGISTER\n';
  csv += '========================================================================\n';
  csv += 'Date,Merchant / Title,Type,Category,Amount,Payment Method,Bank / Card,Notes\n';
  for (const tx of transactions) {
    const bankOrCard = tx.bankName || creditCards.find((c) => c.id === tx.creditCardId)?.cardName || '-';
    const pmName = PaymentMethod[tx.paymentMethod]?.displayName || tx.paymentMethod;
    csv += `${fmtDt(tx.dateMillis)},${escapeCsv(tx.title)},${tx.type},${escapeCsv(getTxCategoryDisplay(tx).name)},${Number(tx.amount).toFixed(2)},${escapeCsv(pmName)},${escapeCsv(bankOrCard)},${escapeCsv(tx.note)}\n`;
  }
  csv += '\n';

  csv += '========================================================================\n';
  csv += 'RECURRING BILLS, SUBSCRIPTIONS & ACTIVE LOANS REGISTER\n';
  csv += '========================================================================\n';
  csv += 'Title,Type,Is Loan EMI,Amount,Frequency,Due Day of Month,Next Due Date,Tenure (Paid/Total),Interest Rate,Status\n';
  for (const rec of recurringItems) {
    const typeName = rec.customCategoryName || RecurringType[rec.recurringType]?.displayName || rec.recurringType;
    const freqName = RecurringFrequency[rec.frequency]?.displayName || rec.frequency;
    const tenure = rec.isLoan ? `${rec.paidTenureMonths}/${rec.totalTenureMonths} Mos` : '-';
    const interest = rec.isLoan ? `${rec.interestRatePercent}%` : '-';
    csv += `${escapeCsv(rec.title)},${escapeCsv(typeName)},${rec.isLoan ? 'YES' : 'NO'},${Number(rec.amount).toFixed(2)},${escapeCsv(freqName)},${rec.dueDayOfMonth},${fmtDate(rec.nextDueDateMillis)},${tenure},${interest},${rec.isActive ? 'ACTIVE' : 'PAUSED'}\n`;
  }
  csv += '\n';

  csv += '========================================================================\n';
  csv += 'MONEY LENT, BORROWED & SPLITS REGISTER\n';
  csv += '========================================================================\n';
  csv += 'Borrower Name,Lent Date,Lent Via,Total Lent,Amount Received,Pending Amount,How To Receive,Expected Due Date,Split Count,Split Details,Notes,Status\n';
  for (const item of borrowedItems) {
    const pending = Math.max(0, item.totalAmount - item.amountReceived);
    const lentVia = item.lentBankName ? `${item.lentMethod} (${item.lentBankName})` : item.lentMethod;
    csv += `${escapeCsv(item.personName)},${fmtDate(item.dateMillis)},${escapeCsv(lentVia)},${Number(item.totalAmount).toFixed(2)},${Number(item.amountReceived).toFixed(2)},${pending.toFixed(2)},${escapeCsv(item.receiveMethod)},${fmtDate(item.dueDateMillis)},${item.splitCount},${escapeCsv(item.splitDetails)},${escapeCsv(item.notes)},${item.isSettled ? 'SETTLED' : 'PENDING'}\n`;
  }
  return csv;
}
