package es.enylrad.nearbyrooms.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import es.enylrad.nearbyrooms.ClosedReason
import es.enylrad.nearbyrooms.Member
import es.enylrad.nearbyrooms.Message

/** How much of the room its members may take before they scroll, so that what is said always has a place. */
private const val MEMBERS_SHARE = 0.5f

/**
 * A room this phone is in: who is there, what is said, and what its host can do. Once it closes it stays as it was,
 * with why. [onBack] leaves the room and goes back to the start.
 */
@Composable
internal fun RoomScreen(
    state: RoomState,
    actions: RoomActions,
    onBack: () -> Unit,
) {
    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = { RoomBar(state, onBack) },
        bottomBar = { Composer(state, actions::send) },
    ) { padding ->
        BoxWithConstraints(Modifier.padding(padding)) {
            val mostForMembers = maxHeight * MEMBERS_SHARE
            Column {
                Column(
                    modifier = Modifier
                        .heightIn(max = mostForMembers)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Gap.WIDE)
                        .padding(bottom = Gap.NORMAL),
                    verticalArrangement = Arrangement.spacedBy(Gap.NORMAL),
                ) {
                    state.closedReason?.let { reason -> ClosedBanner(reason, onBack) }
                    if (state.isHost && state.closedReason == null) HostControls(state.isLocked, actions)
                    Members(state, onSendAway = actions::kick)
                    if (state.sentAway.isNotEmpty()) SentAway(state.sentAway, onLetBack = actions::pardon)
                    state.problem?.let { problem -> ProblemText(problem) }
                }
                HorizontalDivider()
                Messages(state, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RoomBar(
    state: RoomState,
    onBack: () -> Unit,
) {
    TopAppBar(
        title = {
            Column {
                Text(state.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = state.summary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(SampleIcons.back, contentDescription = "Leave the room") }
        },
    )
}

@Composable
private fun ClosedBanner(
    reason: ClosedReason,
    onBack: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(Gap.WIDE), Arrangement.spacedBy(Gap.CLOSE)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Gap.NORMAL)) {
                Icon(SampleIcons.warning, contentDescription = null)
                Column {
                    Text(reason.text, style = MaterialTheme.typography.titleMedium)
                    Text("The room stays here as it was.", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Button(onClick = onBack, modifier = Modifier.align(Alignment.End)) { Text("Back to start") }
        }
    }
}

/** What only the host can do to the whole room. A door that was closed stays closed: a room has no way to open it. */
@Composable
private fun HostControls(
    isLocked: Boolean,
    actions: RoomActions,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Gap.CLOSE)) {
        AssistChip(
            onClick = actions::lock,
            label = { Text(if (isLocked) "The door is closed" else "Close the door") },
            enabled = !isLocked,
            leadingIcon = { Icon(SampleIcons.lock, contentDescription = null) },
        )
        AssistChip(onClick = actions::forgetLeavers, label = { Text("Forget who left") })
    }
}

private const val ME = "ana"
private val ANA = Member(id = ME, name = "Ana", isHost = true)
private val LEO = Member(id = "leo", name = "Leo", isHost = false)
private val MIA = Member(id = "mia", name = "Mia", isHost = false, isConnected = false)
private val NOA = Member(id = "noa", name = "Noa", isHost = false)
private val TALK = listOf(
    Message(senderId = LEO.id, text = "Is everyone here?"),
    Message(senderId = ME, text = "Mia dropped, her seat waits"),
    Message(senderId = LEO.id, text = "Then we start when she is back"),
)

@PreviewLightDark
@Composable
private fun RoomScreenPreview() {
    val state = RoomState(
        name = "Ana's room",
        myId = ME,
        isHost = true,
        members = listOf(ANA, LEO, MIA),
        messages = TALK,
        sentAway = listOf(NOA),
    )
    SampleTheme { RoomScreen(state, NoRoomActions, onBack = {}) }
}

@PreviewLightDark
@Composable
private fun RoomScreenAlonePreview() {
    val state = RoomState(name = "Ana's room", myId = ME, isHost = true, members = listOf(ANA), isLocked = true)
    SampleTheme { RoomScreen(state, NoRoomActions, onBack = {}) }
}

@PreviewLightDark
@Composable
private fun RoomScreenGuestPreview() {
    val state = RoomState(
        name = "Ana's room",
        myId = LEO.id,
        isHost = false,
        members = listOf(ANA, LEO, MIA),
        messages = TALK,
        problem = "A text has 2000 characters at most, not 2400",
    )
    SampleTheme { RoomScreen(state, NoRoomActions, onBack = {}) }
}

@PreviewLightDark
@Composable
private fun RoomScreenClosedPreview() {
    val state = RoomState(
        name = "Ana's room",
        myId = LEO.id,
        isHost = false,
        members = listOf(ANA, LEO, MIA),
        messages = TALK,
        closedReason = ClosedReason.KICKED,
    )
    SampleTheme { RoomScreen(state, NoRoomActions, onBack = {}) }
}

private object NoRoomActions : RoomActions {
    override fun send(
        text: String,
        toId: String?,
    ) = Unit

    override fun lock() = Unit

    override fun forgetLeavers() = Unit

    override fun kick(member: Member) = Unit

    override fun pardon(member: Member) = Unit
}
