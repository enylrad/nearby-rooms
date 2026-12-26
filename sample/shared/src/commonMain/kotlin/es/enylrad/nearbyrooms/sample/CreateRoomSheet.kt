package es.enylrad.nearbyrooms.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import es.enylrad.nearbyrooms.GuestsReach
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** What `NearbyRooms.create` takes: a room for two at least, and for as many as fit in one message at most. */
private const val FEWEST_MEMBERS = 2
private const val MOST_MEMBERS = 48
private val MEMBER_COUNT_WIDTH = 36.dp

/** How long a seat can wait in the form: the two ends a room allows, and two times short enough to see them pass. */
private val SEAT_HOLDS = listOf(
    "No time" to Duration.ZERO,
    "1 min" to 1.minutes,
    "5 min" to 5.minutes,
    "No end" to Duration.INFINITE,
)

/** Half a form hides the button that creates the room, so the sheet has no half-open place to rest in. */
private val WHOLE_OR_HIDDEN = setOf(SheetValue.Hidden, SheetValue.Expanded)

/** The form of a new room, over the start. It stays open while the library refuses the room, saying why. */
@Composable
internal fun CreateRoomSheet(
    suggestedName: String,
    problem: String?,
    onCreate: (RoomDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    val whole = rememberBottomSheetState(SheetValue.Hidden, WHOLE_OR_HIDDEN)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = whole) {
        CreateRoomForm(suggestedName, problem, onCreate, onCancel = onDismiss)
    }
}

/** The name of a room and each of its rules, as its host chooses them. */
@Composable
internal fun CreateRoomForm(
    suggestedName: String,
    problem: String?,
    onCreate: (RoomDraft) -> Unit,
    onCancel: () -> Unit,
) {
    var draft by remember { mutableStateOf(RoomDraft(name = suggestedName)) }
    val edges = PaddingValues(start = Gap.SECTION, end = Gap.SECTION, bottom = Gap.SECTION)
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(edges),
        verticalArrangement = Arrangement.spacedBy(Gap.NORMAL),
    ) {
        Text(CREATE_A_ROOM, style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = draft.name,
            onValueChange = { name -> draft = draft.copy(name = name) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Room name") },
            singleLine = true,
        )
        MemberCount(draft.maxMembers, onChange = { count -> draft = draft.copy(maxMembers = count) })
        Setting(title = "Who leaves may return", note = "To their seat, once the door is closed") {
            Switch(draft.leaversMayReturn, onCheckedChange = { may -> draft = draft.copy(leaversMayReturn = may) })
        }
        SeatHold(draft.seatHoldWhileOpen, onChange = { hold -> draft = draft.copy(seatHoldWhileOpen = hold) })
        Reach(draft.guestsReach, onChange = { reach -> draft = draft.copy(guestsReach = reach) })
        OutlinedTextField(
            value = draft.entryCode,
            onValueChange = { code -> draft = draft.copy(entryCode = code) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Entry code") },
            placeholder = { Text("None") },
            supportingText = { Text("With none, nobody is asked for one.") },
            singleLine = true,
        )
        problem?.let { ProblemText(it) }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Gap.CLOSE, Alignment.End)) {
            TextButton(onClick = onCancel) { Text("Cancel") }
            Button(onClick = { onCreate(draft) }, enabled = draft.name.isNotBlank()) { Text("Create") }
        }
    }
}

/** One rule of a room: what it is, a line that says what it does, and how to change it. */
@Composable
private fun Setting(
    title: String,
    note: String,
    control: @Composable RowScope.() -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Gap.CLOSE), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(note, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        control()
    }
}

@Composable
private fun MemberCount(
    count: Int,
    onChange: (Int) -> Unit,
) {
    Setting(title = "Members", note = "From $FEWEST_MEMBERS to $MOST_MEMBERS, the host included") {
        OutlinedIconButton(onClick = { onChange(count - 1) }, enabled = count > FEWEST_MEMBERS) {
            Icon(SampleIcons.minus, contentDescription = "One member fewer")
        }
        Text(
            text = count.toString(),
            modifier = Modifier.widthIn(min = MEMBER_COUNT_WIDTH),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
        OutlinedIconButton(onClick = { onChange(count + 1) }, enabled = count < MOST_MEMBERS) {
            Icon(SampleIcons.plus, contentDescription = "One member more")
        }
    }
}

@Composable
private fun SeatHold(
    hold: Duration,
    onChange: (Duration) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Gap.TIGHT)) {
        Setting(title = "The seat of who drops waits", note = "While the door is open") {}
        Row(horizontalArrangement = Arrangement.spacedBy(Gap.CLOSE)) {
            SEAT_HOLDS.forEach { (label, time) ->
                val isChosen = time == hold
                FilterChip(
                    selected = isChosen,
                    onClick = { onChange(time) },
                    label = { Text(label) },
                    leadingIcon = { if (isChosen) Icon(SampleIcons.check, contentDescription = null) },
                )
            }
        }
    }
}

@Composable
private fun Reach(
    reach: GuestsReach,
    onChange: (GuestsReach) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Gap.CLOSE)) {
        Text("What a guest says reaches", style = MaterialTheme.typography.bodyLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            GuestsReach.entries.forEachIndexed { index, choice ->
                SegmentedButton(
                    selected = choice == reach,
                    onClick = { onChange(choice) },
                    shape = SegmentedButtonDefaults.itemShape(index, GuestsReach.entries.size),
                ) {
                    Text(choice.label)
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun CreateRoomFormPreview() {
    SampleTheme { CreateRoomForm(suggestedName = "Ana's room", problem = null, onCreate = {}, onCancel = {}) }
}

@PreviewLightDark
@Composable
private fun CreateRoomFormRefusedPreview() {
    val problem = "A code has 64 characters at most, not 80"
    SampleTheme { CreateRoomForm(suggestedName = "Ana's room", problem, onCreate = {}, onCancel = {}) }
}
