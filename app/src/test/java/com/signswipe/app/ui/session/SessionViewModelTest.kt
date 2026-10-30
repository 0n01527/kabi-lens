package com.signswipe.app.ui.session

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Praise
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.fakes.TestApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SessionViewModelTest {
    private val app = TestApp().apply { settingsRepo.value = Settings(lang = Lang.EN, sessionSize = 5) }
    private val last = LastResult()
    private val vm = SessionViewModel(app.content.signs(), app.activeSession, app.answer, app.peek, app.undo, app.finish, app.settings, app.updateSettings, last)
    private fun idle() = ShadowLooper.idleMainLooper()

    private suspend fun started() {
        app.startSession()
        vm.load(); idle()
    }

    @Test fun `loads the running session with the stack behind`() = runTest {
        started()
        val s = assertNotNull(vm.state.value)
        assertEquals("s01", s.top.sign.id.value)
        assertEquals(3, s.behind.size)
        assertEquals(5, s.total)
        assertFalse(s.canUndo)
    }

    @Test fun `no session means leave`() = runTest {
        vm.load(); idle()
        assertEquals(SessionEffect.Missing, vm.effect.first())
    }

    @Test fun `can read moves on and praises`() = runTest {
        started()
        val second = app.sessionRepo.value!!.queue[1].id
        vm.onAction(SessionAction.Swiped(Answer.KNOWN)); idle()
        assertEquals(second, vm.state.value!!.top.sign.id)
        assertEquals(SessionEffect.Praised(Praise.Message(1)), vm.effect.first())
        assertTrue(vm.state.value!!.canUndo)
    }

    @Test fun `v1_10_2 not yet keeps the missed card under its sheet, the next card comes when the sheet closes`() = runTest {
        started()
        val first = app.sessionRepo.value!!.queue[0].id
        val second = app.sessionRepo.value!!.queue[1].id
        vm.onAction(SessionAction.Swiped(Answer.UNKNOWN)); idle()
        assertIs<SessionEffect.OpenSheet>(vm.effect.first())
        // the deck must not show the next sign's photo (and its READ THIS box) above the answer for the missed one
        assertEquals(first, vm.state.value!!.top.sign.id)
        assertEquals(first, vm.sheet.value!!.sign.id)
        vm.onAction(SessionAction.Swiped(Answer.KNOWN)); idle() // ignored while the sheet is open
        assertEquals(1, app.sessionRepo.value!!.index)
        vm.onAction(SessionAction.SheetClosed); idle()
        assertEquals(second, vm.state.value!!.top.sign.id)
        vm.onAction(SessionAction.Swiped(Answer.KNOWN)); idle()
        assertEquals(2, app.sessionRepo.value!!.index)
    }

    @Test fun `the last card finishes and hands over the result`() = runTest {
        app.settingsRepo.value = Settings(lang = Lang.EN, sessionSize = 5)
        started()
        repeat(5) { vm.onAction(SessionAction.Swiped(Answer.KNOWN)); idle() }
        val effects = mutableListOf<SessionEffect>()
        repeat(5) { effects += vm.effect.first() }
        val f = effects.last()
        assertIs<SessionEffect.Finished>(f)
        assertEquals(5, f.result.read)
        assertEquals(f.result, last.value)
    }

    @Test fun `a second appearance answered not-yet at the end finishes after the sheet`() = runTest {
        app.settingsRepo.value = Settings(lang = Lang.EN, sessionSize = 5)
        started()
        // s01 not yet (comes back at the end), then four known, then s01 not yet again (second time: no re-insert)
        vm.onAction(SessionAction.Swiped(Answer.UNKNOWN)); idle(); vm.onAction(SessionAction.SheetClosed); idle()
        repeat(4) { vm.onAction(SessionAction.Swiped(Answer.KNOWN)); idle() }
        vm.onAction(SessionAction.Swiped(Answer.UNKNOWN)); idle()
        vm.onAction(SessionAction.SheetClosed); idle()
        assertNotNull(last.value)
        assertEquals(1, last.value!!.notYet) // a repeated card counts once (its last answer)
        assertEquals(4, last.value!!.read)
    }

    @Test fun `undo restores the previous card`() = runTest {
        started()
        vm.onAction(SessionAction.Swiped(Answer.KNOWN)); idle()
        vm.onAction(SessionAction.Undo); idle()
        assertEquals("s01", vm.state.value!!.top.sign.id.value)
        assertFalse(vm.state.value!!.canUndo)
    }

    @Test fun `flip and sound toggle`() = runTest {
        started()
        vm.onAction(SessionAction.Flip); idle()
        assertTrue(vm.state.value!!.flipped)
        vm.onAction(SessionAction.ToggleSound); idle()
        assertFalse(vm.state.value!!.settings.sound)
        assertFalse(app.settingsRepo.value!!.sound)
    }

    @Test fun `review fix - reopening after the app died on the last sheet shows the result`() = runTest {
        app.settingsRepo.value = Settings(lang = Lang.EN, sessionSize = 5)
        app.startSession()
        repeat(5) { app.answer(Answer.KNOWN) } // finished but FinishSession never ran
        vm.load(); idle()
        assertIs<SessionEffect.Finished>(vm.effect.first())
        assertEquals(1, app.statsRepo.value.streak)
    }

    private fun withFeedback(sound: Boolean): Pair<SessionViewModel, com.signswipe.core.fakes.FakeFeedback> {
        app.settingsRepo.value = Settings(lang = Lang.EN, sessionSize = 5, sound = sound)
        val fb = com.signswipe.core.fakes.FakeFeedback()
        return SessionViewModel(app.content.signs(), app.activeSession, app.answer, app.peek, app.undo, app.finish, app.settings, app.updateSettings, last, fb) to fb
    }

    @Test fun `TC-UI07 FR-29 sound on gives a tick and the matching blip`() = runTest {
        val (v, fb) = withFeedback(sound = true)
        app.startSession(); v.load(); idle()
        v.onAction(SessionAction.Swiped(Answer.KNOWN)); idle()
        v.onAction(SessionAction.Swiped(Answer.UNKNOWN)); idle()
        assertEquals(2, fb.haptics)
        assertEquals(listOf(com.signswipe.core.port.SoundCue.KNOWN, com.signswipe.core.port.SoundCue.UNKNOWN), fb.sounds)
    }

    @Test fun `TC-UI07 sound off still ticks but stays silent`() = runTest {
        val (v, fb) = withFeedback(sound = false)
        app.startSession(); v.load(); idle()
        v.onAction(SessionAction.Swiped(Answer.KNOWN)); idle()
        assertEquals(1, fb.haptics)
        assertTrue(fb.sounds.isEmpty())
    }

    @Test fun `ignored answers give no feedback`() = runTest {
        val (v, fb) = withFeedback(sound = true)
        app.startSession(); v.load(); idle()
        v.onAction(SessionAction.Swiped(Answer.UNKNOWN)); idle()
        v.onAction(SessionAction.Swiped(Answer.KNOWN)); idle() // sheet open: ignored
        assertEquals(1, fb.haptics)
        assertEquals(1, fb.sounds.size)
    }

    @Test fun `toggling sound mid-session silences the next answer`() = runTest {
        val (v, fb) = withFeedback(sound = true)
        app.startSession(); v.load(); idle()
        v.onAction(SessionAction.ToggleSound); idle()
        v.onAction(SessionAction.Swiped(Answer.KNOWN)); idle()
        assertTrue(fb.sounds.isEmpty())
        assertEquals(1, fb.haptics)
    }

    private fun withSheet(): SessionViewModel =
        SessionViewModel(app.content.signs(), app.activeSession, app.answer, app.peek, app.undo, app.finish, app.settings, app.updateSettings, last, null, app.signDetail, app.toggleSaved)

    @Test fun `FR-40 not yet fills the sheet with the missed sign and closing clears it`() = runTest {
        val v = withSheet()
        app.startSession(); v.load(); idle()
        val first = v.state.value!!.top.sign
        v.onAction(SessionAction.Swiped(Answer.UNKNOWN)); idle()
        assertEquals(SheetState(first, saved = false), v.sheet.value)
        v.onAction(SessionAction.SheetClosed); idle()
        assertEquals(null, v.sheet.value)
    }

    @Test fun `FR-41 star toggles the saved state with a toast effect`() = runTest {
        val v = withSheet()
        app.startSession(); v.load(); idle()
        val id = v.state.value!!.top.sign.id
        v.onAction(SessionAction.Swiped(Answer.UNKNOWN)); idle()
        v.onAction(SessionAction.ToggleSave); idle()
        assertTrue(v.sheet.value!!.saved)
        assertTrue(app.progressRepo.loadAll()[id]!!.saved)
        v.onAction(SessionAction.ToggleSave); idle()
        assertFalse(v.sheet.value!!.saved)
        val effects = mutableListOf<SessionEffect>()
        repeat(3) { effects += v.effect.first() }
        assertEquals(listOf(SessionEffect.SavedChanged(true), SessionEffect.SavedChanged(false)), effects.drop(1))
    }

    @Test fun `a sign saved earlier shows a filled star`() = runTest {
        val v = withSheet()
        app.startSession(); v.load(); idle()
        app.toggleSaved(v.state.value!!.top.sign.id)
        v.onAction(SessionAction.Swiped(Answer.UNKNOWN)); idle()
        assertTrue(v.sheet.value!!.saved)
    }

    @Test fun `star without an open sheet does nothing`() = runTest {
        val v = withSheet()
        app.startSession(); v.load(); idle()
        v.onAction(SessionAction.ToggleSave); idle()
        assertTrue(app.progressRepo.loadAll().values.none { it.saved })
    }

    @Test fun `FR-42 not yet on the last card shows the sheet, then the result`() = runTest {
        app.settingsRepo.value = Settings(lang = Lang.EN, sessionSize = 5)
        val v = withSheet()
        app.startSession(); v.load(); idle()
        repeat(4) { v.onAction(SessionAction.Swiped(Answer.KNOWN)); idle() }
        v.onAction(SessionAction.Swiped(Answer.UNKNOWN)); idle() // comes back once at the end
        v.onAction(SessionAction.SheetClosed); idle()
        v.onAction(SessionAction.Swiped(Answer.UNKNOWN)); idle() // second miss: the round is over
        assertNotNull(v.sheet.value)
        assertEquals(null, last.value)
        v.onAction(SessionAction.SheetClosed); idle()
        assertNotNull(last.value)
        assertEquals(null, v.sheet.value)
    }

    private val clips = com.signswipe.core.fakes.FakeClipPlayer()
    private val tts = com.signswipe.core.fakes.FakeDeviceTts()
    private val catalog = com.signswipe.core.fakes.FakeVoiceCatalog(mapOf(com.signswipe.core.domain.model.Voice.GEMINI to setOf("간판s01", "간판s02")))

    private fun withAudio(settings: Settings = Settings(lang = Lang.EN, sessionSize = 5, voice = com.signswipe.core.domain.model.Voice.GEMINI)): SessionViewModel {
        app.settingsRepo.value = settings
        val p = com.signswipe.core.application.Pronounce(app.settings, catalog, clips, tts, app.flagsRepo, app.lock)
        return SessionViewModel(app.content.signs(), app.activeSession, app.answer, app.peek, app.undo, app.finish, app.settings, app.updateSettings, last, null, app.signDetail, app.toggleSaved, p, catalog)
    }

    private fun later(ms: Long) = ShadowLooper.idleMainLooper(ms, java.util.concurrent.TimeUnit.MILLISECONDS)

    @Test fun `FR-24 flipping to the back auto-plays after 0_3 s`() = runTest {
        val v = withAudio()
        app.startSession(); v.load(); idle()
        v.onAction(SessionAction.Flip); idle()
        assertTrue(clips.plays.isEmpty())
        later(320)
        assertEquals("간판s01", clips.plays.single().second)
    }

    @Test fun `flipping back before 0_3 s cancels the auto play`() = runTest {
        val v = withAudio()
        app.startSession(); v.load(); idle()
        v.onAction(SessionAction.Flip); idle()
        later(100)
        v.onAction(SessionAction.Flip); idle()
        later(400)
        assertTrue(clips.plays.isEmpty())
    }

    @Test fun `auto play off - flip stays silent, the button still plays`() = runTest {
        val v = withAudio(Settings(lang = Lang.EN, sessionSize = 5, voice = com.signswipe.core.domain.model.Voice.GEMINI, autoPlay = false, sound = false))
        app.startSession(); v.load(); idle()
        v.onAction(SessionAction.Flip); idle(); later(400)
        assertTrue(clips.plays.isEmpty())
        v.onAction(SessionAction.Speak); idle()
        assertEquals(1, clips.plays.size)
    }

    @Test fun `FR-43 the sheet auto-plays the missed sign after 0_28 s`() = runTest {
        val v = withAudio()
        app.startSession(); v.load(); idle()
        v.onAction(SessionAction.Swiped(Answer.UNKNOWN)); idle()
        later(300)
        assertEquals("간판s01", clips.plays.single().second)
    }

    @Test fun `FR-101 picking a voice saves it and plays with it`() = runTest {
        val v = withAudio()
        app.startSession(); v.load(); idle()
        v.onAction(SessionAction.PickVoice(com.signswipe.core.domain.model.Voice.DEVICE)); idle()
        assertEquals(com.signswipe.core.domain.model.Voice.DEVICE, app.settingsRepo.value!!.voice)
        assertEquals(com.signswipe.core.domain.model.Voice.DEVICE, v.state.value!!.settings.voice)
        assertEquals(listOf("간판s01" to 0.75f), tts.spoken)
    }

    @Test fun `a voice without clips cannot be picked`() = runTest {
        val v = withAudio()
        app.startSession(); v.load(); idle()
        v.onAction(SessionAction.PickVoice(com.signswipe.core.domain.model.Voice.TYPECAST)); idle()
        assertEquals(com.signswipe.core.domain.model.Voice.GEMINI, app.settingsRepo.value!!.voice)
        assertTrue(clips.plays.isEmpty() && tts.spoken.isEmpty())
    }

    @Test fun `answering stops the sound`() = runTest {
        val v = withAudio()
        app.startSession(); v.load(); idle()
        val before = clips.stops
        v.onAction(SessionAction.Swiped(Answer.KNOWN)); idle()
        assertTrue(clips.stops > before)
    }
}
