# EdgeFlow 30-Action Hold-Swipe Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build six fixed edge areas, each opening its own five-action menu after `hold + swipe inward`, for 30 configurable actions total.

**Architecture:** Keep the existing Room tables and reuse `GestureAction.OpenPieMenu(menuId)` as the zone action. Add pure Kotlin helpers for default configuration and hold-swipe recognition so behavior can be tested outside the accessibility service, then wire them into `EdgeOverlayService` and the Compose zone editor.

**Tech Stack:** Kotlin, Android AccessibilityService overlays, Jetpack Compose, Room, JUnit/Robolectric, Gradle.

---

## File Map

- Create `app/src/main/java/com/michael/edgeflow/model/DefaultEdgeConfiguration.kt`: owns fixed six-zone ids, fractions, menu ids, and 30 default menu items.
- Create `app/src/main/java/com/michael/edgeflow/service/EdgeGestureRecognizer.kt`: pure recognizer for hold-armed inward swipe decisions.
- Modify `app/src/main/java/com/michael/edgeflow/data/AppDatabase.kt`: seed six zones and 30 items using `DefaultEdgeConfiguration`.
- Modify `app/src/main/java/com/michael/edgeflow/data/EdgeFlowRepository.kt`: add startup repair and menu-item lookup by menu id.
- Modify `app/src/main/java/com/michael/edgeflow/service/EdgeOverlayService.kt`: remove plain-swipe execution, require hold plus inward swipe, open the matched area menu.
- Modify `app/src/main/java/com/michael/edgeflow/MainActivity.kt`: show six fixed areas and edit five actions for the selected area.
- Create `app/src/test/java/com/michael/edgeflow/model/DefaultEdgeConfigurationTest.kt`: verifies six zones and 30 default items.
- Create `app/src/test/java/com/michael/edgeflow/service/EdgeGestureRecognizerTest.kt`: verifies plain swipe and hold-only do nothing, hold plus inward swipe opens.

### Task 1: Default Configuration

**Files:**
- Create: `app/src/main/java/com/michael/edgeflow/model/DefaultEdgeConfiguration.kt`
- Create: `app/src/test/java/com/michael/edgeflow/model/DefaultEdgeConfigurationTest.kt`

- [ ] **Step 1: Write the failing default configuration test**

```kotlin
package com.michael.edgeflow.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultEdgeConfigurationTest {
    @Test
    fun `default zones cover three equal areas on both edges`() {
        val zones = DefaultEdgeConfiguration.zones()

        assertEquals(6, zones.size)
        assertEquals(listOf("left_top", "left_middle", "left_bottom"), zones.filter { it.edge == ScreenEdge.LEFT }.map { it.id })
        assertEquals(listOf("right_top", "right_middle", "right_bottom"), zones.filter { it.edge == ScreenEdge.RIGHT }.map { it.id })
        assertEquals(0.0f, zones.first { it.id == "left_top" }.startFraction, 0.0001f)
        assertEquals(1f / 3f, zones.first { it.id == "left_top" }.endFraction, 0.0001f)
        assertEquals(1f / 3f, zones.first { it.id == "left_middle" }.startFraction, 0.0001f)
        assertEquals(2f / 3f, zones.first { it.id == "left_middle" }.endFraction, 0.0001f)
        assertEquals(2f / 3f, zones.first { it.id == "left_bottom" }.startFraction, 0.0001f)
        assertEquals(1f, zones.first { it.id == "left_bottom" }.endFraction, 0.0001f)
    }

    @Test
    fun `each default zone opens a unique five item menu`() {
        val zones = DefaultEdgeConfiguration.zones()
        val menuIds = zones.map { (it.action as GestureAction.OpenPieMenu).menuId }
        val itemsByMenu = DefaultEdgeConfiguration.pieItemsByMenu()

        assertEquals(6, menuIds.distinct().size)
        menuIds.forEach { menuId ->
            assertEquals(5, itemsByMenu.getValue(menuId).size)
        }
        assertEquals(30, itemsByMenu.values.sumOf { it.size })
        assertTrue(itemsByMenu.values.flatten().all { it.action !is GestureAction.OpenPieMenu })
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests com.michael.edgeflow.model.DefaultEdgeConfigurationTest`

Expected: FAIL because `DefaultEdgeConfiguration` does not exist.

- [ ] **Step 3: Add default configuration helper**

```kotlin
package com.michael.edgeflow.model

object DefaultEdgeConfiguration {
    private const val TOP_END = 1f / 3f
    private const val MIDDLE_END = 2f / 3f

    val fixedZoneIds = listOf(
        "left_top",
        "left_middle",
        "left_bottom",
        "right_top",
        "right_middle",
        "right_bottom"
    )

    fun menuIdForZone(zoneId: String): String = "menu_$zoneId"

    fun zones(): List<EdgeZone> = listOf(
        zone("left_top", ScreenEdge.LEFT, 0f, TOP_END, "Left Top"),
        zone("left_middle", ScreenEdge.LEFT, TOP_END, MIDDLE_END, "Left Middle"),
        zone("left_bottom", ScreenEdge.LEFT, MIDDLE_END, 1f, "Left Bottom"),
        zone("right_top", ScreenEdge.RIGHT, 0f, TOP_END, "Right Top"),
        zone("right_middle", ScreenEdge.RIGHT, TOP_END, MIDDLE_END, "Right Middle"),
        zone("right_bottom", ScreenEdge.RIGHT, MIDDLE_END, 1f, "Right Bottom")
    )

    fun pieItemsByMenu(): Map<String, List<PieMenuItem>> = zones().associate { zone ->
        val menuId = menuIdForZone(zone.id)
        menuId to defaultActionsFor(zone.id).mapIndexed { index, action ->
            PieMenuItem(
                id = "${menuId}_item_$index",
                label = action.label,
                action = action,
                angleDegrees = index * 45f
            )
        }
    }

    fun defaultItemsForMenu(menuId: String): List<PieMenuItem> {
        return pieItemsByMenu()[menuId] ?: fallbackItems(menuId)
    }

    private fun zone(id: String, edge: ScreenEdge, start: Float, end: Float, name: String): EdgeZone {
        return EdgeZone(
            id = id,
            edge = edge,
            startFraction = start,
            endFraction = end,
            action = GestureAction.OpenPieMenu(menuIdForZone(id)),
            name = name
        )
    }

    private fun defaultActionsFor(zoneId: String): List<GestureAction> {
        return when (zoneId) {
            "left_top" -> listOf(GestureAction.Back, GestureAction.Home, GestureAction.Recents, GestureAction.Notifications, GestureAction.QuickSettings)
            "left_middle" -> listOf(GestureAction.Back, GestureAction.VolumeDown, GestureAction.VolumeUp, GestureAction.Home, GestureAction.Recents)
            "left_bottom" -> listOf(GestureAction.Back, GestureAction.Home, GestureAction.SplitScreen, GestureAction.Notifications, GestureAction.QuickSettings)
            "right_top" -> listOf(GestureAction.Home, GestureAction.Recents, GestureAction.Notifications, GestureAction.QuickSettings, GestureAction.Back)
            "right_middle" -> listOf(GestureAction.VolumeUp, GestureAction.VolumeDown, GestureAction.Home, GestureAction.Recents, GestureAction.Back)
            "right_bottom" -> listOf(GestureAction.SplitScreen, GestureAction.Home, GestureAction.Recents, GestureAction.Notifications, GestureAction.Back)
            else -> fallbackActions()
        }
    }

    private fun fallbackItems(menuId: String): List<PieMenuItem> {
        return fallbackActions().mapIndexed { index, action ->
            PieMenuItem("${menuId}_fallback_$index", action.label, action, index * 45f)
        }
    }

    private fun fallbackActions(): List<GestureAction> = listOf(
        GestureAction.Back,
        GestureAction.Home,
        GestureAction.Recents,
        GestureAction.Notifications,
        GestureAction.QuickSettings
    )
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests com.michael.edgeflow.model.DefaultEdgeConfigurationTest`

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/michael/edgeflow/model/DefaultEdgeConfiguration.kt app/src/test/java/com/michael/edgeflow/model/DefaultEdgeConfigurationTest.kt
git commit -m "feat: add fixed edge defaults"
```

### Task 2: Gesture Recognizer

**Files:**
- Create: `app/src/main/java/com/michael/edgeflow/service/EdgeGestureRecognizer.kt`
- Create: `app/src/test/java/com/michael/edgeflow/service/EdgeGestureRecognizerTest.kt`

- [ ] **Step 1: Write the failing recognizer tests**

```kotlin
package com.michael.edgeflow.service

import com.michael.edgeflow.model.ScreenEdge
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeGestureRecognizerTest {
    @Test
    fun `plain inward swipe is ignored when hold is not armed`() {
        val recognizer = EdgeGestureRecognizer(thresholdPx = 40f)

        assertFalse(recognizer.shouldOpenMenu(ScreenEdge.LEFT, holdArmed = false, deltaX = 90f))
        assertFalse(recognizer.shouldOpenMenu(ScreenEdge.RIGHT, holdArmed = false, deltaX = -90f))
    }

    @Test
    fun `hold without inward swipe is ignored`() {
        val recognizer = EdgeGestureRecognizer(thresholdPx = 40f)

        assertFalse(recognizer.shouldOpenMenu(ScreenEdge.LEFT, holdArmed = true, deltaX = 10f))
        assertFalse(recognizer.shouldOpenMenu(ScreenEdge.RIGHT, holdArmed = true, deltaX = -10f))
    }

    @Test
    fun `hold plus inward swipe opens menu`() {
        val recognizer = EdgeGestureRecognizer(thresholdPx = 40f)

        assertTrue(recognizer.shouldOpenMenu(ScreenEdge.LEFT, holdArmed = true, deltaX = 55f))
        assertTrue(recognizer.shouldOpenMenu(ScreenEdge.RIGHT, holdArmed = true, deltaX = -55f))
    }

    @Test
    fun `outward swipe is ignored even after hold`() {
        val recognizer = EdgeGestureRecognizer(thresholdPx = 40f)

        assertFalse(recognizer.shouldOpenMenu(ScreenEdge.LEFT, holdArmed = true, deltaX = -55f))
        assertFalse(recognizer.shouldOpenMenu(ScreenEdge.RIGHT, holdArmed = true, deltaX = 55f))
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests com.michael.edgeflow.service.EdgeGestureRecognizerTest`

Expected: FAIL because `EdgeGestureRecognizer` does not exist.

- [ ] **Step 3: Add recognizer implementation**

```kotlin
package com.michael.edgeflow.service

import com.michael.edgeflow.model.ScreenEdge

class EdgeGestureRecognizer(private val thresholdPx: Float) {
    fun shouldOpenMenu(edge: ScreenEdge, holdArmed: Boolean, deltaX: Float): Boolean {
        if (!holdArmed) return false
        return when (edge) {
            ScreenEdge.LEFT -> deltaX > thresholdPx
            ScreenEdge.RIGHT -> deltaX < -thresholdPx
        }
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests com.michael.edgeflow.service.EdgeGestureRecognizerTest`

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/michael/edgeflow/service/EdgeGestureRecognizer.kt app/src/test/java/com/michael/edgeflow/service/EdgeGestureRecognizerTest.kt
git commit -m "feat: add hold swipe recognizer"
```

### Task 3: Database Defaults And Repair

**Files:**
- Modify: `app/src/main/java/com/michael/edgeflow/data/AppDatabase.kt`
- Modify: `app/src/main/java/com/michael/edgeflow/data/EdgeFlowRepository.kt`

- [ ] **Step 1: Update database prepopulate code**

Replace the existing hard-coded `defaultZones` and `defaultPieItems` blocks in `DatabasePrepopulateCallback.onCreate` with:

```kotlin
val defaultZones = DefaultEdgeConfiguration.zones().map { ZoneConfigEntity.fromDomain(it) }
database.zoneConfigDao().insertZones(defaultZones)

val defaultPieItems = DefaultEdgeConfiguration.pieItemsByMenu().flatMap { (menuId, items) ->
    items.map { PieMenuItemEntity.fromDomain(it, menuId) }
}
database.pieMenuItemDao().insertPieItems(defaultPieItems)
```

Add this import at the top of `AppDatabase.kt`:

```kotlin
import com.michael.edgeflow.model.DefaultEdgeConfiguration
```

- [ ] **Step 2: Add DAO query helpers**

Add these methods to `ZoneConfigDao`:

```kotlin
@Query("SELECT * FROM zone_configs WHERE id = :id LIMIT 1")
suspend fun getZoneById(id: String): ZoneConfigEntity?
```

Add these methods to `PieMenuItemDao`:

```kotlin
@Query("SELECT * FROM pie_menu_items WHERE menuId = :menuId ORDER BY angleDegrees")
suspend fun getPieItemsForMenu(menuId: String): List<PieMenuItemEntity>
```

- [ ] **Step 3: Add repository repair and menu lookup**

Add this import to `EdgeFlowRepository.kt`:

```kotlin
import com.michael.edgeflow.model.DefaultEdgeConfiguration
```

Add these methods inside `EdgeFlowRepository`:

```kotlin
suspend fun ensureDefaultEdgeConfiguration() {
    val defaultZones = DefaultEdgeConfiguration.zones()
    defaultZones.forEach { zone ->
        if (zoneDao.getZoneById(zone.id) == null) {
            zoneDao.insertZones(listOf(ZoneConfigEntity.fromDomain(zone)))
        }
        val menuId = (zone.action as GestureAction.OpenPieMenu).menuId
        if (pieDao.getPieItemsForMenu(menuId).isEmpty()) {
            pieDao.insertPieItems(DefaultEdgeConfiguration.defaultItemsForMenu(menuId).map {
                PieMenuItemEntity.fromDomain(it, menuId)
            })
        }
    }
}

suspend fun getPieItemsForMenu(menuId: String): List<PieMenuItem> {
    return pieDao.getPieItemsForMenu(menuId).map { it.toDomain() }
}

suspend fun savePieItemsForMenu(menuId: String, items: List<PieMenuItem>) {
    pieDao.insertPieItems(items.map { PieMenuItemEntity.fromDomain(it, menuId) })
}
```

- [ ] **Step 4: Call repair from app startup and service startup**

In `MainActivity.onCreate`, after `repository = EdgeFlowApplication.getRepository()`, add:

```kotlin
lifecycleScope.launch(Dispatchers.IO) {
    repository.ensureDefaultEdgeConfiguration()
}
```

Add this import to `MainActivity.kt`:

```kotlin
import androidx.lifecycle.lifecycleScope
```

In `EdgeOverlayService.onServiceConnected`, before `recreateHandles()`, add:

```kotlin
serviceScope.launch(Dispatchers.IO) {
    repository.ensureDefaultEdgeConfiguration()
}
```

- [ ] **Step 5: Run database-related unit tests**

Run: `./gradlew testDebugUnitTest --tests com.michael.edgeflow.model.DefaultEdgeConfigurationTest`

Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/michael/edgeflow/data/AppDatabase.kt app/src/main/java/com/michael/edgeflow/data/EdgeFlowRepository.kt app/src/main/java/com/michael/edgeflow/MainActivity.kt app/src/main/java/com/michael/edgeflow/service/EdgeOverlayService.kt
git commit -m "feat: seed fixed edge menus"
```

### Task 4: Service Hold-Swipe Menu Opening

**Files:**
- Modify: `app/src/main/java/com/michael/edgeflow/service/EdgeOverlayService.kt`

- [ ] **Step 1: Add recognizer field**

Inside `EdgeHandleView`, replace:

```kotlin
private val swipeThresholdPx = 40f
private val holdTimeoutMs = 280L
```

with:

```kotlin
private val swipeThresholdPx = 40f
private val holdTimeoutMs = 280L
private val gestureRecognizer = EdgeGestureRecognizer(swipeThresholdPx)
```

- [ ] **Step 2: Change hold runnable to arm only**

Replace the current `holdRunnable` body with:

```kotlin
private val holdRunnable = Runnable {
    isHoldTriggered = true
    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    vibrator?.let {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            it.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            it.vibrate(50)
        }
    }
}
```

- [ ] **Step 3: Remove early swipe execution path**

In `ACTION_MOVE`, replace the current threshold logic with:

```kotlin
if (gestureRecognizer.shouldOpenMenu(edge, isHoldTriggered, dx)) {
    val yFrac = downY / height.toFloat().coerceAtLeast(1f)
    handleTriggerAction(edge, yFrac, downX, downY, swipeAndHold = true)
    isGestureActive = false
    gestureHandler.removeCallbacks(holdRunnable)
}
```

- [ ] **Step 4: Make release cancel instead of execute**

In `ACTION_UP, ACTION_CANCEL`, replace the current `if (isGestureActive && !isHoldTriggered)` block with:

```kotlin
if (isGestureActive) {
    gestureHandler.removeCallbacks(holdRunnable)
}
```

- [ ] **Step 5: Update trigger action to always open the matched menu for hold-swipe**

Replace `handleTriggerAction` with:

```kotlin
fun handleTriggerAction(edge: ScreenEdge, yFraction: Float, startX: Float, startY: Float, swipeAndHold: Boolean) {
    val matchingZone = cachedZones.firstOrNull { zone ->
        zone.edge == edge && yFraction >= zone.startFraction && yFraction <= zone.endFraction
    }

    if (swipeAndHold) {
        val menuId = (matchingZone?.action as? GestureAction.OpenPieMenu)?.menuId
            ?: matchingZone?.id?.let { "menu_$it" }
            ?: if (edge == ScreenEdge.LEFT) "menu_left_middle" else "menu_right_middle"
        triggerPieMenu(startX, startY, edge, menuId)
    }
}
```

Change the `triggerPieMenu` signature to:

```kotlin
private fun triggerPieMenu(anchorX: Float, anchorY: Float, edge: ScreenEdge, menuId: String)
```

Inside `triggerPieMenu`, replace `val menuItems = cachedPieItems.ifEmpty { ... }` with:

```kotlin
val menuItems = cachedPieItems.filter { item ->
    item.id.startsWith("${menuId}_")
}.ifEmpty {
    DefaultEdgeConfiguration.defaultItemsForMenu(menuId)
}
```

Add this import to `EdgeOverlayService.kt`:

```kotlin
import com.michael.edgeflow.model.DefaultEdgeConfiguration
```

Update `GestureAction.OpenPieMenu` execution to pass its menu id:

```kotlin
triggerPieMenu(
    if (action.menuId.contains("right")) metrics.widthPixels.toFloat() else 0f,
    edgeCenterY,
    if (action.menuId.contains("right")) ScreenEdge.RIGHT else ScreenEdge.LEFT,
    action.menuId
)
```

- [ ] **Step 6: Run gesture tests and build**

Run: `./gradlew testDebugUnitTest --tests com.michael.edgeflow.service.EdgeGestureRecognizerTest`

Expected: PASS.

Run: `./gradlew assembleDebug`

Expected: BUILD SUCCESSFUL.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/michael/edgeflow/service/EdgeOverlayService.kt
git commit -m "feat: require hold swipe for edge menus"
```

### Task 5: Six-Area, Five-Action UI

**Files:**
- Modify: `app/src/main/java/com/michael/edgeflow/MainActivity.kt`

- [ ] **Step 1: Replace single-zone editor state with menu editor state**

In `AppMainLayout`, replace:

```kotlin
var editingZone by remember { mutableStateOf<EdgeZone?>(null) }
```

with:

```kotlin
var editingZone by remember { mutableStateOf<EdgeZone?>(null) }
var editingMenuItems by remember { mutableStateOf<List<PieMenuItem>>(emptyList()) }
```

Add this import:

```kotlin
import com.michael.edgeflow.model.PieMenuItem
```

- [ ] **Step 2: Load menu items when a zone is selected**

Replace `onEditStart = { editingZone = it }` with:

```kotlin
onEditStart = { zone ->
    editingZone = zone
    coroutineScope.launch(Dispatchers.IO) {
        val menuId = (zone.action as? GestureAction.OpenPieMenu)?.menuId ?: "menu_${zone.id}"
        val items = repository.getPieItemsForMenu(menuId)
        withContext(Dispatchers.Main) {
            editingMenuItems = items.ifEmpty { DefaultEdgeConfiguration.defaultItemsForMenu(menuId) }
        }
    }
}
```

Add this import:

```kotlin
import com.michael.edgeflow.model.DefaultEdgeConfiguration
```

- [ ] **Step 3: Change `ZonesListPanelView` parameters**

Update the signature to:

```kotlin
fun ZonesListPanelView(
    zones: List<EdgeZone>,
    editingZone: EdgeZone?,
    editingMenuItems: List<PieMenuItem>,
    primaryColor: Color,
    onEditStart: (EdgeZone) -> Unit,
    onEditCancel: () -> Unit,
    onSaveMenuItems: (EdgeZone, List<PieMenuItem>) -> Unit
)
```

Update the call site to pass `editingMenuItems = editingMenuItems` and replace `onSaveZone` with:

```kotlin
onSaveMenuItems = { zone, items ->
    coroutineScope.launch(Dispatchers.IO) {
        val menuId = (zone.action as? GestureAction.OpenPieMenu)?.menuId ?: "menu_${zone.id}"
        repository.savePieItemsForMenu(menuId, items)
        withContext(Dispatchers.Main) {
            editingZone = null
            editingMenuItems = emptyList()
            Toast.makeText(context, "Area actions updated", Toast.LENGTH_SHORT).show()
        }
    }
}
```

- [ ] **Step 4: Replace list text to communicate fixed areas**

In the zone list title block, replace:

```kotlin
"Configured Edge Zones"
"Assign actions and vertical boundaries to change sidebar responses."
```

with:

```kotlin
"Edge Areas"
"Each area opens a five-action menu after hold + swipe inward."
```

Replace card action text:

```kotlin
text = "Trigger Action: ${zone.action.label}"
```

with:

```kotlin
text = "Opens 5 custom actions"
```

- [ ] **Step 5: Replace `ZoneEditorForm` with menu item editor**

Create this composable below `ZonesListPanelView` and call it when `editingZone != null`:

```kotlin
@Composable
fun ZoneMenuEditorForm(
    zone: EdgeZone,
    items: List<PieMenuItem>,
    primaryColor: Color,
    onCancel: () -> Unit,
    onSave: (List<PieMenuItem>) -> Unit
) {
    var draftItems by remember(zone.id, items) {
        mutableStateOf(items.ifEmpty {
            val menuId = (zone.action as? GestureAction.OpenPieMenu)?.menuId ?: "menu_${zone.id}"
            DefaultEdgeConfiguration.defaultItemsForMenu(menuId)
        })
    }
    val actionOptions = listOf(
        "BACK" to "System Back",
        "HOME" to "Home",
        "RECENTS" to "Recents",
        "NOTIFICATIONS" to "Notifications",
        "QUICK_SETTINGS" to "Quick Settings",
        "VOLUME_UP" to "Volume Up",
        "VOLUME_DOWN" to "Volume Down",
        "SPLIT_SCREEN" to "Split Screen"
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${zone.name} Actions", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onCancel) { Text("Cancel", color = MaterialTheme.colorScheme.error) }
        }
        Text("Hold + swipe inward opens this five-action menu.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(16.dp))

        draftItems.forEachIndexed { index, item ->
            Text("Action ${index + 1}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            actionOptions.forEach { option ->
                val selected = item.action.toDbString() == option.first
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp)).clickable {
                        draftItems = draftItems.toMutableList().also { list ->
                            list[index] = item.copy(label = option.second, action = GestureAction.fromDbString(option.first))
                        }
                    },
                    color = if (selected) primaryColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (selected) primaryColor else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selected, onClick = {
                            draftItems = draftItems.toMutableList().also { list ->
                                list[index] = item.copy(label = option.second, action = GestureAction.fromDbString(option.first))
                            }
                        }, colors = RadioButtonDefaults.colors(selectedColor = primaryColor))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(option.second, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        Button(
            onClick = { onSave(draftItems) },
            colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Area Actions", fontWeight = FontWeight.Bold)
        }
    }
}
```

- [ ] **Step 6: Run Compose/unit tests and build**

Run: `./gradlew testDebugUnitTest`

Expected: PASS.

Run: `./gradlew assembleDebug`

Expected: BUILD SUCCESSFUL.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/michael/edgeflow/MainActivity.kt
git commit -m "feat: edit five actions per edge area"
```

### Task 6: Final Verification

**Files:**
- Modify only files needed to fix issues found by verification.

- [ ] **Step 1: Run all local checks**

Run: `./gradlew testDebugUnitTest assembleDebug`

Expected: BUILD SUCCESSFUL and all unit tests pass.

- [ ] **Step 2: Inspect git diff for unrelated changes**

Run: `git status --short`

Expected: only intended source/test changes remain uncommitted, or the working tree contains known pre-existing user changes that are not part of this feature.

- [ ] **Step 3: Commit final fixes if any**

If verification required fixes, commit them:

```bash
git add app/src/main/java/com/michael/edgeflow app/src/test/java/com/michael/edgeflow
git commit -m "fix: verify edge action menus"
```

If no fixes were needed, do not create an empty commit.

## Self-Review

- Spec coverage: Task 1 covers six zones and 30 menu items. Task 2 covers the hold-swipe gesture rules. Task 3 covers database seeding and startup repair. Task 4 wires the recognizer into the accessibility service. Task 5 exposes area-level customization in the app. Task 6 verifies build and tests.
- Red-flag scan: no incomplete markers remain.
- Type consistency: the plan consistently uses `DefaultEdgeConfiguration`, `EdgeGestureRecognizer`, `GestureAction.OpenPieMenu`, `PieMenuItem`, `EdgeZone`, `ScreenEdge`, and existing repository/service patterns.
