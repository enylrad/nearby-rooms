package es.enylrad.nearbyrooms

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

/** What phones in a room say to each other. A change here that old versions can't read raises [PROTOCOL]. */
@Serializable
internal sealed interface Envelope {
    /**
     * The first thing a guest says, and the only message read without knowing which version wrote it. So what a later
     * version adds to it, or to its [profile], is skipped: the host still reads [protocol] and [appVersion], and
     * answers that the versions don't match instead of staying silent. Every other message comes after that check,
     * from a phone with the same version, and is refused if it brings anything unknown.
     */
    @Serializable
    @SerialName("hello")
    @JsonIgnoreUnknownKeys
    data class Hello(
        val protocol: Int,
        val appVersion: Int,
        val profile: Profile,
        /** For a room that asks newcomers for a code. Left out when there is none, as a version without it does. */
        val entryCode: String = "",
    ) : Envelope

    @Serializable
    @SerialName("welcome")
    data class Welcome(
        val members: List<Member>,
    ) : Envelope

    @Serializable
    @SerialName("refused")
    data class Refused(
        val reason: JoinRefusal,
    ) : Envelope

    @Serializable
    @SerialName("members")
    data class Members(
        val members: List<Member>,
    ) : Envelope

    @Serializable
    @SerialName("text")
    data class Text(
        val from: String,
        val to: String?,
        val text: String,
    ) : Envelope

    @Serializable
    @SerialName("closed")
    data class Closed(
        val reason: ClosedReason,
    ) : Envelope

    /** Says this phone is still there when it has nothing else to say. */
    @Serializable
    @SerialName("ping")
    data object Ping : Envelope

    /** Written as an [Envelope], and not as the message it is: that is what gives it its `type`. */
    fun encode(): ByteArray = Json.encodeToString<Envelope>(this).encodeToByteArray()

    companion object {
        const val PROTOCOL = 2

        /** Null for bytes that are not an envelope, so a stranger can't break the room. */
        fun decode(bytes: ByteArray): Envelope? =
            runCatching { Json.decodeFromString<Envelope>(bytes.decodeToString()) }.getOrNull()
    }
}
