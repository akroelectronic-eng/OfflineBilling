package com.example.billing

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity
data class Item(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val price: Double, val unit: String = "KG")

@Entity
data class Bill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val total: Double,
    val cashierName: String = "",
    val cashierId: String = "",
    val shopName: String = "My Shop",
    val shopAddress: String = "",
    val shopPhone: String = ""
)

@Entity
data class BillLine(@PrimaryKey(autoGenerate = true) val id: Long = 0, val billId: Long, val name: String, val qty: Double, val price: Double, val unit: String = "KG")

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

@Database(entities = [Item::class, Bill::class, BillLine::class], version = 3, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): ShopDao
    companion object {
        @Volatile private var inst: AppDb? = null
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Item ADD COLUMN unit TEXT NOT NULL DEFAULT 'KG'")
                db.execSQL("ALTER TABLE BillLine ADD COLUMN unit TEXT NOT NULL DEFAULT 'KG'")
            }
        }
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Bill ADD COLUMN cashierName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE Bill ADD COLUMN cashierId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE Bill ADD COLUMN shopName TEXT NOT NULL DEFAULT 'My Shop'")
                db.execSQL("ALTER TABLE Bill ADD COLUMN shopAddress TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE Bill ADD COLUMN shopPhone TEXT NOT NULL DEFAULT ''")
            }
        }
        fun get(c: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, AppDb::class.java, "shop.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { inst = it }
        }
    }
}
