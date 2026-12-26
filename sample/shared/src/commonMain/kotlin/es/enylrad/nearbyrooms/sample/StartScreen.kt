package es.enylrad.nearbyrooms.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import es.enylrad.nearbyrooms.FoundRoom
import es.enylrad.nearbyrooms.JoinRefusal
import es.enylrad.nearbyrooms.LinkStatus

private val STATUS_BADGE_SIZE = 40.dp
private val ENTRY_CODE_WIDTH = 132.dp

/** Keeps the last room clear of the button that floats over the end of the list. */
private val ROOM_FOR_THE_BUTTON = 88.dp

/**
 * The start of the sample: the status of the radio, who this phone is, the rooms around and the way to create one.
 * [onAllow] asks the person for what the radio needs, which each platform does its own way.
 */
@Composable
internal fun StartScreen(
    state: SampleState,
    actions: StartActions,
    onAllow: () -> Unit,
) {
    var entryCode by rememberSaveable { mutableStateOf("") }
    var isCreating by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = { TopAppBar(title = { Text("Nearby rooms") }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { isCreating = true },
                // Material hides the text of this button from a screen reader, which reads its icon.
                icon = { Icon(SampleIcons.plus, contentDescription = CREATE_A_ROOM) },
                text = { Text(CREATE_A_ROOM) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(horizontal = Gap.WIDE).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Gap.NORMAL),
        ) {
            val onRemedy = if (state.status == LinkStatus.MISSING_PERMISSION) onAllow else actions::refreshStatus
            StatusCard(state.status, onRemedy)
            WhoIAm(state.myName, actions::rename, entryCode, onEntryCodeChange = { entryCode = it })
            state.refusal?.let { refusal -> Notice(refusal.text) }
            if (!isCreating) state.problem?.let { problem -> ProblemText(problem) }
            RoomsAround(state, onJoin = { found -> actions.join(found, entryCode) }, onCancel = actions::cancelJoin)
            Spacer(Modifier.height(ROOM_FOR_THE_BUTTON))
        }
    }
    if (isCreating) {
        CreateRoomSheet(
            suggestedName = roomNameOf(state.myName),
            problem = state.problem,
            onCreate = actions::create,
            onDismiss = { isCreating = false },
        )
    }
}

@Composable
private fun StatusCard(
    status: LinkStatus,
    onRemedy: () -> Unit,
) {
    val isReady = status == LinkStatus.READY
    val colors = MaterialTheme.colorScheme
    val cardColors = CardDefaults.cardColors(if (isReady) colors.surfaceContainer else colors.errorContainer)
    Card(modifier = Modifier.fillMaxWidth(), colors = cardColors) {
        Row(
            modifier = Modifier.padding(start = Gap.WIDE, top = Gap.NORMAL, end = Gap.NORMAL, bottom = Gap.NORMAL),
            horizontalArrangement = Arrangement.spacedBy(Gap.NORMAL),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val badgeColor = if (isReady) colors.secondaryContainer else Color.Transparent
            Box(Modifier.size(STATUS_BADGE_SIZE).background(badgeColor, CircleShape), Alignment.Center) {
                Icon(if (isReady) SampleIcons.radio else SampleIcons.warning, contentDescription = null)
            }
            Column(Modifier.weight(1f)) {
                Text(status.title, style = MaterialTheme.typography.titleMedium)
                Text(status.advice, style = MaterialTheme.typography.bodyMedium)
            }
            if (isReady) {
                TextButton(onClick = onRemedy) { Text(status.remedy) }
            } else {
                Button(onClick = onRemedy) { Text(status.remedy) }
            }
        }
    }
}

/** The name the others see, and the code for a room that asks for one. A room does not tell whether it does. */
@Composable
private fun WhoIAm(
    name: String,
    onRename: (String) -> Unit,
    entryCode: String,
    onEntryCodeChange: (String) -> Unit,
) {
    // The field keeps what is being typed: a name that came back from the model a moment later would move the cursor.
    var typedName by rememberSaveable { mutableStateOf(name) }
    Row(horizontalArrangement = Arrangement.spacedBy(Gap.NORMAL)) {
        OutlinedTextField(
            value = typedName,
            onValueChange = { typed ->
                typedName = typed
                onRename(typed)
            },
            modifier = Modifier.weight(1f),
            label = { Text("Your name") },
            singleLine = true,
        )
        OutlinedTextField(
            value = entryCode,
            onValueChange = onEntryCodeChange,
            modifier = Modifier.width(ENTRY_CODE_WIDTH),
            label = { Text("Entry code") },
            placeholder = { Text("None") },
            singleLine = true,
        )
    }
}

/** Something the person should know that is nobody's fault, such as why a room did not let this phone in. */
@Composable
internal fun Notice(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = Gap.WIDE, vertical = Gap.NORMAL),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** What the library refused to do, in its own words. */
@Composable
internal fun ProblemText(
    problem: String,
    modifier: Modifier = Modifier,
) {
    Text(problem, modifier, MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

@PreviewLightDark
@Composable
private fun StartScreenPreview() {
    val awaited = FoundRoom(endpointId = "B4RT", name = "Board games")
    val nearby = listOf(FoundRoom("X7KQ", "Leo's room"), awaited, FoundRoom("M2PD", "Classroom 2B"))
    val state = SampleState(status = LinkStatus.READY, myName = "Ana", nearby = nearby, joining = awaited)
    SampleTheme { StartScreen(state, NoStartActions, onAllow = {}) }
}

@PreviewLightDark
@Composable
private fun StartScreenNotReadyPreview() {
    val state = SampleState(status = LinkStatus.MISSING_PERMISSION, myName = "Ana")
    SampleTheme { StartScreen(state, NoStartActions, onAllow = {}) }
}

@PreviewLightDark
@Composable
private fun StartScreenRefusedPreview() {
    val state = SampleState(
        status = LinkStatus.READY,
        myName = "Ana",
        nearby = listOf(FoundRoom("X7KQ", "Leo's room")),
        refusal = JoinRefusal.FULL,
        problem = "A profile name has 40 characters at most, not 52",
    )
    SampleTheme { StartScreen(state, NoStartActions, onAllow = {}) }
}

private object NoStartActions : StartActions {
    override fun refreshStatus() = Unit

    override fun rename(name: String) = Unit

    override fun create(draft: RoomDraft) = Unit

    override fun join(
        found: FoundRoom,
        entryCode: String,
    ) = Unit

    override fun cancelJoin() = Unit
}
