const DB_NAME = 'MoneyTrackerDB';
const DB_VERSION = 1;
const STORE_KV = 'app_data';
const DATA_KEY = 'snapshot_v1';
const LS_FALLBACK_KEY = 'moneytracker_pwa_snapshot_v1';

export function createEmptyStoreData() {
  return {
    nextId: 1,
    transactions: [],
    bankAccounts: [],
    creditCards: [],
    recurringItems: [],
    borrowedItems: [],
    budgets: [],
    customCategories: [],
    processedSms: [],
    appPreferences: {
      currencySymbol: '₹',
      appLockEnabled: false,
      lockOnBackgroundEnabled: true,
      maskBalancesEnabled: false,
      theme: 'dark'
    }
  };
}

function openIDB() {
  return new Promise((resolve, reject) => {
    if (typeof indexedDB === 'undefined') {
      reject(new Error('IndexedDB not supported'));
      return;
    }
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = (event) => {
      const db = event.target.result;
      if (!db.objectStoreNames.contains(STORE_KV)) {
        db.createObjectStore(STORE_KV);
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error || new Error('IndexedDB open failed'));
  });
}

function idbGet(db, key) {
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_KV, 'readonly');
    const store = tx.objectStore(STORE_KV);
    const req = store.get(key);
    req.onsuccess = () => resolve(req.result || null);
    req.onerror = () => reject(req.error);
  });
}

function idbPut(db, key, val) {
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_KV, 'readwrite');
    const store = tx.objectStore(STORE_KV);
    const req = store.put(val, key);
    req.onsuccess = () => resolve();
    req.onerror = () => reject(req.error);
  });
}

function normalizeData(raw) {
  const base = createEmptyStoreData();
  if (!raw || typeof raw !== 'object') return base;
  return {
    nextId: Number(raw.nextId) || computeMaxId(raw) + 1,
    transactions: Array.isArray(raw.transactions) ? raw.transactions : [],
    bankAccounts: Array.isArray(raw.bankAccounts) ? raw.bankAccounts : [],
    creditCards: Array.isArray(raw.creditCards) ? raw.creditCards : [],
    recurringItems: Array.isArray(raw.recurringItems) ? raw.recurringItems : [],
    borrowedItems: Array.isArray(raw.borrowedItems) ? raw.borrowedItems : [],
    budgets: Array.isArray(raw.budgets) ? raw.budgets : [],
    customCategories: Array.isArray(raw.customCategories) ? raw.customCategories : [],
    processedSms: Array.isArray(raw.processedSms) ? raw.processedSms : [],
    appPreferences: {
      ...base.appPreferences,
      ...(raw.appPreferences || {})
    }
  };
}

export function computeMaxId(raw) {
  let max = 0;
  const tables = [
    raw.transactions,
    raw.bankAccounts,
    raw.creditCards,
    raw.recurringItems,
    raw.borrowedItems,
    raw.budgets,
    raw.customCategories
  ];
  for (const list of tables) {
    if (!Array.isArray(list)) continue;
    for (const item of list) {
      if (item && Number(item.id) > max) max = Number(item.id);
    }
  }
  return max;
}

export async function loadStoreData() {
  try {
    const db = await openIDB();
    const data = await idbGet(db, DATA_KEY);
    if (data) return normalizeData(data);
  } catch {
    // Fall through to localStorage
  }
  try {
    const json = localStorage.getItem(LS_FALLBACK_KEY);
    if (json) return normalizeData(JSON.parse(json));
  } catch {
    // Ignore storage restriction
  }
  return createEmptyStoreData();
}

export async function saveStoreData(data) {
  const normalized = normalizeData(data);
  try {
    const db = await openIDB();
    await idbPut(db, DATA_KEY, normalized);
  } catch {
    // Fallback below
  }
  try {
    localStorage.setItem(LS_FALLBACK_KEY, JSON.stringify(normalized));
  } catch {
    // Ignore quota errors in fallback
  }
  return normalized;
}
