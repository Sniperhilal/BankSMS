package com.example.bankexpense.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import java.io.File

class AppRepository private constructor(context: Context) {

    private val dir: File = context.applicationContext.filesDir
    private val txFile = File(dir, "tx_v4.json")
    private val catFile = File(dir, "cat_v4.json")
    private val ruleFile = File(dir, "rule_v4.json")
    private val senderFile = File(dir, "sender_v4.json")

    private val _transactions = MutableStateFlow<List<TransactionItem>>(emptyList())
    val transactions: StateFlow<List<TransactionItem>> = _transactions

    private val _categories = MutableStateFlow<List<CategoryItem>>(emptyList())
    val categories: StateFlow<List<CategoryItem>> = _categories

    private val _allowedSenders = MutableStateFlow<List<String>>(emptyList())
    val allowedSenders: StateFlow<List<String>> = _allowedSenders

    private var rules: List<MerchantRule> = emptyList()

    init {
        loadAll()
    }

    @Synchronized
    private fun loadAll() {
        _transactions.value = parseTxArray(txFile.takeIf { it.exists() }?.readText() ?: "[]")
        rules = parseRuleArray(ruleFile.takeIf { it.exists() }?.readText() ?: "[]")

        val loadedCats = parseCategoryArray(catFile.takeIf { it.exists() }?.readText() ?: "[]")
        if (loadedCats.isEmpty()) {
            val defaults = listOf(
                CategoryItem("أكل وشرب", "أساسي"),
                CategoryItem("أكل وشرب", "ترفيهي"),
                CategoryItem("السيارة", "البنزين"),
                CategoryItem("السيارة", "الصيانة"),
                CategoryItem("السيارة", "الجراج"),
                CategoryItem("السيارة", "الأجرة"),
                CategoryItem("فواتير", "الإنترنت"),
                CategoryItem("فواتير", "التليفون"),
                CategoryItem("فواتير", "الكهرباء"),
                CategoryItem("فواتير", "الماء"),
                CategoryItem("فواتير", "الغاز"),
                CategoryItem("التسوق", "ملابس"),
                CategoryItem("التسوق", "أحذية"),
                CategoryItem("التسوق", "اكسسوارات"),
                CategoryItem("التسوق", "إلكترونيات"),
                CategoryItem("الصحة", "أدوية"),
                CategoryItem("الصحة", "كشف طبي"),
                CategoryItem("الصحة", "أنشطة رياضية"),
                CategoryItem("تعليم", ""),
                CategoryItem("استثمار", "ذهب")
            )
            _categories.value = defaults
            saveCategories()
        } else {
            _categories.value = loadedCats
        }

        val loadedSenders = parseStringArray(senderFile.takeIf { it.exists() }?.readText() ?: "[]")
        if (loadedSenders.isEmpty()) {
            _allowedSenders.value = listOf("QNB EGYPT")
            saveSenders()
        } else {
            _allowedSenders.value = loadedSenders
        }
    }

    private fun saveTransactions() {
        val arr = JSONArray()
        _transactions.value.forEach { arr.put(it.toJson()) }
        txFile.writeText(arr.toString())
    }

    private fun saveCategories() {
        val arr = JSONArray()
        _categories.value.forEach { arr.put(it.toJson()) }
        catFile.writeText(arr.toString())
    }

    private fun saveRules() {
        val arr = JSONArray()
        rules.forEach { arr.put(it.toJson()) }
        ruleFile.writeText(arr.toString())
    }

    private fun saveSenders() {
        val arr = JSONArray()
        _allowedSenders.value.forEach { arr.put(it) }
        senderFile.writeText(arr.toString())
    }

    @Synchronized
    fun getAllowedSendersSync(): List<String> = _allowedSenders.value

    @Synchronized
    fun addTransactionFromSms(tx: TransactionItem): Boolean {
        val existing = _transactions.value.any {
            !it.isManual && it.smsBody == tx.smsBody && it.timestamp == tx.timestamp && it.amount == tx.amount
        }
        if (existing) return false

        var finalTx = tx
        if (tx.merchant.isNotBlank()) {
            val rule = rules.find { it.merchantKey == tx.merchant.lowercase() }
            if (rule != null) {
                finalTx = tx.copy(mainCategory = rule.mainCategory, subCategory = rule.subCategory)
            }
        }
        _transactions.value = (listOf(finalTx) + _transactions.value).sortedByDescending { it.timestamp }
        saveTransactions()
        return true
    }

    @Synchronized
    fun insertManual(tx: TransactionItem) {
        _transactions.value = (listOf(tx) + _transactions.value).sortedByDescending { it.timestamp }
        saveTransactions()
    }

    @Synchronized
    fun updateTransaction(updated: TransactionItem) {
        _transactions.value = _transactions.value.map { if (it.id == updated.id) updated else it }
            .sortedByDescending { it.timestamp }
        saveTransactions()
    }

    @Synchronized
    fun deleteTransaction(id: Long) {
        _transactions.value = _transactions.value.filterNot { it.id == id }
        saveTransactions()
    }

    @Synchronized
    fun restoreTransaction(tx: TransactionItem) {
        val newTx = tx.copy(id = System.currentTimeMillis())
        _transactions.value = (listOf(newTx) + _transactions.value).sortedByDescending { it.timestamp }
        saveTransactions()
    }

    @Synchronized
    fun updateCategory(tx: TransactionItem, main: String, sub: String) {
        val updatedList = _transactions.value.map { item ->
            if (item.id == tx.id) item.copy(mainCategory = main, subCategory = sub)
            else if (tx.merchant.isNotBlank() && item.merchant.equals(tx.merchant, true) && item.mainCategory.isBlank())
                item.copy(mainCategory = main, subCategory = sub)
            else item
        }
        _transactions.value = updatedList
        saveTransactions()

        if (tx.merchant.isNotBlank()) {
            val key = tx.merchant.lowercase()
            rules = rules.filterNot { it.merchantKey == key } + MerchantRule(key, main, sub)
            saveRules()
        }
    }

    @Synchronized
    fun addMainCategory(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        if (_categories.value.none { it.mainName == clean }) {
            _categories.value = _categories.value + CategoryItem(clean, "")
            saveCategories()
        }
    }

    @Synchronized
    fun addSubCategory(main: String, sub: String) {
        val m = main.trim()
        val s = sub.trim()
        if (m.isBlank() || s.isBlank()) return
        if (_categories.value.none { it.mainName == m && it.subName == s }) {
            _categories.value = _categories.value.filterNot { it.mainName == m && it.subName.isBlank() } + CategoryItem(m, s)
            saveCategories()
        }
    }

    @Synchronized
    fun addAllowedSender(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        if (_allowedSenders.value.none { it.equals(clean, true) }) {
            _allowedSenders.value = (_allowedSenders.value + clean).sorted()
            saveSenders()
        }
    }

    @Synchronized
    fun removeAllowedSender(name: String) {
        _allowedSenders.value = _allowedSenders.value.filterNot { it.equals(name, true) }
        saveSenders()
    }

    companion object {
        @Volatile private var INSTANCE: AppRepository? = null
        fun getInstance(context: Context): AppRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppRepository(context).also { INSTANCE = it }
            }
    }
}