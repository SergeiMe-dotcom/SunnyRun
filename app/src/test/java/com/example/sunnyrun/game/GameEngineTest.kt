package com.example.sunnyrun.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

    @Test
    fun laneSwipesClampToThreeLanes() {
        val engine = GameEngine()
        engine.startNewRun()
        assertEquals(0, engine.targetLane)

        engine.swipeLeft()
        assertEquals(-1, engine.targetLane)
        engine.swipeLeft()
        assertEquals(-1, engine.targetLane)

        engine.swipeRight()
        assertEquals(0, engine.targetLane)
        engine.swipeRight()
        assertEquals(1, engine.targetLane)
        engine.swipeRight()
        assertEquals(1, engine.targetLane)
    }

    @Test
    fun jumpArcAndFastFallSlideWorkCleanly() {
        val engine = GameEngine()
        engine.startNewRun()

        engine.swipeUp()
        assertTrue(engine.verticalVelocity > 0f)

        // Advance mid-air
        repeat(6) { engine.update(0.03f) }
        assertTrue("Runner should rise above low fence height", engine.runnerY > 1.2f)

        // Fast-fall swipe down triggers immediate descent and slide upon landing
        engine.swipeDown()
        repeat(20) { engine.update(0.03f) }
        assertTrue(engine.isGrounded)
        assertTrue("Fast-fall should transition into slide on touchdown", engine.isSliding)
    }

    @Test
    fun speedIncreasesGraduallyAndPauseFreezesSimulation() {
        val engine = GameEngine()
        engine.startNewRun()
        engine.obstacles.clear()

        val initialSpeed = engine.forwardSpeed
        repeat(120) { engine.update(0.04f) }
        assertTrue("Speed should ramp up with distance", engine.forwardSpeed > initialSpeed)
        assertTrue("Score should grow with distance", engine.currentScore > 0)

        val distBeforePause = engine.runDistance
        engine.pauseGame()
        assertEquals(GamePhase.PAUSED, engine.phase)
        repeat(20) { engine.update(0.04f) }
        assertEquals(distBeforePause, engine.runDistance, 0.0001f)

        engine.resumeGame()
        assertEquals(GamePhase.RUNNING, engine.phase)
        engine.update(0.04f)
        assertTrue(engine.runDistance > distBeforePause)
    }

    @Test
    fun shieldAbsorbsCollisionAndKeepsRunAlive() {
        val engine = GameEngine()
        engine.startNewRun()
        engine.obstacles.clear()
        engine.powerUps.clear()

        // Place shield directly ahead and collect it
        engine.powerUps.add(PowerUpEntity(lane = 0, trackDist = 0.5f, type = PowerUpType.SHIELD))
        engine.update(0.03f)
        assertTrue("Shield should be active after pickup", engine.hasShield)

        // Place boulder right ahead; shield should absorb impact instead of crashing
        engine.obstacles.add(ObstacleEntity(lane = 0, trackDist = engine.runDistance + 0.4f, type = ObstacleType.TALL_BOULDER))
        engine.update(0.03f)

        assertFalse("Shield should be consumed on collision", engine.hasShield)
        assertEquals("Runner should remain running after shield save", GamePhase.RUNNING, engine.phase)
    }

    @Test
    fun slidingClearsOverheadGateWithoutCrashing() {
        val engine = GameEngine()
        engine.startNewRun()
        engine.obstacles.clear()

        engine.swipeDown()
        assertTrue(engine.isSliding)

        // Place overhead gate immediately ahead and run through while sliding
        engine.obstacles.add(ObstacleEntity(lane = 0, trackDist = 1.2f, type = ObstacleType.OVERHEAD_GATE))
        repeat(10) { engine.update(0.03f) }

        assertEquals(GamePhase.RUNNING, engine.phase)
    }
}
