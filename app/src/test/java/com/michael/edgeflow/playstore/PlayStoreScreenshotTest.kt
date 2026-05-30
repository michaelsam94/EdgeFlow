package com.michael.edgeflow.playstore

import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val PHONE = "w360dp-h640dp-xxhdpi"
private const val TABLET = "w800dp-h1280dp-xhdpi"
private const val FEATURE = "w1024dp-h500dp-mdpi"

@RunWith(RobolectricTestRunner::class)
@Category(PlayStoreScreenshotTests::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PlayStoreScreenshotTest {
    @Test
    @Config(qualifiers = PHONE)
    fun phone_01_dashboard() {
        capturePlayStoreImage("phone/01_dashboard.png") {
            PlayStoreScreenshotFrame(PlayStoreScene.Dashboard)
        }
    }

    @Test
    @Config(qualifiers = PHONE)
    fun phone_02_edge_zones() {
        capturePlayStoreImage("phone/02_edge_zones.png") {
            PlayStoreScreenshotFrame(PlayStoreScene.Zones)
        }
    }

    @Test
    @Config(qualifiers = PHONE)
    fun phone_03_customize_actions() {
        capturePlayStoreImage("phone/03_customize_actions.png") {
            PlayStoreScreenshotFrame(PlayStoreScene.EditActions)
        }
    }

    @Test
    @Config(qualifiers = PHONE)
    fun phone_04_settings() {
        capturePlayStoreImage("phone/04_settings.png") {
            PlayStoreScreenshotFrame(PlayStoreScene.Settings)
        }
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tablet_01_dashboard() {
        capturePlayStoreImage("tablet/01_dashboard.png") {
            PlayStoreScreenshotFrame(PlayStoreScene.Dashboard)
        }
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tablet_02_edge_zones() {
        capturePlayStoreImage("tablet/02_edge_zones.png") {
            PlayStoreScreenshotFrame(PlayStoreScene.Zones)
        }
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tablet_03_customize_actions() {
        capturePlayStoreImage("tablet/03_customize_actions.png") {
            PlayStoreScreenshotFrame(PlayStoreScene.EditActions)
        }
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tablet_04_settings() {
        capturePlayStoreImage("tablet/04_settings.png") {
            PlayStoreScreenshotFrame(PlayStoreScene.Settings)
        }
    }

    @Test
    @Config(qualifiers = FEATURE)
    fun feature_graphic() {
        capturePlayStoreImage("feature-graphic.png") {
            FeatureGraphicContent()
        }
    }
}
