package es.enylrad.nearbyrooms.sample

/**
 * Something that happened in the room that a person would want to know while they look at something else: what
 * somebody said, or that the room closed. Each platform tells it as a notification, with the [title] over the [text].
 */
data class RoomNews(
    val title: String,
    val text: String,
)
