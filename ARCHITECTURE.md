# MONTRA Architecture

## Stack
- Kotlin 2.0.21 + Jetpack Compose 1.7.3
- Room 2.6.1 + Kotlin Coroutines + StateFlow
- Hilt 2.52 (dependency injection)
- Navigation Compose 2.8.5
- DataStore + WorkManager (backend services)
- Kotlin Serialization

## Layers
1. **Domain** (pure Kotlin)
   - `domain/model/Models.kt` — domain entities and enums
   - `domain/logic/` — LedgerMath, MontraDates, Planning, Validation, Money, Csv
   - `domain/repository/Repositories.kt` — interfaces
   - `domain/service/RecurringService.kt` — recurring transaction processing

2. **Data** (implementation)
   - `data/local/` — Room entities, DAOs, database, mappers, seed data
   - `data/preferences/` — DataStore settings
   - `data/repository/` — repository implementations
   - `data/backup/BackupCodec.kt` — encrypted/plain backup serialization

3. **UI** (Jetpack Compose)
   - `ui/` — compose screens (to be implemented)
   - `ui/components/` — reusable components
   - `ui/navigation/` — navigation graph

4. **DI** (Hilt)
   - `di/` — modules for database, repositories, clock

## Database Schema (Room 1)
- wallets, categories, payment_methods, transactions, attachments
- budgets, recurring_transactions, debts, debt_payments
- savings_goals, savings_contributions

## Accounting Rules
- Wallet balances always derived from ledger (initial balance + adjustments)
- Transfers never count as income/expense
- Debt principal is tracked via ADJUSTMENT rows; repayments are ADJUSTMENT rows
- Savings goals own dedicated wallets; contributions/withdrawals are TRANSFER rows

## Theme: Dark Luxury (default)
- Charcoal (#0B0D0C) background
- Emerald (#3DD68C) accents
- Manrope font family
- Minimal, editorial typography
- Large balance figures
