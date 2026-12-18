# MONTRA Changelog

## Version 1.0.1
- Added Dashboard, Wallets and Add Transaction screens (Compose + ViewModels)
- Wired navigation (MontraNavHost) and app theme into MainActivity
- Fixed WalletBalance imports and suspended DAO helpers
- Added Developer information (in-app card + APK manifest metadata)
- Added Gradle wrapper and GitHub Actions CI (debug APK + unit tests)

## Version 1.0.0

### Domain Layer
- Created domain models (Wallet, Category, PaymentMethod, Transaction, Attachment, Budget, RecurringTransaction, Debt, DebtPayment, SavingsGoal, SavingsContribution, AppSettings)
- Implemented LedgerMath (wallet balance derivation, category spending, daily/monthly series)
- Implemented MontraDates (date range helpers, period presets)
- Implemented Planning (budget calculator, recurrence calculator, debt math, goal math)
- Implemented Validation (transaction form validation, duplicate prevention)
- Implemented Money formatting (IDR, number format, compact labels)
- Implemented Csv (RFC-4180 encoder/decoder)

### Data Layer
- Created Room entities with foreign keys and indexes
- Implemented DAOs with Flow-based queries
- Implemented mappers (entity ↔ domain)
- Implemented seed data (categories, payment methods)
- Implemented repository implementations (Wallet, Transaction, Category, PaymentMethod, Budget, Recurring, Debt, SavingsGoal, Settings, Backup)
- Implemented DataStore for app settings
- Implemented BackupCodec (plain + AES-GCM encrypted backups)

### UI Layer (foundation)
- Created Android manifest and theme (Dark Luxury)
- Created app structure (MontraApp, MainActivity)
- Created base fonts (Manrope, DM Serif Display)

### Accounting Rules
- Wallet balances always derived from ledger (initial + adjustments)
- Transfers never affect income/expense statistics
- Debt principal tracked via ADJUSTMENT rows
- Savings goals own dedicated wallets; contributions/withdrawals are TRANSFER rows

### Documentation
- ARCHITECTURE.md
- DATABASE.md
- DESIGN_SYSTEM.md
- CHANGELOG.md
