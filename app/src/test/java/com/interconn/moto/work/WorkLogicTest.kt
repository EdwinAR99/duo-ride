package com.interconn.moto.work

import com.interconn.moto.work.ModeRules.ShareBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WorkLogicTest {
    @get:Rule val folder = TemporaryFolder()

    private val work = WorkConfig(WorkRole.WORK, WorkKey.generate())
    private val bike = WorkConfig(WorkRole.BIKE, WorkKey.generate())

    // ---- un solo modo activo

    @Test
    fun intercomOnlyWaitsForAnActiveBikePhone() {
        assertTrue(ModeRules.canStartIntercom(WorkConfig()))
        assertTrue(ModeRules.canStartIntercom(work))
        assertTrue(ModeRules.canStartIntercom(bike))
        assertFalse(ModeRules.canStartIntercom(bike.copy(active = true)))
    }

    @Test
    fun receivingNeedsALinkedBikePhoneWithoutIntercom() {
        assertTrue(ModeRules.canReceive(bike, intercomActive = false))
        assertFalse(ModeRules.canReceive(bike, intercomActive = true))
        assertFalse(ModeRules.canReceive(work, intercomActive = false))
        assertFalse(ModeRules.canReceive(WorkConfig(WorkRole.BIKE), intercomActive = false))
    }

    @Test
    fun sharingExplainsWhatIsMissing() {
        assertNull(ModeRules.shareBlock(work, intercomActive = false))
        assertEquals(ShareBlock.INTERCOM_ACTIVE, ModeRules.shareBlock(work, intercomActive = true))
        assertEquals(ShareBlock.NOT_LINKED, ModeRules.shareBlock(WorkConfig(), intercomActive = false))
        assertEquals(ShareBlock.IS_BIKE, ModeRules.shareBlock(bike, intercomActive = false))
    }

    // ---- enlaces

    @Test
    fun linksEncodeTheAddress() {
        val address = " Cra 15 # 93-60 Bogotá & más "
        val q = "Cra%2015%20%23%2093-60%20Bogot%C3%A1%20%26%20m%C3%A1s"
        assertEquals("https://waze.com/ul?q=$q&navigate=yes", NavApp.WAZE.link(address))
        assertEquals("https://www.google.com/maps/dir/?api=1&destination=$q&dir_action=navigate", NavApp.MAPS.link(address))
    }

    // ---- capturas

    private var clock = 1_000L
    private fun captures(dir: File = folder.root) = Captures(dir) { clock }

    @Test
    fun keepsTheTenMostRecent() {
        val c = captures()
        repeat(13) { clock += 10; c.add(byteArrayOf(it.toByte())); c.setLines(clock, listOf("$it")) }
        assertEquals(10, c.list.value.size)
        assertEquals(listOf("12"), c.list.value.first().lines)
        assertEquals(20, folder.root.listFiles()!!.size)
    }

    @Test
    fun idsGrowEvenIfTheClockGoesBack() {
        val c = captures()
        val first = c.add(byteArrayOf(1))
        clock = 5
        assertTrue(c.add(byteArrayOf(2)).id > first.id)
    }

    @Test
    fun survivesARestartUntilTurnedOff() {
        val c = captures()
        val id = c.add(byteArrayOf(1)).id
        c.setLines(id, listOf("Cra 15 # 93-60"))
        c.setAddress(id, "Cra 15 # 93-61")
        val reopened = captures()
        assertEquals(c.list.value, reopened.list.value)

        reopened.clearIfOff(bike.copy(active = true))
        assertEquals(1, reopened.list.value.size)
        reopened.clearIfOff(bike)
        assertTrue(reopened.list.value.isEmpty())
        assertEquals(0, folder.root.listFiles()!!.size)
    }

    @Test
    fun readingThatEndsAfterClearingLeavesNothing() {
        val c = captures()
        val id = c.add(byteArrayOf(1)).id
        c.clear()
        c.setLines(id, listOf("Cra 15 # 93-60"))
        assertEquals(0, folder.root.listFiles()!!.size)
    }

    @Test
    fun interruptedReadingAllowsTypingTheAddress() {
        captures().add(byteArrayOf(1))
        assertEquals(emptyList<String>(), captures().list.value.single().lines)
    }

    @Test
    fun suggestsOnlyWhenThereIsNoDoubt() {
        fun capture(vararg lines: String) = Capture(1, File("x"), lines.toList())
        assertEquals("Cra 15 # 93-60", capture("Pedido", "Cra 15 # 93-60").suggested)
        val two = capture("Cra 15 # 93-60", "Calle 72 # 10-34")
        assertNull(two.suggested)
        assertEquals(2, two.choices.size)
        val none = capture("52", "Edificio Central", "4.5G", "Torre 2")
        assertNull(none.suggested)
        assertEquals(listOf("Edificio Central", "Torre 2"), none.choices)
    }
}
