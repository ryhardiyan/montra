# MONTRA Database Design

## Entities (Room 1)

### wallets
- id (PK)
- name, type (CASH/BANK/EWALLET/SAVINGS/OTHER)
- initialBalance (Long, whole rupiah)
- iconKey, colorArgb
- isArchived, createdAt

### categories
- id (PK)
- name, type (EXPENSE/INCOME)
- iconKey, colorArgb
- parentId (FK to categories, nullable)
- sortOrder

### payment_methods
- id (PK)
- name, iconKey
- sortOrder

### transactions
- id (PK)
- type (INCOME/EXPENSE/TRANSFER/REFUND/ADJUSTMENT)
- amount (Long, positive magnitude for INCOME/EXPENSE/REFUND, signed for ADJUSTMENT)
- description, notes
- categoryId, walletId, toWalletId, paymentMethodId
- occurredAt, dateEpochDay (from occurredAt)
- recurringId, goalId, debtId, debtPaymentId
- createdAt, updatedAt

### attachments
- id (PK)
- transactionId (FK to transactions, cascade delete)
- fileName, mimeType, uri, sizeBytes, createdAt

### budgets
- id (PK)
- name, amount, periodType (WEEKLY/MONTHLY/CUSTOM)
- categoryId, startDateEpochDay, endDateEpochDay
- createdAt, updatedAt

### recurring_transactions
- id (PK)
- type, amount, description, categoryId, walletId, toWalletId, paymentMethodId, notes
- frequency (DAILY/WEEKLY/MONTHLY/YEARLY), interval, startDateEpochDay, endDateEpochDay
- nextDueEpochDay, occurrenceIndex, autoPost, reminderEnabled, isPaused
- lastPostedEpochDay, lastNotifiedEpochDay
- createdAt, updatedAt

### debts
- id (PK)
- type (PAYABLE/RECEIVABLE), contactName, principalAmount
- walletId, dueDateEpochDay, notes
- createdAt, updatedAt

### debt_payments
- id (PK)
- debtId, amount, walletId, occurredAt, dateEpochDay, note, transactionId
- createdAt

### savings_goals
- id (PK)
- name, targetAmount, walletId, targetDateEpochDay
- isArchived, createdAt, updatedAt

### savings_contributions
- id (PK)
- goalId, type (CONTRIBUTION/WITHDRAWAL), amount, walletId, transactionId
- occurredAt, dateEpochDay, note, createdAt

## Indexes
- wallets: name
- categories: parentId, type
- payment_methods: name
- transactions: walletId, toWalletId, categoryId, paymentMethodId, recurringId, goalId, debtId, occurredAt, dateEpochDay, type
- attachments: transactionId
- budgets: categoryId
- recurring_transactions: categoryId, walletId, toWalletId, paymentMethodId, nextDueEpochDay
- debts: walletId, type
- debt_payments: debtId, walletId, transactionId
- savings_goals: walletId
- savings_contributions: goalId, walletId, transactionId

## Foreign Keys (RESTRICT)
- transactions.walletId → wallets.id
- transactions.toWalletId → wallets.id
- transactions.categoryId → categories.id
- transactions.paymentMethodId → payment_methods.id
- transactions.recurringId → recurring_transactions.id
- transactions.goalId → savings_goals.id
- transactions.debtId → debts.id
- attachments.transactionId → transactions.id
- budgets.categoryId → categories.id
- recurring_transactions.categoryId → categories.id
- recurring_transactions.walletId → wallets.id
- recurring_transactions.toWalletId → wallets.id
- recurring_transactions.paymentMethodId → payment_methods.id
- debts.walletId → wallets.id
- debt_payments.debtId → debts.id
- debt_payments.walletId → wallets.id
- debt_payments.transactionId → transactions.id
- savings_goals.walletId → wallets.id
- savings_contributions.goalId → savings_goals.id
- savings_contributions.walletId → wallets.id
- savings_contributions.transactionId → transactions.id

## Migrations
- Version 1: Initial schema (no migrations needed yet)
