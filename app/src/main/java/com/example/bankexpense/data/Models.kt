package com.example.bankexpense.data

import org.json.JSONArray
import org.json.JSONObject

data class TransactionItem(
    val id: Long = System.currentTimeMillis(),
    val bankName: String = "",
    val cardType: String = "",
    val cardNumber: String = "",
    val isCredit: Boolean = false,
    val amount: Double = 0.0,
    val currency: String = "EGP",
    val merchant: String = "",
    val isOnline: Boolean = false,
    val mainCategory: String = "",
    val subCategory: String = "",
    val availableBalance: Double? = null,
    val smsBody: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isManual: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("bankName", bankName)
        put("cardType", cardType)
        put("cardNumber", cardNumber)
        put("isCredit", isCredit)
        put("amount", amount)
        put("currency", currency)
        put("merchant", merchant)
        put("isOnline", isOnline)
        put("mainCategory", mainCategory)
        put("subCategory", subCategory)
        put("smsBody", smsBody)
        put("timestamp", timestamp)
        put("isManual", isManual)
        if (availableBalance != null) put("availableBalance", availableBalance) else put("availableBalance", JSONObject.NULL)
    }

    companion object {
        fun fromJson(o: JSONObject): TransactionItem = TransactionItem(
            id = o.optLong("id", System.currentTimeMillis()),
            bankName = o.optString("bankName", ""),
            cardType = o.optString("cardType", ""),
            cardNumber = o.optString("cardNumber", ""),
            isCredit = o.optBoolean("isCredit", false),
            amount = o.optDouble("amount", 0.0),
            currency = o.optString("currency", "EGP"),
            merchant = o.optString("merchant", ""),
            isOnline = o.optBoolean("isOnline", false),
            mainCategory = o.optString("mainCategory", ""),
            subCategory = o.optString("subCategory", ""),
            availableBalance = if (o.isNull("availableBalance")) null else o.optDouble("availableBalance"),
            smsBody = o.optString("smsBody", ""),
            timestamp = o.optLong("timestamp", System.currentTimeMillis()),
            isManual = o.optBoolean("isManual", false)
        )
    }
}

data class CategoryItem(
    val mainName: String,
    val subName: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("mainName", mainName)
        put("subName", subName)
    }

    companion object {
        fun fromJson(o: JSONObject): CategoryItem = CategoryItem(
            mainName = o.optString("mainName", ""),
            subName = o.optString("subName", "")
        )
    }
}

data class MerchantRule(
    val merchantKey: String,
    val mainCategory: String,
    val subCategory: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("merchantKey", merchantKey)
        put("mainCategory", mainCategory)
        put("subCategory", subCategory)
    }

    companion object {
        fun fromJson(o: JSONObject): MerchantRule = MerchantRule(
            merchantKey = o.optString("merchantKey", ""),
            mainCategory = o.optString("mainCategory", ""),
            subCategory = o.optString("subCategory", "")
        )
    }
}

fun parseTxArray(json: String): List<TransactionItem> {
    return try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { TransactionItem.fromJson(arr.getJSONObject(it)) }
    } catch (_: Exception) { emptyList() }
}

fun parseCategoryArray(json: String): List<CategoryItem> {
    return try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { CategoryItem.fromJson(arr.getJSONObject(it)) }
    } catch (_: Exception) { emptyList() }
}

fun parseRuleArray(json: String): List<MerchantRule> {
    return try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { MerchantRule.fromJson(arr.getJSONObject(it)) }
    } catch (_: Exception) { emptyList() }
}

fun parseStringArray(json: String): List<String> {
    return try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { arr.getString(it) }
    } catch (_: Exception) { emptyList() }
}