package es.enylrad.nearbyrooms.sample

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The icons of the sample, drawn for it: lines of one width on a square of [SIDE]. */
internal object SampleIcons {
    val radio by lazy { icon("Radio", "M5 12a7 7 0 0 1 14 0", "M8.5 12a3.5 3.5 0 0 1 7 0", "M12 12v8") }
    val warning by lazy { icon("Warning", "M12 4l9 16H3z", "M12 10v4", "M12 17h.01") }
    val door by lazy { icon("Door", "M6 21V4h10v17", "M4 21h16", "M13 12h.01") }
    val plus by lazy { icon("Plus", "M12 5v14", "M5 12h14") }
    val minus by lazy { icon("Minus", "M5 12h14") }
    val check by lazy { icon("Check", "M5 12l4 4 10-10") }
    val down by lazy { icon("Down", "M7 10l5 5 5-5") }
    val lock by lazy { icon("Lock", "M6 11h12v9H6z", "M8 11V8a4 4 0 0 1 8 0v3") }
    val back by lazy { icon("Back", "M19 12H5", "M11 6l-6 6 6 6", isMirroredWhenReadFromTheRight = true) }
    val send by lazy { icon("Send", "M4 12l16-8-6 16-2.5-6.5z", isMirroredWhenReadFromTheRight = true) }

    private const val SIDE = 24f
    private const val LINE_WIDTH = 2f

    private fun icon(
        name: String,
        vararg lines: String,
        isMirroredWhenReadFromTheRight: Boolean = false,
    ): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = SIDE.dp,
            defaultHeight = SIDE.dp,
            viewportWidth = SIDE,
            viewportHeight = SIDE,
            autoMirror = isMirroredWhenReadFromTheRight,
        )
        lines.forEach { line ->
            builder.addPath(
                pathData = addPathNodes(line),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = LINE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return builder.build()
    }
}
