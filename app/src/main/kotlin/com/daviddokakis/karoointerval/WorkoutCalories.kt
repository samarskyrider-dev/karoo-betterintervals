package com.daviddokakis.karoointerval

/**
 * The workout's own calories for the ⓘ view and the done screen: what the ride's calories (the
 * Karoo's, worked out from power) go up by while the workout runs, added up reading by reading.
 *
 * Not "the ride's calories now minus at START": a workout that starts with the ride starts before
 * the Karoo has sent any calories, so there was nothing to subtract and the difference stayed 0
 * for the whole workout. Adding the rises also leaves out riding before START and paused time, and
 * a new ride starting its count again from 0 takes nothing away.
 */
class WorkoutCalories {
    /** The ride's calories at the last reading. */
    private var last: Int? = null

    /** kcal so far; null until the Karoo has sent any. */
    var value: Int? = null
        private set

    /** The ride's calories now ([kcal]; null while the Karoo has none); [running]: the workout counts them. */
    fun add(kcal: Int?, running: Boolean) {
        if (kcal == null) return
        val prev = last
        last = kcal
        val sofar = value ?: 0
        value = if (running && prev != null && kcal > prev) sofar + (kcal - prev) else sofar
    }

    /** A new workout (or a restart): from 0, or nothing while the Karoo has sent no calories. */
    fun reset() {
        value = if (last != null) 0 else null
    }
}
