package com.michael.edgeflow.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EdgeFlowRepositoryServiceToggleTest {

  @Test
  fun `edgeflow service toggle defaults on and persists changes`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("edgeflow_preferences", Context.MODE_PRIVATE)
      .edit()
      .remove("edgeflow_enabled")
      .commit()

    val repository = EdgeFlowRepository(context)

    assertTrue(repository.isEdgeFlowEnabled())

    repository.setEdgeFlowEnabled(false)
    assertFalse(repository.isEdgeFlowEnabled())
    assertFalse(repository.isEdgeFlowEnabledFlow.value)

    repository.setEdgeFlowEnabled(true)
    assertTrue(repository.isEdgeFlowEnabled())
    assertTrue(repository.isEdgeFlowEnabledFlow.value)
  }
}
