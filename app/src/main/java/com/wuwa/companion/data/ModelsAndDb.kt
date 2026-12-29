package com.wuwa.companion.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(tableName = "regions")
data class RegionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isStarterFriendly: Boolean
)

@Entity(tableName = "points")
data class PointEntity(
    @PrimaryKey val id: String,
    val regionId: String,
    val title: String,
    val category: String,
    val astriteReward: Int,
    val x: Float,
    val y: Float,
    val requiresStory: Boolean,
    val notes: String,
    val isCollected: Boolean = false
)

@Dao
interface CompanionDao {
    @Query("SELECT * FROM regions ORDER BY name ASC")
    suspend fun getRegions(): List<RegionEntity>

    @Query("SELECT * FROM points")
    suspend fun getAllPoints(): List<PointEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRegions(items: List<RegionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPoints(items: List<PointEntity>)

    @Query("UPDATE points SET isCollected = :collected WHERE id = :pointId")
    suspend fun setCollected(pointId: String, collected: Boolean)
}

@Database(
    entities = [RegionEntity::class, PointEntity::class],
    version = 1,
    exportSchema = false
)
abstract class CompanionDatabase : RoomDatabase() {
    abstract fun dao(): CompanionDao

    companion object {
        @Volatile
        private var INSTANCE: CompanionDatabase? = null

        fun getInstance(context: Context): CompanionDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CompanionDatabase::class.java,
                    "wuwa_companion.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
