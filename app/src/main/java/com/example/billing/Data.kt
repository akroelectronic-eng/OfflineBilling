package com.example.billing

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity
data class Item(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val price: Double
)

@Entity
data class Bill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val total: Double
)

@Entity
data class BillLine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val billId: Long,
    val name: String,
    val qty: Double,
    val price: Double
)

@Dao
interface ShopDao {
    @Query("SELECT * FROM Item ORDER BY name") fun items(): Flow<List<Item>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveItem(i: Item)
    @Delete suspend fun deleteItem(i: Item)
    @Insert suspend fun insertBill(b: Bill): Long
    @Insert suspend fun insertLines(l: List<BillLine>)
    @Query("SELECT * FROM Bill ORDER BY time DESC") fun bills(): Flow<List<Bill>>
    @Query("SELECT * FROM BillLine WHERE billId = :billId") suspend fun lines(billId: Long): List<BillLine>
}

@Database(entities = [Item::class, Bill::class, BillLine::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): ShopDao

    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(c: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, AppDb::class.java, "shop.db")
                .build().also { inst = it }
        }
    }
}
