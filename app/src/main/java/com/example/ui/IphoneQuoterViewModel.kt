package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.entity.IphonePriceEntity
import com.example.data.repository.StoreRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A chosen quality of a model; the price is recalculated from the table so edits and discounts always apply. */
data class IphoneQuoteLine(val key: String, val label: String, val rowId: Long, val quality: String)

/** Public price after the discount. Only rows flagged as discountable get it; half cents round up. */
fun iphonePrice(base: Double, discountable: Boolean, discountPercent: Int): Double =
    if (discountable && discountPercent > 0) Math.round(base * (100 - discountPercent) / 100.0).toDouble() else base

class IphoneQuoterViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StoreRepository(AppDatabase.getInstance(application))

    val prices: StateFlow<List<IphonePriceEntity>> = repository.iphonePrices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val query = MutableStateFlow("")
    val discount = MutableStateFlow(25)
    val customer = MutableStateFlow("")
    val lines = MutableStateFlow<List<IphoneQuoteLine>>(emptyList())

    val results: StateFlow<List<IphonePriceEntity>> = combine(prices, query) { rows, q ->
        val tokens = q.trim().lowercase().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        rows.filter { row -> tokens.all { row.model.lowercase().contains(it) } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch { repository.seedIphonePricesIfEmpty() }
    }

    fun addLine(rowId: Long, quality: String, label: String) {
        val key = "$rowId:$quality"
        if (lines.value.any { it.key == key }) return
        lines.value = lines.value + IphoneQuoteLine(key, label, rowId, quality)
    }

    fun removeLine(key: String) {
        lines.value = lines.value.filter { it.key != key }
    }

    fun clearQuote() {
        lines.value = emptyList()
        customer.value = ""
    }

    fun saveRow(row: IphonePriceEntity) {
        viewModelScope.launch {
            repository.saveIphonePrice(row)
        }
    }

    fun deleteRow(id: Long) {
        viewModelScope.launch {
            repository.deleteIphonePrice(id)
            lines.value = lines.value.filterNot { it.key.startsWith("$id:") }
        }
    }

    /**
     * Replaces the table with a CSV exported from Excel. Columns: model, incell, oled, original, discount (YES/NO).
     * Text such as "SOLO INCELL" counts as not offered. Returns the number of models imported.
     */
    fun importCsv(text: String, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            val rows = com.example.util.CsvParser.parse(text)
            val body = if (rows.isNotEmpty() && rows.first().drop(1).take(3).all { it.trim().toDoubleOrNull() == null }) rows.drop(1) else rows
            fun price(v: String?): Double? = v?.trim()?.replace(",", ".")?.toDoubleOrNull()
            val parsed = body.mapIndexedNotNull { i, r ->
                val model = r.getOrNull(0)?.trim().orEmpty()
                if (model.isEmpty()) return@mapIndexedNotNull null
                val flag = r.getOrNull(4)?.trim()?.lowercase().orEmpty()
                IphonePriceEntity(
                    model = model,
                    incell = price(r.getOrNull(1)),
                    oled = price(r.getOrNull(2)),
                    original = price(r.getOrNull(3)),
                    discountable = flag in setOf("si", "sí", "yes", "y", "1", "true", "x"),
                    sortOrder = i
                )
            }
            if (parsed.isNotEmpty()) {
                repository.replaceIphonePrices(parsed)
                lines.value = emptyList()
            }
            onDone(parsed.size)
        }
    }

    fun resetTable() {
        viewModelScope.launch {
            repository.resetIphonePrices()
            lines.value = emptyList()
        }
    }
}
