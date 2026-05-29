package com.michael.edgeflow.data

import android.content.Context
import androidx.room.*
import com.michael.edgeflow.model.DefaultEdgeConfiguration
import com.michael.edgeflow.model.ScreenEdge
import com.michael.edgeflow.model.GestureAction
import com.michael.edgeflow.model.EdgeZone
import com.michael.edgeflow.model.PieMenuItem
import com.michael.edgeflow.model.GestureEventLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import androidx.sqlite.db.SupportSQLiteDatabase

// 1. Entities
@Entity(tableName = "zone_configs")
data class ZoneConfigEntity(
    @PrimaryKey val id: String,
    val edge: String,
    val startFraction: Float,
    val endFraction: Float,
    val actionDbString: String,
    val name: String
) {
    fun toDomain(): EdgeZone = EdgeZone(
        id = id,
        edge = ScreenEdge.valueOf(edge),
        startFraction = startFraction,
        endFraction = endFraction,
        action = GestureAction.fromDbString(actionDbString),
        name = name
    )

    companion object {
        fun fromDomain(domain: EdgeZone): ZoneConfigEntity = ZoneConfigEntity(
            id = domain.id,
            edge = domain.edge.name,
            startFraction = domain.startFraction,
            endFraction = domain.endFraction,
            actionDbString = domain.action.toDbString(),
            name = domain.name
        )
    }
}

@Entity(tableName = "pie_menu_items")
data class PieMenuItemEntity(
    @PrimaryKey val id: String,
    val menuId: String,
    val label: String,
    val actionDbString: String,
    val angleDegrees: Float
) {
    fun toDomain(): PieMenuItem = PieMenuItem(
        id = id,
        label = label,
        action = GestureAction.fromDbString(actionDbString),
        angleDegrees = angleDegrees
    )

    companion object {
        fun fromDomain(domain: PieMenuItem, menuId: String): PieMenuItemEntity = PieMenuItemEntity(
            id = domain.id,
            menuId = menuId,
            label = domain.label,
            actionDbString = domain.action.toDbString(),
            angleDegrees = domain.angleDegrees
        )
    }
}

@Entity(tableName = "gesture_logs")
data class GestureLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val edge: String,
    val yFraction: Float,
    val velocityX: Float,
    val resolvedActionLabel: String
) {
    fun toDomain(): GestureEventLog = GestureEventLog(
        id = id,
        timestamp = timestamp,
        edge = ScreenEdge.valueOf(edge),
        yFraction = yFraction,
        velocityX = velocityX,
        resolvedActionLabel = resolvedActionLabel
    )

    companion object {
        fun fromDomain(domain: GestureEventLog): GestureLogEntity = GestureLogEntity(
            id = domain.id,
            timestamp = domain.timestamp,
            edge = domain.edge.name,
            yFraction = domain.yFraction,
            velocityX = domain.velocityX,
            resolvedActionLabel = domain.resolvedActionLabel
        )
    }
}

// 2. DAOs
@Dao
interface ZoneConfigDao {
    @Query("SELECT * FROM zone_configs")
    fun observeAllZones(): Flow<List<ZoneConfigEntity>>

    @Query("SELECT * FROM zone_configs")
    suspend fun getAllZones(): List<ZoneConfigEntity>

    @Query("SELECT * FROM zone_configs WHERE id = :id LIMIT 1")
    suspend fun getZoneById(id: String): ZoneConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertZones(zones: List<ZoneConfigEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertZonesIfAbsent(zones: List<ZoneConfigEntity>)

    @Query("DELETE FROM zone_configs WHERE id = :id")
    suspend fun deleteZone(id: String)
}

@Dao
interface PieMenuItemDao {
    @Query("SELECT * FROM pie_menu_items ORDER BY menuId, angleDegrees")
    fun observeAllPieItems(): Flow<List<PieMenuItemEntity>>

    @Query("SELECT * FROM pie_menu_items ORDER BY menuId, angleDegrees")
    suspend fun getAllPieItems(): List<PieMenuItemEntity>

    @Query("SELECT * FROM pie_menu_items WHERE menuId = :menuId ORDER BY angleDegrees, id")
    suspend fun getPieItemsForMenu(menuId: String): List<PieMenuItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPieItems(items: List<PieMenuItemEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPieItemsIfAbsent(items: List<PieMenuItemEntity>)

    @Query("DELETE FROM pie_menu_items WHERE menuId = :menuId AND id NOT IN (:canonicalIds)")
    suspend fun deletePieItemsForMenuExcept(menuId: String, canonicalIds: List<String>)

    @Query("DELETE FROM pie_menu_items WHERE id = :id")
    suspend fun deletePieItem(id: String)
}

@Dao
interface GestureLogDao {
    @Query("SELECT * FROM gesture_logs ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecentLogs(limit: Int): Flow<List<GestureLogEntity>>

    @Query("SELECT * FROM gesture_logs ORDER BY timestamp DESC")
    suspend fun getAllLogs(): List<GestureLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: GestureLogEntity)

    @Query("DELETE FROM gesture_logs WHERE timestamp < :cutoffTime")
    suspend fun clearLogsOlderThan(cutoffTime: Long)

    @Query("DELETE FROM gesture_logs")
    suspend fun clearAllLogs()
}

// 3. Database
@Database(
    entities = [ZoneConfigEntity::class, PieMenuItemEntity::class, GestureLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun zoneConfigDao(): ZoneConfigDao
    abstract fun pieMenuItemDao(): PieMenuItemDao
    abstract fun gestureLogDao(): GestureLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java,
                        "edgeflow_database"
                    )
                    .addCallback(DatabasePrepopulateCallback())
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

// Prepopulate implementation to provide elegant defaults
private class DatabasePrepopulateCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)

        DefaultEdgeConfiguration.zones()
            .map { ZoneConfigEntity.fromDomain(it) }
            .forEach { zone ->
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO zone_configs
                    (id, edge, startFraction, endFraction, actionDbString, name)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    arrayOf<Any?>(
                        zone.id,
                        zone.edge,
                        zone.startFraction,
                        zone.endFraction,
                        zone.actionDbString,
                        zone.name
                    )
                )
            }

        DefaultEdgeConfiguration.pieItemsByMenu()
            .flatMap { (menuId, items) ->
                items.map { PieMenuItemEntity.fromDomain(it, menuId) }
            }
            .forEach { item ->
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO pie_menu_items
                    (id, menuId, label, actionDbString, angleDegrees)
                    VALUES (?, ?, ?, ?, ?)
                    """.trimIndent(),
                    arrayOf<Any?>(
                        item.id,
                        item.menuId,
                        item.label,
                        item.actionDbString,
                        item.angleDegrees
                    )
                )
            }
    }
}
