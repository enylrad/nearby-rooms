package es.enylrad.nearbyrooms.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import es.enylrad.nearbyrooms.Member

private val AVATAR_SIZE = 40.dp
private val AVATAR_LINE_WIDTH = 1.5.dp
private val AVATAR_DASH = 4.dp
private const val NO_NAME_INITIAL = "?"

/** Who is in the room, and for its host the way to send each guest away. */
@Composable
internal fun Members(
    state: RoomState,
    onSendAway: (Member) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Gap.CLOSE)) {
        SectionTitle("Members · ${state.members.size}")
        state.members.forEach { member ->
            val isMe = member.id == state.myId
            val canBeSentAway = state.isHost && state.closedReason == null && !isMe
            MemberRow(member, isMe, onSendAway = { onSendAway(member) }.takeIf { canBeSentAway })
        }
    }
}

@Composable
private fun MemberRow(
    member: Member,
    isMe: Boolean,
    onSendAway: (() -> Unit)?,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Gap.NORMAL), verticalAlignment = Alignment.CenterVertically) {
        Avatar(member)
        Column(Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Gap.CLOSE),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(member.name, style = MaterialTheme.typography.bodyLarge)
                if (member.isHost) Badge("Host")
                if (isMe) Badge("You")
            }
            Text(
                text = if (member.isConnected) "Connected" else "Not connected, the seat waits",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        onSendAway?.let { sendAway -> TextButton(onClick = sendAway) { Text("Send away") } }
    }
}

/** The first letter of a member in a circle, which is only a dashed line while their seat waits for them. */
@Composable
private fun Avatar(member: Member) {
    val colors = MaterialTheme.colorScheme
    val circle = when {
        member.isConnected -> Modifier.background(colors.secondaryContainer, CircleShape)
        else -> Modifier.dashedCircle(colors.outline)
    }
    Box(Modifier.size(AVATAR_SIZE).then(circle), Alignment.Center) {
        val initial = member.name.trim().firstOrNull()?.uppercase() ?: NO_NAME_INITIAL
        val letterColor = if (member.isConnected) colors.onSecondaryContainer else colors.onSurfaceVariant
        Text(initial, color = letterColor, style = MaterialTheme.typography.titleMedium)
    }
}

private fun Modifier.dashedCircle(color: Color): Modifier = drawBehind {
    val dash = AVATAR_DASH.toPx()
    val dashes = PathEffect.dashPathEffect(floatArrayOf(dash, dash))
    val line = Stroke(width = AVATAR_LINE_WIDTH.toPx(), pathEffect = dashes)
    drawCircle(color, radius = (size.minDimension - line.width) / 2, style = line)
}

@Composable
private fun Badge(text: String) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = Gap.CLOSE),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

/** The members the host sent away, who can't join until it lets them back. Only the host knows who they are. */
@Composable
internal fun SentAway(
    members: List<Member>,
    onLetBack: (Member) -> Unit,
) {
    Column {
        SectionTitle("Sent away · ${members.size}")
        members.forEach { member ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(member.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "Cannot join",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                TextButton(onClick = { onLetBack(member) }) { Text("Let back") }
            }
        }
    }
}
