package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.database.AppDatabase
import com.example.data.entity.CashMovementEntity
import com.example.data.entity.InventoryPartEntity
import com.example.data.entity.JobCardEntity
import com.example.data.entity.IphonePriceEntity
import com.example.data.entity.PriceItemEntity
import com.example.data.entity.PurchaseEntity
import com.example.data.entity.SaleEntity
import com.example.data.entity.SaleItemEntity
import com.example.data.entity.CustomerEntity
import com.example.data.entity.SupplierEntity
import com.example.data.model.RepairStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.Calendar

/** One line of the point-of-sale cart. partId == 0 means a free-form item (not tracked in stock). */
data class CartLine(
    val partId: Long,
    val name: String,
    val unitPrice: Double,
    val unitCost: Double,
    val quantity: Int,
    val maxStock: Int = Int.MAX_VALUE
) {
    val lineTotal: Double get() = unitPrice * quantity
}

enum class ReportPeriod { TODAY, LAST_7_DAYS, LAST_30_DAYS }

data class TopItem(val name: String, val quantity: Int, val revenue: Double)

data class PeriodSummary(
    val salesCount: Int = 0,
    val salesTotal: Double = 0.0,
    val salesCost: Double = 0.0,
    val repairsCount: Int = 0,
    val repairsTotal: Double = 0.0,
    val repairPartsCost: Double = 0.0,
    val purchasesTotal: Double = 0.0,
    val cashIn: Double = 0.0,
    val expenses: Double = 0.0,
    val byPaymentMode: Map<String, Double> = emptyMap(),
    val expectedCash: Double = 0.0,
    val profit: Double = 0.0,
    val topItems: List<TopItem> = emptyList()
) {
    val revenue: Double get() = salesTotal + repairsTotal
}

/** Start (inclusive) and end (exclusive) timestamps of a report period. */
fun periodRange(period: ReportPeriod, now: Long = System.currentTimeMillis()): Pair<Long, Long> {
    val cal = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val startOfToday = cal.timeInMillis
    val daysBack = when (period) {
        ReportPeriod.TODAY -> 0
        ReportPeriod.LAST_7_DAYS -> 6
        ReportPeriod.LAST_30_DAYS -> 29
    }
    cal.add(Calendar.DAY_OF_YEAR, -daysBack)
    val from = cal.timeInMillis
    cal.timeInMillis = startOfToday
    cal.add(Calendar.DAY_OF_YEAR, 1)
    return from to cal.timeInMillis
}

private fun isCash(mode: String) = mode.trim().equals("Cash", ignoreCase = true) || mode.isBlank()

/** Money a repair job brought in. Only jobs marked as paid count. */
fun repairRevenue(job: JobCardEntity): Double {
    val total = if (job.finalCost > 0.0) job.finalCost else job.estimatedCost
    return (total - job.discount).coerceAtLeast(0.0)
}

fun buildPeriodSummary(
    from: Long,
    to: Long,
    sales: List<SaleEntity>,
    saleItems: List<SaleItemEntity>,
    purchases: List<PurchaseEntity>,
    movements: List<CashMovementEntity>,
    jobs: List<JobCardEntity>,
    partsById: Map<Long, InventoryPartEntity>
): PeriodSummary {
    val repairMovements = movements.filter { it.type == "REPAIR" }
    val paidJobs = jobs.filter { job ->
        val paidAt = job.deliveredAt ?: job.updatedAt
        job.isPaid && job.stage != RepairStage.CANCELLED && paidAt >= from && paidAt < to
    }

    val byMode = linkedMapOf<String, Double>()
    sales.forEach { s ->
        val key = s.paymentMode.ifBlank { "Cash" }
        byMode[key] = (byMode[key] ?: 0.0) + s.total
    }
    repairMovements.forEach { m ->
        val key = m.paymentMode.ifBlank { "Cash" }
        byMode[key] = (byMode[key] ?: 0.0) + m.amount
    }

    val salesTotal = sales.sumOf { it.total }
    val salesCost = sales.sumOf { it.costTotal }
    val repairsTotal = repairMovements.sumOf { it.amount }
    val repairPartsCost = paidJobs.sumOf { job ->
        job.linkedPartIdsCsv.split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .sumOf { id -> partsById[id]?.purchaseCost ?: 0.0 }
    }
    val cashIn = movements.filter { it.type == "IN" }.sumOf { it.amount }
    val expenses = movements.filter { it.type == "EXPENSE" }.sumOf { it.amount }
    val cashSales = sales.filter { isCash(it.paymentMode) }.sumOf { it.total }
    val cashRepairs = repairMovements.filter { isCash(it.paymentMode) }.sumOf { it.amount }

    val top = saleItems
        .groupBy { it.name }
        .map { (name, items) ->
            TopItem(
                name = name,
                quantity = items.sumOf { it.quantity },
                revenue = items.sumOf { it.unitPrice * it.quantity }
            )
        }
        .sortedByDescending { it.revenue }
        .take(5)

    return PeriodSummary(
        salesCount = sales.size,
        salesTotal = salesTotal,
        salesCost = salesCost,
        repairsCount = repairMovements.filter { it.jobId > 0 }.map { it.jobId }.distinct().size,
        repairsTotal = repairsTotal,
        repairPartsCost = repairPartsCost,
        purchasesTotal = purchases.sumOf { it.unitCost * it.quantity },
        cashIn = cashIn,
        expenses = expenses,
        byPaymentMode = byMode,
        expectedCash = cashSales + cashRepairs + cashIn - expenses,
        profit = (salesTotal - salesCost) + (repairsTotal - repairPartsCost) - expenses,
        topItems = top
    )
}

/** A part recovered from a donor device (or a broken screen bought for glass replacement). */
data class DonorLine(
    val name: String,
    val category: String,
    val quantity: Int,
    val salePrice: Double
)

/** Result of a CSV inventory import. */
data class CsvImportResult(val created: Int, val updated: Int, val skipped: Int)

class StoreRepository(private val db: AppDatabase) {

    private val store = db.storeDao()
    private val inventory = db.inventoryDao()
    private val jobs = db.jobCardDao()

    val parts: Flow<List<InventoryPartEntity>> = inventory.getAllParts()

    val priceItems: Flow<List<PriceItemEntity>> = store.getPriceItems()

    suspend fun replacePriceList(items: List<PriceItemEntity>, replaceExisting: Boolean) = withContext(Dispatchers.IO) {
        db.withTransaction {
            if (replaceExisting) store.clearPriceItems()
            items.chunked(500).forEach { store.insertPriceItems(it) }
        }
    }

    suspend fun clearPriceList() = withContext(Dispatchers.IO) { store.clearPriceItems() }

    suspend fun updatePriceItem(item: PriceItemEntity) = withContext(Dispatchers.IO) { store.updatePriceItem(item) }

    suspend fun addPriceItem(item: PriceItemEntity) = withContext(Dispatchers.IO) { store.insertPriceItem(item) }

    // --- iPhone price table ---
    val iphonePrices: Flow<List<IphonePriceEntity>> = store.getIphonePrices()

    suspend fun seedIphonePricesIfEmpty() = withContext(Dispatchers.IO) {
        if (store.countIphonePrices() == 0) store.insertIphonePrices(com.example.util.IphoneDefaults.rows)
    }

    /** Inserts a new row (id 0) at the end of the table, or updates an existing one. */
    suspend fun saveIphonePrice(row: IphonePriceEntity) = withContext(Dispatchers.IO) {
        val toSave = if (row.id == 0L) row.copy(sortOrder = store.maxIphoneOrder() + 1) else row
        store.upsertIphonePrice(toSave)
    }

    suspend fun deleteIphonePrice(id: Long) = withContext(Dispatchers.IO) { store.deleteIphonePrice(id) }

    suspend fun replaceIphonePrices(rows: List<IphonePriceEntity>) = withContext(Dispatchers.IO) {
        db.withTransaction {
            store.clearIphonePrices()
            store.insertIphonePrices(rows)
        }
    }

    suspend fun resetIphonePrices() = withContext(Dispatchers.IO) {
        db.withTransaction {
            store.clearIphonePrices()
            store.insertIphonePrices(com.example.util.IphoneDefaults.rows)
        }
    }
    val suppliers: Flow<List<SupplierEntity>> = store.getAllSuppliers()
    val customers: Flow<List<CustomerEntity>> = store.getAllCustomers()

    suspend fun saveCustomer(customer: CustomerEntity) = withContext(Dispatchers.IO) {
        if (customer.id == 0L) store.insertCustomer(customer) else store.updateCustomer(customer)
    }

    suspend fun deleteCustomer(customer: CustomerEntity) = withContext(Dispatchers.IO) {
        store.deleteCustomer(customer)
    }
    val allJobs: Flow<List<JobCardEntity>> = jobs.getAllJobs()

    fun salesBetween(from: Long, to: Long) = store.getSalesBetween(from, to)
    fun saleItemsBetween(from: Long, to: Long) = store.getSaleItemsBetween(from, to)
    fun purchasesBetween(from: Long, to: Long) = store.getPurchasesBetween(from, to)
    fun movementsBetween(from: Long, to: Long) = store.getMovementsBetween(from, to)

    // --- Inventory ---
    suspend fun savePart(part: InventoryPartEntity): Long = withContext(Dispatchers.IO) {
        if (part.id == 0L) {
            inventory.insertPart(part.copy(updatedAt = System.currentTimeMillis()))
        } else {
            inventory.updatePart(part.copy(updatedAt = System.currentTimeMillis()))
            part.id
        }
    }

    suspend fun deletePart(part: InventoryPartEntity) = withContext(Dispatchers.IO) {
        inventory.deletePart(part)
    }

    /**
     * Buy-back / teardown: spreads the price paid for a donor device over the parts recovered from it
     * (in proportion to their selling price) and adds them to stock. Parts that already exist are restocked.
     */
    suspend fun registerDonor(
        deviceName: String,
        purchasePrice: Double,
        lines: List<DonorLine>
    ) = withContext(Dispatchers.IO) {
        val valid = lines.filter { it.name.isNotBlank() && it.quantity > 0 }
        require(valid.isNotEmpty()) { "No parts" }
        val weights = valid.map { it.salePrice.coerceAtLeast(0.0) * it.quantity }
        val totalWeight = weights.sum()
        val totalUnits = valid.sumOf { it.quantity }
        db.withTransaction {
            val now = System.currentTimeMillis()
            valid.forEachIndexed { i, line ->
                val lineCost = if (totalWeight > 0.0) {
                    purchasePrice * weights[i] / totalWeight
                } else {
                    purchasePrice * line.quantity / totalUnits
                }
                val unitCost = lineCost / line.quantity
                val existing = inventory.findByName(line.name.trim())
                val partId = if (existing != null) {
                    store.addStock(existing.id, line.quantity, now)
                    store.setPurchaseInfo(existing.id, unitCost, existing.supplierId, now)
                    existing.id
                } else {
                    inventory.insertPart(
                        InventoryPartEntity(
                            partName = line.name.trim(),
                            category = line.category.ifBlank { "Other" },
                            compatibleModels = deviceName.trim(),
                            quantityInStock = line.quantity,
                            minStockThreshold = 1,
                            purchaseCost = unitCost,
                            sellingPrice = line.salePrice,
                            locationRack = "",
                            updatedAt = now
                        )
                    )
                }
                store.insertPurchase(
                    PurchaseEntity(
                        supplierId = 0L,
                        supplierName = "♻ ${deviceName.trim()}",
                        partId = partId,
                        partName = line.name.trim(),
                        quantity = line.quantity,
                        unitCost = unitCost,
                        createdAt = now
                    )
                )
            }
        }
    }

    /**
     * Imports inventory rows. Each row: name, category, compatible models, stock, min stock, cost, price, barcode.
     * Existing parts (same barcode, otherwise same name) are updated; new ones are created.
     */
    suspend fun importInventoryRows(rows: List<List<String>>): CsvImportResult = withContext(Dispatchers.IO) {
        var created = 0
        var updated = 0
        var skipped = 0
        fun num(v: String?): Double? = v?.trim()?.replace(',', '.')?.toDoubleOrNull()
        db.withTransaction {
            val now = System.currentTimeMillis()
            rows.forEach { r ->
                val name = r.getOrNull(0)?.trim().orEmpty()
                if (name.isEmpty()) {
                    skipped++
                    return@forEach
                }
                val category = r.getOrNull(1)?.trim().orEmpty().ifBlank { "Other" }
                val models = r.getOrNull(2)?.trim().orEmpty()
                val stock = num(r.getOrNull(3))?.toInt()?.coerceAtLeast(0) ?: 0
                val minStock = num(r.getOrNull(4))?.toInt()?.coerceAtLeast(0) ?: 3
                val cost = num(r.getOrNull(5)) ?: 0.0
                val price = num(r.getOrNull(6)) ?: 0.0
                val barcode = r.getOrNull(7)?.trim().orEmpty()
                val existing = (if (barcode.isNotEmpty()) inventory.findByBarcode(barcode) else null)
                    ?: inventory.findByName(name)
                if (existing != null) {
                    inventory.updatePart(
                        existing.copy(
                            category = category,
                            compatibleModels = models.ifBlank { existing.compatibleModels },
                            quantityInStock = stock,
                            minStockThreshold = minStock,
                            purchaseCost = cost,
                            sellingPrice = price,
                            barcode = barcode.ifBlank { existing.barcode },
                            updatedAt = now
                        )
                    )
                    updated++
                } else {
                    inventory.insertPart(
                        InventoryPartEntity(
                            partName = name,
                            category = category,
                            compatibleModels = models,
                            quantityInStock = stock,
                            minStockThreshold = minStock,
                            purchaseCost = cost,
                            sellingPrice = price,
                            barcode = barcode,
                            updatedAt = now
                        )
                    )
                    created++
                }
            }
        }
        CsvImportResult(created, updated, skipped)
    }

    // --- Suppliers ---
    suspend fun saveSupplier(supplier: SupplierEntity) = withContext(Dispatchers.IO) {
        if (supplier.id == 0L) store.insertSupplier(supplier) else store.updateSupplier(supplier)
    }

    suspend fun deleteSupplier(supplier: SupplierEntity) = withContext(Dispatchers.IO) {
        store.deleteSupplier(supplier)
    }

    // --- Purchases (receiving stock) ---
    suspend fun receiveStock(
        partId: Long,
        supplier: SupplierEntity?,
        quantity: Int,
        unitCost: Double
    ) = withContext(Dispatchers.IO) {
        require(quantity > 0) { "Quantity must be greater than zero" }
        db.withTransaction {
            val part = store.getPart(partId) ?: throw IllegalStateException("Part not found")
            val now = System.currentTimeMillis()
            store.addStock(partId, quantity, now)
            store.setPurchaseInfo(partId, unitCost, supplier?.id ?: part.supplierId, now)
            store.insertPurchase(
                PurchaseEntity(
                    supplierId = supplier?.id ?: 0L,
                    supplierName = supplier?.name ?: "",
                    partId = partId,
                    partName = part.partName,
                    quantity = quantity,
                    unitCost = unitCost,
                    createdAt = now
                )
            )
        }
    }

    // --- Point of sale ---
    suspend fun checkout(
        lines: List<CartLine>,
        discount: Double,
        paymentMode: String,
        customerName: String
    ): Long = withContext(Dispatchers.IO) {
        require(lines.isNotEmpty()) { "The cart is empty" }
        db.withTransaction {
            val now = System.currentTimeMillis()
            val subtotal = lines.sumOf { it.lineTotal }
            val appliedDiscount = discount.coerceIn(0.0, subtotal)
            lines.filter { it.partId > 0L }.forEach { line ->
                val updated = store.deductStockSafe(line.partId, line.quantity, now)
                if (updated == 0) throw NotEnoughStockException(line.name)
            }
            val saleId = store.insertSale(
                SaleEntity(
                    customerName = customerName.trim(),
                    subtotal = subtotal,
                    discount = appliedDiscount,
                    total = subtotal - appliedDiscount,
                    costTotal = lines.sumOf { it.unitCost * it.quantity },
                    paymentMode = paymentMode,
                    createdAt = now
                )
            )
            store.insertSaleItems(
                lines.map {
                    SaleItemEntity(
                        saleId = saleId,
                        partId = it.partId,
                        name = it.name,
                        quantity = it.quantity,
                        unitPrice = it.unitPrice,
                        unitCost = it.unitCost
                    )
                }
            )
            saleId
        }
    }

    /** Cancels a sale and returns its items to stock. */
    suspend fun voidSale(saleId: Long) = withContext(Dispatchers.IO) {
        db.withTransaction {
            val now = System.currentTimeMillis()
            store.getSaleItems(saleId).filter { it.partId > 0L }.forEach {
                store.addStock(it.partId, it.quantity, now)
            }
            store.deleteSaleItems(saleId)
            store.deleteSale(saleId)
        }
    }

    // --- Cash register ---
    suspend fun addMovement(type: String, amount: Double, note: String) = withContext(Dispatchers.IO) {
        store.insertMovement(CashMovementEntity(type = type, amount = amount, note = note.trim()))
    }

    suspend fun deleteMovement(movement: CashMovementEntity) = withContext(Dispatchers.IO) {
        store.deleteMovement(movement)
    }

    // --- Parts used in a repair ---
    /** Takes [quantity] units out of stock and records them on the job card. */
    suspend fun usePartOnJob(jobId: Long, partId: Long, quantity: Int) = withContext(Dispatchers.IO) {
        require(quantity > 0) { "Quantity must be greater than zero" }
        db.withTransaction {
            val job = jobs.getJobByIdSync(jobId) ?: throw IllegalStateException("Job not found")
            val now = System.currentTimeMillis()
            val updated = store.deductStockSafe(partId, quantity, now)
            if (updated == 0) throw NotEnoughStockException(null)
            val newIds = List(quantity) { partId.toString() }
            val merged = (job.linkedPartIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() } + newIds)
                .joinToString(",")
            jobs.updateJob(job.copy(linkedPartIdsCsv = merged, updatedAt = now))
        }
    }

    /** Puts one unit of [partId] back into stock and removes it from the job card. */
    suspend fun returnPartFromJob(jobId: Long, partId: Long) = withContext(Dispatchers.IO) {
        db.withTransaction {
            val job = jobs.getJobByIdSync(jobId) ?: return@withTransaction
            val ids = job.linkedPartIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
            if (!ids.remove(partId.toString())) return@withTransaction
            val now = System.currentTimeMillis()
            store.addStock(partId, 1, now)
            jobs.updateJob(job.copy(linkedPartIdsCsv = ids.joinToString(","), updatedAt = now))
        }
    }
}

/** Thrown when a stock deduction fails; the UI turns it into a translated message. */
class NotEnoughStockException(val itemName: String?) : IllegalStateException("Not enough stock")
