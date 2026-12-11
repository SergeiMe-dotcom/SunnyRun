package com.example.sunnyrun.game

import com.example.sunnyrun.gl.ProceduralMeshLibrary
import com.example.sunnyrun.gl.RgbColor
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pure Kotlin 3D endless runner simulation engine for Sunny Run.
 * Decoupled from OpenGL calls so gameplay physics, swipe buffering, spawning fairness,
 * power-ups, and collisions remain crisp, deterministic, and unit-testable.
 */
class GameEngine(
    private val onSound: (SoundEffect, Float) -> Unit = { _, _ -> },
    private val onSnapshot: (GameSnapshot) -> Unit = {},
    private val onRunFinished: (score: Int, distanceMeters: Int, coins: Int) -> Unit = { _, _, _ -> }
) {
    // Public read-only simulation fields for the OpenGL renderer
    var phase: GamePhase = GamePhase.TITLE
        private set

    var runDistance: Float = 0f
        private set
    var forwardSpeed: Float = TITLE_SPEED
        private set
    var worldTime: Float = 0f
        private set

    // Runner kinematics
    var targetLane: Int = 0
        private set
    var runnerX: Float = 0f
        private set
    var runnerY: Float = 0f
        private set
    var verticalVelocity: Float = 0f
        private set
    var leanAngleDeg: Float = 0f
        private set
    var stridePhase: Float = 0f
        private set
    var slideTimer: Float = 0f
        private set
    var crashTimer: Float = 0f
        private set
    var invulnTimer: Float = 0f
        private set

    // Power-up state
    var hasShield: Boolean = false
        private set
    var magnetTimer: Float = 0f
        private set
    var multiplierTimer: Float = 0f
        private set

    // Camera state
    var camX: Float = 0f
        private set
    var camY: Float = BASE_CAM_Y
        private set
    var camZ: Float = BASE_CAM_Z
        private set
    var shakeOffsetX: Float = 0f
        private set
    var shakeOffsetY: Float = 0f
        private set

    // Score state
    var scoreFloat: Float = 0f
        private set
    var runCoins: Int = 0
        private set

    // World collections read directly by SunnyRenderer on the GL thread
    val segments: MutableList<TrackSegment> = mutableListOf()
    val obstacles: MutableList<ObstacleEntity> = mutableListOf()
    val coins: MutableList<CoinEntity> = mutableListOf()
    val powerUps: MutableList<PowerUpEntity> = mutableListOf()
    val clouds: MutableList<CloudEntity> = mutableListOf()
    val particles: MutableList<ParticleEntity> = mutableListOf()

    private val rng = Random(System.currentTimeMillis())

    // Input buffering & combo state
    private var bufferedJumpTimer: Float = 0f
    private var fastFallPendingSlide: Boolean = false
    private var shakeTrauma: Float = 0f
    private var nextSpawnDist: Float = FIRST_OBSTACLE_DIST
    private var nextChunkIndex: Int = 0
    private var chunksSinceRiver: Int = 0
    private var coinComboCount: Int = 0
    private var coinComboResetTimer: Float = 0f

    // Snapshot throttling
    private var snapshotTimer: Float = 0f
    private var latestBanner: BannerEvent? = null
    private var bannerSeq: Int = 0

    init {
        initClouds()
        resetWorldForTitle()
    }

    val isSliding: Boolean
        get() = slideTimer > 0f && runnerY <= 0.05f

    val isGrounded: Boolean
        get() = runnerY <= 0.001f

    val currentScore: Int
        get() = scoreFloat.toInt()

    val currentDistanceMeters: Int
        get() = runDistance.toInt()

    fun startNewRun() {
        phase = GamePhase.RUNNING
        runDistance = 0f
        forwardSpeed = BASE_RUN_SPEED
        targetLane = 0
        runnerX = 0f
        runnerY = 0f
        verticalVelocity = 0f
        leanAngleDeg = 0f
        slideTimer = 0f
        crashTimer = 0f
        invulnTimer = 0f
        bufferedJumpTimer = 0f
        fastFallPendingSlide = false
        shakeTrauma = 0f
        shakeOffsetX = 0f
        shakeOffsetY = 0f

        hasShield = false
        magnetTimer = 0f
        multiplierTimer = 0f

        scoreFloat = 0f
        runCoins = 0
        coinComboCount = 0
        coinComboResetTimer = 0f
        latestBanner = null

        obstacles.clear()
        coins.clear()
        powerUps.clear()
        particles.clear()
        rebuildInitialTrack()

        nextSpawnDist = FIRST_OBSTACLE_DIST
        // Pre-populate upcoming obstacles and coins along the horizon
        ensureUpcomingSpawns()

        onSound(SoundEffect.BUTTON, 1f)
        publishSnapshot(force = true)
    }

    fun returnToTitle() {
        resetWorldForTitle()
        onSound(SoundEffect.BUTTON, 1f)
        publishSnapshot(force = true)
    }

    fun pauseGame() {
        if (phase == GamePhase.RUNNING) {
            phase = GamePhase.PAUSED
            publishSnapshot(force = true)
        }
    }

    fun resumeGame() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.RUNNING
            onSound(SoundEffect.BUTTON, 1f)
            publishSnapshot(force = true)
        }
    }

    fun swipeLeft() {
        if (phase != GamePhase.RUNNING) return
        if (targetLane > -1) {
            targetLane -= 1
            onSound(SoundEffect.LANE_SWIPE, 1.0f)
        }
    }

    fun swipeRight() {
        if (phase != GamePhase.RUNNING) return
        if (targetLane < 1) {
            targetLane += 1
            onSound(SoundEffect.LANE_SWIPE, 1.04f)
        }
    }

    fun swipeUp() {
        if (phase != GamePhase.RUNNING) return
        if (isGrounded) {
            performJump()
        } else {
            // Buffer jump slightly before landing for responsive chaining
            bufferedJumpTimer = 0.16f
        }
    }

    fun swipeDown() {
        if (phase != GamePhase.RUNNING) return
        if (isGrounded) {
            performSlide()
        } else {
            // Fast-fall dive from mid-air directly into a crisp slide on landing
            verticalVelocity = min(verticalVelocity, FAST_FALL_VELOCITY)
            fastFallPendingSlide = true
            onSound(SoundEffect.SLIDE, 1.15f)
        }
    }

    private fun performJump() {
        slideTimer = 0f
        fastFallPendingSlide = false
        bufferedJumpTimer = 0f
        verticalVelocity = JUMP_VELOCITY
        spawnDustBurst(runnerX, 0.08f, 0f, count = 6)
        onSound(SoundEffect.JUMP, 1f)
    }

    private fun performSlide() {
        slideTimer = SLIDE_DURATION
        fastFallPendingSlide = false
        spawnDustBurst(runnerX, 0.08f, 0f, count = 5)
        onSound(SoundEffect.SLIDE, 1f)
    }

    fun update(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        if (dt <= 0f || phase == GamePhase.PAUSED) return

        worldTime += dt
        updateClouds(dt)
        updateParticles(dt)
        updateCameraShake(dt)

        when (phase) {
            GamePhase.TITLE -> updateTitleMode(dt)
            GamePhase.RUNNING -> updateRunningMode(dt)
            GamePhase.CRASHING -> updateCrashingMode(dt)
            GamePhase.GAME_OVER -> updateCameraSmooth(dt)
            GamePhase.PAUSED -> Unit
        }
    }

    private fun updateTitleMode(dt: Float) {
        forwardSpeed = TITLE_SPEED
        runDistance += forwardSpeed * dt
        stridePhase += dt * forwardSpeed * 0.62f
        runnerX += (0f - runnerX) * min(1f, dt * 6f)
        runnerY = 0f
        leanAngleDeg = 0f
        recycleTrackSegments()
        updateCameraSmooth(dt)
    }

    private fun updateRunningMode(dt: Float) {
        // Gradually ramp up running speed over distance
        val targetSpeed = min(MAX_RUN_SPEED, BASE_RUN_SPEED + runDistance * SPEED_RAMP_PER_METER)
        forwardSpeed += (targetSpeed - forwardSpeed) * min(1f, dt * 3f)

        val deltaDist = forwardSpeed * dt
        runDistance += deltaDist

        // Score increments with distance (doubled when 2x Multiplier is active)
        val scoreFactor = if (multiplierTimer > 0f) 2f else 1f
        scoreFloat += deltaDist * SCORE_PER_METER * scoreFactor

        // Timers
        if (invulnTimer > 0f) invulnTimer = max(0f, invulnTimer - dt)
        if (magnetTimer > 0f) magnetTimer = max(0f, magnetTimer - dt)
        if (multiplierTimer > 0f) multiplierTimer = max(0f, multiplierTimer - dt)
        if (bufferedJumpTimer > 0f) bufferedJumpTimer = max(0f, bufferedJumpTimer - dt)
        if (coinComboResetTimer > 0f) {
            coinComboResetTimer -= dt
            if (coinComboResetTimer <= 0f) coinComboCount = 0
        }

        // Lateral lane interpolation & banking lean
        val desiredX = targetLane * LANE_WIDTH
        val prevX = runnerX
        val lerpAlpha = 1f - kotlin.math.exp(-LANE_SWITCH_STIFFNESS * dt)
        runnerX += (desiredX - runnerX) * lerpAlpha
        val lateralVel = (runnerX - prevX) / max(dt, 0.001f)
        val targetLean = (-lateralVel * 1.45f).coerceIn(-20f, 20f)
        leanAngleDeg += (targetLean - leanAngleDeg) * min(1f, dt * 14f)

        // Vertical jump & gravity physics
        if (!isGrounded || verticalVelocity > 0f) {
            verticalVelocity += GRAVITY * dt
            runnerY += verticalVelocity * dt
            if (runnerY <= 0f) {
                runnerY = 0f
                verticalVelocity = 0f
                spawnDustBurst(runnerX, 0.08f, 0f, count = 5)
                if (fastFallPendingSlide) {
                    performSlide()
                } else if (bufferedJumpTimer > 0f) {
                    performJump()
                }
            }
        } else if (slideTimer > 0f) {
            slideTimer = max(0f, slideTimer - dt)
        }

        // Running stride cycle frequency scales with speed
        if (isGrounded && !isSliding) {
            stridePhase += dt * forwardSpeed * 0.64f
        } else if (!isGrounded) {
            stridePhase += dt * 2.5f
        }

        recycleTrackSegments()
        ensureUpcomingSpawns()
        updateAndCheckCollectibles(dt)
        checkObstacleCollisions()
        prunePassedEntities()
        updateCameraSmooth(dt)

        snapshotTimer += dt
        if (snapshotTimer >= 0.05f) {
            publishSnapshot(force = false)
        }
    }

    private fun updateCrashingMode(dt: Float) {
        crashTimer += dt
        forwardSpeed = max(0f, forwardSpeed - 38f * dt)
        runDistance += forwardSpeed * dt * 0.3f
        if (runnerY > 0f) {
            verticalVelocity += GRAVITY * dt
            runnerY = max(0f, runnerY + verticalVelocity * dt)
        }
        updateCameraSmooth(dt)

        if (crashTimer >= CRASH_DURATION) {
            phase = GamePhase.GAME_OVER
            val finalScore = currentScore
            val finalMeters = currentDistanceMeters
            val finalCoins = runCoins
            publishSnapshot(force = true)
            onRunFinished(finalScore, finalMeters, finalCoins)
        }
    }

    private fun updateCameraSmooth(dt: Float) {
        val targetCamX = if (phase == GamePhase.TITLE) 0.85f else runnerX * 0.58f
        val targetCamY = if (phase == GamePhase.TITLE) {
            3.35f + sin(worldTime * 0.9f) * 0.14f
        } else {
            BASE_CAM_Y + runnerY * 0.34f - (if (isSliding) 0.35f else 0f)
        }
        val targetCamZ = if (phase == GamePhase.TITLE) 6.3f else BASE_CAM_Z

        val follow = min(1f, dt * 7.5f)
        camX += (targetCamX - camX) * follow
        camY += (targetCamY - camY) * follow
        camZ += (targetCamZ - camZ) * follow
    }

    private fun updateCameraShake(dt: Float) {
        if (shakeTrauma > 0f) {
            shakeTrauma = max(0f, shakeTrauma - dt * 2.1f)
            val intensity = shakeTrauma * shakeTrauma * 0.55f
            shakeOffsetX = (rng.nextFloat() * 2f - 1f) * intensity
            shakeOffsetY = (rng.nextFloat() * 2f - 1f) * intensity
        } else {
            shakeOffsetX = 0f
            shakeOffsetY = 0f
        }
    }

    private fun resetWorldForTitle() {
        phase = GamePhase.TITLE
        runDistance = 0f
        forwardSpeed = TITLE_SPEED
        targetLane = 0
        runnerX = 0f
        runnerY = 0f
        verticalVelocity = 0f
        leanAngleDeg = 0f
        slideTimer = 0f
        crashTimer = 0f
        invulnTimer = 0f
        hasShield = false
        magnetTimer = 0f
        multiplierTimer = 0f
        scoreFloat = 0f
        runCoins = 0
        latestBanner = null
        obstacles.clear()
        coins.clear()
        powerUps.clear()
        particles.clear()
        rebuildInitialTrack()
    }

    private fun rebuildInitialTrack() {
        segments.clear()
        nextChunkIndex = 0
        chunksSinceRiver = 0
        val chunkLen = ProceduralMeshLibrary.CHUNK_LENGTH
        for (i in -1 until VISIBLE_CHUNKS) {
            val centerDist = i * chunkLen
            // Keep first 3 segments meadow so launch & bridge reveals look scenic
            val type = if (i >= 3 && i == 4) ChunkType.RIVER_BRIDGE else ChunkType.MEADOW
            if (type == ChunkType.RIVER_BRIDGE) chunksSinceRiver = 0 else chunksSinceRiver++
            segments.add(buildSegment(centerDist, type, nextChunkIndex++))
        }
    }

    private fun recycleTrackSegments() {
        val chunkLen = ProceduralMeshLibrary.CHUNK_LENGTH
        while (segments.isNotEmpty() && segments.first().centerDist < runDistance - chunkLen * 1.2f) {
            segments.removeAt(0)
            val lastCenter = segments.last().centerDist
            val newCenter = lastCenter + chunkLen
            val makeRiver = chunksSinceRiver >= 4 && (chunksSinceRiver >= 6 || rng.nextFloat() < 0.42f)
            val type = if (makeRiver) ChunkType.RIVER_BRIDGE else ChunkType.MEADOW
            if (makeRiver) chunksSinceRiver = 0 else chunksSinceRiver++
            segments.add(buildSegment(newCenter, type, nextChunkIndex++))
        }
    }

    private fun buildSegment(centerDist: Float, type: ChunkType, seedIndex: Int): TrackSegment {
        val seg = TrackSegment(centerDist = centerDist, type = type)
        val localRng = Random(seedIndex * 92821 + 1337)
        val halfLen = ProceduralMeshLibrary.CHUNK_LENGTH * 0.5f

        val hillTints = arrayOf(
            RgbColor(0.95f, 1.00f, 0.92f),
            RgbColor(0.86f, 0.96f, 0.85f),
            RgbColor(1.04f, 1.02f, 0.86f)
        )
        val treeTints = arrayOf(
            RgbColor(1.00f, 1.00f, 1.00f),
            RgbColor(0.92f, 1.04f, 0.90f),
            RgbColor(1.06f, 0.98f, 0.86f)
        )

        // Distant rolling countryside hills on both sides (skip directly inside the river cut)
        if (type == ChunkType.MEADOW) {
            for (side in listOf(-1f, 1f)) {
                val hillX = side * (25f + localRng.nextFloat() * 14f)
                val hillZ = (localRng.nextFloat() * 2f - 1f) * 7f
                val hillScale = 1.0f + localRng.nextFloat() * 0.85f
                seg.props.add(
                    ScenicProp(
                        kind = PropKind.HILL,
                        x = hillX,
                        y = 0.8f,
                        localZ = hillZ,
                        scale = hillScale,
                        yawDeg = localRng.nextFloat() * 360f,
                        tint = hillTints[localRng.nextInt(hillTints.size)]
                    )
                )
            }
        }

        // Roadside trees, rocks, and wildflower bushes
        val propSlots = if (type == ChunkType.MEADOW) 7 else 3
        for (i in 0 until propSlots) {
            for (side in listOf(-1f, 1f)) {
                val localZ = if (type == ChunkType.MEADOW) {
                    -halfLen + 1.8f + (i + localRng.nextFloat() * 0.7f) * (ProceduralMeshLibrary.CHUNK_LENGTH / propSlots)
                } else {
                    // Keep river banks clear over water (-7..+7); place near bridge approaches only
                    if (localRng.nextBoolean()) -halfLen + 1.5f + localRng.nextFloat() * 3.0f
                    else halfLen - 1.5f - localRng.nextFloat() * 3.0f
                }

                val roll = localRng.nextFloat()
                val kind = when {
                    roll < 0.42f -> PropKind.PINE_TREE
                    roll < 0.70f -> PropKind.OAK_TREE
                    roll < 0.85f -> PropKind.BUSH
                    else -> PropKind.ROCK
                }
                val distFromCenter = when (kind) {
                    PropKind.PINE_TREE, PropKind.OAK_TREE -> 6.8f + localRng.nextFloat() * 16f
                    PropKind.BUSH -> 5.4f + localRng.nextFloat() * 6.5f
                    PropKind.ROCK -> 5.8f + localRng.nextFloat() * 10f
                    PropKind.HILL -> 28f
                }
                val baseY = if (distFromCenter > 15.5f) {
                    0.18f + ((distFromCenter - 15.5f) / 20.5f) * 2.0f
                } else {
                    0.16f
                }
                val scale = when (kind) {
                    PropKind.PINE_TREE -> 0.85f + localRng.nextFloat() * 0.65f
                    PropKind.OAK_TREE -> 0.80f + localRng.nextFloat() * 0.55f
                    PropKind.BUSH -> 0.75f + localRng.nextFloat() * 0.55f
                    PropKind.ROCK -> 0.70f + localRng.nextFloat() * 0.75f
                    PropKind.HILL -> 1.2f
                }

                seg.props.add(
                    ScenicProp(
                        kind = kind,
                        x = side * distFromCenter,
                        y = baseY,
                        localZ = localZ,
                        scale = scale,
                        yawDeg = localRng.nextFloat() * 360f,
                        tint = if (kind == PropKind.PINE_TREE || kind == PropKind.OAK_TREE) {
                            treeTints[localRng.nextInt(treeTints.size)]
                        } else {
                            RgbColor(1f, 1f, 1f)
                        }
                    )
                )
            }
        }
        return seg
    }

    private fun initClouds() {
        clouds.clear()
        for (i in 0 until 10) {
            clouds.add(
                CloudEntity(
                    x = -46f + i * 10.5f + rng.nextFloat() * 6f,
                    y = 17f + rng.nextFloat() * 11f,
                    z = -48f - rng.nextFloat() * 48f,
                    scale = 1.1f + rng.nextFloat() * 1.4f,
                    driftSpeed = 0.65f + rng.nextFloat() * 0.85f
                )
            )
        }
    }

    private fun updateClouds(dt: Float) {
        for (c in clouds) {
            c.x += c.driftSpeed * dt
            if (c.x > 62f) {
                c.x = -62f
                c.y = 17f + rng.nextFloat() * 11f
            }
        }
    }

    /**
     * Generates fair, rhythmic obstacle rows, coin trails, and timed power-ups ahead of the runner.
     */
    private fun ensureUpcomingSpawns() {
        val horizonDist = runDistance + SPAWN_AHEAD_DIST
        while (nextSpawnDist < horizonDist) {
            val spacing = (17.5f + (forwardSpeed - BASE_RUN_SPEED) * 0.42f).coerceIn(17.5f, 26.5f)
            spawnPatternAt(nextSpawnDist)
            nextSpawnDist += spacing
        }
    }

    private fun spawnPatternAt(dist: Float) {
        val pattern = rng.nextInt(10)
        val lanes = listOf(-1, 0, 1).shuffled(rng)

        when (pattern) {
            // Pattern 0-1: Two tall obstacles, one clear lane with a golden coin line
            0, 1 -> {
                obstacles.add(ObstacleEntity(lanes[0], dist, randomTallObstacle()))
                obstacles.add(ObstacleEntity(lanes[1], dist, randomTallObstacle()))
                spawnCoinLine(lanes[2], dist - 4f, count = 5, step = 2.0f, height = COIN_HEIGHT)
            }
            // Pattern 2-3: Low jumpable fence with an inviting coin arc overhead + one side boulder
            2, 3 -> {
                val fenceLane = lanes[0]
                obstacles.add(ObstacleEntity(fenceLane, dist, ObstacleType.LOW_FENCE))
                obstacles.add(ObstacleEntity(lanes[1], dist, randomTallObstacle()))
                spawnJumpCoinArc(fenceLane, dist)
            }
            // Pattern 4-5: Overhead barn gate (slide under!) with low coin line + one side boulder
            4, 5 -> {
                val gateLane = lanes[0]
                obstacles.add(ObstacleEntity(gateLane, dist, ObstacleType.OVERHEAD_GATE))
                obstacles.add(ObstacleEntity(lanes[1], dist, randomTallObstacle()))
                spawnCoinLine(gateLane, dist - 3.2f, count = 4, step = 2.0f, height = 0.55f)
            }
            // Pattern 6: Full-width triple challenge (always solvable: 1 fence, 1 gate, 1 tall)
            6 -> {
                obstacles.add(ObstacleEntity(lanes[0], dist, ObstacleType.LOW_FENCE))
                obstacles.add(ObstacleEntity(lanes[1], dist, ObstacleType.OVERHEAD_GATE))
                obstacles.add(ObstacleEntity(lanes[2], dist, randomTallObstacle()))
                spawnJumpCoinArc(lanes[0], dist)
            }
            // Pattern 7: Slalom diagonal coin trail with single center-ish obstacle
            7 -> {
                obstacles.add(ObstacleEntity(lanes[0], dist, ObstacleType.LOW_FENCE))
                spawnDiagonalCoins(fromLane = lanes[1], toLane = lanes[2], startDist = dist - 5f)
            }
            // Pattern 8: Staggered pair across two lanes
            8 -> {
                obstacles.add(ObstacleEntity(lanes[0], dist - 3.5f, randomTallObstacle()))
                obstacles.add(ObstacleEntity(lanes[1], dist + 3.5f, ObstacleType.LOW_FENCE))
                spawnCoinLine(lanes[2], dist - 4f, count = 5, step = 2.1f, height = COIN_HEIGHT)
            }
            // Pattern 9: Double low fences + clear lane or power-up showcase
            else -> {
                obstacles.add(ObstacleEntity(lanes[0], dist, ObstacleType.LOW_FENCE))
                obstacles.add(ObstacleEntity(lanes[1], dist, ObstacleType.LOW_FENCE))
                spawnCoinLine(lanes[2], dist - 3.5f, count = 4, step = 2.0f, height = COIN_HEIGHT)
            }
        }

        // Occasional power-up spawn in an open lane midway between obstacle waves
        if (rng.nextFloat() < 0.22f && powerUps.count { !it.collected } < 2) {
            val powerLane = lanes[2]
            val pType = when (rng.nextInt(3)) {
                0 -> PowerUpType.MAGNET
                1 -> PowerUpType.SHIELD
                else -> PowerUpType.MULTIPLIER_2X
            }
            powerUps.add(PowerUpEntity(powerLane, dist + 8.5f, pType))
        }
    }

    private fun randomTallObstacle(): ObstacleType =
        if (rng.nextBoolean()) ObstacleType.TALL_BOULDER else ObstacleType.HAY_STACK

    private fun spawnCoinLine(lane: Int, startDist: Float, count: Int, step: Float, height: Float) {
        val x = lane * LANE_WIDTH
        for (i in 0 until count) {
            coins.add(CoinEntity(x = x, y = height, trackDist = startDist + i * step))
        }
    }

    private fun spawnJumpCoinArc(lane: Int, centerDist: Float) {
        val x = lane * LANE_WIDTH
        val offsets = floatArrayOf(-4.2f, -2.1f, 0f, 2.1f, 4.2f)
        val heights = floatArrayOf(1.1f, 2.05f, 2.45f, 2.05f, 1.1f)
        for (i in offsets.indices) {
            coins.add(CoinEntity(x = x, y = heights[i], trackDist = centerDist + offsets[i]))
        }
    }

    private fun spawnDiagonalCoins(fromLane: Int, toLane: Int, startDist: Float) {
        val x0 = fromLane * LANE_WIDTH
        val x1 = toLane * LANE_WIDTH
        val count = 5
        for (i in 0 until count) {
            val t = i / (count - 1f)
            coins.add(CoinEntity(x = x0 + (x1 - x0) * t, y = COIN_HEIGHT, trackDist = startDist + i * 2.2f))
        }
    }

    private fun updateAndCheckCollectibles(dt: Float) {
        val runnerMidY = runnerY + (if (isSliding) 0.48f else 0.95f)
        val magnetActive = magnetTimer > 0f

        for (coin in coins) {
            if (coin.collected) continue

            val dz = coin.trackDist - runDistance
            if (magnetActive && dz in -2.5f..MAGNET_PULL_RANGE) {
                coin.magnetized = true
            }

            if (coin.magnetized) {
                val dx = runnerX - coin.x
                val dy = runnerMidY - coin.y
                val pullDist = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
                val pullStep = min(pullDist, MAGNET_PULL_SPEED * dt)
                coin.x += (dx / pullDist) * pullStep
                coin.y += (dy / pullDist) * pullStep
                coin.trackDist -= (dz / pullDist) * pullStep
            }

            val finalDz = coin.trackDist - runDistance
            val dx = coin.x - runnerX
            val dy = coin.y - runnerMidY
            if (abs(finalDz) < 1.05f && dx * dx + dy * dy < 1.15f * 1.15f) {
                coin.collected = true
                runCoins += 1
                val mult = if (multiplierTimer > 0f) 2 else 1
                scoreFloat += COIN_SCORE_VALUE * mult
                coinComboCount = min(coinComboCount + 1, 10)
                coinComboResetTimer = 0.85f
                val pitch = 1.0f + coinComboCount * 0.045f
                onSound(SoundEffect.COIN, pitch)
                spawnSparkBurst(coin.x, coin.y, -(coin.trackDist - runDistance), RgbColor.fromHex(0xFFD53D), count = 6)
            }
        }

        for (pu in powerUps) {
            if (pu.collected) continue
            val dz = pu.trackDist - runDistance
            val dx = pu.lane * LANE_WIDTH - runnerX
            val dy = 1.15f - runnerMidY
            if (abs(dz) < 1.15f && abs(dx) < 1.05f && abs(dy) < 1.25f) {
                pu.collected = true
                activatePowerUp(pu.type, pu.lane * LANE_WIDTH, -(pu.trackDist - runDistance))
            }
        }
    }

    private fun activatePowerUp(type: PowerUpType, worldX: Float, worldZ: Float) {
        when (type) {
            PowerUpType.MAGNET -> {
                magnetTimer = MAGNET_DURATION
                triggerBanner(BannerEvent.MAGNET_ON)
                spawnSparkBurst(worldX, 1.15f, worldZ, RgbColor.fromHex(0xE04438), count = 12)
            }
            PowerUpType.SHIELD -> {
                hasShield = true
                triggerBanner(BannerEvent.SHIELD_ON)
                spawnSparkBurst(worldX, 1.15f, worldZ, RgbColor.fromHex(0x2F9CE0), count = 12)
            }
            PowerUpType.MULTIPLIER_2X -> {
                multiplierTimer = MULTIPLIER_DURATION
                triggerBanner(BannerEvent.MULTIPLIER_ON)
                spawnSparkBurst(worldX, 1.15f, worldZ, RgbColor.fromHex(0xFF9F1C), count = 12)
            }
        }
        onSound(SoundEffect.POWER_UP, 1f)
        publishSnapshot(force = true)
    }

    private fun checkObstacleCollisions() {
        val runnerBottom = runnerY
        val runnerTop = runnerY + if (isSliding) RUNNER_SLIDE_HEIGHT else RUNNER_STAND_HEIGHT
        val runnerHalfW = 0.42f

        for (obs in obstacles) {
            if (!obs.active) continue
            val dz = obs.trackDist - runDistance
            val halfDepth = when (obs.type) {
                ObstacleType.LOW_FENCE -> 0.42f
                ObstacleType.OVERHEAD_GATE -> 0.44f
                ObstacleType.TALL_BOULDER -> 0.85f
                ObstacleType.HAY_STACK -> 0.88f
            }
            if (abs(dz) > halfDepth + 0.35f) continue

            val obsX = obs.lane * LANE_WIDTH
            val obsHalfW = 0.92f
            if (abs(runnerX - obsX) > obsHalfW + runnerHalfW - 0.16f) continue

            val (obsMinY, obsMaxY) = when (obs.type) {
                ObstacleType.LOW_FENCE -> 0f to 1.02f
                ObstacleType.OVERHEAD_GATE -> 1.18f to 2.60f
                ObstacleType.TALL_BOULDER -> 0f to 2.05f
                ObstacleType.HAY_STACK -> 0f to 1.98f
            }

            val verticalOverlap = runnerTop > obsMinY + 0.08f && runnerBottom < obsMaxY - 0.08f
            if (verticalOverlap) {
                if (invulnTimer > 0f) {
                    // Grace window immediately after shield break
                    obs.active = false
                    continue
                }
                if (hasShield) {
                    // Shield absorbs the impact and shatters the obstacle
                    hasShield = false
                    invulnTimer = 1.1f
                    obs.active = false
                    shakeTrauma = 0.65f
                    triggerBanner(BannerEvent.SHIELD_SAVED)
                    spawnSparkBurst(obsX, 1.1f, -dz, RgbColor.fromHex(0x4FC3F7), count = 16)
                    onSound(SoundEffect.SHIELD_BREAK, 1f)
                    publishSnapshot(force = true)
                } else {
                    // Unshielded collision ends the run with camera shake and stumble
                    phase = GamePhase.CRASHING
                    crashTimer = 0f
                    shakeTrauma = 1.0f
                    spawnSparkBurst(runnerX, runnerY + 0.9f, 0f, RgbColor.fromHex(0xD98B4E), count = 14)
                    onSound(SoundEffect.CRASH, 1f)
                    publishSnapshot(force = true)
                    return
                }
            }
        }
    }

    private fun prunePassedEntities() {
        val cutoff = runDistance - 12f
        obstacles.removeAll { !it.active || it.trackDist < cutoff }
        coins.removeAll { it.collected || it.trackDist < cutoff }
        powerUps.removeAll { it.collected || it.trackDist < cutoff }
    }

    private fun spawnDustBurst(x: Float, y: Float, z: Float, count: Int) {
        val dustCol = RgbColor.fromHex(0xDFC49F)
        for (i in 0 until count) {
            val angle = rng.nextFloat() * 6.283f
            val speed = 1.2f + rng.nextFloat() * 2.2f
            particles.add(
                ParticleEntity(
                    x = x + (rng.nextFloat() - 0.5f) * 0.4f,
                    y = y,
                    z = z + (rng.nextFloat() - 0.5f) * 0.3f,
                    vx = cos(angle) * speed,
                    vy = 1.1f + rng.nextFloat() * 1.8f,
                    vz = sin(angle) * speed + 1.5f,
                    size = 0.14f + rng.nextFloat() * 0.10f,
                    life = 0f,
                    maxLife = 0.32f + rng.nextFloat() * 0.16f,
                    color = dustCol
                )
            )
        }
    }

    private fun spawnSparkBurst(x: Float, y: Float, z: Float, color: RgbColor, count: Int) {
        for (i in 0 until count) {
            val angle = rng.nextFloat() * 6.283f
            val speed = 2.0f + rng.nextFloat() * 3.8f
            particles.add(
                ParticleEntity(
                    x = x,
                    y = y,
                    z = z,
                    vx = cos(angle) * speed,
                    vy = 1.8f + rng.nextFloat() * 3.6f,
                    vz = sin(angle) * speed,
                    size = 0.16f + rng.nextFloat() * 0.14f,
                    life = 0f,
                    maxLife = 0.42f + rng.nextFloat() * 0.22f,
                    color = color
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.life += dt
            if (p.life >= p.maxLife) {
                iter.remove()
                continue
            }
            p.vy -= 14f * dt
            p.x += p.vx * dt
            p.y = max(0.05f, p.y + p.vy * dt)
            p.z += p.vz * dt
        }
    }

    private fun triggerBanner(event: BannerEvent) {
        latestBanner = event
        bannerSeq += 1
    }

    private fun publishSnapshot(force: Boolean) {
        if (!force && snapshotTimer < 0.05f) return
        snapshotTimer = 0f
        onSnapshot(
            GameSnapshot(
                phase = phase,
                score = currentScore,
                distanceMeters = currentDistanceMeters,
                runCoins = runCoins,
                speedMultiplier = (forwardSpeed / BASE_RUN_SPEED).coerceAtLeast(1f),
                hasShield = hasShield,
                magnetFraction = (magnetTimer / MAGNET_DURATION).coerceIn(0f, 1f),
                multiplierFraction = (multiplierTimer / MULTIPLIER_DURATION).coerceIn(0f, 1f),
                bannerEvent = latestBanner,
                bannerSeq = bannerSeq
            )
        )
    }

    companion object {
        const val LANE_WIDTH = 2.6f
        const val BASE_RUN_SPEED = 14.5f
        const val MAX_RUN_SPEED = 31.0f
        const val TITLE_SPEED = 7.5f
        const val SPEED_RAMP_PER_METER = 0.011f

        const val JUMP_VELOCITY = 13.8f
        const val FAST_FALL_VELOCITY = -25.0f
        const val GRAVITY = -38.5f
        const val LANE_SWITCH_STIFFNESS = 16.5f
        const val SLIDE_DURATION = 0.72f
        const val CRASH_DURATION = 0.60f

        const val RUNNER_STAND_HEIGHT = 1.78f
        const val RUNNER_SLIDE_HEIGHT = 0.80f

        const val BASE_CAM_Y = 4.65f
        const val BASE_CAM_Z = 7.5f

        const val VISIBLE_CHUNKS = 7
        const val SPAWN_AHEAD_DIST = 118f
        const val FIRST_OBSTACLE_DIST = 26f

        const val COIN_HEIGHT = 1.05f
        const val COIN_SCORE_VALUE = 15f
        const val SCORE_PER_METER = 2.0f

        const val MAGNET_DURATION = 9.0f
        const val MAGNET_PULL_RANGE = 11.5f
        const val MAGNET_PULL_SPEED = 36.0f
        const val MULTIPLIER_DURATION = 10.0f
    }
}
