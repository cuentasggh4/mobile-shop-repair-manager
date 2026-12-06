package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.entity.CashMovementEntity
import com.example.data.entity.CustomerEntity
import com.example.data.entity.InventoryPartEntity
import com.example.data.entity.IphonePriceEntity
import com.example.data.entity.PriceItemEntity
import com.example.data.entity.PurchaseEntity
import com.example.data.entity.SaleEntity
import com.example.data.entity.SaleItemEntity
import com.example.data.entity.SupplierEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StoreDao {

    // --- Customers ---
    @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE ASC")
    fun getAllCustomers(): Flow<List<CustomerEntity>>

    @Insert
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Delete
    suspend fun deleteCustomer(customer: CustomerEntity)

    // --- Suppliers ---
    @Query("SELECT * FROM suppliers ORDER BY name COLLATE NOCASE ASC")
    fun getAllSuppliers(): Flow<List<SupplierEntity>>

    @Insert
    suspend fun insertSupplier(supplier: SupplierEntity): Long

    @Update
    suspend fun updateSupplier(supplier: SupplierEntity)

    @Delete
    suspend fun deleteSupplier(supplier: SupplierEntity)

    // --- Sales ---
    @Insert
    suspend fun insertSale(sale: SaleEntity): Long

    @Insert
    suspend fun insertSaleItems(items: List<SaleItemEntity>)

    @Query("SELECT * FROM sales WHERE createdAt >= :from AND createdAt < :to ORDER BY createdAt DESC")
    fun getSalesBetween(from: Long, to: Long): Flow<List<SaleEntity>>

    @Query(
        "SELECT si.* FROM sale_items si INNER JOIN sales s ON s.id = si.saleId " +
            "WHERE s.createdAt >= :from AND s.createdAt < :to"
    )
    fun getSaleItemsBetween(from: Long, to: Long): Flow<List<SaleItemEntity>>

    @Query("SELECT * FROM sale_items WHERE saleId = :saleId")
    suspend fun getSaleItems(saleId: Long): List<SaleItemEntity>

    @Query("DELETE FROM sale_items WHERE saleId = :saleId")
    suspend fun deleteSaleItems(saleId: Long)

    @Query("DELETE FROM sales WHERE id = :saleId")
    suspend fun deleteSale(saleId: Long)

    // --- Purchases ---
    @Insert
    suspend fun insertPurchase(purchase: PurchaseEntity): Long

    @Query("SELECT * FROM purchases WHERE createdAt >= :from AND createdAt < :to ORDER BY createdAt DESC")
    fun getPurchasesBetween(from: Long, to: Long): Flow<List<PurchaseEntity>>

    // --- Supplier price lists (quoter) ---
    @Insert
    suspend fun insertPriceItems(items: List<PriceItemEntity>)

    @Query("DELETE FROM price_items")
    suspend fun clearPriceItems()

    @Query("SELECT * FROM price_items ORDER BY name")
    fun getPriceItems(): Flow<List<PriceItemEntity>>

    @Update
    suspend fun updatePriceItem(item: PriceItemEntity)

    @Insert
    suspend fun insertPriceItem(item: PriceItemEntity): Long

    // --- iPhone price table ---
    @Query("SELECT * FROM iphone_prices ORDER BY sortOrder, id")
    fun getIphonePrices(): Flow<List<IphonePriceEntity>>

    @Query("SELECT COUNT(*) FROM iphone_prices")
    suspend fun countIphonePrices(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIphonePrice(row: IphonePriceEntity): Long

    @Insert
    suspend fun insertIphonePrices(rows: List<IphonePriceEntity>)

    @Query("DELETE FROM iphone_prices WHERE id = :id")
    suspend fun deleteIphonePrice(id: Long)

    @Query("DELETE FROM iphone_prices")
    suspend fun clearIphonePrices()

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM iphone_prices")
    suspend fun maxIphoneOrder(): Int

    // --- Cash movements ---
    @Insert
    suspend fun insertMovement(movement: CashMovementEntity): Long

    @Delete
    suspend fun deleteMovement(movement: CashMovementEntity)

    @Query("SELECT * FROM cash_movements WHERE createdAt >= :from AND createdAt < :to ORDER BY createdAt DESC")
    fun getMovementsBetween(from: Long, to: Long): Flow<List<CashMovementEntity>>

    // --- Stock helpers (used inside transactions) ---
    @Query("SELECT * FROM inventory_parts WHERE id = :id")
    suspend fun getPart(id: Long): InventoryPartEntity?

    @Query(
        "UPDATE inventory_parts SET quantityInStock = quantityInStock - :amount, updatedAt = :now " +
            "WHERE id = :id AND quantityInStock >= :amount"
    )
    suspend fun deductStockSafe(id: Long, amount: Int, now: Long): Int

    @Query("UPDATE inventory_parts SET quantityInStock = quantityInStock + :amount, updatedAt = :now WHERE id = :id")
    suspend fun addStock(id: Long, amount: Int, now: Long): Int

    @Query(
        "UPDATE inventory_parts SET purchaseCost = :cost, supplierId = :supplierId, updatedAt = :now WHERE id = :id"
    )
    suspend fun setPurchaseInfo(id: Long, cost: Double, supplierId: Long, now: Long): Int
}
