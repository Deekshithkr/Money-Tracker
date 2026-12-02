import { RecurringScheduleHelper, SmsTransactionParser } from './logic.js';

export function buildDemoDataset() {
  const now = Date.now();
  const day = 86400000;

  const bankAccounts = [
    {
      id: 1,
      bankName: 'HDFC Bank',
      accountHolder: 'Primary Account',
      accountNumberLast4: '4821',
      accountType: 'SALARY',
      initialBalance: 85000,
      colorHex: '#10B981',
      isPrimary: true,
      createdAtMillis: now - 90 * day
    },
    {
      id: 2,
      bankName: 'ICICI Bank',
      accountHolder: 'Savings Vault',
      accountNumberLast4: '9104',
      accountType: 'SAVINGS',
      initialBalance: 42500,
      colorHex: '#3B82F6',
      isPrimary: false,
      createdAtMillis: now - 85 * day
    }
  ];

  const creditCards = [
    {
      id: 1,
      cardName: 'HDFC Millennia',
      bankName: 'HDFC Bank',
      last4Digits: '7742',
      creditLimit: 150000,
      billingCycleDay: 15,
      paymentDueDay: 5,
      cardGradientStart: 0xFF064E3B,
      cardGradientEnd: 0xFF10B981,
      network: 'VISA'
    },
    {
      id: 2,
      cardName: 'Axis Magnus',
      bankName: 'Axis Bank',
      last4Digits: '3319',
      creditLimit: 250000,
      billingCycleDay: 20,
      paymentDueDay: 10,
      cardGradientStart: 0xFF1E3A8A,
      cardGradientEnd: 0xFF3B82F6,
      network: 'MASTERCARD'
    }
  ];

  const transactions = [
    {
      id: 1,
      title: 'Monthly Salary Credit',
      amount: 95000,
      type: 'INCOME',
      category: 'SALARY',
      paymentMethod: 'NET_BANKING',
      bankAccountId: 1,
      bankName: 'HDFC Bank',
      creditCardId: null,
      dateMillis: now - 2 * day,
      note: 'Payroll credit',
      isRecurring: true,
      recurringItemId: 1,
      borrowedItemId: null,
      smsHash: null
    },
    {
      id: 2,
      title: 'Swiggy Dinner Order',
      amount: 640,
      type: 'EXPENSE',
      category: 'FOOD',
      paymentMethod: 'UPI',
      bankAccountId: 1,
      bankName: 'HDFC Bank',
      creditCardId: null,
      dateMillis: now - 1 * day,
      note: 'Paneer bowl & dessert',
      isRecurring: false,
      recurringItemId: null,
      borrowedItemId: null,
      smsHash: null
    },
    {
      id: 3,
      title: 'Blinkit Groceries',
      amount: 1850,
      type: 'EXPENSE',
      category: 'GROCERIES',
      paymentMethod: 'CREDIT_CARD',
      bankAccountId: null,
      bankName: null,
      creditCardId: 1,
      dateMillis: now - 3 * day,
      note: 'Weekly essentials',
      isRecurring: false,
      recurringItemId: null,
      borrowedItemId: null,
      smsHash: null
    },
    {
      id: 4,
      title: 'Amazon Electronics',
      amount: 6499,
      type: 'EXPENSE',
      category: 'SHOPPING',
      paymentMethod: 'CREDIT_CARD',
      bankAccountId: null,
      bankName: null,
      creditCardId: 2,
      dateMillis: now - 4 * day,
      note: 'USB-C hub & SSD enclosure',
      isRecurring: false,
      recurringItemId: null,
      borrowedItemId: null,
      smsHash: null
    },
    {
      id: 5,
      title: 'Shell Fuel Refill',
      amount: 2400,
      type: 'EXPENSE',
      category: 'TRANSPORT',
      paymentMethod: 'CREDIT_CARD',
      bankAccountId: null,
      bankName: null,
      creditCardId: 1,
      dateMillis: now - 5 * day,
      note: 'Full tank',
      isRecurring: false,
      recurringItemId: null,
      borrowedItemId: null,
      smsHash: null
    },
    {
      id: 6,
      title: 'Nifty 50 Index SIP',
      amount: 15000,
      type: 'EXPENSE',
      category: 'INVESTMENT',
      paymentMethod: 'NET_BANKING',
      bankAccountId: 2,
      bankName: 'ICICI Bank',
      creditCardId: null,
      dateMillis: now - 6 * day,
      note: 'Monthly SIP',
      isRecurring: false,
      recurringItemId: null,
      borrowedItemId: null,
      smsHash: null
    },
    {
      id: 7,
      title: 'Freelance UI Audit',
      amount: 18000,
      type: 'INCOME',
      category: 'FREELANCE',
      paymentMethod: 'UPI',
      bankAccountId: 2,
      bankName: 'ICICI Bank',
      creditCardId: null,
      dateMillis: now - 35 * day,
      note: 'Client retainer',
      isRecurring: false,
      recurringItemId: null,
      borrowedItemId: null,
      smsHash: null
    },
    {
      id: 8,
      title: 'Electricity & Fiber Bill',
      amount: 3120,
      type: 'EXPENSE',
      category: 'BILLS',
      paymentMethod: 'UPI',
      bankAccountId: 1,
      bankName: 'HDFC Bank',
      creditCardId: null,
      dateMillis: now - 33 * day,
      note: 'Monthly utilities',
      isRecurring: false,
      recurringItemId: null,
      borrowedItemId: null,
      smsHash: null
    }
  ];

  const recurringItems = [
    {
      id: 1,
      title: 'Monthly Tech Salary',
      amount: 95000,
      recurringType: 'SALARY',
      frequency: 'MONTHLY',
      dueDayOfMonth: 1,
      defaultPaymentMethod: 'NET_BANKING',
      linkedBankAccountId: 1,
      linkedCreditCardId: null,
      isLoan: false,
      hasEndDuration: false,
      totalTenureMonths: 0,
      paidTenureMonths: 1,
      originalLoanAmount: 0,
      interestRatePercent: 0,
      nextDueDateMillis: RecurringScheduleHelper.computeInitialNextDueDate(1, now, true),
      lastPaidMillis: now - 2 * day,
      isActive: true
    },
    {
      id: 2,
      title: 'Car Loan EMI (HDFC)',
      amount: 14500,
      recurringType: 'CAR_LOAN_EMI',
      frequency: 'MONTHLY',
      dueDayOfMonth: 5,
      defaultPaymentMethod: 'NET_BANKING',
      linkedBankAccountId: 1,
      linkedCreditCardId: null,
      isLoan: true,
      hasEndDuration: true,
      totalTenureMonths: 48,
      paidTenureMonths: 14,
      originalLoanAmount: 580000,
      interestRatePercent: 8.75,
      nextDueDateMillis: RecurringScheduleHelper.computeInitialNextDueDate(5, now, false),
      lastPaidMillis: now - 30 * day,
      isActive: true
    },
    {
      id: 3,
      title: 'Netflix & Spotify Duo',
      amount: 799,
      recurringType: 'SUBSCRIPTION',
      frequency: 'MONTHLY',
      dueDayOfMonth: 12,
      defaultPaymentMethod: 'CREDIT_CARD',
      linkedBankAccountId: null,
      linkedCreditCardId: 1,
      isLoan: false,
      hasEndDuration: false,
      totalTenureMonths: 0,
      paidTenureMonths: 6,
      originalLoanAmount: 0,
      interestRatePercent: 0,
      nextDueDateMillis: RecurringScheduleHelper.computeInitialNextDueDate(12, now, false),
      lastPaidMillis: now - 30 * day,
      isActive: true
    }
  ];

  const borrowedItems = [
    {
      id: 1,
      personName: 'Aarav Sharma',
      totalAmount: 2400,
      amountReceived: 800,
      receiveMethod: 'UPI',
      dueDateMillis: now + 4 * day,
      dateMillis: now - 3 * day,
      isSplit: true,
      splitCount: 3,
      splitDetails: 'Weekend Goa Dinner Split',
      isSettled: false,
      notes: 'Dinner & cab share',
      lentMethod: 'UPI',
      lentBankAccountId: 1,
      lentBankName: 'HDFC Bank',
      splitMode: 'SPLIT_INCLUDE_ME',
      myShareAmount: 1200
    }
  ];

  const budgets = [
    {
      id: 1,
      categoryName: 'OVERALL',
      monthlyLimit: 40000,
      alertThresholdPercent: 80,
      lastNotifiedKey: null,
      isActive: true
    },
    {
      id: 2,
      categoryName: 'FOOD',
      monthlyLimit: 5000,
      alertThresholdPercent: 75,
      lastNotifiedKey: null,
      isActive: true
    },
    {
      id: 3,
      categoryName: 'SHOPPING',
      monthlyLimit: 8000,
      alertThresholdPercent: 80,
      lastNotifiedKey: null,
      isActive: true
    }
  ];

  const sampleSmsRaw = [
    {
      sender: 'AD-HDFCBK',
      body: 'Rs.1,250.00 debited from a/c **4821 on 02-12-26 to Zomato UPI Ref 419283712. Avl Bal Rs.176,110.00'
    },
    {
      sender: 'JM-AXISBK',
      body: 'INR 3,499.00 spent on Axis Bank Credit Card ending 3319 at AMAZON PAY INDIA on 02-12-26.'
    },
    {
      sender: 'VK-ICICIB',
      body: 'Acct XX9104 credited with Rs.4,500.00 on 01-12-26 from RAHUL VERMA via UPI.'
    }
  ];

  const processedSms = sampleSmsRaw
    .map((s, i) => SmsTransactionParser.parseSmsBody(s.sender, s.body, now - i * 3600000))
    .filter(Boolean);

  return {
    nextId: 20,
    transactions,
    bankAccounts,
    creditCards,
    recurringItems,
    borrowedItems,
    budgets,
    customCategories: [],
    processedSms
  };
}
