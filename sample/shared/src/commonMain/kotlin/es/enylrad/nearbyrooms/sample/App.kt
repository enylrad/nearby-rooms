package es.enylrad.nearbyrooms.sample

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier

/**
 * The whole sample, the same on every platform: the start, or the room this phone is in. [onAllow] asks the person
 * for what the radio needs, which each platform does its own way.
 */
@Composable
fun App(
    session: SampleSession,
    onAllow: () -> Unit,
) {
    SampleTheme {
        val room by session.model.room.collectAsState()
        val shownRoom = room
        if (shownRoom == null) {
            val state by session.model.state.collectAsState()
            StartScreen(state, session.model, onAllow)
        } else {
            val state by shownRoom.state.collectAsState()
            RoomScreen(state, shownRoom, onBack = session.model::backToStart)
        }
    }
}

/** The colors and the letters of the sample: the ones Material gives, in light or in dark as the phone is. */
@Composable
fun SampleTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize(), content = content)
    }
}
