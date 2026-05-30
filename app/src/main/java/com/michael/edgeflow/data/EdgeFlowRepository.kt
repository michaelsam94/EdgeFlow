package com.michael.edgeflow.data

import android.content.Context
import android.content.SharedPreferences
import com.michael.edgeflow.model.DefaultEdgeConfiguration
import com.michael.edgeflow.model.ScreenEdge
import com.michael.edgeflow.model.GestureAction
import com.michael.edgeflow.model.EdgeZone
import com.michael.edgeflow.model.PieMenuItem
import com.michael.edgeflow.model.GestureEventLog
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

class EdgeFlowRepository(private val context: Context) {

    private companion object {
        const val KEY_EDGEFLOW_ENABLED = "edgeflow_enabled"
    }

    private val db = AppDatabase.getInstance(context)
    private val zoneDao = db.zoneConfigDao()
    private val pieDao = db.pieMenuItemDao()
    private val logDao = db.gestureLogDao()

    private val prefs: SharedPreferences = context.getSharedPreferences("edgeflow_preferences", Context.MODE_PRIVATE)

    // Fixed edge areas are runtime-canonical; DB rows are only retained for legacy repair.
    val observeZones: Flow<List<EdgeZone>> = zoneDao.observeAllZones().map { list ->
        DefaultEdgeConfiguration.canonicalZones(list.map { it.toDomain() })
    }

    // Flow of pie menu items
    val observePieItems: Flow<List<PieMenuItem>> = pieDao.observeAllPieItems().map { list ->
        list.map { it.toDomain() }
    }

    // Flow of logs
    fun observeRecentLogs(limit: Int = 100): Flow<List<GestureEventLog>> = logDao.observeRecentLogs(limit).map { list ->
        list.map { it.toDomain() }
    }

    suspend fun getAllZones(): List<EdgeZone> {
        return DefaultEdgeConfiguration.canonicalZones(zoneDao.getAllZones().map { it.toDomain() })
    }

    suspend fun saveZones(zones: List<EdgeZone>) {
        zoneDao.insertZones(zones.map { ZoneConfigEntity.fromDomain(it) })
    }

    suspend fun ensureDefaultEdgeConfiguration() {
        val defaultZones = DefaultEdgeConfiguration.zones()
        val defaultPieItems = defaultZones.flatMap { zone ->
            val menuId = (zone.action as? GestureAction.OpenPieMenu)?.menuId ?: return@flatMap emptyList()
            DefaultEdgeConfiguration.defaultItemsForMenu(menuId).map {
                PieMenuItemEntity.fromDomain(it, menuId)
            }
        }

        db.withTransaction {
            zoneDao.insertZones(defaultZones.map { ZoneConfigEntity.fromDomain(it) })
            pieDao.insertPieItemsIfAbsent(defaultPieItems)
        }
    }

    suspend fun deleteZone(id: String) {
        zoneDao.deleteZone(id)
    }

    suspend fun getAllPieItems(): List<PieMenuItem> {
        return pieDao.getAllPieItems().map { it.toDomain() }
    }

    suspend fun savePieItems(items: List<PieMenuItem>, menuId: String = "Launcher") {
        pieDao.insertPieItems(items.map { PieMenuItemEntity.fromDomain(it, menuId) })
    }

    suspend fun getPieItemsForMenu(menuId: String): List<PieMenuItem> {
        return DefaultEdgeConfiguration.canonicalItemsForMenu(
            menuId = menuId,
            storedItems = pieDao.getPieItemsForMenu(menuId).map { it.toDomain() }
        )
    }

    suspend fun savePieItemsForMenu(menuId: String, items: List<PieMenuItem>) {
        val canonicalItems = DefaultEdgeConfiguration.canonicalItemsForSave(menuId, items)
        db.withTransaction {
            pieDao.deletePieItemsForMenuExcept(menuId, canonicalItems.map { it.id })
            pieDao.insertPieItems(canonicalItems.map { PieMenuItemEntity.fromDomain(it, menuId) })
        }
    }

    suspend fun deletePieItem(id: String) {
        pieDao.deletePieItem(id)
    }

    suspend fun logGesture(edge: ScreenEdge, yFraction: Float, velocityX: Float, resolvedAction: GestureAction) {
        val entity = GestureLogEntity(
            timestamp = System.currentTimeMillis(),
            edge = edge.name,
            yFraction = yFraction,
            velocityX = velocityX,
            resolvedActionLabel = resolvedAction.label
        )
        logDao.insertLog(entity)
    }

    suspend fun clearAllLogs() {
        logDao.clearAllLogs()
    }

    // Preferences Management
    fun isHapticEnabled(): Boolean = prefs.getBoolean("haptic_enabled", true)
    fun setHapticEnabled(enabled: Boolean) = prefs.edit().putBoolean("haptic_enabled", enabled).apply()

    fun getHandleWidth(): Int {
        val width = prefs.getInt("handle_width", 12)
        return if (width == 8 || width == 24) 12 else width
    }
    fun setHandleWidth(width: Int) = prefs.edit().putInt("handle_width", width).apply()

    fun getHandleAlpha(): Float = prefs.getFloat("handle_alpha", 0.25f)
    fun setHandleAlpha(alpha: Float) = prefs.edit().putFloat("handle_alpha", alpha).apply()

    fun getHandleColorHex(): String = prefs.getString("handle_color_hex", "#1B6EF3") ?: "#1B6EF3"
    fun setHandleColorHex(hex: String) = prefs.edit().putString("handle_color_hex", hex).apply()

    fun isVisualFeedbackEnabled(): Boolean = prefs.getBoolean("visual_feedback", true)
    fun setVisualFeedbackEnabled(enabled: Boolean) = prefs.edit().putBoolean("visual_feedback", enabled).apply()

    private val _isEdgeFlowEnabledFlow = MutableStateFlow(isEdgeFlowEnabled())
    val isEdgeFlowEnabledFlow = _isEdgeFlowEnabledFlow.asStateFlow()

    fun isEdgeFlowEnabled(): Boolean = prefs.getBoolean(KEY_EDGEFLOW_ENABLED, true)
    fun setEdgeFlowEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_EDGEFLOW_ENABLED, enabled).apply()
        _isEdgeFlowEnabledFlow.value = enabled
    }

    // Service Status helpers (triggered when service connect/disconnect)
    private val _isServiceActive = MutableStateFlow(false)
    val isServiceActive = _isServiceActive.asStateFlow()

    fun setServiceActive(active: Boolean) {
        _isServiceActive.value = active
    }
}
