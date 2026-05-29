package com.example.data

import android.content.Context
import androidx.room.*
import com.example.model.ScreenEdge
import com.example.model.GestureAction
import com.example.model.EdgeZone
import com.example.model.PieMenuItem
import com.example.model.GestureEventLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertZones(zones: List<ZoneConfigEntity>)

    @Query("DELETE FROM zone_configs WHERE id = :id")
    suspend fun deleteZone(id: String)
}

@Dao
interface PieMenuItemDao {
    @Query("SELECT * FROM pie_menu_items ORDER BY menuId, angleDegrees")
    fun observeAllPieItems(): Flow<List<PieMenuItemEntity>>

    @Query("SELECT * FROM pie_menu_items ORDER BY menuId, angleDegrees")
    suspend fun getAllPieItems(): List<PieMenuItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPieItems(items: List<PieMenuItemEntity>)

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
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "edgeflow_database"
                )
                .addCallback(DatabasePrepopulateCallback(context.applicationContext))
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

// Prepopulate implementation to provide elegant defaults
private class DatabasePrepopulateCallback(private val context: Context) : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        // Run prepopulate in a coroutine off-main-thread
        CoroutineScope(Dispatchers.IO).launch {
            val database = AppDatabase.getInstance(context)

            // 1. Prepopulate default zones
            val defaultZones = listOf(
                ZoneConfigEntity(
                    id = "left_full",
                    edge = "LEFT",
                    startFraction = 0.0f,
                    endFraction = 1.0f,
                    actionDbString = "BACK",
                    name = "Left Navigation Swipe"
                ),
                ZoneConfigEntity(
                    id = "right_top",
                    edge = "RIGHT",
                    startFraction = 0.0f,
                    endFraction = 0.35f,
                    actionDbString = "VOLUME_UP",
                    name = "Right Top (Volume Up)"
                ),
                ZoneConfigEntity(
                    id = "right_mid",
                    edge = "RIGHT",
                    startFraction = 0.35f,
                    endFraction = 0.70f,
                    actionDbString = "PIE_MENU:Launcher",
                    name = "Right Center (Pie Menu)"
                ),
                ZoneConfigEntity(
                    id = "right_bottom",
                    edge = "RIGHT",
                    startFraction = 0.70f,
                    endFraction = 1.0f,
                    actionDbString = "VOLUME_DOWN",
                    name = "Right Bottom (Volume Down)"
                )
            )
            database.zoneConfigDao().insertZones(defaultZones)

            // 2. Prepopulate circular launcher menu items
            val defaultPieItems = listOf(
                PieMenuItemEntity(
                    id = "pie_home",
                    menuId = "Launcher",
                    label = "Home",
                    actionDbString = "HOME",
                    angleDegrees = 0f
                ),
                PieMenuItemEntity(
                    id = "pie_recents",
                    menuId = "Launcher",
                    label = "Recents",
                    actionDbString = "RECENTS",
                    angleDegrees = 45f
                ),
                PieMenuItemEntity(
                    id = "pie_notifications",
                    menuId = "Launcher",
                    label = "Shade",
                    actionDbString = "NOTIFICATIONS",
                    angleDegrees = 90f
                ),
                PieMenuItemEntity(
                    id = "pie_quick_settings",
                    menuId = "Launcher",
                    label = "Toggles",
                    actionDbString = "QUICK_SETTINGS",
                    angleDegrees = 135f
                ),
                PieMenuItemEntity(
                    id = "pie_split",
                    menuId = "Launcher",
                    label = "Split",
                    actionDbString = "SPLIT_SCREEN",
                    angleDegrees = 180f
                )
            )
            database.pieMenuItemDao().insertPieItems(defaultPieItems)
        }
    }
}
