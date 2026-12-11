package com.example.sunnyrun.game

import com.example.sunnyrun.gl.RgbColor

enum class GamePhase {
    TITLE,
    RUNNING,
    PAUSED,
    CRASHING,
    GAME_OVER
}

enum class ObstacleType {
    LOW_FENCE,
    TALL_BOULDER,
    HAY_STACK,
    OVERHEAD_GATE
}

enum class PowerUpType {
    MAGNET,
    SHIELD,
    MULTIPLIER_2X
}

enum class ChunkType {
    MEADOW,
    RIVER_BRIDGE
}

enum class PropKind {
    PINE_TREE,
    OAK_TREE,
    HILL,
    ROCK,
    BUSH
}

enum class SoundEffect {
    LANE_SWIPE,
    JUMP,
    SLIDE,
    COIN,
    POWER_UP,
    SHIELD_BREAK,
    CRASH,
    BUTTON
}

enum class BannerEvent {
    SHIELD_SAVED,
    MAGNET_ON,
    MULTIPLIER_ON,
    SHIELD_ON
}

/**
 * Immutable snapshot pushed from the simulation thread to the Compose UI layer.
 */
data class GameSnapshot(
    val phase: GamePhase = GamePhase.TITLE,
    val score: Int = 0,
    val distanceMeters: Int = 0,
    val runCoins: Int = 0,
    val speedMultiplier: Float = 1.0f,
    val hasShield: Boolean = false,
    val magnetFraction: Float = 0f,
    val multiplierFraction: Float = 0f,
    val bannerEvent: BannerEvent? = null,
    val bannerSeq: Int = 0
)

class ScenicProp(
    var kind: PropKind,
    var x: Float,
    var y: Float,
    var localZ: Float,
    var scale: Float,
    var yawDeg: Float,
    var tint: RgbColor
)

class TrackSegment(
    var centerDist: Float,
    var type: ChunkType,
    val props: MutableList<ScenicProp> = mutableListOf()
)

class ObstacleEntity(
    var lane: Int,
    var trackDist: Float,
    var type: ObstacleType,
    var active: Boolean = true
)

class CoinEntity(
    var x: Float,
    var y: Float,
    var trackDist: Float,
    var collected: Boolean = false,
    var magnetized: Boolean = false
)

class PowerUpEntity(
    var lane: Int,
    var trackDist: Float,
    var type: PowerUpType,
    var collected: Boolean = false
)

class CloudEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    var scale: Float,
    var driftSpeed: Float
)

class ParticleEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var size: Float,
    var life: Float,
    var maxLife: Float,
    var color: RgbColor
)
