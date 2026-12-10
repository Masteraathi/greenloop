package com.greenloop.data.local

import androidx.room.*

@Entity(tableName = "cached_products")
data class CachedProductEntity(
    @PrimaryKey val id: String,
    val qrCode: String,
    val name: String,
    val category: String,
    val materialInfo: String,
    val embodiedCo2e: Double,
    val cachedAtMillis: Long,
)

@Dao
interface ProductCacheDao {
    @Query("SELECT * FROM cached_products ORDER BY cachedAtMillis DESC LIMIT 10")
    suspend fun getRecentProducts(): List<CachedProductEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedProductEntity)
}

@Database(entities = [CachedProductEntity::class], version = 1, exportSchema = false)
abstract class GreenLoopDatabase : RoomDatabase() {
    abstract fun productCacheDao(): ProductCacheDao
}
