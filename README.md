# MONTRA — Premium Personal Finance Management (Android)

MONTRA adalah aplikasi manajemen keuangan pribadi Android (Kotlin + Jetpack Compose).
"Aplikasi ini membantu pengguna mengelola keuangan pribadi dengan mencatat pendapatan,
pengeluaran, transfer, tabungan, utang, dan aktivitas keuangan lainnya secara manual."

Filosofi produk: *"Know where every rupiah goes."*

- Bahasa: Kotlin / Jetpack Compose / Material 3
- Clean Architecture + MVVM / Coroutines / StateFlow
- Room Database / Hilt / Navigation Compose / DataStore / WorkManager
- Mata uang default: IDR (Rupiah) — penyimpanan `Long` minor units (tanpa float ganda)

## Build
```bash
export JAVA_HOME=<JDK17>
export ANDROID_HOME=<SDK>
./gradlew :app:assembleDebug        # debug APK
./gradlew :app:assembleRelease      # release APK (universal, semua perangkat)
```

## Struktur
- `app/src/main/java/com/montra/app/domain` — pure Kotlin: model, logic (LedgerMath), format (Money, Csv)
- `app/src/main/java/com/montra/app/data` — Room entities/DAO, repositories, backup codec (AES-GCM), DataStore
- `app/src/main/java/com/montra/app/ui` — Jetpack Compose screens
- `app/src/main/java/com/montra/app/di` — Hilt modules

## Aturan Akuntansi (inti)
- Saldo wallet selalu dihitung dari ledger (saldo awal + seluruh transaksi).
- Transfer antar wallet TIDAK pernah dihitung sebagai income/expense.
- Refund mengurangi pengeluaran.
- Utang/piutang dicatat sebagai ADJUSTMENT; pembayaran juga ADJUSTMENT.
- Target tabungan memakai wallet khusus (SAVINGS); setoran/penarikan dicatat sebagai TRANSFER.

## Developer
- **Rahardiyan Yoga Pratama (RyharDev)**
- Website: https://rahardiyan.sang.ceo/
- Email: ryhardev@gmail.com
- WhatsApp: 082323780821

## Dokumentasi
- `ARCHITECTURE.md`, `DATABASE.md`, `DESIGN_SYSTEM.md`, `CHANGELOG.md`
