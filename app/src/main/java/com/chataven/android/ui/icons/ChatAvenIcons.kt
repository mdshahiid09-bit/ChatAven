package com.chataven.android.ui.icons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chataven.android.ui.theme.NebulaColors

object ChatAvenIcons {
    private fun strokeIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block
            )
        }.build()

    val Menu: ImageVector by lazy {
        strokeIcon("Menu") {
            moveTo(4f, 7f); lineTo(20f, 7f)
            moveTo(4f, 12f); lineTo(15f, 12f)
            moveTo(4f, 17f); lineTo(18f, 17f)
        }
    }

    val Pencil: ImageVector by lazy {
        strokeIcon("Pencil") {
            moveTo(12f, 20f); lineTo(21f, 20f)
            moveTo(16.5f, 3.5f); lineTo(20.5f, 7.5f); lineTo(8f, 20f); lineTo(4f, 20f); lineTo(4f, 16f); close()
        }
    }

    val Plus: ImageVector by lazy {
        strokeIcon("Plus") {
            moveTo(12f, 5f); lineTo(12f, 19f)
            moveTo(5f, 12f); lineTo(19f, 12f)
        }
    }

    val SendArrow: ImageVector by lazy {
        strokeIcon("SendArrow") {
            moveTo(12f, 19f); lineTo(12f, 5f)
            moveTo(6f, 11f); lineTo(12f, 5f); lineTo(18f, 11f)
        }
    }

    val StopSquare: ImageVector by lazy {
        ImageVector.Builder("StopSquare", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(7f, 7f); lineTo(17f, 7f); lineTo(17f, 17f); lineTo(7f, 17f); close()
            }
        }.build()
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            moveTo(6f, 6f); lineTo(18f, 18f)
            moveTo(18f, 6f); lineTo(6f, 18f)
        }
    }

    val ArrowLeft: ImageVector by lazy {
        strokeIcon("ArrowLeft") {
            moveTo(19f, 12f); lineTo(5f, 12f)
            moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
        }
    }

    val ArrowRight: ImageVector by lazy {
        strokeIcon("ArrowRight") {
            moveTo(5f, 12f); lineTo(19f, 12f)
            moveTo(13f, 6f); lineTo(19f, 12f); lineTo(13f, 18f)
        }
    }

    val ChevronDown: ImageVector by lazy {
        strokeIcon("ChevronDown") {
            moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("ChevronRight") {
            moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
        }
    }

    val Folder: ImageVector by lazy {
        strokeIcon("Folder") {
            moveTo(3f, 6f); lineTo(9f, 6f); lineTo(11f, 9f); lineTo(21f, 9f)
            lineTo(21f, 19f); lineTo(3f, 19f); close()
        }
    }

    val Terminal: ImageVector by lazy {
        strokeIcon("Terminal") {
            moveTo(4f, 17f); lineTo(10f, 11f); lineTo(4f, 5f)
            moveTo(12f, 19f); lineTo(20f, 19f)
        }
    }

    val Plug: ImageVector by lazy {
        strokeIcon("Plug") {
            moveTo(9f, 3f); lineTo(9f, 8f)
            moveTo(15f, 3f); lineTo(15f, 8f)
            moveTo(6f, 8f); lineTo(18f, 8f); lineTo(18f, 12f)
            lineTo(14f, 16f); lineTo(10f, 16f); lineTo(6f, 12f); close()
            moveTo(12f, 16f); lineTo(12f, 21f)
        }
    }

    val Shield: ImageVector by lazy {
        strokeIcon("Shield") {
            moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 12f)
            lineTo(12f, 21f); lineTo(5f, 12f); lineTo(5f, 6f); close()
        }
    }

    val Photo: ImageVector by lazy {
        strokeIcon("Photo") {
            moveTo(3f, 5f); lineTo(21f, 5f); lineTo(21f, 19f); lineTo(3f, 19f); close()
            moveTo(5f, 17f); lineTo(10f, 12f); lineTo(14f, 15f); lineTo(17f, 12f); lineTo(20f, 16f)
        }
    }

    val Camera: ImageVector by lazy {
        strokeIcon("Camera") {
            moveTo(3f, 7f); lineTo(7f, 7f); lineTo(9f, 5f); lineTo(15f, 5f)
            lineTo(17f, 7f); lineTo(21f, 7f); lineTo(21f, 19f); lineTo(3f, 19f); close()
            moveTo(12f, 10f); lineTo(14.5f, 12.5f); lineTo(12f, 15f); lineTo(9.5f, 12.5f); close()
        }
    }

    val FileUpload: ImageVector by lazy {
        strokeIcon("FileUpload") {
            moveTo(6f, 3f); lineTo(14f, 3f); lineTo(19f, 8f); lineTo(19f, 21f); lineTo(6f, 21f); close()
            moveTo(12f, 17f); lineTo(12f, 11f)
            moveTo(9f, 14f); lineTo(12f, 11f); lineTo(15f, 14f)
        }
    }

    val Download: ImageVector by lazy {
        strokeIcon("Download") {
            moveTo(12f, 4f); lineTo(12f, 15f)
            moveTo(7f, 11f); lineTo(12f, 16f); lineTo(17f, 11f)
            moveTo(4f, 20f); lineTo(20f, 20f)
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            moveTo(5f, 12f); lineTo(10f, 17f); lineTo(19f, 7f)
        }
    }

    val Sliders: ImageVector by lazy {
        strokeIcon("Sliders") {
            moveTo(4f, 7f); lineTo(20f, 7f)
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(4f, 17f); lineTo(20f, 17f)
        }
    }

    val Bell: ImageVector by lazy {
        strokeIcon("Bell") {
            moveTo(18f, 16f); lineTo(6f, 16f); lineTo(7f, 9f); lineTo(12f, 4f); lineTo(17f, 9f); close()
            moveTo(10f, 19f); lineTo(14f, 19f)
        }
    }

    val Cloud: ImageVector by lazy {
        strokeIcon("Cloud") {
            moveTo(6f, 18f); lineTo(18f, 18f); lineTo(20f, 14f); lineTo(17f, 10f)
            lineTo(13f, 7f); lineTo(8f, 9f); lineTo(5f, 13f); close()
        }
    }
}

@Composable
fun ChatAvenRibbonMark(
    width: Dp = 64.dp,
    height: Dp = 40.dp,
    strokeWidthDp: Dp = 6.dp
) {
    Canvas(modifier = Modifier.size(width = width, height = height)) {
        val sx = size.width / 64f
        val sy = size.height / 40f
        val p = Path().apply {
            moveTo(18f * sx, 30f * sy)
            cubicTo(11.5f * sx, 30f * sy, 7f * sx, 25.5f * sy, 7f * sx, 20f * sy)
            cubicTo(7f * sx, 14.5f * sy, 11.5f * sx, 10f * sy, 18f * sx, 10f * sy)
            cubicTo(25f * sx, 10f * sy, 29f * sx, 15f * sy, 32f * sx, 20f * sy)
            cubicTo(35f * sx, 25f * sy, 39f * sx, 30f * sy, 46f * sx, 30f * sy)
            cubicTo(52.5f * sx, 30f * sy, 57f * sx, 25.5f * sy, 57f * sx, 20f * sy)
            cubicTo(57f * sx, 14.5f * sy, 52.5f * sx, 10f * sy, 46f * sx, 10f * sy)
            cubicTo(39f * sx, 10f * sy, 35f * sx, 15f * sy, 32f * sx, 20f * sy)
            cubicTo(29f * sx, 25f * sy, 25f * sx, 30f * sy, 18f * sx, 30f * sy)
        }
        drawPath(
            path = p,
            brush = Brush.horizontalGradient(
                listOf(NebulaColors.SkyGlow, NebulaColors.VioletCore, NebulaColors.NovaRose)
            ),
            style = Stroke(
                width = strokeWidthDp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
