package com.ironset.app.ui.home

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.system.CompletedSessionSummary
import com.ironset.app.system.WorkoutSessionController
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionSummarySheet(
  summary: CompletedSessionSummary,
  weightUnit: WeightUnit,
  onDismiss: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.surfaceCard,
    contentColor = colors.inkPrimary,
    dragHandle = {
      Box(
        modifier = Modifier
          .padding(vertical = 12.dp)
          .width(36.dp)
          .height(4.dp)
          .clip(CircleShape)
          .background(colors.borderStrong),
      )
    },
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 24.dp, vertical = 4.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Badge + Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(colors.success),
        )
        Text(
          text = "SESSION COMPLETE · ${summary.dateIso}",
          style = IronSetTextStyles.TabularSmall.copy(fontSize = 11.sp, letterSpacing = 1.2.sp),
          color = colors.success,
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = summary.splitLabel.ifBlank { summary.dayTitle },
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = colors.inkPrimary,
        )
        Text(
          text = "${summary.dayTitle} · ${summary.streakDays}d active streak",
          style = MaterialTheme.typography.bodySmall,
          color = colors.inkSecondary,
        )
      }

      // 2x2 Nothing-OS Stat Grid
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        SummaryStatTile(
          label = "DURATION",
          value = if (summary.durationSeconds > 0) {
            WorkoutSessionController.formatElapsed(summary.durationSeconds)
          } else {
            "—"
          },
          highlight = false,
          modifier = Modifier.weight(1f),
        )
        SummaryStatTile(
          label = "VOLUME",
          value = if (summary.totalVolumeKg > 0.0) {
            WorkoutLogic.formatWeightWithUnit(summary.totalVolumeKg, weightUnit)
          } else {
            "0 ${weightUnit.label}"
          },
          highlight = true,
          modifier = Modifier.weight(1f),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        SummaryStatTile(
          label = "WORKING SETS",
          value = "${summary.workingSetsCompleted}",
          highlight = false,
          modifier = Modifier.weight(1f),
        )
        SummaryStatTile(
          label = "NEW PRs",
          value = "${summary.prsHit.size}",
          highlight = summary.prsHit.isNotEmpty(),
          modifier = Modifier.weight(1f),
        )
      }

      // New PRs Celebrated
      if (summary.prsHit.isNotEmpty()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.successSoft)
            .border(1.dp, colors.success.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(IronIcons.Spark, contentDescription = null, tint = colors.success, modifier = Modifier.size(15.dp))
            Text(
              text = "PERSONAL RECORDS HIT",
              style = IronSetTextStyles.TabularSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
              color = colors.success,
            )
          }
          summary.prsHit.forEach { pr ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = pr.exerciseName,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "${WorkoutLogic.formatWeightWithUnit(pr.weightKg, weightUnit)} × ${pr.reps} · ${pr.kind.label}",
                style = IronSetTextStyles.TabularSmall.copy(fontSize = 11.sp),
                color = colors.success,
              )
            }
          }
        }
      }

      // Share Image Card + Done Buttons
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 4.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceElevated)
            .border(1.dp, colors.borderStrong, RoundedCornerShape(14.dp))
            .clickable { shareSessionSummaryCard(context, summary, weightUnit) },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(IronIcons.ExportIcon, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(7.dp))
          Text("Share card", style = MaterialTheme.typography.labelLarge, color = colors.inkPrimary)
        }

        Box(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.primary)
            .clickable { onDismiss() },
          contentAlignment = Alignment.Center,
        ) {
          Text("Done", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.onPrimary)
        }
      }
    }
  }
}

@Composable
private fun SummaryStatTile(
  label: String,
  value: String,
  highlight: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = IronSetThemeTokens.colors
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .background(colors.surfaceElevated)
      .border(1.dp, if (highlight) colors.success.copy(alpha = 0.45f) else colors.borderSubtle, RoundedCornerShape(16.dp))
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      text = label,
      style = IronSetTextStyles.TabularSmall.copy(fontSize = 10.sp, letterSpacing = 1.sp),
      color = colors.inkMuted,
    )
    Text(
      text = value,
      style = IronSetTextStyles.TabularTimer.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
      color = if (highlight) colors.success else colors.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/**
 * Renders a crisp 1080x1350 Nothing-OS dot-matrix workout summary PNG card and opens Android's share sheet.
 */
fun shareSessionSummaryCard(
  context: Context,
  summary: CompletedSessionSummary,
  weightUnit: WeightUnit,
) {
  runCatching {
    val width = 1080
    val height = 1350
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    // Pure black Nothing-OS canvas
    canvas.drawColor(android.graphics.Color.BLACK)

    // Subtle dot matrix grid
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb(38, 255, 255, 255)
      style = Paint.Style.FILL
    }
    var y = 36f
    while (y < height) {
      var x = 36f
      while (x < width) {
        canvas.drawCircle(x, y, 2.2f, dotPaint)
        x += 48f
      }
      y += 48f
    }

    // Outer card surface
    val cardRect = RectF(64f, 80f, width - 64f, height - 80f)
    val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.parseColor("#111114") }
    val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.parseColor("#2A2A32")
      style = Paint.Style.STROKE
      strokeWidth = 3f
    }
    canvas.drawRoundRect(cardRect, 56f, 56f, cardBg)
    canvas.drawRoundRect(cardRect, 56f, 56f, cardBorder)

    val red = android.graphics.Color.parseColor("#FF2E36")
    val white = android.graphics.Color.WHITE
    val muted = android.graphics.Color.parseColor("#9A9AA3")

    // Red dot + IRONSET header
    val redPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = red }
    canvas.drawCircle(138f, 168f, 12f, redPaint)

    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = white
      textSize = 36f
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    canvas.drawText("IRONSET", 170f, 180f, brandPaint)

    val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = muted
      textSize = 30f
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
    }
    canvas.drawText(summary.dateIso, width - 340f, 180f, datePaint)

    // Hero title
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = white
      textSize = 74f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val label = summary.splitLabel.ifBlank { summary.dayTitle }.take(24)
    canvas.drawText(label, 124f, 340f, titlePaint)

    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = red
      textSize = 34f
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    canvas.drawText("SESSION COMPLETE · ${summary.streakDays}D STREAK", 124f, 404f, subPaint)

    // 4 Stat Tiles
    val tileBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.parseColor("#18181D") }
    val tileLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = muted
      textSize = 26f
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
    }
    val tileValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = white
      textSize = 54f
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val tileValueRed = Paint(tileValue).apply { color = red }

    val stats = listOf(
      Triple("DURATION", if (summary.durationSeconds > 0) WorkoutSessionController.formatElapsed(summary.durationSeconds) else "—", false),
      Triple("TOTAL VOLUME", WorkoutLogic.formatWeightWithUnit(summary.totalVolumeKg, weightUnit), true),
      Triple("WORKING SETS", "${summary.workingSetsCompleted}", false),
      Triple("NEW PRs", "${summary.prsHit.size}", summary.prsHit.isNotEmpty()),
    )

    stats.forEachIndexed { idx, (k, v, isRed) ->
      val col = idx % 2
      val row = idx / 2
      val left = 124f + col * 428f
      val top = 490f + row * 224f
      val rect = RectF(left, top, left + 404f, top + 196f)
      canvas.drawRoundRect(rect, 32f, 32f, tileBg)
      canvas.drawText(k, left + 32f, top + 66f, tileLabel)
      canvas.drawText(v, left + 32f, top + 144f, if (isRed) tileValueRed else tileValue)
    }

    // PRs list (up to 3)
    if (summary.prsHit.isNotEmpty()) {
      canvas.drawText("PERSONAL RECORDS", 124f, 998f, subPaint)
      val prPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = white
        textSize = 32f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
      }
      summary.prsHit.take(3).forEachIndexed { idx, pr ->
        val line = "• ${pr.exerciseName.take(26)}  —  ${WorkoutLogic.formatWeightWithUnit(pr.weightKg, weightUnit)} × ${pr.reps}"
        canvas.drawText(line, 124f, 1054f + idx * 52f, prPaint)
      }
    }

    // Footer
    canvas.drawText("TRACKED WITH IRONSET", 124f, height - 134f, datePaint)

    val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
    val outFile = File(dir, "ironset-session-${summary.dateIso}.png")
    FileOutputStream(outFile).use { fos ->
      bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
    }
    bmp.recycle()

    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
      type = "image/png"
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_TEXT, "Finished ${summary.splitLabel} in IronSet!")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share workout summary"))
  }.onFailure {
    Toast.makeText(context, "Could not share summary card", Toast.LENGTH_SHORT).show()
  }
}
