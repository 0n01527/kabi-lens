package com.signswipe.app.ui.saved

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.signswipe.app.R
import com.signswipe.app.ui.common.SignThumb
import com.signswipe.app.ui.common.categoryLabel
import com.signswipe.app.ui.components.Choice
import com.signswipe.app.ui.components.ChoiceDialog
import com.signswipe.app.ui.components.EmptyState
import com.signswipe.app.ui.components.PopButton
import com.signswipe.app.ui.components.PopChip
import com.signswipe.app.ui.components.PopIconButton
import com.signswipe.app.ui.components.PopStyle
import com.signswipe.app.ui.components.TopBar
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.core.application.GetSavedSigns
import com.signswipe.core.application.StartSession
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.SessionMode
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.stats.SavedList
import com.signswipe.core.domain.stats.SavedSort
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

data class SavedUiState(val filter: Category?, val sort: SavedSort, val list: SavedList)

sealed interface SavedEffect {
    data object OpenSession : SavedEffect
    data object NothingToStudy : SavedEffect
}

/** SCR-30 (FR-60~62). Filter and sort live for the tab's lifetime; the list reloads whenever the screen shows. */
class SavedViewModel(private val saved: GetSavedSigns, private val startSession: StartSession) : ViewModel() {
    private val _state = MutableStateFlow<SavedUiState?>(null)
    val state: StateFlow<SavedUiState?> = _state.asStateFlow()
    private val effects = Channel<SavedEffect>(Channel.BUFFERED)
    val effect = effects.receiveAsFlow()
    private var filter: Category? = null
    private var sort = SavedSort.RECENT
    private var starting = false

    fun refresh() {
        val f = filter
        val s = sort
        viewModelScope.launch {
            val list = saved(f, s)
            if (f == filter && s == sort) _state.value = SavedUiState(f, s, list)
        }
    }

    fun filter(c: Category?) {
        filter = c
        refresh()
    }

    fun sort(s: SavedSort) {
        sort = s
        refresh()
    }

    /** FR-62: practise exactly the signs on screen. */
    fun practice() {
        val ids = _state.value?.list?.items?.map { it.id }.orEmpty()
        if (ids.isEmpty() || starting) return
        starting = true
        viewModelScope.launch {
            try {
                effects.send(if (startSession(SessionMode.Saved(ids)) != null) SavedEffect.OpenSession else SavedEffect.NothingToStudy)
            } finally {
                starting = false
            }
        }
    }
}

@Composable
fun SavedRoute(onOpenSession: () -> Unit, onOpenDetail: (SignId) -> Unit) {
    val c = LocalAppContainer.current
    val vm: SavedViewModel = viewModel(factory = viewModelFactory { initializer { SavedViewModel(c.savedSigns, c.startSession) } })
    val state by vm.state.collectAsStateWithLifecycle()
    val toast = LocalToast.current
    val res = LocalContext.current.resources
    val open by rememberUpdatedState(onOpenSession)
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(vm) {
        vm.effect.collect {
            when (it) {
                SavedEffect.OpenSession -> open()
                SavedEffect.NothingToStudy -> toast.show(res.getString(R.string.toast_nothing))
            }
        }
    }
    state?.let { SavedScreen(it, vm::filter, vm::sort, vm::practice, onOpenDetail) }
}

@Composable
fun SavedScreen(s: SavedUiState, onFilter: (Category?) -> Unit, onSort: (SavedSort) -> Unit, onPractice: () -> Unit, onOpenDetail: (SignId) -> Unit) {
    var sorting by rememberSaveable { mutableStateOf(false) }
    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().testTag("saved:content")) {
        TopBar(stringResource(R.string.saved_title)) {
            PopIconButton(Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.saved_sort), { sorting = true })
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PopChip(stringResource(R.string.saved_all), s.filter == null, { onFilter(null) })
            Category.entries.forEach { c -> PopChip("${c.emoji} ${categoryLabel(c)}", s.filter == c, { onFilter(c) }, Modifier.testTag("chip:${c.key}")) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                !s.list.anySaved -> EmptyState("⭐", stringResource(R.string.saved_empty_title), stringResource(R.string.saved_empty_body), Modifier.align(Alignment.Center))
                s.list.items.isEmpty() -> EmptyState("", null, stringResource(R.string.saved_emptyTopic), Modifier.align(Alignment.Center))
                else -> LazyVerticalGrid(
                    GridCells.Fixed(2),
                    Modifier.fillMaxSize().testTag("saved:grid"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(s.list.items, key = { it.id.value }) { sign -> SignThumb(sign, { onOpenDetail(sign.id) }) }
                }
            }
        }
        if (s.list.items.isNotEmpty()) {
            Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)) {
                PopButton(stringResource(R.string.saved_practice, s.list.items.size), onPractice, style = PopStyle.Cyan)
            }
        }
    }
    if (sorting) {
        ChoiceDialog(
            stringResource(R.string.sort_title),
            listOf(
                Choice(stringResource(R.string.sort_recent), SavedSort.RECENT),
                Choice(stringResource(R.string.sort_az), SavedSort.AZ),
                Choice(stringResource(R.string.sort_hard), SavedSort.HARD),
            ),
            s.sort, stringResource(R.string.common_cancel),
            onPick = { onSort(it); sorting = false },
            onDismiss = { sorting = false },
        )
    }
}
