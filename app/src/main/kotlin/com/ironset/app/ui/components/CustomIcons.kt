package com.ironset.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object IronIcons {
  private fun strokeIcon(
    name: String,
    strokeWidth: Float = 1.9f,
    builder: ImageVector.Builder.() -> Unit,
  ): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).apply(builder).build()

  private fun ImageVector.Builder.strokePath(
    strokeWidth: Float = 1.9f,
    pathData: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
  ) {
    path(
      stroke = SolidColor(Color.Black),
      strokeLineWidth = strokeWidth,
      strokeLineCap = StrokeCap.Round,
      strokeLineJoin = StrokeJoin.Round,
      pathBuilder = pathData,
    )
  }

  val Check: ImageVector by lazy {
    strokeIcon("Check", 2.3f) {
      strokePath(2.3f) {
        moveTo(5f, 12.5f)
        lineTo(9.5f, 17f)
        lineTo(19f, 7.5f)
      }
    }
  }

  val Plus: ImageVector by lazy {
    strokeIcon("Plus") {
      strokePath(2.1f) {
        moveTo(12f, 5f)
        lineTo(12f, 19f)
        moveTo(5f, 12f)
        lineTo(19f, 12f)
      }
    }
  }

  val Minus: ImageVector by lazy {
    strokeIcon("Minus") {
      strokePath(2.1f) {
        moveTo(5f, 12f)
        lineTo(19f, 12f)
      }
    }
  }

  val ArrowBack: ImageVector by lazy {
    strokeIcon("ArrowBack") {
      strokePath(2.0f) {
        moveTo(19f, 12f)
        lineTo(5f, 12f)
        moveTo(11f, 6f)
        lineTo(5f, 12f)
        lineTo(11f, 18f)
      }
    }
  }

  val ChevronDown: ImageVector by lazy {
    strokeIcon("ChevronDown") {
      strokePath(2.0f) {
        moveTo(6f, 9f)
        lineTo(12f, 15f)
        lineTo(18f, 9f)
      }
    }
  }

  val ChevronUp: ImageVector by lazy {
    strokeIcon("ChevronUp") {
      strokePath(2.0f) {
        moveTo(6f, 15f)
        lineTo(12f, 9f)
        lineTo(18f, 15f)
      }
    }
  }

  val DragHandle: ImageVector by lazy {
    strokeIcon("DragHandle") {
      strokePath(2.0f) {
        moveTo(9f, 6f); lineTo(9.01f, 6f)
        moveTo(15f, 6f); lineTo(15.01f, 6f)
        moveTo(9f, 12f); lineTo(9.01f, 12f)
        moveTo(15f, 12f); lineTo(15.01f, 12f)
        moveTo(9f, 18f); lineTo(9.01f, 18f)
        moveTo(15f, 18f); lineTo(15.01f, 18f)
      }
    }
  }

  val Timer: ImageVector by lazy {
    strokeIcon("Timer") {
      strokePath {
        moveTo(10f, 2f); lineTo(14f, 2f)
        moveTo(12f, 14f); lineTo(15f, 11f)
        moveTo(12f, 6f)
        arcTo(7.5f, 7.5f, 0f, true, true, 11.99f, 6f)
        close()
      }
    }
  }

  val Play: ImageVector by lazy {
    ImageVector.Builder(
      name = "Play",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(fill = SolidColor(Color.Black)) {
        moveTo(7.5f, 5.5f)
        lineTo(19f, 12f)
        lineTo(7.5f, 18.5f)
        close()
      }
    }.build()
  }

  val Pause: ImageVector by lazy {
    strokeIcon("Pause") {
      strokePath(2.4f) {
        moveTo(9f, 6f); lineTo(9f, 18f)
        moveTo(15f, 6f); lineTo(15f, 18f)
      }
    }
  }

  val Close: ImageVector by lazy {
    strokeIcon("Close") {
      strokePath(2.0f) {
        moveTo(6f, 6f); lineTo(18f, 18f)
        moveTo(18f, 6f); lineTo(6f, 18f)
      }
    }
  }

  val Edit: ImageVector by lazy {
    strokeIcon("Edit") {
      strokePath {
        moveTo(16.5f, 3.5f)
        lineTo(20.5f, 7.5f)
        lineTo(8.5f, 19.5f)
        lineTo(4f, 20.5f)
        lineTo(5f, 16f)
        close()
      }
    }
  }

  val Trash: ImageVector by lazy {
    strokeIcon("Trash") {
      strokePath {
        moveTo(4f, 7f); lineTo(20f, 7f)
        moveTo(9f, 4f); lineTo(15f, 4f)
        moveTo(6f, 7f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 7f)
        moveTo(10f, 11f); lineTo(10f, 16f)
        moveTo(14f, 11f); lineTo(14f, 16f)
      }
    }
  }

  val Copy: ImageVector by lazy {
    strokeIcon("Copy") {
      strokePath {
        moveTo(9f, 9f); lineTo(20f, 9f); lineTo(20f, 20f); lineTo(9f, 20f); close()
        moveTo(5f, 15f); lineTo(4f, 15f); lineTo(4f, 4f); lineTo(15f, 4f); lineTo(15f, 5f)
      }
    }
  }

  val Refresh: ImageVector by lazy {
    strokeIcon("Refresh") {
      strokePath {
        moveTo(20f, 11f)
        arcTo(8f, 8f, 0f, true, false, 18.2f, 16.5f)
        moveTo(20f, 4f); lineTo(20f, 11f); lineTo(13f, 11f)
      }
    }
  }

  val MoreVert: ImageVector by lazy {
    strokeIcon("MoreVert") {
      strokePath(2.4f) {
        moveTo(12f, 5.5f); lineTo(12.01f, 5.5f)
        moveTo(12f, 12f); lineTo(12.01f, 12f)
        moveTo(12f, 18.5f); lineTo(12.01f, 18.5f)
      }
    }
  }

  val ImageAdd: ImageVector by lazy {
    strokeIcon("ImageAdd") {
      strokePath {
        moveTo(4f, 6f); lineTo(20f, 6f); lineTo(20f, 18f); lineTo(4f, 18f); close()
        moveTo(4f, 15f); lineTo(9f, 11f); lineTo(13f, 15f); lineTo(16f, 12.5f); lineTo(20f, 16f)
        moveTo(9f, 9.5f); lineTo(9.01f, 9.5f)
      }
    }
  }

  val Link: ImageVector by lazy {
    strokeIcon("Link") {
      strokePath {
        moveTo(10f, 13f)
        arcTo(4f, 4f, 0f, false, false, 15.6f, 13f)
        lineTo(18.5f, 10.1f)
        arcTo(4f, 4f, 0f, false, false, 12.8f, 4.4f)
        lineTo(11.3f, 5.9f)
        moveTo(14f, 11f)
        arcTo(4f, 4f, 0f, false, false, 8.4f, 11f)
        lineTo(5.5f, 13.9f)
        arcTo(4f, 4f, 0f, false, false, 11.2f, 19.6f)
        lineTo(12.7f, 18.1f)
      }
    }
  }

  val User: ImageVector by lazy {
    strokeIcon("User") {
      strokePath {
        moveTo(12f, 4.5f)
        arcTo(3.5f, 3.5f, 0f, true, true, 11.99f, 4.5f)
        close()
        moveTo(5f, 19.5f)
        arcTo(7f, 6.5f, 0f, false, true, 19f, 19.5f)
      }
    }
  }

  val Logout: ImageVector by lazy {
    strokeIcon("Logout") {
      strokePath {
        moveTo(9f, 20f); lineTo(5f, 20f); lineTo(5f, 4f); lineTo(9f, 4f)
        moveTo(15f, 16f); lineTo(20f, 12f); lineTo(15f, 8f)
        moveTo(20f, 12f); lineTo(9f, 12f)
      }
    }
  }

  val Eye: ImageVector by lazy {
    strokeIcon("Eye") {
      strokePath {
        moveTo(2.5f, 12f)
        quadTo(12f, 4.5f, 21.5f, 12f)
        quadTo(12f, 19.5f, 2.5f, 12f)
        close()
        moveTo(12f, 9.5f)
        arcTo(2.5f, 2.5f, 0f, true, true, 11.99f, 9.5f)
        close()
      }
    }
  }

  val EyeOff: ImageVector by lazy {
    strokeIcon("EyeOff") {
      strokePath {
        moveTo(3f, 3f); lineTo(21f, 21f)
        moveTo(10.5f, 6.2f)
        quadTo(16.5f, 6.5f, 21.5f, 12f)
        quadTo(19f, 15.2f, 15.5f, 16.8f)
        moveTo(7.2f, 8.2f)
        quadTo(4.5f, 9.8f, 2.5f, 12f)
        quadTo(7f, 17.5f, 12.5f, 17.5f)
      }
    }
  }

  val Dumbbell: ImageVector by lazy {
    strokeIcon("Dumbbell") {
      strokePath {
        moveTo(6.5f, 7.5f); lineTo(6.5f, 16.5f)
        moveTo(17.5f, 7.5f); lineTo(17.5f, 16.5f)
        moveTo(3.5f, 9.5f); lineTo(3.5f, 14.5f)
        moveTo(20.5f, 9.5f); lineTo(20.5f, 14.5f)
        moveTo(6.5f, 12f); lineTo(17.5f, 12f)
      }
    }
  }

  val MoonRest: ImageVector by lazy {
    strokeIcon("MoonRest") {
      strokePath {
        moveTo(19f, 14.5f)
        arcTo(7.5f, 7.5f, 0f, true, true, 10.5f, 5f)
        arcTo(6f, 6f, 0f, false, false, 19f, 14.5f)
        close()
      }
    }
  }

  val Spark: ImageVector by lazy {
    strokeIcon("Spark") {
      strokePath {
        moveTo(12f, 3f); lineTo(14f, 10f); lineTo(21f, 12f); lineTo(14f, 14f); lineTo(12f, 21f); lineTo(10f, 14f); lineTo(3f, 12f); lineTo(10f, 10f); close()
      }
    }
  }

  val Swap: ImageVector by lazy {
    strokeIcon("Swap") {
      strokePath {
        moveTo(7f, 7f); lineTo(18f, 7f)
        moveTo(14f, 3.5f); lineTo(18f, 7f); lineTo(14f, 10.5f)
        moveTo(17f, 17f); lineTo(6f, 17f)
        moveTo(10f, 13.5f); lineTo(6f, 17f); lineTo(10f, 20.5f)
      }
    }
  }

  val Chart: ImageVector by lazy {
    strokeIcon("Chart") {
      strokePath {
        moveTo(4f, 19f); lineTo(20f, 19f)
        moveTo(6f, 15f); lineTo(10f, 10.5f); lineTo(14f, 13f); lineTo(19f, 6.5f)
      }
    }
  }

  val ExportIcon: ImageVector by lazy {
    strokeIcon("ExportIcon") {
      strokePath {
        moveTo(12f, 15f); lineTo(12f, 4f)
        moveTo(8f, 8f); lineTo(12f, 4f); lineTo(16f, 8f)
        moveTo(4f, 16f); lineTo(4f, 19f); lineTo(20f, 19f); lineTo(20f, 16f)
      }
    }
  }

  val ImportIcon: ImageVector by lazy {
    strokeIcon("ImportIcon") {
      strokePath {
        moveTo(12f, 4f); lineTo(12f, 15f)
        moveTo(8f, 11f); lineTo(12f, 15f); lineTo(16f, 11f)
        moveTo(4f, 16f); lineTo(4f, 19f); lineTo(20f, 19f); lineTo(20f, 16f)
      }
    }
  }

  val Search: ImageVector by lazy {
    strokeIcon("Search") {
      strokePath {
        moveTo(11f, 4.5f)
        arcTo(6.5f, 6.5f, 0f, true, true, 10.99f, 4.5f)
        close()
        moveTo(16f, 16f); lineTo(20.5f, 20.5f)
      }
    }
  }

  val Layers: ImageVector by lazy {
    strokeIcon("Layers") {
      strokePath {
        moveTo(12f, 3.5f); lineTo(20.5f, 8f); lineTo(12f, 12.5f); lineTo(3.5f, 8f); close()
        moveTo(3.5f, 12.5f); lineTo(12f, 17f); lineTo(20.5f, 12.5f)
        moveTo(3.5f, 16.5f); lineTo(12f, 21f); lineTo(20.5f, 16.5f)
      }
    }
  }

  val Bell: ImageVector by lazy {
    strokeIcon("Bell") {
      strokePath {
        moveTo(6.5f, 15f); lineTo(6.5f, 10f)
        arcTo(5.5f, 5.5f, 0f, true, true, 17.5f, 10f)
        lineTo(17.5f, 15f); lineTo(19.5f, 17.5f); lineTo(4.5f, 17.5f); close()
        moveTo(10f, 20.5f); lineTo(14f, 20.5f)
      }
    }
  }

  val BookOpen: ImageVector by lazy {
    strokeIcon("BookOpen") {
      strokePath {
        moveTo(3.5f, 5.5f); lineTo(10.5f, 5.5f); lineTo(12f, 7f); lineTo(12f, 19.5f); lineTo(10.5f, 18.5f); lineTo(3.5f, 18.5f); close()
        moveTo(20.5f, 5.5f); lineTo(13.5f, 5.5f); lineTo(12f, 7f); lineTo(12f, 19.5f); lineTo(13.5f, 18.5f); lineTo(20.5f, 18.5f); close()
      }
    }
  }

  val Cloud: ImageVector by lazy {
    strokeIcon("Cloud") {
      strokePath {
        moveTo(7f, 18f)
        lineTo(17.5f, 18f)
        arcTo(3.5f, 3.5f, 0f, true, false, 17.5f, 11f)
        arcTo(5f, 5f, 0f, false, false, 8f, 9.5f)
        arcTo(4f, 4f, 0f, false, false, 7f, 18f)
        close()
      }
    }
  }

  val Calendar: ImageVector by lazy {
    strokeIcon("Calendar") {
      strokePath {
        moveTo(5f, 6f)
        lineTo(19f, 6f)
        lineTo(20f, 7f)
        lineTo(20f, 19f)
        lineTo(19f, 20f)
        lineTo(5f, 20f)
        lineTo(4f, 19f)
        lineTo(4f, 7f)
        close()
        moveTo(4f, 10.5f); lineTo(20f, 10.5f)
        moveTo(8f, 3.5f); lineTo(8f, 7f)
        moveTo(16f, 3.5f); lineTo(16f, 7f)
        moveTo(8.5f, 14.5f); lineTo(8.6f, 14.5f)
        moveTo(12f, 14.5f); lineTo(12.1f, 14.5f)
        moveTo(15.5f, 14.5f); lineTo(15.6f, 14.5f)
      }
    }
  }

  val CalendarGrid: ImageVector by lazy {
    strokeIcon("CalendarGrid") {
      strokePath {
        moveTo(4.5f, 4.5f); lineTo(10f, 4.5f); lineTo(10f, 10f); lineTo(4.5f, 10f); close()
        moveTo(14f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 10f); lineTo(14f, 10f); close()
        moveTo(4.5f, 14f); lineTo(10f, 14f); lineTo(10f, 19.5f); lineTo(4.5f, 19.5f); close()
        moveTo(14f, 14f); lineTo(19.5f, 14f); lineTo(19.5f, 19.5f); lineTo(14f, 19.5f); close()
      }
    }
  }

  val ChevronLeft: ImageVector by lazy {
    strokeIcon("ChevronLeft") {
      strokePath(2.0f) {
        moveTo(14.5f, 6.5f)
        lineTo(9f, 12f)
        lineTo(14.5f, 17.5f)
      }
    }
  }

  val ChevronRight: ImageVector by lazy {
    strokeIcon("ChevronRight") {
      strokePath(2.0f) {
        moveTo(9.5f, 6.5f)
        lineTo(15f, 12f)
        lineTo(9.5f, 17.5f)
      }
    }
  }

  val Settings: ImageVector by lazy {
    strokeIcon("Settings") {
      strokePath(1.85f) {
        moveTo(12f, 8.8f)
        arcTo(3.2f, 3.2f, 0f, true, true, 11.99f, 8.8f)
        close()
        moveTo(12f, 3f); lineTo(12f, 5.2f)
        moveTo(12f, 18.8f); lineTo(12f, 21f)
        moveTo(3f, 12f); lineTo(5.2f, 12f)
        moveTo(18.8f, 12f); lineTo(21f, 12f)
        moveTo(5.6f, 5.6f); lineTo(7.2f, 7.2f)
        moveTo(16.8f, 16.8f); lineTo(18.4f, 18.4f)
        moveTo(18.4f, 5.6f); lineTo(16.8f, 7.2f)
        moveTo(7.2f, 16.8f); lineTo(5.6f, 18.4f)
      }
    }
  }

  val Share: ImageVector by lazy {
    strokeIcon("Share") {
      strokePath(1.9f) {
        moveTo(12f, 15f); lineTo(12f, 4f)
        moveTo(8.5f, 7.5f); lineTo(12f, 4f); lineTo(15.5f, 7.5f)
        moveTo(6f, 11.5f); lineTo(5f, 11.5f); lineTo(5f, 19.5f); lineTo(19f, 19.5f); lineTo(19f, 11.5f); lineTo(18f, 11.5f)
      }
    }
  }

  val Flame: ImageVector by lazy {
    strokeIcon("Flame") {
      strokePath(1.9f) {
        moveTo(12f, 3.5f)
        quadTo(17.5f, 8.5f, 17.5f, 13.5f)
        arcTo(5.5f, 5.5f, 0f, true, true, 6.5f, 13.5f)
        quadTo(6.5f, 10.5f, 9f, 8f)
        quadTo(9.2f, 10.5f, 11f, 11f)
        quadTo(10.5f, 7.2f, 12f, 3.5f)
        close()
      }
    }
  }

  val Ruler: ImageVector by lazy {
    strokeIcon("Ruler") {
      strokePath(1.85f) {
        moveTo(4f, 15.5f); lineTo(15.5f, 4f); lineTo(20f, 8.5f); lineTo(8.5f, 20f); close()
        moveTo(12.5f, 7f); lineTo(14.3f, 8.8f)
        moveTo(9.8f, 9.7f); lineTo(11.6f, 11.5f)
        moveTo(7.1f, 12.4f); lineTo(8.9f, 14.2f)
      }
    }
  }

  val Camera: ImageVector by lazy {
    strokeIcon("Camera") {
      strokePath(1.85f) {
        moveTo(4f, 8.5f); lineTo(7.5f, 8.5f); lineTo(9f, 6f); lineTo(15f, 6f); lineTo(16.5f, 8.5f); lineTo(20f, 8.5f)
        lineTo(20f, 18.5f); lineTo(4f, 18.5f); close()
        moveTo(12f, 10.8f)
        arcTo(2.7f, 2.7f, 0f, true, true, 11.99f, 10.8f)
        close()
      }
    }
  }

  val BodyMap: ImageVector by lazy {
    strokeIcon("BodyMap") {
      strokePath(1.85f) {
        moveTo(12f, 4.2f)
        arcTo(2.1f, 2.1f, 0f, true, true, 11.99f, 4.2f)
        close()
        moveTo(6.5f, 9.5f); lineTo(17.5f, 9.5f)
        moveTo(12f, 9.5f); lineTo(12f, 14.5f)
        moveTo(9.5f, 20.5f); lineTo(12f, 14.5f); lineTo(14.5f, 20.5f)
      }
    }
  }

  val Crown: ImageVector by lazy {
    strokeIcon("Crown") {
      strokePath(1.85f) {
        moveTo(4f, 17.5f); lineTo(5.5f, 8.5f); lineTo(9.5f, 12f); lineTo(12f, 6.5f); lineTo(14.5f, 12f); lineTo(18.5f, 8.5f); lineTo(20f, 17.5f); close()
      }
    }
  }

  val ActivityRing: ImageVector by lazy {
    strokeIcon("ActivityRing") {
      strokePath(2.4f) {
        moveTo(12f, 4f)
        arcTo(8f, 8f, 0f, true, true, 4.4f, 14.5f)
      }
    }
  }

  /**
   * Apple Fitness–style running athlete silhouette (matches the Workout icon in the reference screenshot).
   */
  val WorkoutRunner: ImageVector by lazy {
    ImageVector.Builder(
      name = "WorkoutRunner",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      // Head
      path(fill = SolidColor(Color.Black)) {
        moveTo(15.2f, 4.2f)
        arcTo(1.85f, 1.85f, 0f, true, true, 15.19f, 4.2f)
        close()
      }
      // Dynamic running body, arms & legs
      strokePath(2.15f) {
        // Arms: back arm -> shoulders -> forward arm
        moveTo(7.5f, 10.6f)
        lineTo(10.3f, 8.8f)
        lineTo(13.4f, 9.2f)
        lineTo(16.2f, 10.7f)
        lineTo(18.2f, 9.4f)
        // Torso
        moveTo(12.2f, 9.2f)
        lineTo(10.9f, 13.7f)
        // Back leg
        moveTo(10.9f, 13.7f)
        lineTo(7.4f, 15.6f)
        lineTo(5.6f, 18.8f)
        // Forward striding leg
        moveTo(10.9f, 13.7f)
        lineTo(14.5f, 15.4f)
        lineTo(13.6f, 19.6f)
      }
    }.build()
  }
}
