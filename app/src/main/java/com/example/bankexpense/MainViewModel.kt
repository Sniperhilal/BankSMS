package com.example.bankexpense

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.bankexpense.data.AppRepository
import com.example.bankexpense.data.CategoryItem
import com.example.bankexpense.data.TransactionItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar
import kotlin.math.max

data class LargeTxInfo(
    val tx: TransactionItem,
    val timesAverage: Double
)

data class DashboardData(
    val totalSpent: Double = 0.0,
    val creditTotal: Double = 0.0,
    val cashTotal: Double = 0.0,
    val dailyAverage: Double = 0.0,
    val categoryTotals: List<Pair<String, Double>> = emptyList(),
    val onlineCredit: Double = 0.0,
    val offlineCredit: Double = 0.0,
    val largeTransactions: List<LargeTxInfo> = emptyList(),
    val count: Int = 0
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = AppRepository.getInstance(app)

    val transactions: StateFlow<List<TransactionItem>> = repo.transactions
    val categories: StateFlow<List<CategoryItem>> = repo.categories
    val allowedSenders: StateFlow<List<String>> = repo.allowedSenders

    val startDate = MutableStateFlow<Long?>(null)
    val endDate = MutableStateFlow<Long?>(null)

    val filteredTransactions: StateFlow<List<TransactionItem>> =
        combine(transactions, startDate, endDate) { list, start, end ->
            list.filter { tx ->
                (start == null || tx.timestamp >= start) &&
                (end == null || tx.timestamp <= end)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dashboard: StateFlow<DashboardData> =
        combine(filteredTransactions, startDate, endDate) { list, start, end ->
            val credit = list.filter { it.isCredit }.sumOf { it.amount }
            val cash = list.filter { !it.isCredit }.sumOf { it.amount }
            val total = credit + cash

            val dailyAvg: Double = if (list.isEmpty()) 0.0 else {
                val minTs = list.minOf { it.timestamp }
                val maxTs = max(System.currentTimeMillis(), list.maxOf { it.timestamp })
                val startCal = Calendar.getInstance().apply {
                    timeInMillis = start ?: minTs
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val endCal = Calendar.getInstance().apply {
                    timeInMillis = end ?: maxTs
                    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
                }
                val diffDays = ((endCal.timeInMillis - startCal.timeInMillis) / 86400000L).toInt() + 1
                total / max(1, diffDays).toDouble()
            }

            val largeList = if (dailyAvg > 0.0) {
                list.filter { it.amount >= dailyAvg * 1.5 }
                    .sortedByDescending { it.amount }
                    .map { LargeTxInfo(it, it.amount / dailyAvg) }
            } else emptyList()

            val catMap = list.groupBy { it.mainCategory.ifBlank { "غير مصنف" } }
                .mapValues { (_, v) -> v.sumOf { it.amount } }
                .entries.sortedByDescending { it.value }
                .map { it.key to it.value }

            val online = list.filter { it.isCredit && it.isOnline }.sumOf { it.amount }
            val offline = list.filter { it.isCredit && !it.isOnline }.sumOf { it.amount }

            DashboardData(
                totalSpent = total,
                creditTotal = credit,
                cashTotal = cash,
                dailyAverage = dailyAvg,
                categoryTotals = catMap,
                onlineCredit = online,
                offlineCredit = offline,
                largeTransactions = largeList,
                count = list.size
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardData())

    fun toggleOnline(tx: TransactionItem, checked: Boolean) {
        repo.updateTransaction(tx.copy(isOnline = checked))
    }

    fun updateCategory(tx: TransactionItem, main: String, sub: String) {
        repo.updateCategory(tx, main, sub)
    }

    fun updateDate(tx: TransactionItem, newTimestamp: Long) {
        repo.updateTransaction(tx.copy(timestamp = newTimestamp))
    }

    fun addMainCategory(name: String) = repo.addMainCategory(name)
    fun addSubCategory(main: String, sub: String) = repo.addSubCategory(main, sub)

    fun addManualCash(
        timestamp: Long, amount: Double, currency: String,
        merchant: String, isOnline: Boolean, main: String, sub: String
    ) {
        repo.insertManual(
            TransactionItem(
                id = System.currentTimeMillis(),
                bankName = "Cash",
                cardType = "Cash",
                cardNumber = "",
                isCredit = false,
                amount = amount,
                currency = currency.ifBlank { "EGP" }.uppercase(),
                merchant = merchant.trim(),
                isOnline = isOnline,
                mainCategory = main,
                subCategory = sub,
                timestamp = timestamp,
                isManual = true
            )
        )
    }

    fun deleteTransaction(tx: TransactionItem) = repo.deleteTransaction(tx.id)
    fun restoreTransaction(tx: TransactionItem) = repo.restoreTransaction(tx)

    fun setDateRange(start: Long?, end: Long?) {
        startDate.value = start
        endDate.value = end
    }

    fun addAllowedSender(name: String) = repo.addAllowedSender(name)
    fun removeAllowedSender(name: String) = repo.removeAllowedSender(name)
}