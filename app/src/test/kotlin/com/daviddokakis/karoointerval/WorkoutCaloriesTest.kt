package com.daviddokakis.karoointerval

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutCaloriesTest {
    @Test fun aWorkoutThatStartsWithTheRideCountsItsCalories() {
        // 5 Dec: START with the ride, before the Karoo had any calories: the ⓘ view showed 0 all ride
        val c = WorkoutCalories()
        c.reset()
        assertNull(c.value)
        c.add(0, running = true)
        assertEquals(0, c.value)
        c.add(5, running = true)
        c.add(12, running = true)
        assertEquals(12, c.value)
    }

    @Test fun startedMidRideOnlyWhatComesAfter() {
        val c = WorkoutCalories()
        c.add(150, running = false) // riding before START
        c.add(160, running = false)
        c.reset()
        assertEquals(0, c.value)
        c.add(170, running = true)
        c.add(185, running = true)
        assertEquals(25, c.value)
    }

    @Test fun pausedTimeDoesNotCount() {
        val c = WorkoutCalories()
        c.add(10, running = true)
        c.add(20, running = true)
        c.add(30, running = false)
        c.add(35, running = true)
        assertEquals(15, c.value)
    }

    @Test fun aNewRideStartingFromZeroTakesNothingAway() {
        val c = WorkoutCalories()
        c.add(400, running = true)
        c.add(410, running = true)
        c.add(0, running = true)
        c.add(6, running = true)
        assertEquals(16, c.value)
    }

    @Test fun noCaloriesFromTheKarooStaysEmpty() {
        val c = WorkoutCalories()
        c.add(null, running = true)
        c.reset()
        assertNull(c.value)
    }
}
