package com.example.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lean local vector definitions replacing androidx.compose.material:material-icons-extended (~7 MB saved).
 * Core symbols (Add, ArrowBack, Close, Edit, Favorite, FavoriteBorder, MoreVert, Person, PlayArrow,
 * Refresh, Search, Settings, Share) remain backed by material-icons-core.
 */
object WalkmanIcons {

    private inline fun icon(
        name: String,
        autoMirror: Boolean = false,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.NonZero,
            pathBuilder = block
        )
    }.build()

    val Pause: ImageVector by lazy {
        icon("WalkmanIcons.Pause") {
            moveTo(6f, 19f); horizontalLineToRelative(4f); verticalLineTo(5f); horizontalLineTo(6f); verticalLineToRelative(14f); close()
            moveTo(14f, 5f); verticalLineToRelative(14f); horizontalLineToRelative(4f); verticalLineTo(5f); horizontalLineToRelative(-4f); close()
        }
    }

    val Favorite: ImageVector by lazy {
        icon("WalkmanIcons.Favorite") {
            moveTo(12f, 21.35f)
            lineToRelative(-1.45f, -1.32f)
            curveTo(5.4f, 15.36f, 2f, 12.28f, 2f, 8.5f)
            curveTo(2f, 5.42f, 4.42f, 3f, 7.5f, 3f)
            curveToRelative(1.74f, 0f, 3.41f, 0.81f, 4.5f, 2.09f)
            curveTo(13.09f, 3.81f, 14.76f, 3f, 16.5f, 3f)
            curveTo(19.58f, 3f, 22f, 5.42f, 22f, 8.5f)
            curveToRelative(0f, 3.78f, -3.4f, 6.86f, -8.55f, 11.54f)
            lineTo(12f, 21.35f)
            close()
        }
    }

    val FavoriteBorder: ImageVector by lazy {
        icon("WalkmanIcons.FavoriteBorder") {
            moveTo(16.5f, 3f)
            curveToRelative(-1.74f, 0f, -3.41f, 0.81f, -4.5f, 2.09f)
            curveTo(10.91f, 3.81f, 9.24f, 3f, 7.5f, 3f)
            curveTo(4.42f, 3f, 2f, 5.42f, 2f, 8.5f)
            curveToRelative(0f, 3.78f, 3.4f, 6.86f, 8.55f, 11.54f)
            lineTo(12f, 21.35f)
            lineToRelative(1.45f, -1.32f)
            curveTo(18.6f, 15.36f, 22f, 12.28f, 22f, 8.5f)
            curveTo(22f, 5.42f, 19.58f, 3f, 16.5f, 3f)
            close()
            moveTo(12.1f, 18.55f)
            lineToRelative(-0.1f, 0.1f)
            lineToRelative(-0.1f, -0.1f)
            curveTo(7.14f, 14.24f, 4f, 11.39f, 4f, 8.5f)
            curveTo(4f, 6.5f, 5.5f, 5f, 7.5f, 5f)
            curveToRelative(1.54f, 0f, 3.04f, 0.99f, 3.57f, 2.36f)
            horizontalLineToRelative(1.87f)
            curveTo(13.46f, 5.99f, 14.96f, 5f, 16.5f, 5f)
            curveToRelative(2f, 0f, 3.5f, 1.5f, 3.5f, 3.5f)
            curveToRelative(0f, 2.89f, -3.14f, 5.74f, -7.9f, 10.05f)
            close()
        }
    }

    val SkipNext: ImageVector by lazy {
        icon("WalkmanIcons.SkipNext") {
            moveTo(6f, 18f); lineToRelative(8.5f, -6f); lineTo(6f, 6f); verticalLineToRelative(12f); close()
            moveTo(16f, 6f); verticalLineToRelative(12f); horizontalLineToRelative(2f); verticalLineTo(6f); horizontalLineToRelative(-2f); close()
        }
    }

    val SkipPrevious: ImageVector by lazy {
        icon("WalkmanIcons.SkipPrevious") {
            moveTo(6f, 6f); horizontalLineToRelative(2f); verticalLineToRelative(12f); horizontalLineTo(6f); close()
            moveTo(9.5f, 12f); lineToRelative(8.5f, 6f); verticalLineTo(6f); close()
        }
    }

    val Shuffle: ImageVector by lazy {
        icon("WalkmanIcons.Shuffle") {
            moveTo(10.59f, 9.17f); lineTo(5.41f, 4f); lineTo(4f, 5.41f); lineToRelative(5.17f, 5.17f); lineToRelative(1.42f, -1.41f); close()
            moveTo(14.5f, 4f); lineToRelative(2.04f, 2.04f); lineTo(4f, 18.59f); lineTo(5.41f, 20f); lineTo(17.96f, 7.46f); lineTo(20f, 9.5f); verticalLineTo(4f); horizontalLineToRelative(-5.5f); close()
            moveTo(14.83f, 13.41f); lineToRelative(-1.41f, 1.41f); lineToRelative(3.13f, 3.13f); lineTo(14.5f, 20f); horizontalLineTo(20f); verticalLineToRelative(-5.5f); lineToRelative(-2.04f, 2.04f); lineToRelative(-3.13f, -3.13f); close()
        }
    }

    val Repeat: ImageVector by lazy {
        icon("WalkmanIcons.Repeat") {
            moveTo(7f, 7f); horizontalLineToRelative(10f); verticalLineToRelative(3f); lineToRelative(4f, -4f); lineToRelative(-4f, -4f); verticalLineToRelative(3f); horizontalLineTo(5f); verticalLineToRelative(6f); horizontalLineToRelative(2f); verticalLineTo(7f); close()
            moveTo(17f, 17f); horizontalLineTo(7f); verticalLineToRelative(-3f); lineToRelative(-4f, 4f); lineToRelative(4f, 4f); verticalLineToRelative(-3f); horizontalLineToRelative(12f); verticalLineToRelative(-6f); horizontalLineToRelative(-2f); verticalLineToRelative(4f); close()
        }
    }

    val RepeatOne: ImageVector by lazy {
        icon("WalkmanIcons.RepeatOne") {
            moveTo(7f, 7f); horizontalLineToRelative(10f); verticalLineToRelative(3f); lineToRelative(4f, -4f); lineToRelative(-4f, -4f); verticalLineToRelative(3f); horizontalLineTo(5f); verticalLineToRelative(6f); horizontalLineToRelative(2f); verticalLineTo(7f); close()
            moveTo(17f, 17f); horizontalLineTo(7f); verticalLineToRelative(-3f); lineToRelative(-4f, 4f); lineToRelative(4f, 4f); verticalLineToRelative(-3f); horizontalLineToRelative(12f); verticalLineToRelative(-6f); horizontalLineToRelative(-2f); verticalLineToRelative(4f); close()
            moveTo(13f, 15f); verticalLineTo(9f); horizontalLineToRelative(-1f); lineToRelative(-2f, 1f); verticalLineToRelative(1f); horizontalLineToRelative(1.5f); verticalLineToRelative(4f); horizontalLineTo(13f); close()
        }
    }

    val QueueMusic: ImageVector by lazy {
        icon("WalkmanIcons.QueueMusic", autoMirror = true) {
            moveTo(15f, 6f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(12f); verticalLineTo(6f); close()
            moveTo(15f, 10f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(12f); verticalLineToRelative(-2f); close()
            moveTo(3f, 16f); horizontalLineToRelative(8f); verticalLineToRelative(-2f); horizontalLineTo(3f); verticalLineToRelative(2f); close()
            moveTo(17f, 6f); verticalLineToRelative(8.18f); curveToRelative(-0.31f, -0.11f, -0.65f, -0.18f, -1f, -0.18f); curveToRelative(-1.66f, 0f, -3f, 1.34f, -3f, 3f); reflectiveCurveToRelative(1.34f, 3f, 3f, 3f); reflectiveCurveToRelative(3f, -1.34f, 3f, -3f); verticalLineTo(8f); horizontalLineToRelative(3f); verticalLineTo(6f); horizontalLineToRelative(-5f); close()
        }
    }

    val PlaylistPlay: ImageVector by lazy {
        icon("WalkmanIcons.PlaylistPlay", autoMirror = true) {
            moveTo(3f, 10f); horizontalLineToRelative(11f); verticalLineToRelative(2f); horizontalLineTo(3f); close()
            moveTo(3f, 6f); horizontalLineToRelative(11f); verticalLineToRelative(2f); horizontalLineTo(3f); close()
            moveTo(3f, 14f); horizontalLineToRelative(7f); verticalLineToRelative(2f); horizontalLineTo(3f); close()
            moveTo(16f, 13f); verticalLineToRelative(8f); lineToRelative(6f, -4f); close()
        }
    }

    val PlaylistAdd: ImageVector by lazy {
        icon("WalkmanIcons.PlaylistAdd", autoMirror = true) {
            moveTo(14f, 10f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(11f); verticalLineToRelative(-2f); close()
            moveTo(14f, 6f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(11f); verticalLineTo(6f); close()
            moveTo(18f, 14f); verticalLineToRelative(-4f); horizontalLineToRelative(-2f); verticalLineToRelative(4f); horizontalLineToRelative(-4f); verticalLineToRelative(2f); horizontalLineToRelative(4f); verticalLineToRelative(4f); horizontalLineToRelative(2f); verticalLineToRelative(-4f); horizontalLineToRelative(4f); verticalLineToRelative(-2f); horizontalLineToRelative(-4f); close()
            moveTo(3f, 16f); horizontalLineToRelative(7f); verticalLineToRelative(-2f); horizontalLineTo(3f); verticalLineToRelative(2f); close()
        }
    }

    val LibraryMusic: ImageVector by lazy {
        icon("WalkmanIcons.LibraryMusic") {
            moveTo(20f, 2f); horizontalLineTo(8f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(12f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(12f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(4f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(18f, 7f); horizontalLineToRelative(-3f); verticalLineToRelative(5.5f); curveToRelative(0f, 1.38f, -1.12f, 2.5f, -2.5f, 2.5f); reflectiveCurveTo(10f, 13.88f, 10f, 12.5f); reflectiveCurveToRelative(1.12f, -2.5f, 2.5f, -2.5f); curveToRelative(0.57f, 0f, 1.08f, 0.19f, 1.5f, 0.51f); verticalLineTo(5f); horizontalLineToRelative(4f); verticalLineToRelative(2f); close()
            moveTo(4f, 6f); horizontalLineTo(2f); verticalLineToRelative(14f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(14f); verticalLineToRelative(-2f); horizontalLineTo(4f); verticalLineTo(6f); close()
        }
    }

    val Album: ImageVector by lazy {
        icon("WalkmanIcons.Album") {
            moveTo(12f, 2f); curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f); reflectiveCurveToRelative(4.48f, 10f, 10f, 10f); reflectiveCurveToRelative(10f, -4.48f, 10f, -10f); reflectiveCurveTo(17.52f, 2f, 12f, 2f); close()
            moveTo(12f, 16.5f); curveToRelative(-2.49f, 0f, -4.5f, -2.01f, -4.5f, -4.5f); reflectiveCurveTo(9.51f, 7.5f, 12f, 7.5f); reflectiveCurveToRelative(4.5f, 2.01f, 4.5f, 4.5f); reflectiveCurveToRelative(-2.01f, 4.5f, -4.5f, 4.5f); close()
            moveTo(12f, 11f); curveToRelative(-0.55f, 0f, -1f, 0.45f, -1f, 1f); reflectiveCurveToRelative(0.45f, 1f, 1f, 1f); reflectiveCurveToRelative(1f, -0.45f, 1f, -1f); reflectiveCurveToRelative(-0.45f, -1f, -1f, -1f); close()
        }
    }

    val AudioFile: ImageVector by lazy {
        icon("WalkmanIcons.AudioFile") {
            moveTo(14f, 2f); horizontalLineTo(6f); curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f); lineTo(4f, 20f); curveToRelative(0f, 1.1f, 0.89f, 2f, 1.99f, 2f); horizontalLineTo(18f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(8f); lineToRelative(-6f, -6f); close()
            moveTo(16f, 13f); horizontalLineToRelative(-3f); verticalLineToRelative(3.75f); curveToRelative(0f, 1.24f, -1.01f, 2.25f, -2.25f, 2.25f); reflectiveCurveTo(8.5f, 17.99f, 8.5f, 16.75f); curveToRelative(0f, -1.24f, 1.01f, -2.25f, 2.25f, -2.25f); curveToRelative(0.46f, 0f, 0.89f, 0.14f, 1.25f, 0.38f); verticalLineTo(11f); horizontalLineToRelative(4f); verticalLineToRelative(2f); close()
            moveTo(13f, 9f); verticalLineTo(3.5f); lineTo(18.5f, 9f); horizontalLineTo(13f); close()
        }
    }

    val Equalizer: ImageVector by lazy {
        icon("WalkmanIcons.Equalizer") {
            moveTo(10f, 20f); horizontalLineToRelative(4f); verticalLineTo(4f); horizontalLineToRelative(-4f); verticalLineToRelative(16f); close()
            moveTo(4f, 20f); horizontalLineToRelative(4f); verticalLineToRelative(-8f); horizontalLineTo(4f); verticalLineToRelative(8f); close()
            moveTo(16f, 9f); verticalLineToRelative(11f); horizontalLineToRelative(4f); verticalLineTo(9f); horizontalLineToRelative(-4f); close()
        }
    }

    val GraphicEq: ImageVector by lazy {
        icon("WalkmanIcons.GraphicEq") {
            moveTo(7f, 18f); horizontalLineToRelative(2f); verticalLineTo(6f); horizontalLineTo(7f); verticalLineToRelative(12f); close()
            moveTo(11f, 22f); horizontalLineToRelative(2f); verticalLineTo(2f); horizontalLineToRelative(-2f); verticalLineToRelative(20f); close()
            moveTo(3f, 14f); horizontalLineToRelative(2f); verticalLineToRelative(-4f); horizontalLineTo(3f); verticalLineToRelative(4f); close()
            moveTo(15f, 18f); horizontalLineToRelative(2f); verticalLineTo(6f); horizontalLineToRelative(-2f); verticalLineToRelative(12f); close()
            moveTo(19f, 10f); verticalLineToRelative(4f); horizontalLineToRelative(2f); verticalLineToRelative(-4f); horizontalLineToRelative(-2f); close()
        }
    }

    val SurroundSound: ImageVector by lazy {
        icon("WalkmanIcons.SurroundSound") {
            moveTo(20f, 4f); horizontalLineTo(4f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(12f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(16f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(6f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(7.76f, 16.24f); lineToRelative(-1.41f, 1.41f); curveTo(4.78f, 16.1f, 4f, 14.05f, 4f, 12f); curveToRelative(0f, -2.05f, 0.78f, -4.1f, 2.34f, -5.66f); lineToRelative(1.41f, 1.41f); curveTo(6.59f, 8.93f, 6f, 10.46f, 6f, 12f); reflectiveCurveToRelative(0.59f, 3.07f, 1.76f, 4.24f); close()
            moveTo(12f, 16f); curveToRelative(-2.21f, 0f, -4f, -1.79f, -4f, -4f); reflectiveCurveToRelative(1.79f, -4f, 4f, -4f); reflectiveCurveToRelative(4f, 1.79f, 4f, 4f); reflectiveCurveToRelative(-1.79f, 4f, -4f, 4f); close()
            moveTo(17.66f, 17.66f); lineToRelative(-1.41f, -1.41f); curveTo(17.41f, 15.07f, 18f, 13.54f, 18f, 12f); reflectiveCurveToRelative(-0.59f, -3.07f, -1.76f, -4.24f); lineToRelative(1.41f, -1.41f); curveTo(19.22f, 7.9f, 20f, 9.95f, 20f, 12f); curveToRelative(0f, 2.05f, -0.78f, 4.1f, -2.34f, 5.66f); close()
            moveTo(12f, 10f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); reflectiveCurveToRelative(0.9f, 2f, 2f, 2f); reflectiveCurveToRelative(2f, -0.9f, 2f, -2f); reflectiveCurveToRelative(-0.9f, -2f, -2f, -2f); close()
        }
    }

    val Speed: ImageVector by lazy {
        icon("WalkmanIcons.Speed") {
            moveTo(20.38f, 8.57f); lineToRelative(-1.23f, 1.85f); curveToRelative(0.34f, 0.72f, 0.55f, 1.52f, 0.59f, 2.36f); curveToRelative(0.06f, 1.24f, -0.27f, 2.48f, -0.94f, 3.55f); lineTo(20.22f, 17.5f); curveToRelative(1.1f, -1.62f, 1.54f, -3.57f, 1.25f, -5.54f); curveToRelative(-0.18f, -1.25f, -0.64f, -2.41f, -1.09f, -3.39f); close()
            moveTo(10.59f, 15.41f); curveToRelative(0.78f, 0.78f, 2.05f, 0.78f, 2.83f, 0f); lineToRelative(5.66f, -8.49f); lineToRelative(-8.49f, 5.66f); curveToRelative(-0.78f, 0.78f, -0.78f, 2.05f, 0f, 2.83f); close()
            moveTo(12f, 4f); curveTo(6.48f, 4f, 2f, 8.48f, 2f, 14f); curveToRelative(0f, 1.22f, 0.22f, 2.42f, 0.65f, 3.54f); horizontalLineToRelative(2.19f); curveToRelative(-0.54f, -1.06f, -0.84f, -2.26f, -0.84f, -3.54f); curveToRelative(0f, -4.41f, 3.59f, -8f, 8f, -8f); curveToRelative(1.37f, 0f, 2.66f, 0.35f, 3.79f, 0.96f); lineToRelative(1.53f, -1.53f); curveTo(15.72f, 4.53f, 13.92f, 4f, 12f, 4f); close()
        }
    }

    val Tune: ImageVector by lazy {
        icon("WalkmanIcons.Tune") {
            moveTo(3f, 17f); verticalLineToRelative(2f); horizontalLineToRelative(6f); verticalLineToRelative(-2f); horizontalLineTo(3f); close()
            moveTo(3f, 5f); verticalLineToRelative(2f); horizontalLineToRelative(10f); verticalLineTo(5f); horizontalLineTo(3f); close()
            moveTo(13f, 21f); verticalLineToRelative(-2f); horizontalLineToRelative(8f); verticalLineToRelative(-2f); horizontalLineToRelative(-8f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f); verticalLineToRelative(6f); horizontalLineToRelative(2f); close()
            moveTo(7f, 9f); verticalLineToRelative(2f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(4f); verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineTo(9f); horizontalLineTo(7f); close()
            moveTo(21f, 13f); verticalLineToRelative(-2f); horizontalLineTo(11f); verticalLineToRelative(2f); horizontalLineToRelative(10f); close()
            moveTo(15f, 9f); horizontalLineToRelative(2f); verticalLineTo(7f); horizontalLineToRelative(4f); verticalLineTo(5f); horizontalLineToRelative(-4f); verticalLineTo(3f); horizontalLineToRelative(-2f); verticalLineToRelative(6f); close()
        }
    }

    val Headphones: ImageVector by lazy {
        icon("WalkmanIcons.Headphones") {
            moveTo(12f, 3f); curveToRelative(-4.97f, 0f, -9f, 4.03f, -9f, 9f); verticalLineToRelative(7f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(4f); verticalLineToRelative(-8f); horizontalLineTo(5f); verticalLineToRelative(-1f); curveToRelative(0f, -3.87f, 3.13f, -7f, 7f, -7f); reflectiveCurveToRelative(7f, 3.13f, 7f, 7f); verticalLineToRelative(1f); horizontalLineToRelative(-4f); verticalLineToRelative(8f); horizontalLineToRelative(4f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineToRelative(-7f); curveToRelative(0f, -4.97f, -4.03f, -9f, -9f, -9f); close()
        }
    }

    val ShowChart: ImageVector by lazy {
        icon("WalkmanIcons.ShowChart", autoMirror = true) {
            moveTo(3.5f, 18.49f); lineToRelative(6f, -6.01f); lineToRelative(4f, 4f); lineTo(22f, 6.92f); lineToRelative(-1.41f, -1.41f); lineToRelative(-7.09f, 7.97f); lineToRelative(-4f, -4f); lineTo(2f, 16.99f); close()
        }
    }

    val BarChart: ImageVector by lazy {
        icon("WalkmanIcons.BarChart") {
            moveTo(4f, 9f); horizontalLineToRelative(4f); verticalLineToRelative(11f); horizontalLineTo(4f); close()
            moveTo(16f, 13f); horizontalLineToRelative(4f); verticalLineToRelative(7f); horizontalLineToRelative(-4f); close()
            moveTo(10f, 4f); horizontalLineToRelative(4f); verticalLineToRelative(16f); horizontalLineToRelative(-4f); close()
        }
    }

    val Bedtime: ImageVector by lazy {
        icon("WalkmanIcons.Bedtime") {
            moveTo(12.34f, 2.02f); curveToRelative(-2.59f, -0.1f, -5.06f, 0.77f, -6.99f, 2.5f); curveToRelative(-4.2f, 3.74f, -4.35f, 10.27f, -0.35f, 14.23f); curveToRelative(3.9f, 3.86f, 10.22f, 3.87f, 14.12f, 0.01f); curveToRelative(0.51f, -0.51f, 0.96f, -1.07f, 1.35f, -1.67f); curveToRelative(0.28f, -0.43f, -0.09f, -0.99f, -0.59f, -0.92f); curveToRelative(-0.85f, 0.13f, -1.74f, 0.12f, -2.64f, -0.07f); curveToRelative(-3.47f, -0.73f, -6.12f, -3.72f, -6.34f, -7.26f); curveToRelative(-0.15f, -2.32f, 0.7f, -4.46f, 2.15f, -6.02f); curveToRelative(0.35f, -0.38f, 0.11f, -0.99f, -0.41f, -1.0f); curveToRelative(-0.1f, 0f, -0.2f, 0.2f, -0.3f, 0.2f); close()
        }
    }

    val Schedule: ImageVector by lazy {
        icon("WalkmanIcons.Schedule") {
            moveTo(11.99f, 2f); curveTo(6.47f, 2f, 2f, 6.48f, 2f, 12f); reflectiveCurveToRelative(4.47f, 10f, 9.99f, 10f); curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f); reflectiveCurveTo(17.52f, 2f, 11.99f, 2f); close()
            moveTo(12f, 20f); curveToRelative(-4.42f, 0f, -8f, -3.58f, -8f, -8f); reflectiveCurveToRelative(3.58f, -8f, 8f, -8f); reflectiveCurveToRelative(8f, 3.58f, 8f, 8f); reflectiveCurveToRelative(-3.58f, 8f, -8f, 8f); close()
            moveTo(12.5f, 7f); horizontalLineTo(11f); verticalLineToRelative(6f); lineToRelative(5.25f, 3.15f); lineToRelative(0.75f, -1.23f); lineToRelative(-4.5f, -2.67f); close()
        }
    }

    val Bookmark: ImageVector by lazy {
        icon("WalkmanIcons.Bookmark") {
            moveTo(17f, 3f); horizontalLineTo(7f); curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f); lineTo(5f, 21f); lineToRelative(7f, -3f); lineToRelative(7f, 3f); verticalLineTo(5f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
        }
    }

    val BookmarkAdd: ImageVector by lazy {
        icon("WalkmanIcons.BookmarkAdd") {
            moveTo(21f, 7f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); verticalLineTo(7f); horizontalLineToRelative(-2f); verticalLineTo(5f); horizontalLineToRelative(2f); verticalLineTo(3f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineTo(7f); close()
            moveTo(19f, 21f); lineToRelative(-7f, -3f); lineToRelative(-7f, 3f); verticalLineTo(5f); curveToRelative(0f, -1.1f, 0.9f, -2f, 2f, -2f); horizontalLineToRelative(7f); curveToRelative(-0.63f, 0.84f, -1f, 1.87f, -1f, 3f); curveToRelative(0f, 2.76f, 2.24f, 5f, 5f, 5f); curveToRelative(0.34f, 0f, 0.68f, -0.03f, 1f, -0.1f); verticalLineTo(21f); close()
        }
    }

    val DirectionsCar: ImageVector by lazy {
        icon("WalkmanIcons.DirectionsCar") {
            moveTo(18.92f, 6.01f); curveTo(18.72f, 5.42f, 18.16f, 5f, 17.5f, 5f); horizontalLineToRelative(-11f); curveToRelative(-0.66f, 0f, -1.21f, 0.42f, -1.42f, 1.01f); lineTo(3f, 12f); verticalLineToRelative(8f); curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f); horizontalLineToRelative(1f); curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1f); verticalLineToRelative(-1f); horizontalLineToRelative(12f); verticalLineToRelative(1f); curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f); horizontalLineToRelative(1f); curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1f); verticalLineToRelative(-8f); lineToRelative(-2.08f, -5.99f); close()
            moveTo(6.5f, 16f); curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f); reflectiveCurveTo(5.67f, 13f, 6.5f, 13f); reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f); reflectiveCurveTo(7.33f, 16f, 6.5f, 16f); close()
            moveTo(17.5f, 16f); curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f); reflectiveCurveToRelative(0.67f, -1.5f, 1.5f, -1.5f); reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f); reflectiveCurveToRelative(-0.67f, 1.5f, -1.5f, 1.5f); close()
            moveTo(5f, 11f); lineToRelative(1.5f, -4.5f); horizontalLineToRelative(11f); lineTo(19f, 11f); horizontalLineTo(5f); close()
        }
    }

    val Lyrics: ImageVector by lazy {
        icon("WalkmanIcons.Lyrics") {
            moveTo(14f, 9f); curveToRelative(0f, -2.04f, 1.24f, -3.79f, 3f, -4.57f); verticalLineTo(4f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); horizontalLineTo(4f); curveTo(2.9f, 2f, 2.01f, 2.9f, 2.01f, 4f); lineTo(2f, 22f); lineToRelative(4f, -4f); horizontalLineToRelative(9f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineToRelative(-2.42f); curveToRelative(-1.76f, -0.78f, -3f, -2.53f, -3f, -4.58f); close()
            moveTo(10f, 14f); horizontalLineTo(6f); verticalLineToRelative(-2f); horizontalLineToRelative(4f); verticalLineToRelative(2f); close()
            moveTo(13f, 11f); horizontalLineTo(6f); verticalLineTo(9f); horizontalLineToRelative(7f); verticalLineToRelative(2f); close()
            moveTo(13f, 8f); horizontalLineTo(6f); verticalLineTo(6f); horizontalLineToRelative(7f); verticalLineToRelative(2f); close()
            moveTo(20f, 6.18f); curveTo(19.69f, 6.07f, 19.35f, 6f, 19f, 6f); curveToRelative(-1.66f, 0f, -3f, 1.34f, -3f, 3f); reflectiveCurveToRelative(1.34f, 3f, 3f, 3f); reflectiveCurveToRelative(3f, -1.34f, 3f, -3f); verticalLineTo(3f); horizontalLineToRelative(2f); verticalLineTo(1f); horizontalLineToRelative(-4f); verticalLineTo(6.18f); close()
        }
    }

    val VolumeUp: ImageVector by lazy {
        icon("WalkmanIcons.VolumeUp", autoMirror = true) {
            moveTo(3f, 9f); verticalLineToRelative(6f); horizontalLineToRelative(4f); lineToRelative(5f, 5f); verticalLineTo(4f); lineTo(7f, 9f); horizontalLineTo(3f); close()
            moveTo(16.5f, 12f); curveToRelative(0f, -1.77f, -1.02f, -3.29f, -2.5f, -4.03f); verticalLineToRelative(8.05f); curveToRelative(1.48f, -0.73f, 2.5f, -2.25f, 2.5f, -4.02f); close()
            moveTo(14f, 3.23f); verticalLineToRelative(2.06f); curveToRelative(2.89f, 0.86f, 5f, 3.54f, 5f, 6.71f); reflectiveCurveToRelative(-2.11f, 5.85f, -5f, 6.71f); verticalLineToRelative(2.06f); curveToRelative(4.01f, -0.91f, 7f, -4.49f, 7f, -8.77f); reflectiveCurveToRelative(-2.99f, -7.86f, -7f, -8.77f); close()
        }
    }

    val VolumeOff: ImageVector by lazy {
        icon("WalkmanIcons.VolumeOff", autoMirror = true) {
            moveTo(16.5f, 12f); curveToRelative(0f, -1.77f, -1.02f, -3.29f, -2.5f, -4.03f); verticalLineToRelative(2.21f); lineToRelative(2.45f, 2.45f); curveToRelative(0.03f, -0.2f, 0.05f, -0.41f, 0.05f, -0.63f); close()
            moveTo(19f, 12f); curveToRelative(0f, 0.94f, -0.2f, 1.82f, -0.54f, 2.64f); lineToRelative(1.51f, 1.51f); curveTo(20.63f, 14.91f, 21f, 13.5f, 21f, 12f); curveToRelative(0f, -4.28f, -2.99f, -7.86f, -7f, -8.77f); verticalLineToRelative(2.06f); curveToRelative(2.89f, 0.86f, 5f, 3.54f, 5f, 6.71f); close()
            moveTo(4.27f, 3f); lineTo(3f, 4.27f); lineTo(7.73f, 9f); horizontalLineTo(3f); verticalLineToRelative(6f); horizontalLineToRelative(4f); lineToRelative(5f, 5f); verticalLineToRelative(-6.73f); lineToRelative(4.25f, 4.25f); curveToRelative(-0.67f, 0.52f, -1.42f, 0.93f, -2.25f, 1.18f); verticalLineToRelative(2.06f); curveToRelative(1.38f, -0.31f, 2.63f, -0.95f, 3.69f, -1.81f); lineTo(19.73f, 21f); lineTo(21f, 19.73f); lineToRelative(-9f, -9f); lineTo(4.27f, 3f); close()
            moveTo(12f, 4f); lineTo(9.91f, 6.09f); lineTo(12f, 8.18f); verticalLineTo(4f); close()
        }
    }

    val Vibration: ImageVector by lazy {
        icon("WalkmanIcons.Vibration") {
            moveTo(0f, 15f); horizontalLineToRelative(2f); verticalLineTo(9f); horizontalLineTo(0f); verticalLineToRelative(6f); close()
            moveTo(3f, 17f); horizontalLineToRelative(2f); verticalLineTo(7f); horizontalLineTo(3f); verticalLineToRelative(10f); close()
            moveTo(22f, 9f); verticalLineToRelative(6f); horizontalLineToRelative(2f); verticalLineTo(9f); horizontalLineToRelative(-2f); close()
            moveTo(19f, 17f); horizontalLineToRelative(2f); verticalLineTo(7f); horizontalLineToRelative(-2f); verticalLineToRelative(10f); close()
            moveTo(16.5f, 3f); horizontalLineToRelative(-9f); curveTo(6.67f, 3f, 6f, 3.67f, 6f, 4.5f); verticalLineToRelative(15f); curveToRelative(0f, 0.83f, 0.67f, 1.5f, 1.5f, 1.5f); horizontalLineToRelative(9f); curveToRelative(0.83f, 0f, 1.5f, -0.67f, 1.5f, -1.5f); verticalLineToRelative(-15f); curveToRelative(0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f); close()
            moveTo(16f, 19f); horizontalLineTo(8f); verticalLineTo(5f); horizontalLineToRelative(8f); verticalLineToRelative(14f); close()
        }
    }

    val AutoAwesome: ImageVector by lazy {
        icon("WalkmanIcons.AutoAwesome") {
            moveTo(19f, 9f); lineToRelative(1.25f, -2.75f); lineTo(23f, 5f); lineToRelative(-2.75f, -1.25f); lineTo(19f, 1f); lineToRelative(-1.25f, 2.75f); lineTo(15f, 5f); lineToRelative(2.75f, 1.25f); lineTo(19f, 9f); close()
            moveTo(11.5f, 9.5f); lineTo(9f, 4f); lineTo(6.5f, 9.5f); lineTo(1f, 12f); lineToRelative(5.5f, 2.5f); lineTo(9f, 20f); lineToRelative(2.5f, -5.5f); lineTo(17f, 12f); lineToRelative(-5.5f, -2.5f); close()
            moveTo(19f, 15f); lineToRelative(-1.25f, 2.75f); lineTo(15f, 19f); lineToRelative(2.75f, 1.25f); lineTo(19f, 23f); lineToRelative(1.25f, -2.75f); lineTo(23f, 19f); lineToRelative(-2.75f, -1.25f); lineTo(19f, 15f); close()
        }
    }

    val Backup: ImageVector by lazy {
        icon("WalkmanIcons.Backup") {
            moveTo(19.35f, 10.04f); curveTo(18.67f, 6.59f, 15.64f, 4f, 12f, 4f); curveTo(9.11f, 4f, 6.6f, 5.64f, 5.35f, 8.04f); curveTo(2.34f, 8.36f, 0f, 10.91f, 0f, 14f); curveToRelative(0f, 3.31f, 2.69f, 6f, 6f, 6f); horizontalLineToRelative(13f); curveToRelative(2.76f, 0f, 5f, -2.24f, 5f, -5f); curveToRelative(0f, -2.64f, -2.05f, -4.78f, -4.65f, -4.96f); close()
            moveTo(14f, 13f); verticalLineToRelative(4f); horizontalLineToRelative(-4f); verticalLineToRelative(-4f); horizontalLineTo(7f); lineToRelative(5f, -5f); lineToRelative(5f, 5f); horizontalLineToRelative(-3f); close()
        }
    }

    val CloudDownload: ImageVector by lazy {
        icon("WalkmanIcons.CloudDownload") {
            moveTo(19.35f, 10.04f); curveTo(18.67f, 6.59f, 15.64f, 4f, 12f, 4f); curveTo(9.11f, 4f, 6.6f, 5.64f, 5.35f, 8.04f); curveTo(2.34f, 8.36f, 0f, 10.91f, 0f, 14f); curveToRelative(0f, 3.31f, 2.69f, 6f, 6f, 6f); horizontalLineToRelative(13f); curveToRelative(2.76f, 0f, 5f, -2.24f, 5f, -5f); curveToRelative(0f, -2.64f, -2.05f, -4.78f, -4.65f, -4.96f); close()
            moveTo(17f, 13f); lineToRelative(-5f, 5f); lineToRelative(-5f, -5f); horizontalLineToRelative(3f); verticalLineTo(9f); horizontalLineToRelative(4f); verticalLineToRelative(4f); horizontalLineToRelative(3f); close()
        }
    }

    val Download: ImageVector by lazy {
        icon("WalkmanIcons.Download") {
            moveTo(5f, 20f); horizontalLineToRelative(14f); verticalLineToRelative(-2f); horizontalLineTo(5f); verticalLineToRelative(2f); close()
            moveTo(19f, 9f); horizontalLineToRelative(-4f); verticalLineTo(3f); horizontalLineTo(9f); verticalLineToRelative(6f); horizontalLineTo(5f); lineToRelative(7f, 7f); lineToRelative(7f, -7f); close()
        }
    }

    val FileOpen: ImageVector by lazy {
        icon("WalkmanIcons.FileOpen") {
            moveTo(14f, 2f); horizontalLineTo(6f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(16f); curveToRelative(0f, 1.1f, 0.89f, 2f, 1.99f, 2f); horizontalLineTo(15f); verticalLineToRelative(-8f); horizontalLineToRelative(5f); verticalLineTo(8f); lineToRelative(-6f, -6f); close()
            moveTo(13f, 9f); verticalLineTo(3.5f); lineTo(18.5f, 9f); horizontalLineTo(13f); close()
            moveTo(17f, 21.66f); verticalLineTo(16f); horizontalLineToRelative(5.66f); verticalLineToRelative(2f); horizontalLineToRelative(-2.24f); lineToRelative(2.95f, 2.95f); lineToRelative(-1.41f, 1.41f); lineTo(19f, 19.41f); verticalLineToRelative(2.24f); horizontalLineToRelative(-2f); close()
        }
    }

    val FileUpload: ImageVector by lazy {
        icon("WalkmanIcons.FileUpload") {
            moveTo(9f, 16f); horizontalLineToRelative(6f); verticalLineToRelative(-6f); horizontalLineToRelative(4f); lineToRelative(-7f, -7f); lineToRelative(-7f, 7f); horizontalLineToRelative(4f); close()
            moveTo(5f, 18f); horizontalLineToRelative(14f); verticalLineToRelative(2f); horizontalLineTo(5f); close()
        }
    }

    val Folder: ImageVector by lazy {
        icon("WalkmanIcons.Folder") {
            moveTo(10f, 4f); horizontalLineTo(4f); curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f); lineTo(2f, 18f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(16f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(8f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); horizontalLineToRelative(-8f); lineToRelative(-2f, -2f); close()
        }
    }

    val FolderOpen: ImageVector by lazy {
        icon("WalkmanIcons.FolderOpen") {
            moveTo(20f, 6f); horizontalLineToRelative(-8f); lineToRelative(-2f, -2f); horizontalLineTo(4f); curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f); lineTo(2f, 18f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(16f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(8f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(20f, 18f); horizontalLineTo(4f); verticalLineTo(8f); horizontalLineToRelative(16f); verticalLineToRelative(10f); close()
        }
    }

    val FolderOff: ImageVector by lazy {
        icon("WalkmanIcons.FolderOff") {
            moveTo(20f, 6f); horizontalLineToRelative(-8f); lineToRelative(-2f, -2f); horizontalLineTo(6.83f); lineToRelative(14.93f, 14.93f); curveTo(21.91f, 18.65f, 22f, 18.34f, 22f, 18f); verticalLineTo(8f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(2.1f, 2.1f); lineTo(0.69f, 3.51f); lineToRelative(1.56f, 1.56f); curveTo(2.1f, 5.35f, 2.01f, 5.66f, 2.01f, 6f); lineTo(2f, 18f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(13.17f); lineToRelative(3.31f, 3.31f); lineToRelative(1.41f, -1.41f); lineTo(2.1f, 2.1f); close()
        }
    }

    val DeleteOutline: ImageVector by lazy {
        icon("WalkmanIcons.DeleteOutline") {
            moveTo(6f, 19f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(8f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(7f); horizontalLineTo(6f); verticalLineToRelative(12f); close()
            moveTo(8f, 9f); horizontalLineToRelative(8f); verticalLineToRelative(10f); horizontalLineTo(8f); verticalLineTo(9f); close()
            moveTo(15.5f, 4f); lineToRelative(-1f, -1f); horizontalLineToRelative(-5f); lineToRelative(-1f, 1f); horizontalLineTo(5f); verticalLineToRelative(2f); horizontalLineToRelative(14f); verticalLineTo(4f); close()
        }
    }

    val Info: ImageVector by lazy {
        icon("WalkmanIcons.Info") {
            moveTo(12f, 2f); curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f); reflectiveCurveToRelative(4.48f, 10f, 10f, 10f); reflectiveCurveToRelative(10f, -4.48f, 10f, -10f); reflectiveCurveTo(17.52f, 2f, 12f, 2f); close()
            moveTo(13f, 17f); horizontalLineToRelative(-2f); verticalLineToRelative(-6f); horizontalLineToRelative(2f); verticalLineToRelative(6f); close()
            moveTo(13f, 9f); horizontalLineToRelative(-2f); verticalLineTo(7f); horizontalLineToRelative(2f); verticalLineToRelative(2f); close()
        }
    }

    val CleaningServices: ImageVector by lazy {
        icon("WalkmanIcons.CleaningServices") {
            moveTo(16f, 11f); horizontalLineToRelative(-1f); verticalLineTo(3f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); horizontalLineToRelative(-2f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(8f); horizontalLineTo(8f); curveToRelative(-2.76f, 0f, -5f, 2.24f, -5f, 5f); verticalLineToRelative(7f); horizontalLineToRelative(18f); verticalLineToRelative(-7f); curveToRelative(0f, -2.76f, -2.24f, -5f, -5f, -5f); close()
            moveTo(19f, 21f); horizontalLineToRelative(-2f); verticalLineToRelative(-3f); curveToRelative(0f, -0.55f, -0.45f, -1f, -1f, -1f); reflectiveCurveToRelative(-1f, 0.45f, -1f, 1f); verticalLineToRelative(3f); horizontalLineToRelative(-2f); verticalLineToRelative(-3f); curveToRelative(0f, -0.55f, -0.45f, -1f, -1f, -1f); reflectiveCurveToRelative(-1f, 0.45f, -1f, 1f); verticalLineToRelative(3f); horizontalLineTo(9f); verticalLineToRelative(-3f); curveToRelative(0f, -0.55f, -0.45f, -1f, -1f, -1f); reflectiveCurveToRelative(-1f, 0.45f, -1f, 1f); verticalLineToRelative(3f); horizontalLineTo(5f); verticalLineToRelative(-5f); curveToRelative(0f, -1.65f, 1.35f, -3f, 3f, -3f); horizontalLineToRelative(8f); curveToRelative(1.65f, 0f, 3f, 1.35f, 3f, 3f); verticalLineToRelative(5f); close()
        }
    }

    val RestartAlt: ImageVector by lazy {
        icon("WalkmanIcons.RestartAlt") {
            moveTo(12f, 5f); verticalLineTo(2f); lineTo(8f, 6f); lineToRelative(4f, 4f); verticalLineTo(7f); curveToRelative(3.31f, 0f, 6f, 2.69f, 6f, 6f); curveToRelative(0f, 2.97f, -2.17f, 5.43f, -5f, 5.91f); verticalLineToRelative(2.02f); curveToRelative(3.95f, -0.49f, 7f, -3.85f, 7f, -7.93f); curveToRelative(0f, -4.42f, -3.58f, -8f, -8f, -8f); close()
            moveTo(6f, 13f); curveToRelative(0f, -1.65f, 0.67f, -3.15f, 1.76f, -4.24f); lineTo(6.34f, 7.34f); curveTo(4.9f, 8.79f, 4f, 10.79f, 4f, 13f); curveToRelative(0f, 4.08f, 3.05f, 7.44f, 7f, 7.93f); verticalLineToRelative(-2.02f); curveToRelative(-2.83f, -0.48f, -5f, -2.94f, -5f, -5.91f); close()
        }
    }

    val Restore: ImageVector by lazy {
        icon("WalkmanIcons.Restore") {
            moveTo(13f, 3f); curveToRelative(-4.97f, 0f, -9f, 4.03f, -9f, 9f); horizontalLineTo(1f); lineToRelative(3.89f, 3.89f); lineToRelative(0.07f, 0.14f); lineTo(9f, 12f); horizontalLineTo(6f); curveToRelative(0f, -3.87f, 3.13f, -7f, 7f, -7f); reflectiveCurveToRelative(7f, 3.13f, 7f, 7f); reflectiveCurveToRelative(-3.13f, 7f, -7f, 7f); curveToRelative(-1.93f, 0f, -3.68f, -0.79f, -4.94f, -2.06f); lineToRelative(-1.42f, 1.42f); curveTo(8.27f, 19.99f, 10.51f, 21f, 13f, 21f); curveToRelative(4.97f, 0f, 9f, -4.03f, 9f, -9f); reflectiveCurveToRelative(-4.03f, -9f, -9f, -9f); close()
            moveTo(12f, 8f); verticalLineToRelative(5f); lineToRelative(4.28f, 2.54f); lineToRelative(0.72f, -1.21f); lineToRelative(-3.5f, -2.08f); verticalLineTo(8f); horizontalLineTo(12f); close()
        }
    }

    val BugReport: ImageVector by lazy {
        icon("WalkmanIcons.BugReport") {
            moveTo(20f, 8f); horizontalLineToRelative(-2.81f); curveToRelative(-0.45f, -0.78f, -1.07f, -1.45f, -1.82f, -1.96f); lineTo(17f, 4.41f); lineTo(15.59f, 3f); lineToRelative(-2.17f, 2.17f); curveTo(12.96f, 5.06f, 12.49f, 5f, 12f, 5f); curveToRelative(-0.49f, 0f, -0.96f, 0.06f, -1.41f, 0.17f); lineTo(8.41f, 3f); lineTo(7f, 4.41f); lineToRelative(1.62f, 1.63f); curveTo(7.88f, 6.55f, 7.26f, 7.22f, 6.81f, 8f); horizontalLineTo(4f); verticalLineToRelative(2f); horizontalLineToRelative(2.09f); curveToRelative(-0.05f, 0.33f, -0.09f, 0.66f, -0.09f, 1f); verticalLineToRelative(1f); horizontalLineTo(4f); verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineToRelative(1f); curveToRelative(0f, 0.34f, 0.04f, 0.67f, 0.09f, 1f); horizontalLineTo(4f); verticalLineToRelative(2f); horizontalLineToRelative(2.81f); curveToRelative(1.04f, 1.79f, 2.97f, 3f, 5.19f, 3f); reflectiveCurveToRelative(4.15f, -1.21f, 5.19f, -3f); horizontalLineTo(20f); verticalLineToRelative(-2f); horizontalLineToRelative(-2.09f); curveToRelative(0.05f, -0.33f, 0.09f, -0.66f, 0.09f, -1f); verticalLineToRelative(-1f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f); verticalLineToRelative(-1f); curveToRelative(0f, -0.34f, -0.04f, -0.67f, -0.09f, -1f); horizontalLineTo(20f); verticalLineTo(8f); close()
            moveTo(14f, 16f); horizontalLineToRelative(-4f); verticalLineToRelative(-2f); horizontalLineToRelative(4f); verticalLineToRelative(2f); close()
            moveTo(14f, 12f); horizontalLineToRelative(-4f); verticalLineToRelative(-2f); horizontalLineToRelative(4f); verticalLineToRelative(2f); close()
        }
    }

    val Memory: ImageVector by lazy {
        icon("WalkmanIcons.Memory") {
            moveTo(15f, 9f); horizontalLineTo(9f); verticalLineToRelative(6f); horizontalLineToRelative(6f); verticalLineTo(9f); close()
            moveTo(13f, 13f); horizontalLineToRelative(-2f); verticalLineToRelative(-2f); horizontalLineToRelative(2f); verticalLineToRelative(2f); close()
            moveTo(21f, 11f); verticalLineTo(9f); horizontalLineToRelative(-2f); verticalLineTo(7f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); horizontalLineToRelative(-2f); verticalLineTo(3f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); verticalLineTo(3f); horizontalLineTo(9f); verticalLineToRelative(2f); horizontalLineTo(7f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(2f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineToRelative(2f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(2f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineToRelative(-2f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f); verticalLineToRelative(-2f); horizontalLineToRelative(2f); close()
            moveTo(17f, 17f); horizontalLineTo(7f); verticalLineTo(7f); horizontalLineToRelative(10f); verticalLineToRelative(10f); close()
        }
    }

    val BatteryChargingFull: ImageVector by lazy {
        icon("WalkmanIcons.BatteryChargingFull") {
            moveTo(15.67f, 4f); horizontalLineTo(14f); verticalLineTo(2f); horizontalLineToRelative(-4f); verticalLineToRelative(2f); horizontalLineTo(8.33f); curveTo(7.6f, 4f, 7f, 4.6f, 7f, 5.33f); verticalLineToRelative(15.33f); curveTo(7f, 21.4f, 7.6f, 22f, 8.33f, 22f); horizontalLineToRelative(7.33f); curveToRelative(0.74f, 0f, 1.34f, -0.6f, 1.34f, -1.33f); verticalLineTo(5.33f); curveTo(17f, 4.6f, 16.4f, 4f, 15.67f, 4f); close()
            moveTo(11f, 20f); verticalLineToRelative(-5.5f); horizontalLineTo(9f); lineTo(13f, 7f); verticalLineToRelative(5.5f); horizontalLineToRelative(2f); lineTo(11f, 20f); close()
        }
    }

    val CheckBox: ImageVector by lazy {
        icon("WalkmanIcons.CheckBox") {
            moveTo(19f, 3f); horizontalLineTo(5f); curveToRelative(-1.11f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(14f); curveToRelative(0f, 1.1f, 0.89f, 2f, 2f, 2f); horizontalLineToRelative(14f); curveToRelative(1.11f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(5f); curveToRelative(0f, -1.1f, -0.89f, -2f, -2f, -2f); close()
            moveTo(10f, 17f); lineToRelative(-5f, -5f); lineToRelative(1.41f, -1.41f); lineTo(10f, 14.17f); lineToRelative(7.59f, -7.59f); lineTo(19f, 8f); lineToRelative(-9f, 9f); close()
        }
    }

    val CheckBoxOutlineBlank: ImageVector by lazy {
        icon("WalkmanIcons.CheckBoxOutlineBlank") {
            moveTo(19f, 5f); verticalLineToRelative(14f); horizontalLineTo(5f); verticalLineTo(5f); horizontalLineToRelative(14f); close()
            moveTo(19f, 3f); horizontalLineTo(5f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(14f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(14f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(5f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
        }
    }

    val SelectAll: ImageVector by lazy {
        icon("WalkmanIcons.SelectAll") {
            moveTo(3f, 5f); horizontalLineToRelative(2f); verticalLineTo(3f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); close()
            moveTo(3f, 13f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineTo(3f); verticalLineToRelative(2f); close()
            moveTo(7f, 21f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineTo(7f); verticalLineToRelative(2f); close()
            moveTo(3f, 9f); horizontalLineToRelative(2f); verticalLineTo(7f); horizontalLineTo(3f); verticalLineToRelative(2f); close()
            moveTo(13f, 3f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineTo(3f); close()
            moveTo(19f, 3f); verticalLineToRelative(2f); horizontalLineToRelative(2f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(5f, 21f); verticalLineToRelative(-2f); horizontalLineTo(3f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); close()
            moveTo(3f, 17f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineTo(3f); verticalLineToRelative(2f); close()
            moveTo(9f, 3f); horizontalLineTo(7f); verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineTo(3f); close()
            moveTo(11f, 21f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); close()
            moveTo(19f, 13f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); close()
            moveTo(19f, 21f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); close()
            moveTo(19f, 9f); horizontalLineToRelative(2f); verticalLineTo(7f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); close()
            moveTo(19f, 17f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); close()
            moveTo(15f, 21f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); close()
            moveTo(15f, 5f); horizontalLineToRelative(2f); verticalLineTo(3f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); close()
            moveTo(7f, 17f); horizontalLineToRelative(10f); verticalLineTo(7f); horizontalLineTo(7f); verticalLineToRelative(10f); close()
            moveTo(9f, 9f); horizontalLineToRelative(6f); verticalLineToRelative(6f); horizontalLineTo(9f); verticalLineTo(9f); close()
        }
    }

    val ExpandMore: ImageVector by lazy {
        icon("WalkmanIcons.ExpandMore") {
            moveTo(16.59f, 8.59f); lineTo(12f, 13.17f); lineTo(7.41f, 8.59f); lineTo(6f, 10f); lineToRelative(6f, 6f); lineToRelative(6f, -6f); close()
        }
    }

    val ExpandLess: ImageVector by lazy {
        icon("WalkmanIcons.ExpandLess") {
            moveTo(12f, 8f); lineToRelative(-6f, 6f); lineToRelative(1.41f, 1.41f); lineTo(12f, 10.83f); lineToRelative(4.59f, 4.58f); lineTo(18f, 14f); close()
        }
    }

    val KeyboardArrowUp: ImageVector by lazy {
        icon("WalkmanIcons.KeyboardArrowUp") {
            moveTo(7.41f, 15.41f); lineTo(12f, 10.83f); lineToRelative(4.59f, 4.58f); lineTo(18f, 14f); lineToRelative(-6f, -6f); lineToRelative(-6f, 6f); close()
        }
    }

    val KeyboardArrowDown: ImageVector by lazy {
        icon("WalkmanIcons.KeyboardArrowDown") {
            moveTo(7.41f, 8.59f); lineTo(12f, 13.17f); lineToRelative(4.59f, -4.58f); lineTo(18f, 10f); lineToRelative(-6f, 6f); lineToRelative(-6f, -6f); lineToRelative(1.41f, -1.41f); close()
        }
    }

    val Remove: ImageVector by lazy {
        icon("WalkmanIcons.Remove") {
            moveTo(19f, 13f); horizontalLineTo(5f); verticalLineToRelative(-2f); horizontalLineToRelative(14f); verticalLineToRelative(2f); close()
        }
    }

    val Language: ImageVector by lazy {
        icon("WalkmanIcons.Language") {
            moveTo(11.99f, 2f); curveTo(6.47f, 2f, 2f, 6.48f, 2f, 12f); reflectiveCurveToRelative(4.47f, 10f, 9.99f, 10f); curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f); reflectiveCurveTo(17.52f, 2f, 11.99f, 2f); close()
            moveTo(18.92f, 8f); horizontalLineToRelative(-2.95f); curveToRelative(-0.32f, -1.25f, -0.78f, -2.45f, -1.38f, -3.56f); curveToRelative(1.84f, 0.63f, 3.37f, 1.91f, 4.33f, 3.56f); close()
            moveTo(12f, 4.04f); curveToRelative(0.83f, 1.2f, 1.48f, 2.53f, 1.91f, 3.96f); horizontalLineToRelative(-3.82f); curveToRelative(0.43f, -1.43f, 1.08f, -2.76f, 1.91f, -3.96f); close()
            moveTo(4.26f, 14f); curveTo(4.1f, 13.36f, 4f, 12.69f, 4f, 12f); reflectiveCurveToRelative(0.1f, -1.36f, 0.26f, -2f); horizontalLineToRelative(3.38f); curveToRelative(-0.08f, 0.66f, -0.14f, 1.32f, -0.14f, 2f); reflectiveCurveToRelative(0.06f, 1.34f, 0.14f, 2f); horizontalLineTo(4.26f); close()
            moveTo(5.08f, 16f); horizontalLineToRelative(2.95f); curveToRelative(0.32f, 1.25f, 0.78f, 2.45f, 1.38f, 3.56f); curveToRelative(-1.84f, -0.63f, -3.37f, -1.9f, -4.33f, -3.56f); close()
            moveTo(8.03f, 8f); horizontalLineTo(5.08f); curveToRelative(0.96f, -1.66f, 2.49f, -2.93f, 4.33f, -3.56f); curveTo(8.81f, 5.55f, 8.35f, 6.75f, 8.03f, 8f); close()
            moveTo(12f, 19.96f); curveToRelative(-0.83f, -1.2f, -1.48f, -2.53f, -1.91f, -3.96f); horizontalLineToRelative(3.82f); curveToRelative(-0.43f, 1.43f, -1.08f, 2.76f, -1.91f, 3.96f); close()
            moveTo(14.34f, 14f); horizontalLineTo(9.66f); curveToRelative(-0.09f, -0.66f, -0.16f, -1.32f, -0.16f, -2f); reflectiveCurveToRelative(0.07f, -1.35f, 0.16f, -2f); horizontalLineToRelative(4.68f); curveToRelative(0.09f, 0.65f, 0.16f, 1.32f, 0.16f, 2f); reflectiveCurveToRelative(-0.07f, 1.34f, -0.16f, 2f); close()
            moveTo(14.59f, 19.56f); curveToRelative(0.6f, -1.11f, 1.06f, -2.31f, 1.38f, -3.56f); horizontalLineToRelative(2.95f); curveToRelative(-0.96f, 1.65f, -2.49f, 2.93f, -4.33f, 3.56f); close()
            moveTo(16.36f, 14f); curveToRelative(0.08f, -0.66f, 0.14f, -1.32f, 0.14f, -2f); reflectiveCurveToRelative(-0.06f, -1.34f, -0.14f, -2f); horizontalLineToRelative(3.38f); curveToRelative(0.16f, 0.64f, 0.26f, 1.31f, 0.26f, 2f); reflectiveCurveToRelative(-0.1f, 1.36f, -0.26f, 2f); horizontalLineToRelative(-3.38f); close()
        }
    }

    val Add: ImageVector by lazy {
        icon("WalkmanIcons.Add") {
            moveTo(19f, 13f); horizontalLineToRelative(-6f); verticalLineToRelative(6f); horizontalLineToRelative(-2f); verticalLineToRelative(-6f); horizontalLineTo(5f); verticalLineToRelative(-2f); horizontalLineToRelative(6f); verticalLineTo(5f); horizontalLineToRelative(2f); verticalLineToRelative(6f); horizontalLineToRelative(6f); verticalLineToRelative(2f); close()
        }
    }

    val ArrowBack: ImageVector by lazy {
        icon("WalkmanIcons.ArrowBack", autoMirror = true) {
            moveTo(20f, 11f); horizontalLineTo(7.83f); lineToRelative(5.59f, -5.59f); lineTo(12f, 4f); lineToRelative(-8f, 8f); lineToRelative(8f, 8f); lineToRelative(1.41f, -1.41f); lineTo(7.83f, 13f); horizontalLineTo(20f); verticalLineToRelative(-2f); close()
        }
    }

    val Close: ImageVector by lazy {
        icon("WalkmanIcons.Close") {
            moveTo(19f, 6.41f); lineTo(17.59f, 5f); lineTo(12f, 10.59f); lineTo(6.41f, 5f); lineTo(5f, 6.41f); lineTo(10.59f, 12f); lineTo(5f, 17.59f); lineTo(6.41f, 19f); lineTo(12f, 13.41f); lineTo(17.59f, 19f); lineTo(19f, 17.59f); lineTo(13.41f, 12f); close()
        }
    }

    val Edit: ImageVector by lazy {
        icon("WalkmanIcons.Edit") {
            moveTo(3f, 17.25f); verticalLineTo(21f); horizontalLineToRelative(3.75f); lineTo(17.81f, 9.94f); lineToRelative(-3.75f, -3.75f); lineTo(3f, 17.25f); close()
            moveTo(20.71f, 7.04f); curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0f, -1.41f); lineToRelative(-2.34f, -2.34f); curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0f); lineToRelative(-1.83f, 1.83f); lineToRelative(3.75f, 3.75f); lineToRelative(1.83f, -1.83f); close()
        }
    }

    val MoreVert: ImageVector by lazy {
        icon("WalkmanIcons.MoreVert") {
            moveTo(12f, 8f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); reflectiveCurveToRelative(-0.9f, -2f, -2f, -2f); reflectiveCurveToRelative(-2f, 0.9f, -2f, 2f); reflectiveCurveToRelative(0.9f, 2f, 2f, 2f); close()
            moveTo(12f, 10f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); reflectiveCurveToRelative(0.9f, 2f, 2f, 2f); reflectiveCurveToRelative(2f, -0.9f, 2f, -2f); reflectiveCurveToRelative(-0.9f, -2f, -2f, -2f); close()
            moveTo(12f, 16f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); reflectiveCurveToRelative(0.9f, 2f, 2f, 2f); reflectiveCurveToRelative(2f, -0.9f, 2f, -2f); reflectiveCurveToRelative(-0.9f, -2f, -2f, -2f); close()
        }
    }

    val Person: ImageVector by lazy {
        icon("WalkmanIcons.Person") {
            moveTo(12f, 12f); curveToRelative(2.21f, 0f, 4f, -1.79f, 4f, -4f); reflectiveCurveToRelative(-1.79f, -4f, -4f, -4f); reflectiveCurveToRelative(-4f, 1.79f, -4f, 4f); reflectiveCurveToRelative(1.79f, 4f, 4f, 4f); close()
            moveTo(12f, 14f); curveToRelative(-2.67f, 0f, -8f, 1.34f, -8f, 4f); verticalLineToRelative(2f); horizontalLineToRelative(16f); verticalLineToRelative(-2f); curveToRelative(0f, -2.66f, -5.33f, -4f, -8f, -4f); close()
        }
    }

    val PlayArrow: ImageVector by lazy {
        icon("WalkmanIcons.PlayArrow") {
            moveTo(8f, 5f); verticalLineToRelative(14f); lineToRelative(11f, -7f); close()
        }
    }

    val Refresh: ImageVector by lazy {
        icon("WalkmanIcons.Refresh") {
            moveTo(17.65f, 6.35f); curveTo(16.2f, 4.9f, 14.21f, 4f, 12f, 4f); curveToRelative(-4.42f, 0f, -7.99f, 3.58f, -7.99f, 8f); reflectiveCurveToRelative(3.57f, 8f, 7.99f, 8f); curveToRelative(3.73f, 0f, 6.84f, -2.55f, 7.73f, -6f); horizontalLineToRelative(-2.08f); curveToRelative(-0.82f, 2.33f, -3.04f, 4f, -5.65f, 4f); curveToRelative(-3.31f, 0f, -6f, -2.69f, -6f, -6f); reflectiveCurveToRelative(2.69f, -6f, 6f, -6f); curveToRelative(1.66f, 0f, 3.14f, 0.69f, 4.22f, 1.78f); lineTo(13f, 11f); horizontalLineToRelative(7f); verticalLineTo(4f); lineToRelative(-2.35f, 2.35f); close()
        }
    }

    val Search: ImageVector by lazy {
        icon("WalkmanIcons.Search") {
            moveTo(15.5f, 14f); horizontalLineToRelative(-0.79f); lineToRelative(-0.28f, -0.27f); curveTo(15.41f, 12.59f, 16f, 11.11f, 16f, 9.5f); curveTo(16f, 5.91f, 13.09f, 3f, 9.5f, 3f); reflectiveCurveTo(3f, 5.91f, 3f, 9.5f); reflectiveCurveTo(5.91f, 16f, 9.5f, 16f); curveToRelative(1.61f, 0f, 3.09f, -0.59f, 4.23f, -1.57f); lineToRelative(0.27f, 0.28f); verticalLineToRelative(0.79f); lineToRelative(5f, 4.99f); lineTo(20.49f, 19f); lineToRelative(-4.99f, -5f); close()
            moveTo(9.5f, 14f); curveTo(7.01f, 14f, 5f, 11.99f, 5f, 9.5f); reflectiveCurveTo(7.01f, 5f, 9.5f, 5f); reflectiveCurveTo(14f, 7.01f, 14f, 9.5f); reflectiveCurveTo(11.99f, 14f, 9.5f, 14f); close()
        }
    }

    val Settings: ImageVector by lazy {
        icon("WalkmanIcons.Settings") {
            moveTo(19.14f, 12.94f); curveToRelative(0.04f, -0.3f, 0.06f, -0.61f, 0.06f, -0.94f); curveToRelative(0f, -0.32f, -0.02f, -0.64f, -0.07f, -0.94f); lineToRelative(2.03f, -1.58f); curveToRelative(0.18f, -0.14f, 0.23f, -0.41f, 0.12f, -0.61f); lineToRelative(-1.92f, -3.32f); curveToRelative(-0.12f, -0.22f, -0.37f, -0.29f, -0.59f, -0.22f); lineToRelative(-2.39f, 0.96f); curveToRelative(-0.5f, -0.38f, -1.03f, -0.7f, -1.62f, -0.94f); lineTo(14.4f, 2.81f); curveToRelative(-0.04f, -0.24f, -0.24f, -0.41f, -0.48f, -0.41f); horizontalLineToRelative(-3.84f); curveToRelative(-0.24f, 0f, -0.43f, 0.17f, -0.47f, 0.41f); lineTo(9.25f, 5.35f); curveTo(8.66f, 5.59f, 8.12f, 5.92f, 7.63f, 6.29f); lineTo(5.24f, 5.33f); curveToRelative(-0.22f, -0.08f, -0.47f, 0f, -0.59f, 0.22f); lineTo(2.74f, 8.87f); curveToRelative(-0.12f, 0.21f, -0.08f, 0.47f, 0.12f, 0.61f); lineToRelative(2.03f, 1.58f); curveToRelative(-0.05f, 0.3f, -0.09f, 0.63f, -0.09f, 0.94f); reflectiveCurveToRelative(0.02f, 0.64f, 0.07f, 0.94f); lineToRelative(-2.03f, 1.58f); curveToRelative(-0.18f, 0.14f, -0.23f, 0.41f, -0.12f, 0.61f); lineToRelative(1.92f, 3.32f); curveToRelative(0.12f, 0.22f, 0.37f, 0.29f, 0.59f, 0.22f); lineToRelative(2.39f, -0.96f); curveToRelative(0.5f, 0.38f, 1.03f, 0.7f, 1.62f, 0.94f); lineToRelative(0.36f, 2.54f); curveToRelative(0.05f, 0.24f, 0.24f, 0.41f, 0.48f, 0.41f); horizontalLineToRelative(3.84f); curveToRelative(0.24f, 0f, 0.44f, -0.17f, 0.47f, -0.41f); lineToRelative(0.36f, -2.54f); curveToRelative(0.59f, -0.24f, 1.13f, -0.56f, 1.62f, -0.94f); lineToRelative(2.39f, 0.96f); curveToRelative(0.22f, 0.08f, 0.47f, 0f, 0.59f, -0.22f); lineToRelative(1.92f, -3.32f); curveToRelative(0.12f, -0.22f, 0.07f, -0.47f, -0.12f, -0.61f); lineToRelative(-2.01f, -1.58f); close()
            moveTo(12f, 15.6f); curveToRelative(-1.98f, 0f, -3.6f, -1.62f, -3.6f, -3.6f); reflectiveCurveToRelative(1.62f, -3.6f, 3.6f, -3.6f); reflectiveCurveToRelative(3.6f, 1.62f, 3.6f, 3.6f); reflectiveCurveToRelative(-1.62f, 3.6f, -3.6f, 3.6f); close()
        }
    }

    val Share: ImageVector by lazy {
        icon("WalkmanIcons.Share") {
            moveTo(18f, 16.08f); curveToRelative(-0.76f, 0f, -1.44f, 0.3f, -1.96f, 0.77f); lineTo(8.91f, 12.7f); curveToRelative(0.05f, -0.23f, 0.09f, -0.46f, 0.09f, -0.7f); reflectiveCurveToRelative(-0.04f, -0.47f, -0.09f, -0.7f); lineToRelative(7.05f, -4.11f); curveToRelative(0.54f, 0.5f, 1.25f, 0.81f, 2.04f, 0.81f); curveToRelative(1.66f, 0f, 3f, -1.34f, 3f, -3f); reflectiveCurveToRelative(-1.34f, -3f, -3f, -3f); reflectiveCurveToRelative(-3f, 1.34f, -3f, 3f); curveToRelative(0f, 0.24f, 0.04f, 0.47f, 0.09f, 0.7f); lineTo(8.04f, 9.81f); curveTo(7.5f, 9.31f, 6.79f, 9f, 6f, 9f); curveToRelative(-1.66f, 0f, -3f, 1.34f, -3f, 3f); reflectiveCurveToRelative(1.34f, 3f, 3f, 3f); curveToRelative(0.79f, 0f, 1.5f, -0.31f, 2.04f, -0.81f); lineToRelative(7.12f, 4.16f); curveToRelative(-0.05f, 0.21f, -0.08f, 0.43f, -0.08f, 0.65f); curveToRelative(0f, 1.61f, 1.31f, 2.92f, 2.92f, 2.92f); reflectiveCurveToRelative(2.92f, -1.31f, 2.92f, -2.92f); reflectiveCurveToRelative(-1.31f, -2.92f, -2.92f, -2.92f); close()
        }
    }

    val Bluetooth: ImageVector by lazy {
        icon("WalkmanIcons.Bluetooth") {
            moveTo(17.71f, 7.71f); lineTo(12f, 2f); horizontalLineToRelative(-1f); verticalLineToRelative(7.59f); lineTo(6.41f, 5f); lineTo(5f, 6.41f); lineTo(10.59f, 12f); lineTo(5f, 17.59f); lineTo(6.41f, 19f); lineTo(11f, 14.41f); verticalLineTo(22f); horizontalLineToRelative(1f); lineToRelative(5.71f, -5.71f); lineToRelative(-4.3f, -4.29f); lineToRelative(4.3f, -4.29f); close()
            moveTo(13f, 5.83f); lineToRelative(1.88f, 1.88f); lineTo(13f, 9.59f); verticalLineTo(5.83f); close()
            moveTo(14.88f, 16.29f); lineTo(13f, 18.17f); verticalLineToRelative(-3.76f); lineToRelative(1.88f, 1.88f); close()
        }
    }
}
