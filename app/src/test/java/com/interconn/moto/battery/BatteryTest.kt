package com.interconn.moto.battery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryTest {
    @Test
    fun invalidLevelsAreUnknown() {
        assertNull(BatteryLevels.valid(-1))
        assertNull(BatteryLevels.valid(-100))
        assertNull(BatteryLevels.valid(101))
        assertNull(BatteryLevels.valid(null))
        assertEquals(0, BatteryLevels.valid(0))
        assertEquals(100, BatteryLevels.valid(100))
        assertEquals(50, BatteryLevels.fromScale(100, 200))
        assertNull(BatteryLevels.fromScale(-1, 100))
        assertNull(BatteryLevels.fromScale(5, 0))
    }

    @Test
    fun alertsOnceAt15AndRearmsAbove20() {
        val a = BatteryAlert()
        assertFalse(a.update(16))
        assertTrue(a.update(15))
        assertFalse(a.update(14))
        assertFalse(a.update(20))
        assertFalse(a.update(15))
        assertFalse(a.update(21))
        assertTrue(a.update(15))
    }

    @Test
    fun unknownLevelDoesNotRearm() {
        val a = BatteryAlert()
        assertTrue(a.update(10))
        assertFalse(a.update(null))
        assertFalse(a.update(10))
    }
}
