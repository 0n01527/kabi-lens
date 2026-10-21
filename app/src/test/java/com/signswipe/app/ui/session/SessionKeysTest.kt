package com.signswipe.app.ui.session

import android.view.KeyEvent as NativeKeyEvent
import androidx.compose.ui.input.key.KeyEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.core.domain.model.Answer
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SessionKeysTest {
    private val flown = mutableListOf<Answer>()
    private val acts = mutableListOf<SessionAction>()
    private fun press(code: Int, repeat: Int = 0, action: Int = NativeKeyEvent.ACTION_DOWN) =
        SessionKeys.handle(KeyEvent(NativeKeyEvent(0, 0, action, code, repeat)), { flown += it }, { acts += it })

    @Test fun `FR-29a maps arrows, space and undo keys`() {
        assertTrue(press(NativeKeyEvent.KEYCODE_DPAD_RIGHT))
        assertTrue(press(NativeKeyEvent.KEYCODE_DPAD_LEFT))
        assertTrue(press(NativeKeyEvent.KEYCODE_SPACE))
        assertTrue(press(NativeKeyEvent.KEYCODE_Z))
        assertTrue(press(NativeKeyEvent.KEYCODE_DEL))
        assertEquals(listOf(Answer.KNOWN, Answer.UNKNOWN), flown)
        assertEquals(listOf(SessionAction.Flip, SessionAction.Undo, SessionAction.Undo), acts)
    }

    @Test fun `held keys and key-ups do nothing, other keys pass through`() {
        assertTrue(press(NativeKeyEvent.KEYCODE_DPAD_RIGHT, repeat = 1))
        assertFalse(press(NativeKeyEvent.KEYCODE_DPAD_RIGHT, action = NativeKeyEvent.ACTION_UP))
        assertFalse(press(NativeKeyEvent.KEYCODE_A))
        assertTrue(flown.isEmpty() && acts.isEmpty())
    }

    @Test fun `praise text follows the prototype`() {
        val res = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().resources
        assertEquals("Nice!", praiseText(res, com.signswipe.core.domain.model.Praise.Message(0)))
        assertEquals("You got it!", praiseText(res, com.signswipe.core.domain.model.Praise.Message(2)))
        assertEquals("⚡ 6 in a row!", praiseText(res, com.signswipe.core.domain.model.Praise.Combo(6)))
    }
}
