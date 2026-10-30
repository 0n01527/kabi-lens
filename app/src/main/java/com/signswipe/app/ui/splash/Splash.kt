package com.signswipe.app.ui.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.signswipe.app.R
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.application.SyncLanguage
import com.signswipe.core.port.AppFlagsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** FR-01: sync the language, wait [splashMillis], then report whether onboarding is done. */
class SplashViewModel(
    private val syncLanguage: SyncLanguage,
    private val flags: AppFlagsRepository,
    private val splashMillis: Long,
) : ViewModel() {
    suspend fun run(): Boolean {
        try {
            syncLanguage()
        } catch (e: CancellationException) {
            throw e // never swallow cancellation
        } catch (e: Exception) {
            // A broken settings file must not block start-up; defaults are used.
        }
        delay(splashMillis)
        return flags.load().onboardingDone
    }
}

@Composable
fun SplashRoute(onDone: (onboardingDone: Boolean) -> Unit) {
    val c = LocalAppContainer.current
    val vm: SplashViewModel = viewModel(factory = viewModelFactory { initializer { SplashViewModel(c.syncLanguage, c.flagsRepo, c.splashMillis) } })
    val done = rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        val onboardingDone = vm.run()
        // Navigation must happen on the main thread even if the work above resumed elsewhere.
        withContext(Dispatchers.Main.immediate) { done.value(onboardingDone) }
    }
    SplashScreen()
}

@Composable
fun SplashScreen() {
    Column(
        Modifier.fillMaxSize().testTag("screen:splash"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier
                .rotate(-6f)
                .size(104.dp)
                .popShadow(Dimens.popMd, 30.dp)
                .background(Palette.known, RoundedCornerShape(30.dp))
                .border(1.dp, Palette.outline, RoundedCornerShape(30.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text("간", fontSize = 54.sp, style = MaterialTheme.typography.displayLarge, color = Palette.ink)
        }
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
        Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.titleSmall, color = Palette.textSub)
    }
}
