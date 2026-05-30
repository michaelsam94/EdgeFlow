package com.michael.edgeflow

import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityDisclosureCopyTest {

  @Test
  fun `disclosure explains accessibility use and sensitive data handling`() {
    val fullDisclosure = listOf(
      AccessibilityDisclosureCopy.title,
      AccessibilityDisclosureCopy.description,
      AccessibilityDisclosureCopy.dataUse,
      AccessibilityDisclosureCopy.consent
    ).joinToString(" ")

    assertTrue(fullDisclosure.contains("Accessibility Services API"))
    assertTrue(fullDisclosure.contains("Back"))
    assertTrue(fullDisclosure.contains("Home"))
    assertTrue(fullDisclosure.contains("Notifications"))
    assertTrue(fullDisclosure.contains("does not collect"))
    assertTrue(fullDisclosure.contains("passwords"))
    assertTrue(fullDisclosure.contains("payment"))
    assertTrue(fullDisclosure.contains("Continue"))
  }
}
