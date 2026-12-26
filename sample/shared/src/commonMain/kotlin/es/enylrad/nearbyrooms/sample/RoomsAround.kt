package es.enylrad.nearbyrooms.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.enylrad.nearbyrooms.FoundRoom
import es.enylrad.nearbyrooms.LinkStatus

private val LOOKING_SIGN_SIZE = 14.dp
private val WAITING_SIGN_SIZE = 20.dp
private val SIGN_LINE_WIDTH = 2.dp
private val NO_ROOMS_ICON_SIZE = 32.dp

/** The rooms this phone finds, each with the way in. While one is asked, the others have to wait. */
@Composable
internal fun RoomsAround(
    state: SampleState,
    onJoin: (FoundRoom) -> Unit,
    onCancel: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Gap.CLOSE)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            SectionTitle("Rooms around")
            if (state.status == LinkStatus.READY) Looking()
        }
        if (state.nearby.isEmpty()) NoRooms()
        state.nearby.forEach { found ->
            FoundRoomRow(
                found = found,
                isAwaited = found == state.joining,
                canJoin = state.joining == null,
                onJoin = { onJoin(found) },
                onCancel = onCancel,
            )
        }
    }
}

/** The name of a part of a screen, over what belongs to it. */
@Composable
internal fun SectionTitle(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun Looking() {
    Row(horizontalArrangement = Arrangement.spacedBy(Gap.TIGHT), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(LOOKING_SIGN_SIZE), strokeWidth = SIGN_LINE_WIDTH)
        Text(
            text = "Looking",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun NoRooms() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(Gap.SECTION),
        verticalArrangement = Arrangement.spacedBy(Gap.TIGHT),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val soft = MaterialTheme.colorScheme.onSurfaceVariant
        Icon(SampleIcons.door, contentDescription = null, modifier = Modifier.size(NO_ROOMS_ICON_SIZE), tint = soft)
        Text("No rooms around yet", style = MaterialTheme.typography.bodyLarge)
        Text(
            text = "They show up here when a phone nearby hosts one.",
            color = soft,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun FoundRoomRow(
    found: FoundRoom,
    isAwaited: Boolean,
    canJoin: Boolean,
    onJoin: () -> Unit,
    onCancel: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier.padding(start = Gap.WIDE, top = Gap.NORMAL, end = Gap.NORMAL, bottom = Gap.NORMAL),
            horizontalArrangement = Arrangement.spacedBy(Gap.NORMAL),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val soft = MaterialTheme.colorScheme.onSurfaceVariant
            Icon(SampleIcons.door, contentDescription = null, tint = soft)
            Column(Modifier.weight(1f)) {
                Text(found.name, style = MaterialTheme.typography.bodyLarge)
                val note = if (isAwaited) "Waiting for the host…" else found.endpointId
                Text(note, color = soft, style = MaterialTheme.typography.bodyMedium)
            }
            if (isAwaited) {
                CircularProgressIndicator(Modifier.size(WAITING_SIGN_SIZE), strokeWidth = SIGN_LINE_WIDTH)
                TextButton(onClick = onCancel) { Text("Cancel") }
            } else {
                FilledTonalButton(onClick = onJoin, enabled = canJoin) { Text("Join") }
            }
        }
    }
}
