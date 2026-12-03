package com.iyonzkasir.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.iyonzkasir.core.newUuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        OutletEntity::class, StoreTableEntity::class, StaffEntity::class, CategoryEntity::class,
        ProductEntity::class, OutletStockEntity::class, StockMovementEntity::class,
        BundleEntity::class, BundleGroupEntity::class, BundleOptionEntity::class,
        OrderEntity::class, OrderItemEntity::class, ExpenseCategoryEntity::class,
        ExpenseEntity::class, ShiftEntity::class, MemberEntity::class,
        MemberTxEntity::class, VoucherEntity::class, WebOrderInboxEntity::class,
        AuditEntryEntity::class, LocalPrefEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class IyonzDatabase : RoomDatabase() {
    abstract fun outletDao(): OutletDao
    abstract fun tableDao(): TableDao
    abstract fun staffDao(): StaffDao
    abstract fun categoryDao(): CategoryDao
    abstract fun productDao(): ProductDao
    abstract fun stockDao(): StockDao
    abstract fun bundleDao(): BundleDao
    abstract fun orderDao(): OrderDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun shiftDao(): ShiftDao
    abstract fun crmDao(): CrmDao
    abstract fun webOrderDao(): WebOrderDao
    abstract fun auditDao(): AuditDao
    abstract fun localPrefDao(): LocalPrefDao

    companion object {
        const val DB_NAME = "iyonzkasir_v2.db"

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE outlets ADD COLUMN webSlug TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN unit TEXT NOT NULL DEFAULT 'pcs'")
                db.execSQL("ALTER TABLE products ADD COLUMN wholesaleMinQty INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE products ADD COLUMN wholesalePrice INTEGER NOT NULL DEFAULT 0")

                db.execSQL("CREATE TABLE IF NOT EXISTS outlet_stocks_new (id TEXT NOT NULL PRIMARY KEY, businessId TEXT NOT NULL, outletId TEXT NOT NULL, productId TEXT NOT NULL, available INTEGER NOT NULL, stockQty REAL NOT NULL, minStock REAL NOT NULL, updatedAt INTEGER NOT NULL, syncStatus TEXT NOT NULL)")
                db.execSQL("INSERT INTO outlet_stocks_new (id, businessId, outletId, productId, available, stockQty, minStock, updatedAt, syncStatus) SELECT id, businessId, outletId, productId, available, CAST(stockQty AS REAL), CAST(minStock AS REAL), updatedAt, syncStatus FROM outlet_stocks")
                db.execSQL("DROP TABLE outlet_stocks")
                db.execSQL("ALTER TABLE outlet_stocks_new RENAME TO outlet_stocks")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_outlet_stocks_outletId_productId ON outlet_stocks (outletId, productId)")

                db.execSQL("CREATE TABLE IF NOT EXISTS stock_movements_new (id TEXT NOT NULL PRIMARY KEY, businessId TEXT NOT NULL, outletId TEXT NOT NULL, productId TEXT NOT NULL, productName TEXT NOT NULL, moveType TEXT NOT NULL, delta REAL NOT NULL, beforeQty REAL NOT NULL, afterQty REAL NOT NULL, note TEXT NOT NULL, orderId TEXT NOT NULL, staffId TEXT NOT NULL, staffName TEXT NOT NULL, timestamp INTEGER NOT NULL, syncStatus TEXT NOT NULL)")
                db.execSQL("INSERT INTO stock_movements_new (id, businessId, outletId, productId, productName, moveType, delta, beforeQty, afterQty, note, orderId, staffId, staffName, timestamp, syncStatus) SELECT id, businessId, outletId, productId, productName, moveType, CAST(delta AS REAL), CAST(beforeQty AS REAL), CAST(afterQty AS REAL), note, orderId, staffId, staffName, timestamp, syncStatus FROM stock_movements")
                db.execSQL("DROP TABLE stock_movements")
                db.execSQL("ALTER TABLE stock_movements_new RENAME TO stock_movements")

                db.execSQL("CREATE TABLE IF NOT EXISTS order_items_new (id TEXT NOT NULL PRIMARY KEY, orderId TEXT NOT NULL, productId TEXT NOT NULL, bundleId TEXT NOT NULL, isBundleHeader INTEGER NOT NULL, isBundleComponent INTEGER NOT NULL, parentItemId TEXT NOT NULL, name TEXT NOT NULL, unitPrice INTEGER NOT NULL, unitCostHpp INTEGER NOT NULL, qty REAL NOT NULL, unit TEXT NOT NULL, lineTotal INTEGER NOT NULL, note TEXT NOT NULL, picksJson TEXT NOT NULL)")
                db.execSQL("INSERT INTO order_items_new (id, orderId, productId, bundleId, isBundleHeader, isBundleComponent, parentItemId, name, unitPrice, unitCostHpp, qty, unit, lineTotal, note, picksJson) SELECT id, orderId, productId, bundleId, isBundleHeader, isBundleComponent, parentItemId, name, unitPrice, unitCostHpp, CAST(qty AS REAL), '', lineTotal, note, picksJson FROM order_items")
                db.execSQL("DROP TABLE order_items")
                db.execSQL("ALTER TABLE order_items_new RENAME TO order_items")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_order_items_orderId ON order_items (orderId)")

                db.execSQL("CREATE TABLE IF NOT EXISTS store_tables (id TEXT NOT NULL PRIMARY KEY, businessId TEXT NOT NULL, outletId TEXT NOT NULL, name TEXT NOT NULL, area TEXT NOT NULL, capacity INTEGER NOT NULL, sortOrder INTEGER NOT NULL, active INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deletedAt INTEGER, syncStatus TEXT NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_store_tables_outletId ON store_tables (outletId)")
            }
        }

        @Volatile
        private var INSTANCE: IyonzDatabase? = null

        fun get(context: Context): IyonzDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDb(context.applicationContext).also { INSTANCE = it }
            }
        }

        fun closeAndReset() {
            synchronized(this) {
                try { INSTANCE?.close() } catch (_: Exception) {}
                INSTANCE = null
            }
        }

        private fun buildDb(appContext: Context): IyonzDatabase {
            return Room.databaseBuilder(appContext, IyonzDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedDefaultsIfNeeded(get(appContext))
                        }
                    }
                }).build()
        }

        suspend fun seedDefaultsIfNeeded(db: IyonzDatabase) {
            if (db.expenseDao().categoryCount() == 0) {
                val defaults = listOf(
                    Triple("Bahan Baku / Belanja Pasar", "📦", "#43A047"),
                    Triple("Gaji / Uang Harian Karyawan", "👥", "#1E88E5"),
                    Triple("Sewa Tempat / Lapak", "🏠", "#8E24AA"),
                    Triple("Listrik, Air & Gas", "💡", "#F9A825"),
                    Triple("Bensin & Transport", "🚗", "#FB8C00"),
                    Triple("Kemasan / Plastik / Cup", "🥤", "#00897B"),
                    Triple("Alat & Perbaikan", "🔧", "#546E7A"),
                    Triple("Lain-lain", "📝", "#6D4C41")
                ).mapIndexed { idx, (name, icon, color) ->
                    ExpenseCategoryEntity(
                        id = newUuid(), name = name, icon = icon,
                        colorHex = color, sortOrder = idx, isDefault = true
                    )
                }
                db.expenseDao().upsertCategories(defaults)
            }
        }
    }
}
