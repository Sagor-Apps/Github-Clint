package dev.sagor.gitx.ui.components.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal inline fun iconsaxBrokenIcon(
    name: String,
    strokeWidth: Float = 1.6f,
    crossinline block: ImageVector.Builder.(SolidColor) -> Unit
): ImageVector {
    val stroke = SolidColor(Color.Black)
    return ImageVector.Builder(
        name = "IconsaxBroken.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        block(stroke)
    }.build()
}

internal fun ImageVector.Builder.brokenStroke(
    stroke: SolidColor,
    strokeWidth: Float = 1.6f,
    pathData: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
) {
    path(
        fill = null,
        stroke = stroke,
        strokeLineWidth = strokeWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathFillType = PathFillType.NonZero,
        pathBuilder = pathData
    )
}

object IconsaxBroken {
    // Navigation & Core
    val Home: ImageVector by lazy {
        iconsaxBrokenIcon("Home") { s ->
            brokenStroke(s) {
                moveTo(2f, 10.5f)
                curveTo(2f, 9.29f, 2.74f, 7.77f, 3.69f, 7.03f)
                lineTo(9.87f, 2.22f)
                curveTo(11.05f, 1.3f, 12.95f, 1.3f, 14.13f, 2.22f)
                lineTo(20.31f, 7.03f)
                curveTo(21.26f, 7.77f, 22f, 9.29f, 22f, 10.5f)
                verticalLineTo(18.5f)
                curveTo(22f, 20.71f, 20.21f, 22.5f, 18f, 22.5f)
                horizontalLineTo(6f)
                curveTo(3.79f, 22.5f, 2f, 20.71f, 2f, 18.5f)
                verticalLineTo(14.5f)
            }
            brokenStroke(s) {
                moveTo(12f, 18f)
                verticalLineTo(15f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        iconsaxBrokenIcon("Folder") { s ->
            brokenStroke(s) {
                moveTo(22f, 11f)
                verticalLineTo(17f)
                curveTo(22f, 21f, 21f, 22f, 17f, 22f)
                horizontalLineTo(7f)
                curveTo(3f, 22f, 2f, 21f, 2f, 17f)
                verticalLineTo(7f)
                curveTo(2f, 3f, 3f, 2f, 7f, 2f)
                horizontalLineTo(8.5f)
                curveTo(10f, 2f, 10.33f, 2.44f, 10.9f, 3.2f)
                lineTo(12.4f, 5.2f)
                curveTo(12.78f, 5.7f, 13f, 6f, 14f, 6f)
                horizontalLineTo(17f)
                curveTo(21f, 6f, 22f, 7f, 22f, 11f)
            }
            brokenStroke(s) {
                moveTo(8f, 2f)
                horizontalLineTo(17f)
                curveTo(19f, 2f, 20f, 3f, 20f, 5f)
                verticalLineTo(6.38f)
            }
        }
    }

    val Flash: ImageVector by lazy {
        iconsaxBrokenIcon("Flash") { s ->
            brokenStroke(s) {
                moveTo(9.32f, 13.28f)
                horizontalLineTo(12.41f)
                verticalLineTo(20.48f)
                curveTo(12.41f, 21.54f, 13.73f, 22.04f, 14.43f, 21.24f)
                lineTo(22f, 12.64f)
                curveTo(22.66f, 11.89f, 22.13f, 10.72f, 21.13f, 10.72f)
                horizontalLineTo(18.04f)
                verticalLineTo(3.52f)
                curveTo(18.04f, 2.46f, 16.72f, 1.96f, 16.02f, 2.76f)
                lineTo(13.15f, 6.02f)
            }
            brokenStroke(s) {
                moveTo(11.1f, 8.35f)
                lineTo(8.45f, 11.36f)
            }
            brokenStroke(s) {
                moveTo(2f, 12f)
                horizontalLineTo(5f)
            }
            brokenStroke(s) {
                moveTo(3f, 16f)
                horizontalLineTo(6f)
            }
            brokenStroke(s) {
                moveTo(4f, 8f)
                horizontalLineTo(7f)
            }
        }
    }

    val Notification: ImageVector by lazy {
        iconsaxBrokenIcon("Notification") { s ->
            brokenStroke(s) {
                moveTo(12.02f, 2.91f)
                curveTo(8.71f, 2.91f, 6.02f, 5.6f, 6.02f, 8.91f)
                verticalLineTo(11.8f)
                curveTo(6.02f, 12.41f, 5.76f, 13.34f, 5.45f, 13.86f)
                lineTo(4.3f, 15.77f)
                curveTo(3.59f, 16.95f, 4.08f, 18.26f, 5.38f, 18.7f)
                curveTo(9.69f, 20.14f, 14.34f, 20.14f, 18.65f, 18.7f)
                curveTo(19.86f, 18.3f, 20.39f, 16.87f, 19.73f, 15.77f)
                lineTo(18.58f, 13.86f)
                curveTo(18.28f, 13.34f, 18.02f, 12.41f, 18.02f, 11.8f)
                verticalLineTo(8.91f)
                curveTo(18.02f, 7.11f, 17.22f, 5.5f, 15.96f, 4.4f)
            }
            brokenStroke(s) {
                moveTo(15.02f, 19.06f)
                curveTo(15.02f, 20.71f, 13.67f, 22.06f, 12.02f, 22.06f)
                curveTo(11.2f, 22.06f, 10.44f, 21.72f, 9.9f, 21.18f)
            }
        }
    }

    val User: ImageVector by lazy {
        iconsaxBrokenIcon("User") { s ->
            brokenStroke(s) {
                moveTo(15.02f, 3.01f)
                curveTo(14.18f, 2.37f, 13.14f, 2f, 12f, 2f)
                curveTo(9.24f, 2f, 7f, 4.24f, 7f, 7f)
                curveTo(7f, 9.76f, 9.24f, 12f, 12f, 12f)
                curveTo(14.76f, 12f, 17f, 9.76f, 17f, 7f)
            }
            brokenStroke(s) {
                moveTo(20.59f, 22f)
                curveTo(20.59f, 18.13f, 16.74f, 15f, 12f, 15f)
                curveTo(7.26f, 15f, 3.41f, 18.13f, 3.41f, 22f)
            }
        }
    }

    val Search: ImageVector by lazy {
        iconsaxBrokenIcon("Search") { s ->
            brokenStroke(s) {
                moveTo(11.5f, 21f)
                curveTo(16.75f, 21f, 21f, 16.75f, 21f, 11.5f)
                curveTo(21f, 6.25f, 16.75f, 2f, 11.5f, 2f)
                curveTo(6.25f, 2f, 2f, 6.25f, 2f, 11.5f)
                curveTo(2f, 13.52f, 2.63f, 15.39f, 3.71f, 16.93f)
            }
            brokenStroke(s) {
                moveTo(22f, 22f)
                lineTo(20f, 20f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        iconsaxBrokenIcon("Settings") { s ->
            brokenStroke(s) {
                moveTo(12f, 15f)
                curveTo(13.66f, 15f, 15f, 13.66f, 15f, 12f)
                curveTo(15f, 10.34f, 13.66f, 9f, 12f, 9f)
                curveTo(10.34f, 9f, 9f, 10.34f, 9f, 12f)
            }
            brokenStroke(s) {
                moveTo(2f, 12.88f)
                verticalLineTo(11.12f)
                curveTo(2f, 10.08f, 2.85f, 9.22f, 3.9f, 9.22f)
                curveTo(5.71f, 9.22f, 6.45f, 7.94f, 5.54f, 6.37f)
                curveTo(5.02f, 5.47f, 5.33f, 4.3f, 6.24f, 3.78f)
                lineTo(7.97f, 2.79f)
                curveTo(8.76f, 2.32f, 9.78f, 2.6f, 10.25f, 3.39f)
                lineTo(10.36f, 3.58f)
                curveTo(11.26f, 5.15f, 12.74f, 5.15f, 13.65f, 3.58f)
                lineTo(13.76f, 3.39f)
                curveTo(14.23f, 2.6f, 15.25f, 2.32f, 16.04f, 2.79f)
                lineTo(17.77f, 3.78f)
                curveTo(18.68f, 4.3f, 18.99f, 5.47f, 18.47f, 6.37f)
                curveTo(17.56f, 7.94f, 18.3f, 9.22f, 20.11f, 9.22f)
                curveTo(21.15f, 9.22f, 22.01f, 10.07f, 22.01f, 11.12f)
                verticalLineTo(12.88f)
                curveTo(22.01f, 13.92f, 21.16f, 14.78f, 20.11f, 14.78f)
                curveTo(18.3f, 14.78f, 17.56f, 16.06f, 18.47f, 17.63f)
                curveTo(18.99f, 18.54f, 18.68f, 19.7f, 17.77f, 20.22f)
                lineTo(16.04f, 21.21f)
                curveTo(15.25f, 21.68f, 14.23f, 21.4f, 13.76f, 20.61f)
                lineTo(13.65f, 20.42f)
                curveTo(12.75f, 18.85f, 11.27f, 18.85f, 10.36f, 20.42f)
                lineTo(10.25f, 20.61f)
                curveTo(9.78f, 21.4f, 8.76f, 21.68f, 7.97f, 21.21f)
                lineTo(6.24f, 20.22f)
                curveTo(5.33f, 19.7f, 5.02f, 18.53f, 5.54f, 17.63f)
                curveTo(6.45f, 16.06f, 5.71f, 14.78f, 3.9f, 14.78f)
            }
        }
    }

    val Add: ImageVector by lazy {
        iconsaxBrokenIcon("Add") { s ->
            brokenStroke(s) {
                moveTo(12f, 18f)
                verticalLineTo(6f)
            }
            brokenStroke(s) {
                moveTo(16f, 12f)
                horizontalLineTo(18f)
            }
            brokenStroke(s) {
                moveTo(6f, 12f)
                horizontalLineTo(12f)
            }
        }
    }

    val Close: ImageVector by lazy {
        iconsaxBrokenIcon("Close") { s ->
            brokenStroke(s) {
                moveTo(16f, 8f)
                lineTo(8f, 16f)
            }
            brokenStroke(s) {
                moveTo(8f, 8f)
                lineTo(11f, 11f)
            }
            brokenStroke(s) {
                moveTo(13.5f, 13.5f)
                lineTo(16f, 16f)
            }
        }
    }

    val ArrowLeft: ImageVector by lazy {
        iconsaxBrokenIcon("ArrowLeft") { s ->
            brokenStroke(s) {
                moveTo(9.57f, 5.93f)
                lineTo(3.5f, 12f)
                lineTo(9.57f, 18.07f)
            }
            brokenStroke(s) {
                moveTo(12.82f, 12f)
                horizontalLineTo(3.67f)
            }
            brokenStroke(s) {
                moveTo(20.5f, 12f)
                horizontalLineTo(16.85f)
            }
        }
    }

    val ArrowRight: ImageVector by lazy {
        iconsaxBrokenIcon("ArrowRight") { s ->
            brokenStroke(s) {
                moveTo(14.43f, 5.93f)
                lineTo(20.5f, 12f)
                lineTo(14.43f, 18.07f)
            }
            brokenStroke(s) {
                moveTo(11.01f, 12f)
                horizontalLineTo(20.33f)
            }
            brokenStroke(s) {
                moveTo(3.5f, 12f)
                horizontalLineTo(6.97f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        iconsaxBrokenIcon("ChevronDown") { s ->
            brokenStroke(s) {
                moveTo(19.92f, 8.95f)
                lineTo(13.4f, 15.47f)
                curveTo(12.63f, 16.24f, 11.37f, 16.24f, 10.6f, 15.47f)
                lineTo(4.08f, 8.95f)
            }
        }
    }

    val ChevronUp: ImageVector by lazy {
        iconsaxBrokenIcon("ChevronUp") { s ->
            brokenStroke(s) {
                moveTo(19.92f, 15.05f)
                lineTo(13.4f, 8.53f)
                curveTo(12.63f, 7.76f, 11.37f, 7.76f, 10.6f, 8.53f)
                lineTo(4.08f, 15.05f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        iconsaxBrokenIcon("ChevronRight") { s ->
            brokenStroke(s) {
                moveTo(8.91f, 19.92f)
                lineTo(15.43f, 13.4f)
                curveTo(16.2f, 12.63f, 16.2f, 11.37f, 15.43f, 10.6f)
                lineTo(8.91f, 4.08f)
            }
        }
    }

    val Check: ImageVector by lazy {
        iconsaxBrokenIcon("Check") { s ->
            brokenStroke(s) {
                moveTo(12f, 22f)
                curveTo(17.5f, 22f, 22f, 17.5f, 22f, 12f)
                curveTo(22f, 6.5f, 17.5f, 2f, 12f, 2f)
                curveTo(6.5f, 2f, 2f, 6.5f, 2f, 12f)
                curveTo(2f, 15.53f, 3.85f, 18.63f, 6.64f, 20.4f)
            }
            brokenStroke(s) {
                moveTo(7.75f, 12f)
                lineTo(10.58f, 14.83f)
                lineTo(16.25f, 9.17f)
            }
        }
    }

    val Tick: ImageVector by lazy {
        iconsaxBrokenIcon("Tick") { s ->
            brokenStroke(s) {
                moveTo(4.5f, 12.5f)
                lineTo(9.5f, 17.5f)
                lineTo(19.5f, 6.5f)
            }
        }
    }

    val MoreVertical: ImageVector by lazy {
        iconsaxBrokenIcon("MoreVertical") { s ->
            brokenStroke(s) {
                moveTo(12f, 5.5f)
                arcTo(1.5f, 1.5f, 0f, true, true, 12.01f, 5.5f)
                moveTo(12f, 12f)
                arcTo(1.5f, 1.5f, 0f, true, true, 12.01f, 12f)
                moveTo(12f, 18.5f)
                arcTo(1.5f, 1.5f, 0f, true, true, 12.01f, 18.5f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        iconsaxBrokenIcon("Refresh") { s ->
            brokenStroke(s) {
                moveTo(14.55f, 21.67f)
                curveTo(18.84f, 20.54f, 22f, 16.64f, 22f, 12f)
                curveTo(22f, 6.48f, 17.56f, 2f, 12f, 2f)
                curveTo(5.33f, 2f, 2f, 7.56f, 2f, 7.56f)
                moveTo(2f, 7.56f)
                verticalLineTo(3f)
                moveTo(2f, 7.56f)
                horizontalLineTo(6.44f)
            }
            brokenStroke(s) {
                moveTo(2f, 12f)
                curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        iconsaxBrokenIcon("Copy") { s ->
            brokenStroke(s) {
                moveTo(16f, 12.9f)
                verticalLineTo(17.1f)
                curveTo(16f, 20.6f, 14.6f, 22f, 11.1f, 22f)
                horizontalLineTo(6.9f)
                curveTo(3.4f, 22f, 2f, 20.6f, 2f, 17.1f)
                verticalLineTo(12.9f)
                curveTo(2f, 9.4f, 3.4f, 8f, 6.9f, 8f)
                horizontalLineTo(11.1f)
                curveTo(14.6f, 8f, 16f, 9.4f, 16f, 12.9f)
            }
            brokenStroke(s) {
                moveTo(22f, 6.9f)
                verticalLineTo(11.1f)
                curveTo(22f, 14.6f, 20.6f, 16f, 17.1f, 16f)
                horizontalLineTo(16f)
                verticalLineTo(12.9f)
                curveTo(16f, 9.4f, 14.6f, 8f, 11.1f, 8f)
                horizontalLineTo(8f)
                verticalLineTo(6.9f)
                curveTo(8f, 3.4f, 9.4f, 2f, 12.9f, 2f)
                horizontalLineTo(17.1f)
            }
        }
    }

    val Share: ImageVector by lazy {
        iconsaxBrokenIcon("Share") { s ->
            brokenStroke(s) {
                moveTo(16.96f, 6.17f)
                curveTo(18.96f, 7.56f, 20.34f, 9.77f, 20.62f, 12.32f)
                moveTo(3.49f, 12.37f)
                curveTo(3.75f, 9.83f, 5.11f, 7.62f, 7.09f, 6.22f)
                moveTo(8.19f, 20.94f)
                curveTo(9.35f, 21.53f, 10.67f, 21.86f, 12.06f, 21.86f)
                curveTo(13.4f, 21.86f, 14.67f, 21.55f, 15.81f, 21f)
            }
            brokenStroke(s) {
                moveTo(14.84f, 4.84f)
                arcTo(2.78f, 2.78f, 0f, true, true, 9.28f, 4.84f)
                arcTo(2.78f, 2.78f, 0f, true, true, 14.84f, 4.84f)
            }
            brokenStroke(s) {
                moveTo(7.61f, 17.17f)
                arcTo(2.78f, 2.78f, 0f, true, true, 2.05f, 17.17f)
                arcTo(2.78f, 2.78f, 0f, true, true, 7.61f, 17.17f)
            }
            brokenStroke(s) {
                moveTo(21.95f, 17.17f)
                arcTo(2.78f, 2.78f, 0f, true, true, 16.39f, 17.17f)
                arcTo(2.78f, 2.78f, 0f, true, true, 21.95f, 17.17f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        iconsaxBrokenIcon("Edit") { s ->
            brokenStroke(s) {
                moveTo(11f, 2f)
                horizontalLineTo(9f)
                curveTo(4f, 2f, 2f, 4f, 2f, 9f)
                verticalLineTo(15f)
                curveTo(2f, 20f, 4f, 22f, 9f, 22f)
                horizontalLineTo(15f)
                curveTo(20f, 22f, 22f, 20f, 22f, 15f)
                verticalLineTo(13f)
            }
            brokenStroke(s) {
                moveTo(16.04f, 3.02f)
                lineTo(8.16f, 10.9f)
                curveTo(7.86f, 11.2f, 7.56f, 11.79f, 7.5f, 12.22f)
                lineTo(7.07f, 15.23f)
                curveTo(6.91f, 16.32f, 7.68f, 17.08f, 8.77f, 16.93f)
                lineTo(11.78f, 16.5f)
                curveTo(12.2f, 16.44f, 12.79f, 16.14f, 13.1f, 15.84f)
                lineTo(20.98f, 7.96f)
                curveTo(22.34f, 6.6f, 22.98f, 5.02f, 20.98f, 3.02f)
                curveTo(18.98f, 1.02f, 17.4f, 1.66f, 16.04f, 3.02f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        iconsaxBrokenIcon("Trash") { s ->
            brokenStroke(s) {
                moveTo(21f, 5.98f)
                curveTo(17.67f, 5.65f, 14.32f, 5.48f, 10.98f, 5.48f)
                curveTo(9f, 5.48f, 7.02f, 5.58f, 5.04f, 5.78f)
                lineTo(3f, 5.98f)
            }
            brokenStroke(s) {
                moveTo(8.5f, 4.97f)
                lineTo(8.72f, 3.66f)
                curveTo(8.88f, 2.71f, 9f, 2f, 10.69f, 2f)
                horizontalLineTo(13.31f)
                curveTo(15f, 2f, 15.13f, 2.75f, 15.28f, 3.67f)
                lineTo(15.5f, 4.97f)
            }
            brokenStroke(s) {
                moveTo(18.85f, 9.14f)
                lineTo(18.2f, 19.21f)
                curveTo(18.09f, 20.78f, 18f, 22f, 15.21f, 22f)
                horizontalLineTo(8.79f)
                curveTo(6f, 22f, 5.91f, 20.78f, 5.8f, 19.21f)
                lineTo(5.15f, 9.14f)
            }
            brokenStroke(s) {
                moveTo(10.33f, 16.5f)
                horizontalLineTo(13.66f)
                moveTo(9.5f, 12.5f)
                horizontalLineTo(14.5f)
            }
        }
    }

    val Download: ImageVector by lazy {
        iconsaxBrokenIcon("Download") { s ->
            brokenStroke(s) {
                moveTo(12f, 2f)
                verticalLineTo(14f)
                lineTo(14f, 12f)
            }
            brokenStroke(s) {
                moveTo(12f, 14f)
                lineTo(10f, 12f)
            }
            brokenStroke(s) {
                moveTo(1.98f, 13f)
                curveTo(1.98f, 18f, 3.98f, 20f, 8.98f, 20f)
                horizontalLineTo(14.98f)
                curveTo(19.98f, 20f, 21.98f, 18f, 21.98f, 13f)
                verticalLineTo(12f)
            }
        }
    }

    val Upload: ImageVector by lazy {
        iconsaxBrokenIcon("Upload") { s ->
            brokenStroke(s) {
                moveTo(12f, 15f)
                verticalLineTo(3f)
                lineTo(14f, 5f)
            }
            brokenStroke(s) {
                moveTo(12f, 3f)
                lineTo(10f, 5f)
            }
            brokenStroke(s) {
                moveTo(2f, 13f)
                curveTo(2f, 18f, 4f, 20f, 9f, 20f)
                horizontalLineTo(15f)
                curveTo(20f, 20f, 22f, 18f, 22f, 13f)
                verticalLineTo(12f)
            }
        }
    }
}
