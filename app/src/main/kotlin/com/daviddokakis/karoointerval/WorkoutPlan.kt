package com.daviddokakis.karoointerval

import kotlin.math.roundToInt

/**
 * One step of the workout.
 * - [ramp] true: target moves from [startWatts] to [endWatts] over the step.
 * - otherwise a single target ([startWatts] == [endWatts]).
 * [rangeLow]..[rangeHigh] is the "in range" band for a non-ramp step (intervals.icu sends one
 * for every target); [isRange] marks steps that were *written* as a range, e.g. 80–85%.
 *
 * [hr]: the step has a heart-rate target instead of a power target. Then the "watts" fields hold
 * beats per minute, and the screen runs the step on heart rate.
 * [pctUnit]: a heart-rate step written as a percentage, "%hr" (of max HR, "85% HR") or "%lthr"
 * ("95% LTHR"), with the written numbers: [pctLow]..[pctHigh] for a range or a ramp, else both
 * the same. Shown as written when the Target tile is tapped to %.
 * [free]: a freeride step (intervals.icu "freeride", ERG off): no target. Indoors the trainer rides
 * a flat road for it and the rider sprints on the gears; the "watts" fields are 0.
 * [mode]: the step's own way to ride the trainer instead of ERG, from a tag in its text ("#ROAD 4#",
 * "#RES 30#", see [StepMode]); null: ERG for a power step, Settings › Freeride steps for a free one.
 * [cues]: the coach's words for the step (intervals.icu step text, "- Hold steady 20m 90%"), each
 * from its second into the step: the step's own text from 0 s, timed prompts later. A step in a
 * repeat without its own text gets the block's ("Main set 1/2"). Shown on the workout screen.
 */
data class PlanStep(
    val durationSec: Int,
    val startWatts: Int,
    val endWatts: Int,
    val ramp: Boolean = false,
    val rangeLow: Int? = null,
    val rangeHigh: Int? = null,
    val isRange: Boolean = false,
    val hr: Boolean = false,
    val pctUnit: String? = null,
    val pctLow: Int? = null,
    val pctHigh: Int? = null,
    val free: Boolean = false,
    val mode: StepMode? = null,
    /** The step's cadence target in rpm (intervals.icu "90rpm" or "85-95rpm"): one number has both ends the same. */
    val cadLow: Int? = null,
    val cadHigh: Int? = null,
    val cues: List<Cue> = emptyList(),
) {
    /** The coach's words in force [elapsedSec] into the step: the last cue that has started and not ended. */
    fun cueAt(elapsedSec: Int): String? = cues.lastOrNull { it.atSec <= elapsedSec && (it.endSec == null || elapsedSec < it.endSec) }?.text

    /** The step's first words, for NEXT UP and FIRST UP. */
    val cue: String? get() = cues.firstOrNull()?.text
    val avgWatts: Int get() = (startWatts + endWatts) / 2

    /**
     * The cadence that counts as on target: a written range as it is, one number ±[tolerance] rpm
     * (Settings › Cadence, [CADENCE_TOLERANCE] at first). Null without a cadence target.
     */
    fun cadenceRange(tolerance: Int = CADENCE_TOLERANCE): IntRange? {
        val lo = cadLow ?: cadHigh ?: return null
        val hi = cadHigh ?: lo
        return if (lo == hi) (lo - tolerance)..(hi + tolerance) else minOf(lo, hi)..maxOf(lo, hi)
    }
    val isRamp: Boolean get() = ramp && startWatts != endWatts

    /** Target at [elapsedSec] into the step. */
    fun targetAt(elapsedSec: Int): Int = if (isRamp && durationSec > 0) {
        val f = elapsedSec.coerceIn(0, durationSec).toDouble() / durationSec
        (startWatts + (endWatts - startWatts) * f).roundToInt()
    } else {
        avgWatts
    }

    /**
     * Acceptable range at [elapsedSec]. A range the workout writes ([isRange], or any heart-rate range)
     * is the band as it is. One power number (or a ramp's target now) gets ±[POWER_TOLERANCE]: power
     * swings a lot on the road, and a tight band reads as always over or under (rides 2026-11-10).
     * The ±2.5 % intervals.icu sends with a single number is ignored for that reason. Heart rate
     * without a range: ±[HR_TOLERANCE].
     */
    fun rangeAt(elapsedSec: Int): IntRange {
        val written = !isRamp && rangeLow != null && rangeHigh != null && (hr || isRange)
        if (written) return minOf(rangeLow!!, rangeHigh!!)..maxOf(rangeLow, rangeHigh)
        val t = targetAt(elapsedSec)
        val tol = if (hr) maxOf(2, (t * HR_TOLERANCE).roundToInt()) else maxOf(5, (t * POWER_TOLERANCE).roundToInt())
        return (t - tol)..(t + tol)
    }

    /** The step with its power targets at [pct] % (heart-rate targets stay as written). */
    fun scaled(pct: Int): PlanStep {
        if (hr || pct == 100) return this
        fun s(v: Int) = (v * pct / 100.0).roundToInt()
        return copy(startWatts = s(startWatts), endWatts = s(endWatts), rangeLow = rangeLow?.let(::s), rangeHigh = rangeHigh?.let(::s))
    }

    companion object {
        /** Same idea as intervals.icu's default power range for outdoor workouts. */
        const val POWER_TOLERANCE = 0.12
        const val HR_TOLERANCE = 0.03
        /** One cadence number: on target within this many rpm either side. */
        const val CADENCE_TOLERANCE = 4
    }
}

/**
 * How a step rides the trainer instead of ERG, written as a tag in the step's text on intervals.icu
 * (intervals.icu itself has no slope or resistance targets): `- Sprint! #RES 30# 12s freeride`.
 * Works on any step: on a power step the trainer follows the tag and the watts stay on the screen
 * as a guide. The app switches by itself, so the rider never changes modes mid-workout.
 */
sealed interface StepMode {
    /** `#ROAD#`, `#ROAD 4#`: a road at [gradePct] % (FE-C page 51), ridden on the gears. */
    data class Road(val gradePct: Float = 0f) : StepMode {
        /** "4", "2.5", "-2". */
        val gradeText: String get() = if (gradePct == gradePct.roundToInt().toFloat()) gradePct.roundToInt().toString() else "%.1f".format(java.util.Locale.US, gradePct)
    }
    /** `#RES 30#`: a fixed brake at [pct] % of the trainer's range (FE-C page 48). */
    data class Resist(val pct: Int) : StepMode

    /** For the ERG mark on the workout screen, in its place: "ROAD", "ROAD 4%", "RES 30%". */
    val mark: String get() = when (this) {
        is Road -> if (gradePct == 0f) "ROAD" else "ROAD ${gradeText}%"
        is Resist -> "RES $pct%"
    }

    companion object {
        /**
         * `#ROAD#`, `#ROAD 4#`, `#ROAD -2.5#`, `#RES 30#`, in any case, with or without a % sign
         * (best without: a "%" in the text can read as a power target to intervals.icu and others).
         * `#RES#` without a level is no tag and stays in the words, so a typo shows.
         */
        val TAG = Regex("""#\s*(?:ROAD(?:\s*([-+]?\d{1,2}(?:[.,]\d+)?)\s*%?)?|RES\s*(\d{1,3})\s*%?)\s*#""", RegexOption.IGNORE_CASE)
        /** Slopes outside this are a typo, not a workout: clamped. */
        val GRADE = -10f..25f

        /** The first tag in [text], or null. */
        fun parse(text: String?): StepMode? {
            val m = TAG.find(text ?: return null) ?: return null
            val res = m.groupValues[2]
            if (res.isNotEmpty()) return Resist(res.toInt().coerceIn(0, 100))
            val g = m.groupValues[1].replace(',', '.').toFloatOrNull() ?: 0f
            return Road(g.coerceIn(GRADE.start, GRADE.endInclusive))
        }

        /** [text] without its tags, for the screen. */
        fun strip(text: String): String = TAG.replace(text, " ").replace(Regex("""\s{2,}"""), " ").trim()
    }
}

/** Words for the rider from [atSec] seconds into the step, until [endSec] if the coach gave a length. */
data class Cue(val atSec: Int, val text: String, val endSec: Int? = null)

/**
 * A workout loaded from intervals.icu, run by this app (not by Karoo's workout player).
 * [lthr]: the athlete's lactate threshold heart rate from the workout, for "% LTHR".
 * [scalePct]: Workouts › Scale workout (100 = as planned); the steps are already scaled.
 */
data class WorkoutPlan(
    val id: String,
    val name: String,
    val steps: List<PlanStep>,
    val ftp: Int?,
    val lthr: Int? = null,
    val scalePct: Int = 100,
    /** The workout's repeat blocks ("Set 1 13x"), as the plan runs them: [stepSets]. */
    val sets: List<StepSet> = emptyList(),
) {
    val totalSec: Int = steps.sumOf { it.durationSec }

    /** The repeat block plan step [index] is in, if any. */
    fun setOf(index: Int): StepSet? = sets.firstOrNull { index in it }
    fun startSecOf(index: Int): Int = steps.take(index).sumOf { it.durationSec }
    val maxWatts: Int = steps.filter { !it.hr && !it.free }.maxOfOrNull { maxOf(it.startWatts, it.endWatts) } ?: 0

    /** Every step has a heart-rate target (no power targets at all). */
    val hrOnly: Boolean get() = steps.isNotEmpty() && steps.all { it.hr }

    /** This workout with every power target at [pct] % of the plan. Call it on the plan as loaded (100 %). */
    fun scaled(pct: Int): WorkoutPlan = if (pct == scalePct) this else copy(steps = steps.map { it.scaled(pct) }, scalePct = pct)
}
