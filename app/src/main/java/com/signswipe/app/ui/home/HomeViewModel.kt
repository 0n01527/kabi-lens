package com.signswipe.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signswipe.app.R
import com.signswipe.app.ui.common.UiText
import com.signswipe.core.application.GetHomeSummary
import com.signswipe.core.application.StartSession
import com.signswipe.core.domain.model.SessionMode
import com.signswipe.core.domain.stats.HomeSummary
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface HomeAction {
    data object Primary : HomeAction
    data class Topic(val category: com.signswipe.core.domain.model.Category) : HomeAction

    /** v1.3 FR-131: start a regional food course. */
    data class Course(val course: com.signswipe.core.domain.model.Course) : HomeAction
    data object StreakTip : HomeAction

    /** v1.15 FR-201: learn this season's signs as one short course. */
    data class Season(val picks: com.signswipe.core.application.SeasonalPicks) : HomeAction
}

sealed interface HomeEffect {
    data object OpenSession : HomeEffect
    data class Toast(val text: UiText) : HomeEffect
}

/** SCR-10 (FR-10~16). */
class HomeViewModel(
    private val summary: GetHomeSummary,
    private val startSession: StartSession,
    private val finishLeftover: com.signswipe.core.application.FinishSession? = null,
    private val ageRecommendation: com.signswipe.core.application.GetAgeRecommendation? = null,
    private val seasonal: com.signswipe.core.application.GetSeasonalPicks? = null,
) : ViewModel() {
    private val _season = MutableStateFlow<com.signswipe.core.application.SeasonalPicks?>(null)
    /** v1.15 FR-201: this season's signs; null when seasonal touches are off. */
    val season: StateFlow<com.signswipe.core.application.SeasonalPicks?> = _season.asStateFlow()
    private val _state = MutableStateFlow<HomeSummary?>(null)
    val state: StateFlow<HomeSummary?> = _state.asStateFlow()
    private val _forYou = MutableStateFlow<com.signswipe.core.application.AgeRecommendation?>(null)
    /** v1.9 FR-172: courses for the learner's age range; null when none is set. */
    val forYou: StateFlow<com.signswipe.core.application.AgeRecommendation?> = _forYou.asStateFlow()
    private val effects = Channel<HomeEffect>(Channel.BUFFERED)
    val effect = effects.receiveAsFlow()
    private var busy = false

    fun refresh() {
        viewModelScope.launch {
            // A session finished but never closed (app killed on the last sheet) still counts toward the streak.
            finishLeftover?.invoke()
            _forYou.value = ageRecommendation?.invoke()
            _season.value = seasonal?.invoke()
            _state.value = summary()
        }
    }

    fun onAction(a: HomeAction) {
        when (a) {
            HomeAction.StreakTip -> effects.trySend(HomeEffect.Toast(UiText.res(R.string.home_streakTip)))
            HomeAction.Primary -> when (_state.value?.hero) {
                is com.signswipe.core.domain.stats.HeroMode.Continue -> effects.trySend(HomeEffect.OpenSession)
                is com.signswipe.core.domain.stats.HeroMode.Practice -> start(SessionMode.Practice)
                else -> start(SessionMode.Normal)
            }
            is HomeAction.Topic -> start(SessionMode.Topic(a.category))
            is HomeAction.Course -> start(SessionMode.Course(a.course.id, a.course.signIds))
            is HomeAction.Season -> start(SessionMode.Course("season-${a.picks.season.key}", a.picks.signIds))
        }
    }

    private fun start(mode: SessionMode) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                if (startSession(mode) != null) effects.send(HomeEffect.OpenSession) else effects.send(HomeEffect.Toast(UiText.res(R.string.toast_nothing)))
            } finally {
                busy = false
            }
        }
    }
}
