package com.ironset.app.ui.components

import androidx.annotation.DrawableRes
import com.ironset.app.R
import java.io.File

object ExerciseImageResolver {
  const val DRAWABLE_PREFIX = "drawable://"

  private val drawableMap: Map<String, Int> = mapOf(
    "ex_push_a_1_incline_db_press" to R.drawable.ex_push_a_1_incline_db_press,
    "ex_push_a_2_flat_barbell_bench" to R.drawable.ex_push_a_2_flat_barbell_bench,
    "ex_push_a_3_pec_deck_fly" to R.drawable.ex_push_a_3_pec_deck_fly,
    "ex_push_a_4_cable_lateral_raise" to R.drawable.ex_push_a_4_cable_lateral_raise,
    "ex_push_a_5_overhead_db_triceps" to R.drawable.ex_push_a_5_overhead_db_triceps,
    "ex_pull_a_1_neutral_lat_pulldown" to R.drawable.ex_pull_a_1_neutral_lat_pulldown,
    "ex_pull_a_2_tbar_row" to R.drawable.ex_pull_a_2_tbar_row,
    "ex_pull_a_3_single_arm_cable_row" to R.drawable.ex_pull_a_3_single_arm_cable_row,
    "ex_pull_a_4_reverse_pec_deck" to R.drawable.ex_pull_a_4_reverse_pec_deck,
    "ex_pull_a_5_incline_db_curl" to R.drawable.ex_pull_a_5_incline_db_curl,
    "ex_pull_a_6_db_hammer_curl" to R.drawable.ex_pull_a_6_db_hammer_curl,
    "ex_legs_a_1_leg_press" to R.drawable.ex_legs_a_1_leg_press,
    "ex_legs_a_2_rdl" to R.drawable.ex_legs_a_2_rdl,
    "ex_legs_a_3_seated_leg_extension" to R.drawable.ex_legs_a_3_seated_leg_extension,
    "ex_legs_a_4_seated_leg_curl" to R.drawable.ex_legs_a_4_seated_leg_curl,
    "ex_legs_a_5_leg_press_calf_raise" to R.drawable.ex_legs_a_5_leg_press_calf_raise,
    "ex_legs_a_6_weighted_cable_crunch" to R.drawable.ex_legs_a_6_weighted_cable_crunch,
    "ex_push_b_1_seated_db_ohp" to R.drawable.ex_push_b_1_seated_db_ohp,
    "ex_push_b_2_incline_barbell_press" to R.drawable.ex_push_b_2_incline_barbell_press,
    "ex_push_b_3_chest_dips" to R.drawable.ex_push_b_3_chest_dips,
    "ex_push_b_4_cable_lateral_raise" to R.drawable.ex_push_b_4_cable_lateral_raise,
    "ex_push_b_5_ez_bar_skullcrusher" to R.drawable.ex_push_b_5_ez_bar_skullcrusher,
    "ex_push_b_6_cable_triceps_pushdown" to R.drawable.ex_push_b_6_cable_triceps_pushdown,
    "ex_pull_b_1_chest_supported_db_row" to R.drawable.ex_pull_b_1_chest_supported_db_row,
    "ex_pull_b_2_wide_grip_lat_pulldown" to R.drawable.ex_pull_b_2_wide_grip_lat_pulldown,
    "ex_pull_b_3_straight_arm_pulldown" to R.drawable.ex_pull_b_3_straight_arm_pulldown,
    "ex_pull_b_4_cable_face_pull" to R.drawable.ex_pull_b_4_cable_face_pull,
    "ex_pull_b_5_preacher_curl" to R.drawable.ex_pull_b_5_preacher_curl,
    "ex_pull_b_6_bayesian_cable_curl" to R.drawable.ex_pull_b_6_bayesian_cable_curl,
    "ex_legs_b_1_bulgarian_split_squat" to R.drawable.ex_legs_b_1_bulgarian_split_squat,
    "ex_legs_b_2_seated_leg_curl" to R.drawable.ex_legs_b_2_seated_leg_curl,
    "ex_legs_b_3_back_extension" to R.drawable.ex_legs_b_3_back_extension,
    "ex_legs_b_4_seated_leg_extension" to R.drawable.ex_legs_b_4_seated_leg_extension,
    "ex_legs_b_5_leg_press_calf_raise" to R.drawable.ex_legs_b_5_leg_press_calf_raise,
    "ex_legs_b_6_hanging_leg_raise" to R.drawable.ex_legs_b_6_hanging_leg_raise,
  )

  @DrawableRes
  fun resolveDrawableRes(imagePath: String?): Int? {
    if (imagePath.isNullOrBlank() || !imagePath.startsWith(DRAWABLE_PREFIX)) return null
    val key = imagePath.removePrefix(DRAWABLE_PREFIX)
    return drawableMap[key]
  }

  fun isBundledAsset(imagePath: String?): Boolean = resolveDrawableRes(imagePath) != null

  fun resolveRemoteOrFileModel(imagePath: String?): Any? {
    val path = imagePath?.takeIf { it.isNotBlank() } ?: return null
    if (path.startsWith(DRAWABLE_PREFIX)) return null
    return when {
      path.startsWith("http://", ignoreCase = true) || path.startsWith("https://", ignoreCase = true) -> path
      else -> File(path).takeIf { it.exists() }
    }
  }
}
