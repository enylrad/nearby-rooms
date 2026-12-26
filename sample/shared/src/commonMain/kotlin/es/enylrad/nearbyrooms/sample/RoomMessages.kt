package es.enylrad.nearbyrooms.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.enylrad.nearbyrooms.Member

private val BUBBLE_MAX_WIDTH = 280.dp
private val RECIPIENT_MAX_WIDTH = 96.dp
private const val COMPOSER_MAX_LINES = 3
private const val EVERYONE = "Everyone"

/** What was said in the room, the last at the bottom: what this phone sent on one side, the rest on the other. */
@Composable
internal fun Messages(
    state: RoomState,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(Gap.WIDE),
        reverseLayout = true,
        verticalArrangement = Arrangement.spacedBy(Gap.CLOSE, Alignment.Bottom),
    ) {
        items(state.messages.asReversed()) { message ->
            val isMine = message.senderId == state.myId
            val sender = state.members.firstOrNull { it.id == message.senderId }?.name ?: "Someone who left"
            Bubble(message.text, sender = sender.takeUnless { isMine })
        }
    }
}

/** A text in the room. With no [sender] it is one this phone sent. */
@Composable
private fun Bubble(
    text: String,
    sender: String?,
) {
    val isMine = sender == null
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (isMine) Alignment.End else Alignment.Start) {
        sender?.let { name ->
            Text(name, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
        Surface(
            modifier = Modifier.widthIn(max = BUBBLE_MAX_WIDTH),
            shape = MaterialTheme.shapes.large,
            color = if (isMine) colors.primaryContainer else colors.surfaceContainerHigh,
        ) {
            Text(text, Modifier.padding(horizontal = Gap.NORMAL, vertical = Gap.CLOSE))
        }
    }
}

/** Where a text is written, and whom it is for. A room that closed takes no more. */
@Composable
internal fun Composer(
    state: RoomState,
    onSend: (text: String, toId: String?) -> Unit,
) {
    val isOpen = state.closedReason == null
    var text by rememberSaveable { mutableStateOf("") }
    var chosenId by rememberSaveable { mutableStateOf<String?>(null) }
    val others = state.members.filter { it.id != state.myId }
    // Somebody who left is nobody to write to: the text is for everyone again.
    val recipient = others.firstOrNull { it.id == chosenId }
    val send = {
        if (isOpen && text.isNotBlank()) {
            onSend(text, recipient?.id)
            text = ""
        }
    }
    Row(
        modifier = Modifier.navigationBarsPadding().padding(horizontal = Gap.NORMAL, vertical = Gap.CLOSE),
        horizontalArrangement = Arrangement.spacedBy(Gap.CLOSE),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RecipientChoice(recipient, others, isOpen, onChoose = { member -> chosenId = member?.id })
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f).onPreviewKeyEvent { event ->
                if (event.isPlainEnter) send()
                event.isPlainEnter
            },
            enabled = isOpen,
            placeholder = { Text(if (isOpen) "Message" else "The room is closed") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { send() }),
            maxLines = COMPOSER_MAX_LINES,
        )
        FilledIconButton(onClick = send, enabled = isOpen && text.isNotBlank()) {
            Icon(SampleIcons.send, contentDescription = "Send")
        }
    }
}

/** Enter on a keyboard with keys sends, as the key of the one on the screen does. With Shift it adds a line. */
private val KeyEvent.isPlainEnter: Boolean
    get() = key == Key.Enter && type == KeyEventType.KeyDown && !isShiftPressed

/** Whom the next text is for: everyone, or [recipient] alone. */
@Composable
private fun RecipientChoice(
    recipient: Member?,
    others: List<Member>,
    isEnabled: Boolean,
    onChoose: (Member?) -> Unit,
) {
    var isChoosing by remember { mutableStateOf(false) }
    val choose = { member: Member? ->
        onChoose(member)
        isChoosing = false
    }
    Box {
        AssistChip(
            onClick = { isChoosing = true },
            label = {
                Text(
                    text = recipient?.name ?: EVERYONE,
                    modifier = Modifier.widthIn(max = RECIPIENT_MAX_WIDTH),
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                )
            },
            enabled = isEnabled,
            trailingIcon = { Icon(SampleIcons.down, contentDescription = "Choose whom the text is for") },
        )
        DropdownMenu(expanded = isChoosing, onDismissRequest = { isChoosing = false }) {
            DropdownMenuItem(text = { Text(EVERYONE) }, onClick = { choose(null) })
            others.forEach { member ->
                DropdownMenuItem(text = { Text(member.name) }, onClick = { choose(member) })
            }
        }
    }
}
