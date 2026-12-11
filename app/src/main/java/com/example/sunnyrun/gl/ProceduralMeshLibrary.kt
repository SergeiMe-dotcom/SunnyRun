package com.example.sunnyrun.gl

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates and holds all procedural 3D meshes used in Sunny Run.
 * Every mesh is built purely in code with natural, saturated pastoral colors.
 */
class ProceduralMeshLibrary {

    val unitBox: GlMesh
    val meadowChunk: GlMesh
    val riverBridgeChunk: GlMesh
    val pineTree: GlMesh
    val oakTree: GlMesh
    val hillMound: GlMesh
    val scenicRock: GlMesh
    val bushCluster: GlMesh
    val obstacleFence: GlMesh
    val obstacleBoulder: GlMesh
    val obstacleHayStack: GlMesh
    val obstacleOverheadGate: GlMesh
    val coin: GlMesh
    val powerUpMagnet: GlMesh
    val powerUpShield: GlMesh
    val powerUpMultiplier: GlMesh
    val cloud: GlMesh
    val unitQuad2D: GlQuad2D

    init {
        unitBox = buildUnitBox()
        meadowChunk = buildMeadowChunk()
        riverBridgeChunk = buildRiverBridgeChunk()
        pineTree = buildPineTree()
        oakTree = buildOakTree()
        hillMound = buildHillMound()
        scenicRock = buildScenicRock()
        bushCluster = buildBushCluster()
        obstacleFence = buildObstacleFence()
        obstacleBoulder = buildObstacleBoulder()
        obstacleHayStack = buildObstacleHayStack()
        obstacleOverheadGate = buildObstacleOverheadGate()
        coin = buildCoin()
        powerUpMagnet = buildPowerUpMagnet()
        powerUpShield = buildPowerUpShield()
        powerUpMultiplier = buildPowerUpMultiplier()
        cloud = buildCloud()
        unitQuad2D = GlQuad2D.createUnitQuad()
    }

    fun release() {
        unitBox.release()
        meadowChunk.release()
        riverBridgeChunk.release()
        pineTree.release()
        oakTree.release()
        hillMound.release()
        scenicRock.release()
        bushCluster.release()
        obstacleFence.release()
        obstacleBoulder.release()
        obstacleHayStack.release()
        obstacleOverheadGate.release()
        coin.release()
        powerUpMagnet.release()
        powerUpShield.release()
        powerUpMultiplier.release()
        cloud.release()
        unitQuad2D.release()
    }

    private fun buildUnitBox(): GlMesh = MeshBuilder().apply {
        addBox(0f, 0f, 0f, 1f, 1f, 1f, RgbColor(1f, 1f, 1f), subtleFaceVariation = true)
    }.upload()

    /**
     * 24m long countryside meadow segment centered at Z = 0 (-12..+12):
     * - Wide sunlit grass fields with gentle raised countryside side slopes
     * - 3-lane warm dirt trail (width 8.4m) with subtle darker wheel ruts & grassy verge borders
     */
    private fun buildMeadowChunk(): GlMesh = MeshBuilder().apply {
        val len = CHUNK_LENGTH
        val halfLen = len * 0.5f

        val dirtMain = RgbColor.fromHex(0xCCA070)
        val dirtTrack = RgbColor.fromHex(0xB48556)
        val dirtEdge = RgbColor.fromHex(0x9C7248)
        val grassLight = RgbColor.fromHex(0x69BC49)
        val grassRich = RgbColor.fromHex(0x55A73D)
        val grassHill = RgbColor.fromHex(0x4A9837)

        // Central 3-lane dirt path (x from -4.2 to +4.2)
        addQuad(
            -4.2f, 0f, halfLen,
             4.2f, 0f, halfLen,
             4.2f, 0f, -halfLen,
            -4.2f, 0f, -halfLen,
            dirtMain
        )

        // Subtle lane divider ruts (between left/center at -1.3 and center/right at +1.3)
        for (divX in listOf(-1.32f, 1.32f)) {
            addQuad(
                divX - 0.14f, 0.012f, halfLen,
                divX + 0.14f, 0.012f, halfLen,
                divX + 0.14f, 0.012f, -halfLen,
                divX - 0.14f, 0.012f, -halfLen,
                dirtTrack
            )
        }

        // Raised earthen curbs along left and right edges of dirt trail
        for (side in listOf(-1f, 1f)) {
            val xInner = side * 4.2f
            val xOuter = side * 4.75f
            if (side > 0f) {
                addQuad(xInner, 0f, halfLen, xOuter, 0.18f, halfLen, xOuter, 0.18f, -halfLen, xInner, 0f, -halfLen, dirtEdge)
            } else {
                addQuad(xOuter, 0.18f, halfLen, xInner, 0f, halfLen, xInner, 0f, -halfLen, xOuter, 0.18f, -halfLen, dirtEdge)
            }
        }

        // Left & right meadow plains with subtle stepped low-poly color bands for visual richness
        // Band 1: flat lush verge (4.75..15.5)
        addQuad(-15.5f, 0.18f, halfLen, -4.75f, 0.18f, halfLen, -4.75f, 0.18f, -halfLen, -15.5f, 0.18f, -halfLen, grassLight)
        addQuad(4.75f, 0.18f, halfLen, 15.5f, 0.18f, halfLen, 15.5f, 0.18f, -halfLen, 4.75f, 0.18f, -halfLen, grassLight)

        // Band 2: gently rising meadow slope (15.5..36)
        addQuad(-36f, 2.2f, halfLen, -15.5f, 0.18f, halfLen, -15.5f, 0.18f, -halfLen, -36f, 2.2f, -halfLen, grassRich)
        addQuad(15.5f, 0.18f, halfLen, 36f, 2.2f, halfLen, 36f, 2.2f, -halfLen, 15.5f, 0.18f, -halfLen, grassRich)

        // Band 3: outer horizon countryside shelf (36..62)
        addQuad(-62f, 5.2f, halfLen, -36f, 2.2f, halfLen, -36f, 2.2f, -halfLen, -62f, 5.2f, -halfLen, grassHill)
        addQuad(36f, 2.2f, halfLen, 62f, 5.2f, halfLen, 62f, 5.2f, -halfLen, 36f, 2.2f, -halfLen, grassHill)

        // Occasional tiny pebble patches along the dirt road edges for speed perception
        val pebbleCol = RgbColor.fromHex(0xA68A6B)
        for (i in 0 until 6) {
            val pz = -halfLen + 2f + i * 4f
            val px = if (i % 2 == 0) -3.7f else 3.7f
            addBox(px, 0.04f, pz, 0.35f, 0.08f, 0.55f, pebbleCol)
        }
    }.upload()

    /**
     * 24m river-crossing chunk:
     * - Approach dirt/grass banks on both ends (z in [-12..-6.5] and [+6.5..+12])
     * - Sparkling turquoise river flowing horizontally beneath from z = -6.5 to +6.5 at y = -1.65
     * - Rustic wooden timber bridge spanning all 3 lanes with plank ridges, support pilings, and side railings
     */
    private fun buildRiverBridgeChunk(): GlMesh = MeshBuilder().apply {
        val halfLen = CHUNK_LENGTH * 0.5f
        val bankZ = 6.6f

        val dirtMain = RgbColor.fromHex(0xCCA070)
        val bankEarth = RgbColor.fromHex(0x8E6743)
        val grassLight = RgbColor.fromHex(0x69BC49)
        val grassRich = RgbColor.fromHex(0x55A73D)
        val waterDeep = RgbColor.fromHex(0x2896C7)
        val waterFoam = RgbColor.fromHex(0x8FE0F7)
        val plankLight = RgbColor.fromHex(0xAF7440)
        val plankDark = RgbColor.fromHex(0x965F32)
        val timberPost = RgbColor.fromHex(0x704523)

        // Front and back land strips (z: +6.6..+12 and -12..-6.6)
        for (sign in listOf(-1f, 1f)) {
            val zNear = if (sign > 0f) halfLen else -bankZ
            val zFar = if (sign > 0f) bankZ else -halfLen

            // Dirt approach
            addQuad(-4.2f, 0f, zNear, 4.2f, 0f, zNear, 4.2f, 0f, zFar, -4.2f, 0f, zFar, dirtMain)
            // Grass approaches
            addQuad(-26f, 0.18f, zNear, -4.2f, 0.18f, zNear, -4.2f, 0.18f, zFar, -26f, 0.18f, zFar, grassLight)
            addQuad(4.2f, 0.18f, zNear, 26f, 0.18f, zNear, 26f, 0.18f, zFar, 4.2f, 0.18f, zFar, grassLight)
            addQuad(-60f, 3.8f, zNear, -26f, 0.18f, zNear, -26f, 0.18f, zFar, -60f, 3.8f, zFar, grassRich)
            addQuad(26f, 0.18f, zNear, 60f, 3.8f, zNear, 60f, 3.8f, zFar, 26f, 3.8f, zFar, grassRich)
        }

        // Sloped earthen riverbanks dropping from y = 0.18 down to y = -1.7
        addQuad(-60f, 0.18f, bankZ, 60f, 0.18f, bankZ, 60f, -1.75f, bankZ - 1.6f, -60f, -1.75f, bankZ - 1.6f, bankEarth)
        addQuad(-60f, -1.75f, -bankZ + 1.6f, 60f, -1.75f, -bankZ + 1.6f, 60f, 0.18f, -bankZ, -60f, 0.18f, -bankZ, bankEarth)

        // Wide sparkling turquoise river surface
        addQuad(-62f, -1.55f, bankZ - 0.8f, 62f, -1.55f, bankZ - 0.8f, 62f, -1.55f, -bankZ + 0.8f, -62f, -1.55f, -bankZ + 0.8f, waterDeep)

        // Stylized low-poly whitewater ripple strips across the river
        for (i in -5..5) {
            val rx = i * 9.5f + (if (i % 2 == 0) 2f else -2f)
            val rz = if (i % 2 == 0) -2.2f else 2.1f
            addBox(rx, -1.49f, rz, 4.2f, 0.05f, 0.45f, waterFoam, subtleFaceVariation = false)
            addBox(rx + 3.0f, -1.49f, -rz * 0.7f, 2.8f, 0.05f, 0.32f, waterFoam, subtleFaceVariation = false)
        }

        // Wooden bridge planks across the river (z from -6.8 to +6.8)
        val plankCount = 16
        val bridgeSpan = 13.8f
        val plankStep = bridgeSpan / plankCount
        for (i in 0 until plankCount) {
            val pz = -bridgeSpan * 0.5f + (i + 0.5f) * plankStep
            val col = if (i % 2 == 0) plankLight else plankDark
            addBox(0f, -0.14f, pz, 8.6f, 0.28f, plankStep * 0.88f, col)
        }

        // Longitudinal bridge beams underneath + sturdy timber pilings going into water
        for (bx in listOf(-3.6f, 0f, 3.6f)) {
            addBox(bx, -0.46f, 0f, 0.45f, 0.42f, bridgeSpan + 0.6f, timberPost)
        }
        for (bx in listOf(-3.8f, 3.8f)) {
            for (pz in listOf(-4.2f, 0f, 4.2f)) {
                addBox(bx, -1.1f, pz, 0.48f, 1.8f, 0.48f, timberPost)
            }
        }

        // Rustic side bridge railings (outside the 3 playable lanes at x = ±4.45)
        for (side in listOf(-1f, 1f)) {
            val rx = side * 4.45f
            for (pz in listOf(-6.4f, -3.2f, 0f, 3.2f, 6.4f)) {
                addBox(rx, 0.58f, pz, 0.30f, 1.25f, 0.30f, timberPost)
            }
            // Top & middle horizontal handrail timbers
            addBox(rx, 1.06f, 0f, 0.24f, 0.18f, bridgeSpan + 0.3f, plankLight)
            addBox(rx, 0.56f, 0f, 0.20f, 0.15f, bridgeSpan + 0.3f, plankDark)
        }
    }.upload()

    private fun buildPineTree(): GlMesh = MeshBuilder().apply {
        val trunk = RgbColor.fromHex(0x7B5030)
        val pineDark = RgbColor.fromHex(0x2D7A39)
        val pineMid = RgbColor.fromHex(0x389143)
        val pineBright = RgbColor.fromHex(0x47A64B)

        addFrustum(0f, 0f, 0f, 0.32f, 0.22f, 1.45f, 6, trunk, capTop = false)
        addFrustum(0f, 1.15f, 0f, 1.65f, 0.0f, 2.25f, 6, pineDark, capBottom = true)
        addFrustum(0f, 2.45f, 0f, 1.32f, 0.0f, 2.00f, 6, pineMid, capBottom = true)
        addFrustum(0f, 3.65f, 0f, 0.92f, 0.0f, 1.65f, 6, pineBright, capBottom = true)
    }.upload()

    private fun buildOakTree(): GlMesh = MeshBuilder().apply {
        val trunk = RgbColor.fromHex(0x825736)
        val leaf1 = RgbColor.fromHex(0x49A640)
        val leaf2 = RgbColor.fromHex(0x5FBC4B)
        val leaf3 = RgbColor.fromHex(0x3C8E38)

        addFrustum(0f, 0f, 0f, 0.38f, 0.26f, 2.15f, 6, trunk, capTop = false)
        addFacetedBoulder(0f, 3.0f, 0f, 1.55f, 1.30f, 1.50f, leaf1, seed = 11)
        addFacetedBoulder(0.9f, 2.55f, 0.4f, 1.00f, 0.88f, 1.00f, leaf2, seed = 23)
        addFacetedBoulder(-0.85f, 2.60f, -0.35f, 1.05f, 0.92f, 1.02f, leaf3, seed = 37)
    }.upload()

    private fun buildHillMound(): GlMesh = MeshBuilder().apply {
        val hillBase = RgbColor.fromHex(0x5CB344)
        addFrustum(0f, 0f, 0f, 10.5f, 2.2f, 6.4f, 7, hillBase, capBottom = false, capTop = true)
    }.upload()

    private fun buildScenicRock(): GlMesh = MeshBuilder().apply {
        val stone = RgbColor.fromHex(0x959088)
        addFacetedBoulder(0f, 0.55f, 0f, 1.0f, 0.72f, 0.90f, stone, seed = 41)
    }.upload()

    private fun buildBushCluster(): GlMesh = MeshBuilder().apply {
        val bushGreen = RgbColor.fromHex(0x4CA33E)
        val flowerYellow = RgbColor.fromHex(0xFFD54F)
        val flowerWhite = RgbColor.fromHex(0xFFFDF5)

        addFacetedBoulder(0f, 0.42f, 0f, 0.80f, 0.55f, 0.75f, bushGreen, seed = 53)
        addFacetedBoulder(0.55f, 0.32f, 0.25f, 0.52f, 0.40f, 0.50f, bushGreen.scaled(1.08f), seed = 67)
        addBox(0.22f, 0.82f, 0.18f, 0.18f, 0.18f, 0.18f, flowerYellow)
        addBox(-0.28f, 0.76f, -0.14f, 0.16f, 0.16f, 0.16f, flowerWhite)
        addBox(0.58f, 0.62f, 0.28f, 0.16f, 0.16f, 0.16f, flowerYellow)
    }.upload()

    /**
     * Low jumpable wooden countryside fence (height ~1.05m, width 2.2m).
     */
    private fun buildObstacleFence(): GlMesh = MeshBuilder().apply {
        val postWood = RgbColor.fromHex(0x7B4C27)
        val railCream = RgbColor.fromHex(0xF6EFE2)
        val railRed = RgbColor.fromHex(0xD94E3B)

        // Two sturdy fence posts
        addBox(-0.92f, 0.56f, 0f, 0.24f, 1.12f, 0.24f, postWood)
        addBox(0.92f, 0.56f, 0f, 0.24f, 1.12f, 0.24f, postWood)

        // Top striped hurdle rail for crisp daytime jump readability
        addBox(-0.56f, 0.90f, 0f, 0.68f, 0.22f, 0.14f, railRed)
        addBox(0.0f, 0.90f, 0f, 0.52f, 0.22f, 0.14f, railCream)
        addBox(0.56f, 0.90f, 0f, 0.68f, 0.22f, 0.14f, railRed)

        // Lower timber rail
        addBox(0f, 0.46f, 0f, 2.08f, 0.18f, 0.12f, RgbColor.fromHex(0xB87E49))
    }.upload()

    /**
     * Tall faceted mossy countryside boulder (height ~2.05m, dodge left/right).
     */
    private fun buildObstacleBoulder(): GlMesh = MeshBuilder().apply {
        val rockMain = RgbColor.fromHex(0x8D8880)
        val rockAccent = RgbColor.fromHex(0x7B766F)
        val moss = RgbColor.fromHex(0x55A13E)

        addFacetedBoulder(0f, 1.05f, 0f, 1.05f, 1.12f, 0.98f, rockMain, seed = 91)
        addFacetedBoulder(0.42f, 0.52f, 0.45f, 0.55f, 0.55f, 0.52f, rockAccent, seed = 109)
        addFacetedBoulder(-0.22f, 1.78f, 0.12f, 0.58f, 0.26f, 0.52f, moss, seed = 127)
    }.upload()

    /**
     * Tall stacked farm hay bales tied with twine (height ~2.0m, dodge left/right).
     */
    private fun buildObstacleHayStack(): GlMesh = MeshBuilder().apply {
        val hayGold = RgbColor.fromHex(0xE2B241)
        val hayWarm = RgbColor.fromHex(0xD4A135)
        val twine = RgbColor.fromHex(0x8B5A2B)

        // Bottom double bales
        addBox(-0.48f, 0.52f, 0f, 0.96f, 1.04f, 1.45f, hayGold)
        addBox(0.48f, 0.52f, 0f, 0.96f, 1.04f, 1.45f, hayWarm)
        // Top centered bale
        addBox(0f, 1.50f, 0f, 1.32f, 0.94f, 1.32f, hayGold.scaled(1.04f))
        // Twine straps
        addBox(-0.48f, 0.52f, 0f, 0.99f, 1.06f, 0.12f, twine)
        addBox(0.48f, 0.52f, 0f, 0.99f, 1.06f, 0.12f, twine)
        addBox(0f, 1.50f, 0f, 1.36f, 0.96f, 0.12f, twine)
    }.upload()

    /**
     * Overhead wooden barn gate arch: clear gap underneath (y = 0..1.25m) to slide under!
     */
    private fun buildObstacleOverheadGate(): GlMesh = MeshBuilder().apply {
        val postDark = RgbColor.fromHex(0x734624)
        val beamWarm = RgbColor.fromHex(0xA86E3B)
        val signRed = RgbColor.fromHex(0xD94E3B)
        val signCream = RgbColor.fromHex(0xFFF6E5)

        // Side posts positioned outside runner shoulder clearance
        addBox(-1.12f, 1.32f, 0f, 0.24f, 2.64f, 0.26f, postDark)
        addBox(1.12f, 1.32f, 0f, 0.24f, 2.64f, 0.26f, postDark)

        // Heavy top crossbeam (y = 2.15..2.58)
        addBox(0f, 2.38f, 0f, 2.62f, 0.36f, 0.36f, beamWarm)

        // Hanging barn signboard (y = 1.28..2.18) with high-contrast stripes so players immediately know to slide!
        addBox(0f, 1.72f, 0f, 2.02f, 0.86f, 0.16f, signRed)
        addBox(0f, 1.72f, 0.09f, 1.66f, 0.24f, 0.04f, signCream)
        addBox(0f, 1.72f, -0.09f, 1.66f, 0.24f, 0.04f, signCream)
    }.upload()

    private fun buildCoin(): GlMesh = MeshBuilder().apply {
        val rimGold = RgbColor.fromHex(0xE89B0C)
        val faceGold = RgbColor.fromHex(0xFFD029)
        val innerGold = RgbColor.fromHex(0xFFE575)

        addCylinderZ(0f, 0f, 0f, 0.42f, 0.14f, 10, rimGold, faceGold)
        addBox(0f, 0f, 0f, 0.22f, 0.36f, 0.18f, innerGold)
    }.upload()

    private fun buildPowerUpMagnet(): GlMesh = MeshBuilder().apply {
        val red = RgbColor.fromHex(0xE04438)
        val silver = RgbColor.fromHex(0xE6ECF2)

        // U-shaped magnet
        addBox(0f, -0.34f, 0f, 0.78f, 0.24f, 0.24f, red)
        addBox(-0.27f, 0.04f, 0f, 0.24f, 0.60f, 0.24f, red)
        addBox(0.27f, 0.04f, 0f, 0.24f, 0.60f, 0.24f, red)
        // Silver magnetic tips
        addBox(-0.27f, 0.40f, 0f, 0.26f, 0.22f, 0.26f, silver)
        addBox(0.27f, 0.40f, 0f, 0.26f, 0.22f, 0.26f, silver)
    }.upload()

    private fun buildPowerUpShield(): GlMesh = MeshBuilder().apply {
        val skyBlue = RgbColor.fromHex(0x2F9CE0)
        val goldTrim = RgbColor.fromHex(0xFFCA28)

        // Faceted kite shield emblem
        addBox(0f, 0.14f, 0f, 0.78f, 0.56f, 0.22f, skyBlue)
        addBox(0f, -0.26f, 0f, 0.52f, 0.32f, 0.20f, skyBlue)
        addBox(0f, -0.48f, 0f, 0.26f, 0.18f, 0.18f, skyBlue)
        // Golden crest cross
        addBox(0f, 0.06f, 0f, 0.18f, 0.74f, 0.26f, goldTrim)
        addBox(0f, 0.14f, 0f, 0.68f, 0.18f, 0.26f, goldTrim)
    }.upload()

    private fun buildPowerUpMultiplier(): GlMesh = MeshBuilder().apply {
        val amber = RgbColor.fromHex(0xFF9F1C)
        val gold = RgbColor.fromHex(0xFFE047)

        // Chunky low-poly 3D star/sunburst for 2X score
        addBox(0f, 0f, 0f, 0.54f, 0.54f, 0.24f, gold)
        val spikes = 6
        for (i in 0 until spikes) {
            val angle = (2.0 * PI * i / spikes).toFloat()
            val sx = cos(angle) * 0.42f
            val sy = sin(angle) * 0.42f
            addBox(sx, sy, 0f, 0.24f, 0.24f, 0.22f, amber)
        }
    }.upload()

    private fun buildCloud(): GlMesh = MeshBuilder().apply {
        val cloudWhite = RgbColor.fromHex(0xFAFDFC)
        val cloudWarm = RgbColor.fromHex(0xEDF5FA)

        addBox(0f, 0f, 0f, 4.6f, 1.35f, 2.3f, cloudWhite)
        addBox(-1.6f, -0.18f, 0.15f, 2.6f, 1.05f, 1.9f, cloudWarm)
        addBox(1.8f, -0.15f, -0.1f, 2.5f, 1.10f, 1.85f, cloudWarm)
        addBox(0.25f, 0.65f, 0.0f, 2.4f, 0.95f, 1.75f, cloudWhite)
    }.upload()

    companion object {
        const val CHUNK_LENGTH = 24f
    }
}
