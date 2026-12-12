package dev.thecabin.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CabinGameTest {

    private fun CabinGame.press(vararg indices: Int) = apply { indices.forEach { act(it) } }

    private fun CabinGame.solveHearth() = press(0, 1, 2, 3, 4)
    private fun CabinGame.solveRadio() = press(1, 1, 1, 1, 1, 1, 3, 3, 3, 3, 4)
    private fun CabinGame.solveBeacon() = press(0, 1, 2, 4)

    @Test
    fun fullWalkthroughReachesEnding() {
        val game = CabinGame()
        assertEquals(0, game.stage)
        game.solveHearth()
        assertEquals(1, game.stage)
        game.solveRadio()
        assertEquals(2, game.stage)
        game.solveBeacon()
        assertEquals(3, game.stage)
        assertEquals(listOf("Begin again"), game.actions)
        assertTrue(game.readout.contains("20 moves"))
    }

    @Test
    fun hearthRejectsWrongOrderAndClosedDamper() {
        val wrongOrder = CabinGame().press(1, 0, 2, 3, 4)
        assertEquals(0, wrongOrder.stage)
        assertTrue(wrongOrder.readout.startsWith("Grate: empty"))

        val noLog = CabinGame().press(0, 1, 3, 4)
        assertEquals(0, noLog.stage)

        val closedDamper = CabinGame().press(0, 1, 2, 4)
        assertEquals(0, closedDamper.stage)
        assertTrue(closedDamper.narrative.contains("smoke"))

        // Damper can be opened before laying fuel; retry after failure succeeds.
        closedDamper.press(3, 0, 1, 2, 4)
        assertEquals(1, closedDamper.stage)
    }

    @Test
    fun radioOnlyAnswersOnDeducedFrequencyAndClampsDial() {
        val game = CabinGame().solveHearth()
        game.press(4)
        assertEquals(1, game.stage)
        repeat(40) { game.act(0) }
        assertTrue(game.readout.startsWith("6.00 MHz"))
        repeat(40) { game.act(1) }
        assertTrue(game.readout.startsWith("8.00 MHz"))
        repeat(9) { game.act(0) }
        game.press(2, 2, 2, 2, 2, 2)
        assertTrue(game.readout.startsWith("7.04 MHz"))
        assertFalse(game.readout.contains("▮▮▮▮▮"))
        repeat(10) { game.act(3) }
        assertTrue(game.readout.startsWith("7.14 MHz ") && game.readout.contains("▮▮▮▮▮"))
        game.act(4)
        assertEquals(2, game.stage)
    }

    @Test
    fun beaconLinkageHasUniqueSolutionAndLampNeedsAllOpen() {
        val solutions = (0 until 16).filter { mask ->
            val game = CabinGame().solveHearth().solveRadio()
            (0..3).filter { mask shr it and 1 == 1 }.forEach { game.act(it) }
            game.act(4)
            game.stage == 3
        }
        assertEquals(listOf(0b0111), solutions)

        val game = CabinGame().solveHearth().solveRadio().press(3, 4)
        assertEquals(2, game.stage)
        game.press(5)
        assertEquals("Shutters: [open]  [shut]  [open]  [shut]", game.readout)
    }

    @Test
    fun outOfRangeActionsAreIgnored() {
        val game = CabinGame()
        val before = game.save()
        game.act(-1)
        game.act(game.actions.size)
        assertEquals(before, game.save())
    }

    @Test
    fun saveAndRestoreRoundTripsMidPuzzleState() {
        val hearth = CabinGame().press(0, 1, 3)
        assertEquals(hearth.save(), CabinGame.restore(hearth.save()).save())
        assertEquals(1, CabinGame.restore(hearth.save()).press(2, 4).stage)

        val radio = CabinGame().solveHearth().press(1, 1, 3)
        val restoredRadio = CabinGame.restore(radio.save())
        assertEquals(radio.readout, restoredRadio.readout)

        val beacon = CabinGame().solveHearth().solveRadio().press(0)
        val restoredBeacon = CabinGame.restore(beacon.save())
        assertEquals(beacon.readout, restoredBeacon.readout)
        assertEquals(3, restoredBeacon.press(1, 2, 4).stage)

        val ending = CabinGame.restore(CabinGame().solveHearth().solveRadio().solveBeacon().save())
        assertEquals(3, ending.stage)
        ending.act(0)
        assertEquals(CabinGame().save(), ending.save())
    }

    @Test
    fun restoreFallsBackToNewGameOnBadInput() {
        val fresh = CabinGame().save()
        val bad = listOf(
            null, "", "garbage", "thecabin/v2;stage=1",
            fresh.replace("stage=0", "stage=7"),
            fresh.replace("grate=", "grate=BB"),
            fresh.replace("freq=650", "freq=abc"),
            fresh.replace("shutters=1010", "shutters=10"),
            fresh.replace("moves=0", "moves=-3"),
            fresh.replace(";damper=0", ""),
            "$fresh;stage=2",
        )
        bad.forEach { assertEquals("input: $it", fresh, CabinGame.restore(it).save()) }
    }
}
