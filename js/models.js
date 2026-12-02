export const TransactionType = {
  EXPENSE: 'EXPENSE',
  INCOME: 'INCOME',
  TRANSFER: 'TRANSFER'
};

export const BankAccountType = {
  SAVINGS: { key: 'SAVINGS', displayName: 'Savings Account' },
  CURRENT: { key: 'CURRENT', displayName: 'Current Account' },
  SALARY: { key: 'SALARY', displayName: 'Salary Account' },
  WALLET: { key: 'WALLET', displayName: 'Digital Wallet / Cash' }
};

export const PaymentMethod = {
  CREDIT_CARD: { key: 'CREDIT_CARD', displayName: 'Credit Card', icon: '💳' },
  UPI: { key: 'UPI', displayName: 'UPI / Instant Transfer', icon: '📱' },
  DEBIT_CARD: { key: 'DEBIT_CARD', displayName: 'Debit Card', icon: '🏧' },
  CASH: { key: 'CASH', displayName: 'Cash', icon: '💵' },
  NET_BANKING: { key: 'NET_BANKING', displayName: 'Net Banking', icon: '🌐' }
};

export const Category = {
  FOOD: { key: 'FOOD', displayName: 'Food & Dining', emoji: '🍔', color: '#FF7043', colorHex: 0xFFFF7043, isExpenseCategory: true },
  GROCERIES: { key: 'GROCERIES', displayName: 'Groceries', emoji: '🛒', color: '#26A69A', colorHex: 0xFF26A69A, isExpenseCategory: true },
  SHOPPING: { key: 'SHOPPING', displayName: 'Shopping', emoji: '🛍️', color: '#EC407A', colorHex: 0xFFEC407A, isExpenseCategory: true },
  BILLS: { key: 'BILLS', displayName: 'Bills & Utilities', emoji: '💡', color: '#FFCA28', colorHex: 0xFFFFCA28, isExpenseCategory: true },
  TRANSPORT: { key: 'TRANSPORT', displayName: 'Transport & Fuel', emoji: '🚗', color: '#42A5F5', colorHex: 0xFF42A5F5, isExpenseCategory: true },
  ENTERTAINMENT: { key: 'ENTERTAINMENT', displayName: 'Entertainment', emoji: '🎬', color: '#AB47BC', colorHex: 0xFFAB47BC, isExpenseCategory: true },
  HEALTH: { key: 'HEALTH', displayName: 'Health & Medical', emoji: '💊', color: '#26C6DA', colorHex: 0xFF26C6DA, isExpenseCategory: true },
  LOAN_EMI: { key: 'LOAN_EMI', displayName: 'Loan & EMI', emoji: '🏦', color: '#EF5350', colorHex: 0xFFEF5350, isExpenseCategory: true },
  INVESTMENT: { key: 'INVESTMENT', displayName: 'Investments', emoji: '📈', color: '#66BB6A', colorHex: 0xFF66BB6A, isExpenseCategory: true },
  SALARY: { key: 'SALARY', displayName: 'Salary & Income', emoji: '💰', color: '#10B981', colorHex: 0xFF10B981, isExpenseCategory: false },
  FREELANCE: { key: 'FREELANCE', displayName: 'Freelance & Business', emoji: '💼', color: '#34D399', colorHex: 0xFF34D399, isExpenseCategory: false },
  CASHBACK: { key: 'CASHBACK', displayName: 'Cashback & Rewards', emoji: '🎁', color: '#FBBF24', colorHex: 0xFFFBBF24, isExpenseCategory: false },
  OTHER: { key: 'OTHER', displayName: 'Others', emoji: '📦', color: '#78909C', colorHex: 0xFF78909C, isExpenseCategory: true }
};

export const RecurringType = {
  SALARY: { key: 'SALARY', displayName: 'Salary Inflow', isCredit: true, isLoan: false },
  RENTAL_INCOME: { key: 'RENTAL_INCOME', displayName: 'Rental Income', isCredit: true, isLoan: false },
  FREELANCE_RETAINER: { key: 'FREELANCE_RETAINER', displayName: 'Freelance Retainer', isCredit: true, isLoan: false },
  HOME_LOAN_EMI: { key: 'HOME_LOAN_EMI', displayName: 'Home Loan EMI', isCredit: false, isLoan: true },
  CAR_LOAN_EMI: { key: 'CAR_LOAN_EMI', displayName: 'Car Loan EMI', isCredit: false, isLoan: true },
  PERSONAL_LOAN_EMI: { key: 'PERSONAL_LOAN_EMI', displayName: 'Personal Loan EMI', isCredit: false, isLoan: true },
  SUBSCRIPTION: { key: 'SUBSCRIPTION', displayName: 'Subscription (Netflix/Spotify/etc)', isCredit: false, isLoan: false },
  HOUSE_RENT: { key: 'HOUSE_RENT', displayName: 'House Rent', isCredit: false, isLoan: false },
  UTILITY_BILL: { key: 'UTILITY_BILL', displayName: 'Utility Bill (WiFi/Electricity)', isCredit: false, isLoan: false },
  SIP_INVESTMENT: { key: 'SIP_INVESTMENT', displayName: 'SIP / Mutual Fund', isCredit: false, isLoan: false }
};

export const RecurringFrequency = {
  MONTHLY: { key: 'MONTHLY', displayName: 'Monthly' },
  YEARLY: { key: 'YEARLY', displayName: 'Yearly' },
  WEEKLY: { key: 'WEEKLY', displayName: 'Weekly' }
};

export const CARD_GRADIENTS = [
  { name: 'Emerald Obsidian', start: '#064E3B', end: '#10B981', startLong: 0xFF064E3B, endLong: 0xFF10B981 },
  { name: 'Royal Sapphire', start: '#1E3A8A', end: '#3B82F6', startLong: 0xFF1E3A8A, endLong: 0xFF3B82F6 },
  { name: 'Midnight Slate', start: '#161E29', end: '#334155', startLong: 0xFF161E29, endLong: 0xFF334155 },
  { name: 'Crimson Velvet', start: '#7F1D1D', end: '#DC2626', startLong: 0xFF7F1D1D, endLong: 0xFFDC2626 },
  { name: 'Violet Pulse', start: '#4C1D95', end: '#8B5CF6', startLong: 0xFF4C1D95, endLong: 0xFF8B5CF6 },
  { name: 'Amber Gold', start: '#78350F', end: '#D97706', startLong: 0xFF78350F, endLong: 0xFFD97706 }
];

export const BANK_COLORS = ['#10B981', '#3B82F6', '#6366F1', '#F59E0B', '#EC4899', '#14B8A6', '#8B5CF6'];

export function escapeHtml(str) {
  return String(str ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export function argbLongToCss(val, fallback = '#10B981') {
  if (typeof val === 'string' && val.startsWith('#')) return val;
  if (typeof val === 'number' && Number.isFinite(val)) {
    const rgb = (val >>> 0) & 0xFFFFFF;
    return '#' + rgb.toString(16).padStart(6, '0');
  }
  return fallback;
}

export function formatMoney(amount, currencySymbol = '₹', revealed = true, decimals = 0) {
  if (!revealed) return `${currencySymbol}••••••`;
  const num = Number(amount) || 0;
  const locale = currencySymbol === '₹' ? 'en-IN' : 'en-US';
  const formatted = new Intl.NumberFormat(locale, {
    minimumFractionDigits: decimals,
    maximumFractionDigits: decimals
  }).format(Math.abs(num));
  return `${num < 0 ? '-' : ''}${currencySymbol}${formatted}`;
}

export function formatDateShort(millis) {
  const d = new Date(Number(millis) || Date.now());
  return d.toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' });
}

export function formatDateTime(millis) {
  const d = new Date(Number(millis) || Date.now());
  return d.toLocaleDateString('en-GB', { day: '2-digit', month: 'short' }) + ', ' +
    d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

export function toDateInputValue(millis) {
  const d = new Date(Number(millis) || Date.now());
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

export function fromDateInputValue(val) {
  if (!val) return Date.now();
  const [y, m, d] = val.split('-').map(Number);
  if (!y || !m || !d) return Date.now();
  const now = new Date();
  return new Date(y, m - 1, d, now.getHours(), now.getMinutes(), now.getSeconds()).getTime();
}

export function getTxCategoryDisplay(tx) {
  if (tx.customCategoryName && tx.customCategoryName.trim()) {
    return {
      name: tx.customCategoryName.trim(),
      emoji: (tx.customCategoryEmoji && tx.customCategoryEmoji.trim()) || '🏷️'
    };
  }
  const cat = Category[tx.category] || Category.OTHER;
  return { name: cat.displayName, emoji: cat.emoji };
}

export function getBudgetDisplay(budget) {
  if (budget.categoryName === 'OVERALL') {
    return { name: 'Overall Monthly Budget', emoji: '🎯', isOverall: true, isCustom: false };
  }
  if (budget.categoryName && budget.categoryName.startsWith('CUSTOM:')) {
    const raw = budget.categoryName.slice('CUSTOM:'.length);
    const idx = raw.indexOf('|');
    const emoji = idx > 0 ? raw.slice(0, idx) : '🏷️';
    const name = idx >= 0 ? raw.slice(idx + 1) : raw;
    return { name, emoji, isOverall: false, isCustom: true, customLabel: name };
  }
  const cat = Category[budget.categoryName];
  return {
    name: cat ? cat.displayName : budget.categoryName,
    emoji: cat ? cat.emoji : '🎯',
    isOverall: false,
    isCustom: false,
    categoryEnum: cat ? cat.key : null
  };
}
