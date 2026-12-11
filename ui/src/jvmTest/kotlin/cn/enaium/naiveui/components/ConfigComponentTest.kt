package cn.enaium.naiveui.components

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import cn.enaium.naiveui.theme.LocalNComponentSize
import cn.enaium.naiveui.theme.LocalNLocale
import cn.enaium.naiveui.theme.LocalNTheme
import cn.enaium.naiveui.theme.NComponentOverrides
import cn.enaium.naiveui.theme.NConfigProvider
import cn.enaium.naiveui.theme.NGlobalStyle
import cn.enaium.naiveui.theme.NLocale
import cn.enaium.naiveui.theme.NSize
import cn.enaium.naiveui.theme.NTheme
import cn.enaium.naiveui.theme.NThemeOverrides
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ConfigComponentTest {
    @Test
    fun configProviderInheritsSizeAndLocale() = runComposeUiTest {
        var size: NSize? = null
        var locale: NLocale? = null
        setNContent {
            NConfigProvider(size = NSize.Small, locale = NLocale.Chinese) {
                val resolvedSize = LocalNComponentSize.current
                val resolvedLocale = LocalNLocale.current
                SideEffect {
                    size = resolvedSize
                    locale = resolvedLocale
                }
                NText("Configured content")
            }
        }
        onNodeWithText("Configured content").assertExists()
        runOnIdle {
            assertEquals(NSize.Small, size)
            assertEquals("zh-CN", locale?.name)
        }
    }

    @Test
    fun configProviderAppliesTheme() = runComposeUiTest {
        var isDark = false
        setNContent {
            NConfigProvider(theme = NTheme.Dark) {
                val dark = LocalNTheme.current.isDark
                SideEffect { isDark = dark }
                NText("Dark themed content")
            }
        }
        onNodeWithText("Dark themed content").assertExists()
        runOnIdle { assertTrue(isDark) }
    }

    @Test
    fun configProviderAppliesThemeOverrides() = runComposeUiTest {
        var primary: Color? = null
        val custom = Color(0xFF123456)
        setNContent {
            NConfigProvider(themeOverrides = NThemeOverrides(primaryColor = custom)) {
                val resolvedPrimary = LocalNTheme.current.colors.primary
                SideEffect { primary = resolvedPrimary }
                NText("Overridden content")
            }
        }
        onNodeWithText("Overridden content").assertExists()
        runOnIdle { assertEquals(custom, primary) }
    }

    @Test
    fun nestedProviderFollowsParentConfigurationAcrossUpdates() = runComposeUiTest {
        var dark by mutableStateOf(true)
        setNContent {
            NConfigProvider(
                theme = if (dark) NTheme.Dark else NTheme.Light,
                locale = if (dark) NLocale.Chinese else NLocale.English,
                size = if (dark) NSize.Small else NSize.Large,
                rtl = dark,
            ) {
                NConfigProvider(themeOverrides = NThemeOverrides(borderRadius = 9.dp)) {
                    NEmpty(showIcon = false)
                    val theme = LocalNTheme.current
                    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                    NButton(modifier = Modifier.testTag("nested-button")) {
                        NText("dark=${theme.isDark}, rtl=$rtl")
                    }
                }
            }
        }
        onNodeWithText(NLocale.Chinese.emptyDescription).assertExists()
        onNodeWithText("dark=true, rtl=true").assertExists()
        onNodeWithTag("nested-button").assertHeightIsEqualTo(NTheme.Dark.heightFor(NSize.Small))
        runOnIdle { dark = false }
        onNodeWithText(NLocale.English.emptyDescription).assertExists()
        onNodeWithText("dark=false, rtl=false").assertExists()
        onNodeWithTag("nested-button").assertHeightIsEqualTo(NTheme.Light.heightFor(NSize.Large))
    }

    @Test
    fun nestedOverridesMergeAcrossBaseThemesAndCanBeCleared() = runComposeUiTest {
        var inherited: NTheme? = null
        var cleared: NTheme? = null
        setNContent {
            NConfigProvider(
                theme = NTheme.Dark,
                themeOverrides = NThemeOverrides(
                    primaryColor = Color.Red,
                    primaryColorHover = Color.Yellow,
                    borderRadius = 12.dp,
                    components = mapOf("Button" to NComponentOverrides(color = Color.Red, height = 30.dp)),
                ),
            ) {
                NConfigProvider(
                    theme = NTheme.Light,
                    themeOverrides = NThemeOverrides(
                        primaryColor = Color.Blue,
                        components = mapOf("Button" to NComponentOverrides(color = Color.Blue)),
                    ),
                ) {
                    val merged = LocalNTheme.current
                    SideEffect { inherited = merged }
                    NConfigProvider(themeOverrides = null) {
                        val base = LocalNTheme.current
                        SideEffect { cleared = base }
                    }
                }
            }
        }
        runOnIdle {
            val merged = requireNotNull(inherited)
            assertEquals(false, merged.isDark)
            assertEquals(Color.Blue, merged.colors.primary)
            assertEquals(Color.Yellow, merged.colors.primaryHover)
            assertEquals(12.dp, merged.borderRadius)
            assertEquals(NComponentOverrides(color = Color.Blue, height = 30.dp), merged.component("Button"))
            assertEquals(NTheme.Light, cleared)
        }
    }

    @Test
    fun globalStyleRendersContent() = runComposeUiTest {
        setNContent {
            NGlobalStyle {
                NText("Globally styled content")
            }
        }
        onNodeWithText("Globally styled content").assertExists()
    }

    @Test
    fun elementRendersArbitraryContent() = runComposeUiTest {
        setNContent {
            NElement {
                NElement(contentColor = Color.White) {
                    NText("Nested element content")
                }
                NText("Element content")
            }
        }
        onNodeWithText("Nested element content").assertExists()
        onNodeWithText("Element content").assertExists()
    }
}
