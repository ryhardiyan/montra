package com.montra.app.data.local

import android.content.Context
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import com.montra.app.data.local.entity.CategoryEntity
import com.montra.app.data.local.entity.PaymentMethodEntity
import java.util.Locale

data class SeedCategory(
    val id: String,
    val nameId: String,
    val nameEn: String,
    val type: String,
    val iconKey: String,
    val colorArgb: Long,
    val parentId: String?,
    val sortOrder: Int
)

data class SeedPaymentMethod(
    val id: String,
    val nameId: String,
    val nameEn: String,
    val iconKey: String,
    val sortOrder: Int
)

object DefaultSeedData {
    const val LANG_PREFS = "montra_locale"
    const val KEY_LANGUAGE = "language"

    val categories: List<SeedCategory> = listOf(
        SeedCategory("cat_exp_food", "Makanan & Minuman", "Food & drinks", "EXPENSE", "food", 0xFFE0A458, null, 0),
        SeedCategory("cat_exp_food_coffee", "Kopi & Minuman", "Coffee & drinks", "EXPENSE", "food", 0xFFE0A458, "cat_exp_food", 100),
        SeedCategory("cat_exp_food_groceries", "Belanja Dapur", "Groceries", "EXPENSE", "food", 0xFFE0A458, "cat_exp_food", 101),
        SeedCategory("cat_exp_food_dining", "Makan di Luar", "Dining out", "EXPENSE", "food", 0xFFE0A458, "cat_exp_food", 102),
        SeedCategory("cat_exp_transport", "Transportasi", "Transportation", "EXPENSE", "transport", 0xFF6F9ED8, null, 1),
        SeedCategory("cat_exp_transport_fuel", "Bahan Bakar", "Fuel", "EXPENSE", "transport", 0xFF6F9ED8, "cat_exp_transport", 110),
        SeedCategory("cat_exp_transport_public", "Transportasi Umum", "Public transport", "EXPENSE", "transport", 0xFF6F9ED8, "cat_exp_transport", 111),
        SeedCategory("cat_exp_household", "Rumah Tangga", "Household", "EXPENSE", "household", 0xFFB08968, null, 2),
        SeedCategory("cat_exp_shopping", "Belanja", "Shopping", "EXPENSE", "shopping", 0xFFD98CA3, null, 3),
        SeedCategory("cat_exp_bills", "Tagihan", "Bills", "EXPENSE", "bills", 0xFF8C93A8, null, 4),
        SeedCategory("cat_exp_bills_utilities", "Listrik & Air", "Electricity & water", "EXPENSE", "bills", 0xFF8C93A8, "cat_exp_bills", 120),
        SeedCategory("cat_exp_bills_internet", "Internet & Pulsa", "Internet & mobile", "EXPENSE", "bills", 0xFF8C93A8, "cat_exp_bills", 121),
        SeedCategory("cat_exp_health", "Kesehatan", "Health", "EXPENSE", "health", 0xFFE06C5E, null, 5),
        SeedCategory("cat_exp_entertainment", "Hiburan", "Entertainment", "EXPENSE", "entertainment", 0xFFB38FD9, null, 6),
        SeedCategory("cat_exp_education", "Pendidikan", "Education", "EXPENSE", "education", 0xFF5BA8A0, null, 7),
        SeedCategory("cat_exp_personal", "Perawatan Diri", "Personal care", "EXPENSE", "personal", 0xFFD9A6A0, null, 8),
        SeedCategory("cat_exp_communication", "Komunikasi", "Communication", "EXPENSE", "communication", 0xFF7EA6C9, null, 9),
        SeedCategory("cat_exp_travel", "Perjalanan", "Travel", "EXPENSE", "travel", 0xFF69B59B, null, 10),
        SeedCategory("cat_exp_subscriptions", "Langganan", "Subscriptions", "EXPENSE", "subscriptions", 0xFFC9A86A, null, 11),
        SeedCategory("cat_exp_other", "Lainnya", "Other", "EXPENSE", "other", 0xFF8A928B, null, 12),

        SeedCategory("cat_inc_salary", "Gaji", "Salary", "INCOME", "salary", 0xFF45C486, null, 20),
        SeedCategory("cat_inc_business", "Usaha", "Business", "INCOME", "business", 0xFF5BA8A0, null, 21),
        SeedCategory("cat_inc_freelance", "Pekerjaan Lepas", "Freelance", "INCOME", "freelance", 0xFF6F9ED8, null, 22),
        SeedCategory("cat_inc_investment", "Hasil Investasi", "Investment income", "INCOME", "investment", 0xFF8FBF6A, null, 23),
        SeedCategory("cat_inc_gift", "Hadiah", "Gifts", "INCOME", "gift", 0xFFD98CA3, null, 24),
        SeedCategory("cat_inc_refund", "Pengembalian Dana", "Refunds", "INCOME", "refund", 0xFFC9A86A, null, 25),
        SeedCategory("cat_inc_other", "Lainnya", "Other", "INCOME", "other_income", 0xFF8A928B, null, 26)
    )

    val paymentMethods: List<SeedPaymentMethod> = listOf(
        SeedPaymentMethod("pm_cash", "Tunai", "Cash", "cash", 0),
        SeedPaymentMethod("pm_gopay", "GoPay", "GoPay", "ewallet", 1),
        SeedPaymentMethod("pm_dana", "DANA", "DANA", "ewallet", 2),
        SeedPaymentMethod("pm_ovo", "OVO", "OVO", "ewallet", 3),
        SeedPaymentMethod("pm_shopeepay", "ShopeePay", "ShopeePay", "ewallet", 4),
        SeedPaymentMethod("pm_qris", "QRIS", "QRIS", "qris", 5),
        SeedPaymentMethod("pm_bank_transfer", "Transfer Bank", "Bank transfer", "bank", 6),
        SeedPaymentMethod("pm_debit", "Kartu Debit", "Debit card", "card", 7),
        SeedPaymentMethod("pm_credit", "Kartu Kredit", "Credit card", "card", 8),
        SeedPaymentMethod("pm_other", "Lainnya", "Other", "other", 9)
    )

    fun isEnglish(context: Context): Boolean {
        val language = context.getSharedPreferences(LANG_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, "id") ?: "id"
        return when (language) {
            "en" -> true
            "system" -> Locale.getDefault().language == "en"
            else -> false
        }
    }

    fun categoriesFor(language: String, english: Boolean): List<CategoryEntity> =
        categories.map { c ->
            CategoryEntity(
                id = c.id, name = if (english) c.nameEn else c.nameId, type = c.type,
                iconKey = c.iconKey, colorArgb = c.colorArgb, parentId = c.parentId, sortOrder = c.sortOrder
            )
        }

    fun paymentMethodsFor(english: Boolean): List<PaymentMethodEntity> =
        paymentMethods.map { p ->
            PaymentMethodEntity(p.id, if (english) p.nameEn else p.nameId, p.iconKey, p.sortOrder)
        }

    val categoryIdsExpense: List<String> get() = categories.filter { it.type == "EXPENSE" && it.parentId == null }.map { it.id }
    val categoryIdsIncome: List<String> get() = categories.filter { it.type == "INCOME" }.map { it.id }
}

class MontraDatabaseCallback @Inject constructor(@ApplicationContext private val context: Context) : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        val english = DefaultSeedData.isEnglish(context)
        for (c in DefaultSeedData.categories) {
            db.execSQL(
                "INSERT INTO categories (id, name, type, iconKey, colorArgb, parentId, sortOrder) VALUES (?, ?, ?, ?, ?, ?, ?)",
                arrayOf(c.id, if (english) c.nameEn else c.nameId, c.type, c.iconKey, c.colorArgb, c.parentId, c.sortOrder)
            )
        }
        for (p in DefaultSeedData.paymentMethods) {
            db.execSQL(
                "INSERT INTO payment_methods (id, name, iconKey, sortOrder) VALUES (?, ?, ?, ?)",
                arrayOf(p.id, if (english) p.nameEn else p.nameId, p.iconKey, p.sortOrder)
            )
        }
    }
}
