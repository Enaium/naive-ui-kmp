package cn.enaium.naiveui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

/**
 * Imperative provider API tests for messages and notifications.
 */
@OptIn(ExperimentalTestApi::class)
class FeedbackProviderTest {
    @Test
    fun messageProviderShowsAndHandleCloses() = runComposeUiTest {
        var handle: NMessageHandle? = null
        setNContent {
            NMessageProvider {
                val message = rememberNMessage()
                NButton(
                    onClick = { handle = message.success("Saved successfully", duration = 0) },
                ) { NText("Show message") }
            }
        }
        onNodeWithText("Show message").performClick()
        waitUntil { onAllNodesWithText("Saved successfully").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Saved successfully").assertExists()
        assertNotNull(handle)

        runOnIdle { handle!!.close() }
        waitUntil { onAllNodesWithText("Saved successfully").fetchSemanticsNodes().isEmpty() }
        onNodeWithText("Saved successfully").assertDoesNotExist()
    }

    @Test
    fun messageHandleUpdatesTextAndType() = runComposeUiTest {
        var handle: NMessageHandle? = null
        setNContent {
            NMessageProvider {
                val message = rememberNMessage()
                NButton(onClick = { handle = message.loading("Working", duration = 0) }) {
                    NText("Start loading")
                }
            }
        }
        onNodeWithText("Start loading").performClick()
        waitUntil { onAllNodesWithText("Working").fetchSemanticsNodes().isNotEmpty() }

        runOnIdle {
            handle!!.text = "Still working"
            handle!!.type = NMessageType.Success
        }
        waitUntil { onAllNodesWithText("Still working").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Working").assertDoesNotExist()
    }

    @Test
    fun messageDestroyAllClearsMessages() = runComposeUiTest {
        setNContent {
            NMessageProvider {
                val message = rememberNMessage()
                Column {
                    NButton(
                        onClick = {
                            message.success("First message", duration = 0)
                            message.info("Second message", duration = 0)
                        },
                    ) { NText("Show messages") }
                    NButton(onClick = { message.destroyAll() }) { NText("Clear messages") }
                }
            }
        }
        onNodeWithText("Show messages").performClick()
        waitUntil { onAllNodesWithText("First message").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Second message").assertExists()

        onNodeWithText("Clear messages").performClick()
        waitUntil { onAllNodesWithText("First message").fetchSemanticsNodes().isEmpty() }
        waitUntil { onAllNodesWithText("Second message").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun replacingClosingMessageAtCapacityKeepsOlderVisibleMessage() = runComposeUiTest {
        lateinit var message: NMessageApi
        lateinit var closing: NMessageHandle
        setNContent { NMessageProvider(max = 2) { message = rememberNMessage() } }
        runOnIdle {
            message.info("Still active", duration = 0)
            closing = message.info("Closing", duration = 0)
        }
        onNodeWithText("Closing").assertExists()

        runOnIdle {
            closing.close()
            message.info("Replacement", duration = 0)
        }
        onNodeWithText("Replacement").assertExists()
        onNodeWithText("Still active").assertExists()
        onNodeWithText("Closing").assertDoesNotExist()
    }

    @Test
    fun hoveringMessageKeepsOriginalDeadlineByDefault() = runComposeUiTest {
        lateinit var message: NMessageApi
        setNContent { NMessageProvider { message = rememberNMessage() } }
        assertExpiresWhileHovered("Timed message") { message.info("Timed message", duration = 2000) }
    }

    @Test
    fun messageCustomContentRenders() = runComposeUiTest {
        setNContent {
            NMessageProvider {
                val message = rememberNMessage()
                NButton(
                    onClick = {
                        message.custom(duration = 0) { NText("Custom message body") }
                    },
                ) { NText("Show custom") }
            }
        }
        onNodeWithText("Show custom").performClick()
        waitUntil { onAllNodesWithText("Custom message body").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Custom message body").assertExists()
    }

    @Test
    fun notificationProviderShowsAndActionCloses() = runComposeUiTest {
        val callbacks = mutableListOf<String>()
        setNContent {
            NNotificationProvider {
                val notification = rememberNNotification()
                NButton(
                    onClick = {
                        notification.create(
                            NNotificationOptions(
                                title = "Sync complete",
                                content = "All files are synced",
                                type = NNotificationType.Success,
                                duration = 0,
                                actionText = "Undo",
                                onAction = { callbacks.add("action") },
                                onAfterLeave = { callbacks.add("left") },
                            ),
                        )
                    },
                ) { NText("Notify") }
            }
        }
        onNodeWithText("Notify").performClick()
        waitUntil { onAllNodesWithText("Sync complete").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("All files are synced").assertExists()

        onNodeWithText("Undo").performClick()
        runOnIdle { assertEquals(listOf("action", "left"), callbacks) }
        waitUntil { onAllNodesWithText("Sync complete").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun notificationHandleUpdatesContentAndCloses() = runComposeUiTest {
        var handle: NNotificationHandle? = null
        var leaves = 0
        setNContent {
            NNotificationProvider {
                val notification = rememberNNotification()
                NButton(
                    onClick = {
                        handle = notification.create(
                            NNotificationOptions(
                                title = "Update available",
                                content = "Version 1",
                                duration = 0,
                                onAfterLeave = { leaves++ },
                            ),
                        )
                    },
                ) { NText("Show notification") }
            }
        }
        onNodeWithText("Show notification").performClick()
        waitUntil { onAllNodesWithText("Version 1").fetchSemanticsNodes().isNotEmpty() }
        assertNotNull(handle)

        runOnIdle { handle!!.content = "Version 2" }
        waitUntil { onAllNodesWithText("Version 2").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Version 1").assertDoesNotExist()

        runOnIdle {
            handle!!.close()
            handle!!.close()
            assertEquals(1, leaves)
        }
        waitUntil { onAllNodesWithText("Update available").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun notificationTimeoutFreesCapacityBeforeCreatingFollowUp() = runComposeUiTest {
        lateinit var notification: NNotificationApi
        setNContent { NNotificationProvider(max = 2) { notification = rememberNNotification() } }
        runOnIdle {
            notification.info("Persistent notice", duration = 0)
            notification.create(
                NNotificationOptions(
                    title = "Expiring notice",
                    duration = 100,
                    onAfterLeave = { notification.info("Follow-up", duration = 0) },
                ),
            )
        }
        waitUntil { onAllNodesWithText("Follow-up").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Expiring notice").assertDoesNotExist()
        onNodeWithText("Persistent notice").assertExists()
    }

    @Test
    fun evictionAndDestroyAllNotifyOnceAndPreserveNewNotifications() = runComposeUiTest {
        lateinit var notification: NNotificationApi
        val removed = mutableListOf<String>()
        setNContent { NNotificationProvider(max = 2) { notification = rememberNNotification() } }
        runOnIdle {
            val evicted = notification.create(
                NNotificationOptions(title = "First", duration = 0, onAfterLeave = { removed.add("First") }),
            )
            notification.create(
                NNotificationOptions(title = "Second", duration = 0, onAfterLeave = {
                    removed.add("Second")
                    notification.info("Created during clear", duration = 0)
                }),
            )
            notification.create(
                NNotificationOptions(title = "Third", duration = 0, onAfterLeave = { removed.add("Third") }),
            )
            evicted.close()
            assertEquals(listOf("First"), removed)
            notification.destroyAll()
            assertEquals(listOf("First", "Second", "Third"), removed)
        }
        onNodeWithText("Created during clear").assertExists()
        onNodeWithText("Second").assertDoesNotExist()
        onNodeWithText("Third").assertDoesNotExist()
    }

    @Test
    fun hoveringNotificationKeepsOriginalDeadlineByDefault() = runComposeUiTest {
        lateinit var notification: NNotificationApi
        setNContent { NNotificationProvider { notification = rememberNNotification() } }
        assertExpiresWhileHovered("Timed notice") { notification.info("Timed notice", duration = 2000) }
    }

    private fun ComposeUiTest.assertExpiresWhileHovered(text: String, show: () -> Unit) {
        runOnIdle(show)
        onNodeWithText(text).assertExists()
        mainClock.autoAdvance = false
        mainClock.advanceTimeBy(1000)
        onNodeWithText(text).performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1400)
        onNodeWithText(text).assertDoesNotExist()
    }

    @Test
    fun switchingDiscreteApiStartsTimersForNewItemsWithSameIds() = runComposeUiTest {
        lateinit var first: NDiscreteApi
        lateinit var second: NDiscreteApi
        var useSecond by mutableStateOf(false)
        setNContent {
            first = rememberNDiscreteApi()
            second = rememberNDiscreteApi()
            NDiscreteApiHost(if (useSecond) second else first) {}
        }
        runOnIdle {
            first.message.create("First message", durationMillis = 10_000)
            first.notification.create("First notice", durationMillis = 10_000)
            first.loadingBar.finish()
        }
        onNodeWithText("First message").assertExists()
        onNodeWithText("First notice").assertExists()
        runOnIdle {
            second.message.create("Second message", durationMillis = 500)
            second.notification.create("Second notice", durationMillis = 500)
            second.loadingBar.finish()
            useSecond = true
        }
        onNodeWithText("Second message").assertExists()
        onNodeWithText("Second notice").assertExists()
        mainClock.advanceTimeBy(600)
        onNodeWithText("Second message").assertDoesNotExist()
        onNodeWithText("Second notice").assertDoesNotExist()
        runOnIdle { assertFalse(second.loadingBar.visible) }
    }

    @Test
    fun notificationDestroyAllClearsCards() = runComposeUiTest {
        setNContent {
            NNotificationProvider {
                val notification = rememberNNotification()
                Column {
                    NButton(
                        onClick = {
                            notification.success("First notice", duration = 0)
                            notification.warning("Second notice", duration = 0)
                        },
                    ) { NText("Show notices") }
                    NButton(onClick = { notification.destroyAll() }) { NText("Clear notices") }
                }
            }
        }
        onNodeWithText("Show notices").performClick()
        waitUntil { onAllNodesWithText("First notice").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Second notice").assertExists()

        onNodeWithText("Clear notices").performClick()
        waitUntil { onAllNodesWithText("First notice").fetchSemanticsNodes().isEmpty() }
        waitUntil { onAllNodesWithText("Second notice").fetchSemanticsNodes().isEmpty() }
    }
}
