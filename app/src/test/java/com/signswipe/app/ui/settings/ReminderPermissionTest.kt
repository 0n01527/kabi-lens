package com.signswipe.app.ui.settings

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.ui.theme.SignSwipeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/**
 * QA Q-06 (S25 Ultra): after "Don't allow" twice Android stops showing the permission prompt, and the
 * Daily reminder switch did nothing at all — no prompt, no message, no way to fix it.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ReminderPermissionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `Q-06 the dialog explains and opens the phone settings`() {
        var opened = 0
        compose.setContent { SignSwipeTheme { NotificationsOffDialog(onOpen = { opened++ }, onDismiss = {}) } }
        compose.onNodeWithText("Notifications are off").assertExists()
        compose.onNodeWithText("Open settings").performClick()
        assertEquals(1, opened)
    }

    @Test fun `allowed turns the reminder on`() = assertEquals(ReminderNext.ENABLE, afterNotificationRequest(granted = true, canAskAgain = false))

    @Test fun `a first refusal is respected quietly (Android can still ask next time)`() =
        assertEquals(ReminderNext.NOTHING, afterNotificationRequest(granted = false, canAskAgain = true))

    @Test fun `Q-06 when Android will not ask again, the app sends the learner to the phone settings`() =
        assertEquals(ReminderNext.OPEN_SETTINGS, afterNotificationRequest(granted = false, canAskAgain = false))
}
