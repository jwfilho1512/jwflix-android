package com.jwflix.mobile.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Ícones do app: traço de 1,8 com pontas redondas em uma grade de 24, como no JWFlix de PC. */
object Icons {
    val Home = stroke("M4 11L12 4L20 11V19A1.5 1.5 0 0 1 18.5 20.5H5.5A1.5 1.5 0 0 1 4 19Z", "M9.5 20.5V14.5H14.5V20.5")
    val Tv = stroke("M5 7.5H19A1.8 1.8 0 0 1 20.8 9.3V17.7A1.8 1.8 0 0 1 19 19.5H5A1.8 1.8 0 0 1 3.2 17.7V9.3A1.8 1.8 0 0 1 5 7.5Z", "M8 3.5L12 7.5L16 3.5")
    val Movie = stroke("M4.8 5H19.2A1.6 1.6 0 0 1 20.8 6.6V17.4A1.6 1.6 0 0 1 19.2 19H4.8A1.6 1.6 0 0 1 3.2 17.4V6.6A1.6 1.6 0 0 1 4.8 5Z", "M8 5V19M16 5V19M3.2 9.7H8M3.2 14.3H8M16 9.7H20.8M16 14.3H20.8")
    val Series = stroke("M5 9H19A1.6 1.6 0 0 1 20.6 10.6V18.4A1.6 1.6 0 0 1 19 20H5A1.6 1.6 0 0 1 3.4 18.4V10.6A1.6 1.6 0 0 1 5 9Z", "M6 6.3H18M8 3.6H16")
    val Search = stroke("M10.8 17.6A6.8 6.8 0 1 0 10.8 4A6.8 6.8 0 1 0 10.8 17.6Z", "M15.8 15.8L20.3 20.3")
    val Bookmark = stroke("M6.5 4H17.5V20.5L12 16.3L6.5 20.5Z")
    val BookmarkFilled = filled("M6.5 4H17.5V20.5L12 16.3L6.5 20.5Z")
    val Settings = stroke("M4 7.5H13M17.5 7.5H20M4 16.5H6.5M11 16.5H20", "M15.2 9.7A2.2 2.2 0 1 0 15.2 5.3A2.2 2.2 0 1 0 15.2 9.7Z", "M8.8 18.7A2.2 2.2 0 1 0 8.8 14.3A2.2 2.2 0 1 0 8.8 18.7Z")
    val Play = filled("M8 5.2L18.8 12L8 18.8Z")
    val Pause = stroke("M8.5 5.5V18.5M15.5 5.5V18.5", width = 3f)
    val Back = stroke("M14.5 5L7.5 12L14.5 19")
    val Forward = stroke("M9.5 5L16.5 12L9.5 19")
    val Up = stroke("M5 14.5L12 7.5L19 14.5")
    val Down = stroke("M5 9.5L12 16.5L19 9.5")
    val Close = stroke("M6 6L18 18M18 6L6 18")
    val Previous = stroke("M17.5 6L9.5 12L17.5 18Z", "M6.5 6V18")
    val Next = stroke("M6.5 6L14.5 12L6.5 18Z", "M17.5 6V18")
    val Rewind = stroke("M4.5 12A7.5 7.5 0 1 0 7.2 6.2", "M7.6 2.9L7 6.5L10.6 7.1")
    val Skip = stroke("M19.5 12A7.5 7.5 0 1 1 16.8 6.2", "M16.4 2.9L17 6.5L13.4 7.1")
    val Aspect = stroke("M4 9V5.5H8M16 5.5H20V9M20 15V18.5H16M8 18.5H4V15")
    val Tracks = stroke("M5 5.5H19A1.6 1.6 0 0 1 20.6 7.1V16.9A1.6 1.6 0 0 1 19 18.5H5A1.6 1.6 0 0 1 3.4 16.9V7.1A1.6 1.6 0 0 1 5 5.5Z", "M7 11.5H10.5M13.5 11.5H17M7 15H13M16 15H17")
    val Float = stroke("M11 18.5H5A1.6 1.6 0 0 1 3.4 16.9V7.1A1.6 1.6 0 0 1 5 5.5H19A1.6 1.6 0 0 1 20.6 7.1V10", "M14 13.5H20.6V18.5H14Z")
    val List = stroke("M8.5 6.5H20M8.5 12H20M8.5 17.5H20M4.2 6.5H4.3M4.2 12H4.3M4.2 17.5H4.3")
    val Refresh = stroke("M19.5 12A7.5 7.5 0 1 1 16.8 6.2L19.5 8.5", "M19.5 4.5V8.5H15.5")
    val Logout = stroke("M10 4.5H5.5V19.5H10", "M10 12H20M16.5 8.5L20 12L16.5 15.5")
    val Star = filled("M12 4L14.4 9.2L20 9.9L15.9 13.8L16.9 19.4L12 16.7L7.1 19.4L8.1 13.8L4 9.9L9.6 9.2Z")
    val Eye = stroke("M2.8 12C5 7.8 8.2 5.8 12 5.8S19 7.8 21.2 12C19 16.2 15.8 18.2 12 18.2S5 16.2 2.8 12Z", "M12 14.8A2.8 2.8 0 1 0 12 9.2A2.8 2.8 0 1 0 12 14.8Z")
    val EyeOff = stroke("M5.5 8.2A15 15 0 0 0 2.8 12C5 16.2 8.2 18.2 12 18.2A9 9 0 0 0 16.5 17M9 6.3A10 10 0 0 1 12 5.8C15.8 5.8 19 7.8 21.2 12A15 15 0 0 1 19.3 14.9", "M4 4L20 20")
    val Plus = stroke("M12 5V19M5 12H19")
    val Check = stroke("M5 12.5L10 17.5L19.5 7")
    val Sun = stroke("M12 16A4 4 0 1 0 12 8A4 4 0 1 0 12 16Z", "M12 2.8V4.8M12 19.2V21.2M2.8 12H4.8M19.2 12H21.2M5.5 5.5L6.9 6.9M17.1 17.1L18.5 18.5M18.5 5.5L17.1 6.9M6.9 17.1L5.5 18.5")
    val Volume = stroke("M4 9.5H7.5L12 5.5V18.5L7.5 14.5H4Z", "M15.5 9A4.2 4.2 0 0 1 15.5 15M18 6.5A7.8 7.8 0 0 1 18 17.5")

    private fun stroke(vararg paths: String, width: Float = 1.8f): ImageVector = builder().apply {
        paths.forEach { path ->
            addPath(
                pathData = addPathNodes(path),
                stroke = SolidColor(Color.White),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

    private fun filled(path: String): ImageVector = builder().apply {
        addPath(
            pathData = addPathNodes(path),
            fill = SolidColor(Color.White),
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()

    private fun builder() = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
}
