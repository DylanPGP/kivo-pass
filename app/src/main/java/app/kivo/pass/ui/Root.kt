package app.kivo.pass.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.kivo.pass.AppViewModel
import app.kivo.pass.Screen

private data class NavState(val screen: Screen, val depth: Int)

@Composable
fun KivoRoot(vm: AppViewModel) {
    val state = NavState(vm.stack.last(), vm.stack.size)
    BackHandler(enabled = vm.stack.size > 1) { vm.pop() }
    Box(Modifier.fillMaxSize().background(KC.Ink).statusBarsPadding()) {
        AnimatedContent(
            targetState = state,
            transitionSpec = {
                if (targetState.depth >= initialState.depth) {
                    (slideInHorizontally { it / 6 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 6 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 6 } + fadeIn()) togetherWith (slideOutHorizontally { it / 6 } + fadeOut())
                }
            },
            label = "nav",
        ) { st -> ScreenHost(vm, st.screen) }
        ToastHost(vm)
    }
}

@Composable
private fun ScreenHost(vm: AppViewModel, s: Screen) {
    when (s) {
        Screen.Welcome -> WelcomeScreen(vm)
        is Screen.AccessSelect -> AccessSelectScreen(vm, s.changing)
        is Screen.SetSecret -> SetSecretScreen(vm, s.mode, s.changing)
        Screen.Unlock -> UnlockScreen(vm)
        Screen.Home -> HomeScreen(vm)
        is Screen.PasswordDetail -> PasswordDetailScreen(vm, s.id)
        is Screen.PasswordForm -> PasswordFormScreen(vm, s.id)
        is Screen.TotpForm -> TotpFormScreen(vm, s.id, s.draft)
        is Screen.CardDetail -> CardDetailScreen(vm, s.id)
        is Screen.CardForm -> CardFormScreen(vm, s.id)
        is Screen.SeedDetail -> SeedDetailScreen(vm, s.id)
        is Screen.SeedForm -> SeedFormScreen(vm, s.id)
        Screen.Settings -> SettingsScreen(vm)
        Screen.Audit -> AuditScreen(vm)
    }
}
