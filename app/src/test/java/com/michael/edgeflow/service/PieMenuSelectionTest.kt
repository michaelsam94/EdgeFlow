package com.michael.edgeflow.service

import com.michael.edgeflow.model.GestureAction
import com.michael.edgeflow.model.PieMenuItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PieMenuSelectionTest {

  @Test
  fun `selection dismisses overlay before running action`() {
    val events = mutableListOf<String>()
    val item = PieMenuItem(
      id = "back",
      label = "System Back",
      action = GestureAction.Back,
      angleDegrees = 0f
    )

    val selected = completePieMenuSelection(
      selectedItem = item,
      dismiss = { events += "dismiss" },
      onSelect = { events += "select:${it.action.label}" }
    )

    assertTrue(selected)
    assertEquals(listOf("dismiss", "select:System Back"), events)
  }
}
