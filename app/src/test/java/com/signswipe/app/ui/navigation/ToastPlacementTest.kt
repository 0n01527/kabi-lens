package com.signswipe.app.ui.navigation

import androidx.compose.ui.unit.dp
import com.signswipe.app.ui.theme.Dimens
import org.junit.Test
import kotlin.test.assertTrue

/**
 * QA Q-01 (S25 Ultra, 3-button navigation = 48dp bar): the toast was drawn under the system navigation bar
 * on screens without tabs (Topics, Detail) and over the tab labels on tab screens.
 */
class ToastPlacementTest {
    private val navBar = 48.dp

    @Test fun `screens without tabs keep the toast above the system navigation bar`() {
        assertTrue(toastBottom(Routes.TOPICS, navBar) >= navBar + 16.dp)
        assertTrue(toastBottom(Routes.DETAIL, navBar) >= navBar + 16.dp)
    }

    @Test fun `tab screens keep the toast above the tab bar and the navigation bar`() {
        assertTrue(toastBottom(Routes.HOME, navBar) >= navBar + Dimens.tabBarHeight + 8.dp)
    }

    @Test fun `session keeps the toast above the answer buttons and the navigation bar`() {
        assertTrue(toastBottom(Routes.SESSION, navBar) >= navBar + 150.dp)
    }

    @Test fun `gesture navigation (no bar) keeps the old spacing`() {
        assertTrue(toastBottom(Routes.TOPICS, 0.dp) == 24.dp)
    }
}
