package com.interconn.moto.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpaceCheckTest {
    private val needed = 106L

    @Test
    fun plentyOfSpace() {
        assertTrue(SpaceCheck.of(needed, usable = 14_000, allocatable = 15_000).enough)
    }

    @Test
    fun cacheThatAndroidCanDeleteCounts() {
        val space = SpaceCheck.of(needed, usable = 20, allocatable = 2_000)
        assertTrue(space.enough)
        assertEquals(2_000L, space.available)
    }

    @Test
    fun notEnoughEvenWithoutCache() {
        val space = SpaceCheck.of(needed, usable = 20, allocatable = 60)
        assertFalse(space.enough)
        assertEquals(60L, space.available)
    }

    @Test
    fun unknownSpaceDoesNotBlock() {
        // Cero es también lo que devuelve Android cuando no puede leer la carpeta.
        val space = SpaceCheck.of(needed, usable = 0, allocatable = null)
        assertTrue(space.enough)
        assertNull(space.available)
        assertEquals(500L, SpaceCheck.of(needed, usable = 500, allocatable = null).available)
    }

    @Test
    fun spaceIsOnlyBlamedWhenItIsShort() {
        assertEquals(UpdateError.DOWNLOAD, SpaceCheck(needed, 14_000).errorOr(UpdateError.DOWNLOAD))
        assertEquals(UpdateError.NO_SPACE, SpaceCheck(needed, 60).errorOr(UpdateError.DOWNLOAD))
        assertEquals(UpdateError.NO_SPACE, SpaceCheck(needed, null).errorOr(UpdateError.DOWNLOAD))
    }

    @Test
    fun missingFolderIsNotLackOfSpace() {
        assertEquals(UpdateError.DOWNLOAD, SpaceCheck.blocks(null))
        assertEquals(UpdateError.NO_SPACE, SpaceCheck.blocks(SpaceCheck(needed, 60)))
        assertNull(SpaceCheck.blocks(SpaceCheck(needed, 14_000)))
        assertNull(SpaceCheck.blocks(SpaceCheck(needed, null)))
    }

    @Test
    fun linksStayInTheProject() {
        assertEquals("https://github.com/EdwinAR99/duo-ride", ReleaseInfo.PROJECT_URL)
        assertEquals("https://github.com/EdwinAR99/duo-ride/releases/latest", ReleaseInfo.LATEST_PAGE)
    }
}
