package io.github.gcbond.openhc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.gcbond.openhc.connection.ConnectionUiState
import io.github.gcbond.openhc.connection.ScreenSpec
import io.github.gcbond.openhc.IdentityLoader
import io.github.gcbond.openhc.settings.AppSettings
import io.github.gcbond.openhc.wireless.WirelessUiState
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 界面截图：把页面在 JVM 上真实渲染成 PNG，用来核对 HIG 的排版与栅格。
 *
 * 车机（1280×480dp）与竖屏手机（411×914dp）各截深浅两套，产物在
 * `app/build/screenshots/`。这些图只用于设计与回归核对，不进安装包。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HigScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun record() {
        System.setProperty("roborazzi.test.record", "true")
    }

    private fun shoot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        Palette.dark = dark
        compose.setContent {
            OpenHcTheme {
                Box(Modifier.fillMaxSize().background(Palette.Background).systemBarsPadding()) { content() }
            }
        }
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    private val homeActions get() = HomeActions(
        onStart = {},
        onStop = {},
        onRetryNow = {},
        onGrantVpn = {},
        onResetTrustStore = {},
        phonePlugged = { false },
    )

    private val wirelessActions get() = WirelessActions(
        onStart = {},
        onStop = {},
        onShowProjection = {},
        onOpenSettings = {},
        onOpenAppSettings = {},
        onEnableBluetooth = {},
        onResetTrustStore = {},
    )

    @Composable
    private fun home(identity: IdentityLoader.Result) {
        HomeScreen(
            wired = ConnectionUiState(),
            wireless = WirelessUiState(),
            identity = identity,
            actions = homeActions,
            wirelessActions = wirelessActions,
            onShowProjection = {},
            onOpenSettings = {},
            onOpenMirror = {},
        )
    }

    @Composable
    private fun settings() {
        SettingsScreen(
            settings = AppSettings(ApplicationProvider.getApplicationContext()),
            screen = ScreenSpec(1280, 480, 160, 60),
            systemBluetoothAddress = "AA:BB:CC:DD:EE:FF",
            onBack = {},
        )
    }

    /** 「关于」一页最挤：更新组、版本、作者、协议、完整性、赞赏、诊断四组都在这里，专截一页看排版。 */
    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h480dp-xhdpi")
    fun aboutCarLight() {
        Palette.dark = false
        compose.setContent {
            OpenHcTheme {
                Box(Modifier.fillMaxSize().background(Palette.Background).systemBarsPadding()) { settings() }
            }
        }
        compose.onNodeWithText("关于").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/about-car-light.png")
        // 更新与诊断这两组在这页的下半截，滚到底再拍一张，专门看新加的行有没有挤在一起。
        compose.onNodeWithText("实时指标").performScrollTo()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/about-car-bottom.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h480dp-xhdpi")
    fun settingsCarLight() = shoot("settings-car-light", dark = false) { settings() }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h480dp-xhdpi")
    fun settingsCarDark() = shoot("settings-car-dark", dark = true) { settings() }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h914dp-xhdpi")
    fun settingsPhoneLight() = shoot("settings-phone-light", dark = false) { settings() }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h480dp-xhdpi")
    fun homeCarDark() = shoot("home-car-dark", dark = true) { home(IdentityLoader.Result.Missing) }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h480dp-xhdpi")
    fun homeCarLight() = shoot("home-car-light", dark = false) { home(IdentityLoader.Result.Missing) }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h914dp-xhdpi")
    fun homePhoneDark() = shoot("home-phone-dark", dark = true) { home(IdentityLoader.Result.Missing) }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h914dp-xhdpi")
    fun homePhoneLight() = shoot("home-phone-light", dark = false) { home(IdentityLoader.Result.Missing) }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h480dp-xhdpi")
    fun mirrorRoleCarDark() = shoot("mirror-role-car-dark", dark = true) { MirrorScreen(onBack = {}) }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h480dp-xhdpi")
    fun settingsScaleCarLight() = shoot("settings-scale-car-light", dark = false) {
        Column(Modifier.padding(horizontal = Dimens.PageSide, vertical = Dimens.Space4)) {
            SettingsGroup("画面") { ScaleSetting() }
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h914dp-xhdpi")
    fun mirrorRolePhoneLight() = shoot("mirror-role-phone-light", dark = false) { MirrorScreen(onBack = {}) }
}
