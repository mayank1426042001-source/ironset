package com.ironset.app.ui.home

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.ironset.app.R
import com.ironset.app.domain.model.WeightUnit
import com.ironset.app.domain.util.WorkoutLogic
import com.ironset.app.system.CompletedSessionSummary
import com.ironset.app.system.WorkoutSessionController
import com.ironset.app.ui.components.IronIcons
import com.ironset.app.ui.components.sheetElevation
import com.ironset.app.ui.theme.IronSetTextStyles
import com.ironset.app.ui.theme.IronSetThemeTokens
import com.ironset.app.ui.theme.pressScale
import com.ironset.app.ui.theme.tick
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionSummarySheet(
  summary: CompletedSessionSummary,
  weightUnit: WeightUnit,
  onDismiss: () -> Unit,
) {
  val colors = IronSetThemeTokens.colors
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    modifier = Modifier.sheetElevation(),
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
            .background(colors.accent),
        )
        Text(
          text = "SESSION COMPLETE · ${summary.dateIso}",
          style = IronSetTextStyles.TabularSmall.copy(fontSize = 11.sp, letterSpacing = 1.2.sp),
          color = colors.accent,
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

      // 2x2 stat grid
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

      // New PRs, in semantic success green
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
        val shareInteraction = remember { MutableInteractionSource() }
        Row(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .pressScale(shareInteraction)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceElevated)
            .border(1.dp, colors.borderStrong, RoundedCornerShape(14.dp))
            .clickable(interactionSource = shareInteraction, indication = null) {
              haptic.tick()
              shareSessionSummaryCard(context, summary, weightUnit)
            },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(IronIcons.ExportIcon, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(7.dp))
          Text("Share card", style = MaterialTheme.typography.labelLarge, color = colors.inkPrimary)
        }

        val doneInteraction = remember { MutableInteractionSource() }
        Box(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .pressScale(doneInteraction)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.primary)
            .clickable(interactionSource = doneInteraction, indication = null) {
              haptic.tick()
              onDismiss()
            },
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
      .border(1.dp, if (highlight) colors.accent.copy(alpha = 0.45f) else colors.borderSubtle, RoundedCornerShape(16.dp))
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
      color = if (highlight) colors.accent else colors.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/**
 * Renders a 1080x1350 shareable session poster and opens Android's share sheet.
 *
 * Drawn manually with android.graphics.Canvas rather than Compose graphics-layer
 * capture: full control over the always-dark poster (real Space Grotesk /
 * JetBrains Mono typefaces, sweep-gradient ring matching the in-app ring) with
 * no capture-timing or API-surface risk. Dark by design in both themes.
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
    try {
      drawSummaryPoster(context, Canvas(bmp), width, height, summary, weightUnit)

      val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
      val outFile = File(dir, "ironset-session-${summary.dateIso}.png")
      FileOutputStream(outFile).use { fos ->
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
      }

      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
      val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "Finished ${summary.splitLabel} in IronSet!")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(shareIntent, "Share workout summary"))
    } finally {
      bmp.recycle()
    }
  }.onFailure {
    Toast.makeText(context, "Could not share summary card", Toast.LENGTH_SHORT).show()
  }
}

private fun drawSummaryPoster(
  context: Context,
  canvas: Canvas,
  width: Int,
  height: Int,
  summary: CompletedSessionSummary,
  weightUnit: WeightUnit,
) {
  // Dark-palette tokens, hardcoded: the poster is always dark.
  val accent = android.graphics.Color.parseColor("#FA114F")
  val accentBright = android.graphics.Color.parseColor("#FF4D7D")
  val accentWarm = android.graphics.Color.parseColor("#FF5E3A")
  val success = android.graphics.Color.parseColor("#30D158")
  val ringTrack = android.graphics.Color.parseColor("#350814")
  val white = android.graphics.Color.WHITE
  val muted = android.graphics.Color.parseColor("#9E9EA8")
  val faint = android.graphics.Color.parseColor("#82828E")

  val displayFont = ResourcesCompat.getFont(context, R.font.space_grotesk_bold)
    ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
  val monoBold = ResourcesCompat.getFont(context, R.font.jetbrains_mono_bold)
    ?: Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
  val monoMedium = ResourcesCompat.getFont(context, R.font.jetbrains_mono_medium)
    ?: Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
  val geistSemiBold = ResourcesCompat.getFont(context, R.font.geist_semibold)
    ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

  fun paint(color: Int, textSize: Float, typeface: Typeface, letterSpacing: Float = 0f) =
    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      this.color = color
      this.textSize = textSize
      this.typeface = typeface
      this.letterSpacing = letterSpacing
    }

  fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String =
    TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()

  // OLED black ground + soft accent glow behind the ring.
  canvas.drawColor(android.graphics.Color.BLACK)
  val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    shader = RadialGradient(
      width / 2f, 600f, 560f,
      android.graphics.Color.argb(46, 250, 17, 79),
      android.graphics.Color.TRANSPARENT,
      Shader.TileMode.CLAMP,
    )
  }
  canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glowPaint)

  // Card surface
  val cardRect = RectF(64f, 72f, width - 64f, height - 72f)
  canvas.drawRoundRect(
    cardRect, 56f, 56f,
    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.parseColor("#111114") },
  )
  canvas.drawRoundRect(
    cardRect, 56f, 56f,
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.parseColor("#2A2A32")
      style = Paint.Style.STROKE
      strokeWidth = 3f
    },
  )

  val left = 124f
  val right = width - 124f

  // IRONSET eyebrow wordmark + date
  canvas.drawCircle(left + 9f, 158f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
  val eyebrowPaint = paint(white, 34f, geistSemiBold, letterSpacing = 0.32f)
  canvas.drawText("IRONSET", left + 36f, 170f, eyebrowPaint)
  val datePaint = paint(faint, 30f, monoMedium)
  canvas.drawText(summary.dateIso, right - datePaint.measureText(summary.dateIso), 170f, datePaint)

  // Title + session line
  val titlePaint = paint(white, 78f, displayFont)
  val title = ellipsize(summary.splitLabel.ifBlank { summary.dayTitle }, titlePaint, right - left)
  canvas.drawText(title, left, 296f, titlePaint)
  val subPaint = paint(accent, 30f, monoBold, letterSpacing = 0.14f)
  val subText = ellipsize(
    "SESSION COMPLETE · ${summary.dayTitle.uppercase()} · ${summary.streakDays}D STREAK",
    subPaint, right - left,
  )
  canvas.drawText(subText, left, 352f, subPaint)

  // With no PRs to list, the ring + stats breathe lower on the poster.
  val shift = if (summary.prsHit.isEmpty()) 84f else 0f

  // Progress ring: exercises completed, sweep gradient mirroring the in-app ring
  // (accent at the top, bright pink at 3 o'clock, warm orange at the bottom).
  val ringCenterX = width / 2f
  val ringCenterY = 592f + shift
  val ringRadius = 158f
  val ringStroke = 34f
  val ringRect = RectF(
    ringCenterX - ringRadius, ringCenterY - ringRadius,
    ringCenterX + ringRadius, ringCenterY + ringRadius,
  )
  val fraction = if (summary.totalExercises > 0) {
    (summary.exercisesCompleted.toFloat() / summary.totalExercises).coerceIn(0f, 1f)
  } else {
    1f
  }
  val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = ringTrack
    style = Paint.Style.STROKE
    strokeWidth = ringStroke
    strokeCap = Paint.Cap.ROUND
  }
  canvas.drawArc(ringRect, 0f, 360f, false, trackPaint)
  if (fraction > 0.005f) {
    val sweep = (360f * fraction).coerceAtLeast(6f)
    canvas.drawArc(
      ringRect, -90f, sweep, false,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(56, 250, 17, 79)
        style = Paint.Style.STROKE
        strokeWidth = ringStroke * 1.32f
        strokeCap = Paint.Cap.ROUND
      },
    )
    val gradient = SweepGradient(
      ringCenterX, ringCenterY,
      intArrayOf(accentBright, accentWarm, accent, accent, accentBright),
      floatArrayOf(0f, 0.22f, 0.48f, 0.75f, 1f),
    )
    // SweepGradient starts at 3 o'clock (0°), so stop 0.75 (accent) naturally sits at 12 o'clock (-90°),
    // matching ActivityRingCanvas in RingCalendarSheet.kt.
    canvas.drawArc(
      ringRect, -90f, sweep, false,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = gradient
        style = Paint.Style.STROKE
        strokeWidth = ringStroke
        strokeCap = Paint.Cap.ROUND
      },
    )
    if (fraction < 0.995f) {
      val tipAngle = (-90f + sweep) * PI.toFloat() / 180f
      canvas.drawCircle(
        ringCenterX + ringRadius * cos(tipAngle),
        ringCenterY + ringRadius * sin(tipAngle),
        ringStroke / 2f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentBright },
      )
    }
  }
  val percentText = "${(fraction * 100).toInt()}%"
  val percentPaint = paint(white, 88f, monoBold)
  canvas.drawText(
    percentText,
    ringCenterX - percentPaint.measureText(percentText) / 2f,
    ringCenterY + 30f,
    percentPaint,
  )
  val ringLabel = if (summary.totalExercises > 0) {
    "${summary.exercisesCompleted}/${summary.totalExercises} EXERCISES"
  } else {
    "EXERCISES"
  }
  val ringLabelPaint = paint(faint, 26f, geistSemiBold, letterSpacing = 0.22f)
  canvas.drawText(
    ringLabel,
    ringCenterX - ringLabelPaint.measureText(ringLabel) / 2f,
    ringCenterY + 76f,
    ringLabelPaint,
  )

  // Mono stat row: duration / volume / sets
  val stats = listOf(
    "DURATION" to if (summary.durationSeconds > 0) {
      WorkoutSessionController.formatElapsed(summary.durationSeconds)
    } else {
      "—"
    },
    "VOLUME" to WorkoutLogic.formatWeightWithUnit(summary.totalVolumeKg, weightUnit),
    "SETS" to "${summary.workingSetsCompleted}",
  )
  val statLabelPaint = paint(faint, 25f, geistSemiBold, letterSpacing = 0.2f)
  val colWidth = (right - left) / stats.size.toFloat()
  val maxStatTextWidth = colWidth - 20f
  stats.forEachIndexed { index, (label, value) ->
    val x = left + index * colWidth
    canvas.drawText(label, x, 856f + shift, statLabelPaint)
    val valuePaint = paint(if (index == 1) accent else white, 54f, monoBold)
    while (valuePaint.measureText(value) > maxStatTextWidth && valuePaint.textSize > 28f) {
      valuePaint.textSize -= 4f
    }
    val fitted = ellipsize(value, valuePaint, maxStatTextWidth)
    canvas.drawText(fitted, x, 922f + shift, valuePaint)
  }

  // PRs in success green (section omitted entirely when there are none)
  if (summary.prsHit.isNotEmpty()) {
    val prHeaderPaint = paint(success, 27f, geistSemiBold, letterSpacing = 0.22f)
    canvas.drawText("PERSONAL RECORDS", left, 1006f, prHeaderPaint)
    val prNamePaint = paint(white, 34f, geistSemiBold)
    val prValuePaint = paint(success, 32f, monoBold)
    summary.prsHit.take(3).forEachIndexed { index, pr ->
      val y = 1064f + index * 52f
      canvas.drawCircle(left + 7f, y - 11f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = success })
      val valueText = "${WorkoutLogic.formatWeightWithUnit(pr.weightKg, weightUnit)} × ${pr.reps}"
      val valueWidth = prValuePaint.measureText(valueText)
      val name = ellipsize(pr.exerciseName, prNamePaint, right - left - 36f - valueWidth - 28f)
      canvas.drawText(name, left + 36f, y, prNamePaint)
      canvas.drawText(valueText, right - valueWidth, y, prValuePaint)
    }
    if (summary.prsHit.size > 3) {
      canvas.drawText("+${summary.prsHit.size - 3} more", left + 36f, 1064f + 3 * 52f, paint(muted, 30f, monoMedium))
    }
  }

  // Footer
  val footerY = height - 128f
  canvas.drawLine(
    left, footerY - 44f, right, footerY - 44f,
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.parseColor("#222227")
      strokeWidth = 2f
    },
  )
  canvas.drawCircle(left + 7f, footerY - 10f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
  canvas.drawText(
    "TRACKED WITH IRONSET", left + 30f, footerY,
    paint(faint, 26f, geistSemiBold, letterSpacing = 0.26f),
  )
}
