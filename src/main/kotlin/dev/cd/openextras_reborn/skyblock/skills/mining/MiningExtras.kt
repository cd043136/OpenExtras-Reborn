package dev.cd.openextras_reborn.skyblock.skills.mining

import dev.cd.openextras_reborn.OpenExtrasReborn
import dev.cd.openextras_reborn.common.util.ColorUtils
import dev.cd.openextras_reborn.common.util.LocationTracker
import dev.cd.openextras_reborn.common.util.SkyblockIsland
import dev.cd.openextras_reborn.common.util.Utils
import dev.cd.openextras_reborn.common.util.legacyText
import dev.cd.openextras_reborn.config.core.OerConfig
import dev.cd.openextras_reborn.event.SubscribeEvent
import dev.cd.openextras_reborn.event.container.ContainerTooltipEvent
import dev.cd.openextras_reborn.event.container.OpenWindowEvent
import dev.cd.openextras_reborn.event.container.SetSlotEvent
import dev.cd.openextras_reborn.event.game.ClientChatReceivedEvent
import dev.cd.openextras_reborn.event.game.RenderWorldLastEvent
import dev.cd.openextras_reborn.features.LabeledWaypoint
import dev.cd.openextras_reborn.features.WaypointFeatures
import dev.cd.openextras_reborn.mixin.accessor.AccessorAbstractContainerScreen
import dev.cd.openextras_reborn.skyblock.hud.dispatch.ChatDispatcher
import dev.cd.openextras_reborn.skyblock.hud.listener.ChatListener
import dev.cd.openextras_reborn.skyblock.misc.SlotHighlighter
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import java.awt.Color
import java.util.regex.Pattern

/**
 * The fossil excavator solver (slots most likely to hold fossil highlighted), Dwarven Mines
 * gemstone collector waypoints for the commissions taken, and the mineshaft exit waypoint.
 *
 * Ported from OpenExtras skyblock.skills.mining.MiningExtras.
 */
object MiningExtras : ChatListener {
    private val EXCAVATION_PROGRESS_PATTERN = Pattern.compile("Fossil Excavation Progress: (?<percent>[\\d.]+)%")

    /** Aquamarine, Citrine, Onyx and Peridot collector spots. */
    private val GEMSTONE_WAYPOINTS: Array<Set<LabeledWaypoint>> = arrayOf(
        setOf(
            LabeledWaypoint(BlockPos(85, 150, 325), "§bAquamarine"), LabeledWaypoint(BlockPos(56, 117, 303), "§bAquamarine"),
            LabeledWaypoint(BlockPos(-2, 139, 438), "§bAquamarine"), LabeledWaypoint(BlockPos(17, 138, 410), "§bAquamarine"),
        ),
        setOf(
            LabeledWaypoint(BlockPos(-64, 144, 427), "§4Citrine"), LabeledWaypoint(BlockPos(36, 119, 388), "§4Citrine"),
            LabeledWaypoint(BlockPos(-92, 143, 264), "§4Citrine"), LabeledWaypoint(BlockPos(-45, 127, 415), "§4Citrine"),
        ),
        setOf(
            LabeledWaypoint(BlockPos(-67, 130, 402), "§8Onyx"), LabeledWaypoint(BlockPos(-17, 132, 386), "§8Onyx"),
            LabeledWaypoint(BlockPos(76, 119, 411), "§8Onyx"),
        ),
        setOf(
            LabeledWaypoint(BlockPos(-79, 120, 279), "§2Peridot"), LabeledWaypoint(BlockPos(-72, 122, 453), "§2Peridot"),
            LabeledWaypoint(BlockPos(-62, 147, 307), "§2Peridot"), LabeledWaypoint(BlockPos(90, 122, 395), "§2Peridot"),
        ),
    )
    private val GEMSTONE_COLORS = arrayOf(
        Color(38, 190, 255, 200), Color(171, 3, 3, 200), Color(88, 94, 94, 200), Color(28, 135, 37, 200),
    )
    private val GEMSTONE_NAMES = arrayOf("Aquamarine", "Citrine", "Onyx", "Peridot")

    private var inFossilMenu = false
    private var menuItems = arrayOfNulls<ItemStack>(0)
    private var excavationPercent: String? = null
    private var bestCount = 0
    private var lowestCount = Int.MAX_VALUE
    private val candidateSlots = HashSet<Int>()
    private val gemstoneQuests = BooleanArray(4)

    var mineshaftEntrance: BlockPos? = null

    fun init() {
        DwarvenMapHud()
        GhostLootHud()
        MiningUtilitiesHud()
        SlotHighlighter.addOverlayHighlighter(::fossilColor)
        ChatDispatcher.register(this)
    }

    @SubscribeEvent
    fun onOpenWindow(event: OpenWindowEvent) {
        inFossilMenu = false
        if (!LocationTracker.onSkyblock || event.guiId != "minecraft:chest" || !OerConfig.fossilSolver) return
        if (!Utils.stripFormatting(event.title.legacyText).contains("Fossil Excavator")) return
        inFossilMenu = true
        menuItems = arrayOfNulls(event.slotCount)
        excavationPercent = null
        candidateSlots.clear()
    }

    @SubscribeEvent
    fun onSetSlot(event: SetSlotEvent) {
        if (!inFossilMenu || event.slot < 0 || event.slot > 53 || event.slot >= menuItems.size) return
        val stack = event.stack.takeUnless { it.isEmpty }
        val old = menuItems[event.slot]
        if (stack == null && old == null) return
        // 1.8.9 compared item and damage; the glass colours are separate items now.
        if (stack != null && old != null && stack.item == old.item) return
        menuItems[event.slot] = stack
        if (!isFinished()) {
            parseExcavationProgress(stack)
            solveFossil()
        }
    }

    /** The excavator shows a barrier in slot 49 once the fossil is dug up. */
    private fun isFinished() = menuItems.getOrNull(49)?.item == Items.BARRIER

    fun resetGemstoneQuests() = gemstoneQuests.fill(false)

    /** A commission line from the tab list: gemstone collector commissions turn on their waypoints. */
    fun updateGemstoneQuest(text: String) {
        if (!text.contains("Collector")) return
        for (i in GEMSTONE_NAMES.indices) if (text.contains(GEMSTONE_NAMES[i])) gemstoneQuests[i] = true
    }

    /** 0 for a tile still to dig, 1 for one with fossil, -1 for anything else. */
    private fun tileState(stack: ItemStack?): Int {
        if (stack == null) return -1
        if (stack.item == Items.STAINED_GLASS_PANE.brown()) return 0
        if (stack.item == Items.STAINED_GLASS_PANE.white()) return 1
        return if (stack.has(DataComponents.CUSTOM_NAME) && stack.hoverName.legacyText.contains("Dirt")) 0 else -1
    }

    private fun solveFossil() {
        val grid = Array(6) { row -> IntArray(9) { col -> tileState(menuItems.getOrNull(row * 9 + col)) } }
        solve(grid, fossilCandidates())
        for (slot in candidateSlots) SlotHighlighter.updateSlotItem(menuItems[slot] ?: ItemStack.EMPTY, slot)
    }

    @SubscribeEvent
    fun onContainerTooltip(event: ContainerTooltipEvent) {
        if (!LocationTracker.onSkyblock || !inFossilMenu) return
        if (OerConfig.hideFossilTooltips == 2) {
            event.isCanceled = true
        } else if (OerConfig.hideFossilTooltips == 1) {
            val slot = (event.container as AccessorAbstractContainerScreen).oerHoveredSlot ?: return
            if (slot.hasItem() && slot.item.hoverName.legacyText.contains("Dirt")) event.isCanceled = true
        }
    }

    @SubscribeEvent
    fun onRenderWorldLast(event: RenderWorldLastEvent) {
        val viewer = Minecraft.getInstance().cameraEntity ?: return
        if (OerConfig.showGemstoneLocations && LocationTracker.currentIsland == SkyblockIsland.DWARVEN_MINES) {
            val pos = viewer.getPosition(event.partialTicks)
            for (i in 0 until 4) {
                if (gemstoneQuests[i]) WaypointFeatures.renderWaypoints(GEMSTONE_WAYPOINTS[i], pos, viewer, GEMSTONE_COLORS[i])
            }
        }
        val entrance = mineshaftEntrance
        if (OerConfig.mineshaftWaypoint && entrance != null && LocationTracker.currentIsland == SkyblockIsland.MINESHAFT) {
            WaypointFeatures.renderWaypointAt(entrance, "Mineshaft Exit ")
        }
    }

    /** The excavator's white "Fossil" pane tells how much of the fossil each tile is, which narrows the shapes. */
    private fun parseExcavationProgress(stack: ItemStack?) {
        if (excavationPercent != null || stack == null) return
        if (stack.item != Items.STAINED_GLASS_PANE.white() || !stack.hoverName.legacyText.contains("Fossil")) return
        for (line in Utils.getLore(stack)) {
            val matcher = EXCAVATION_PROGRESS_PATTERN.matcher(Utils.stripFormatting(line))
            if (matcher.find()) excavationPercent = matcher.group("percent")
        }
    }

    override fun onChatMessage(event: ClientChatReceivedEvent, cleanText: String, formattedText: String, containsColon: Boolean) {
        if (containsColon || !OerConfig.mineshaftWaypoint) return
        if (cleanText.contains("entered the mineshaft!") && cleanText.contains(OpenExtrasReborn.username)) {
            val player = Minecraft.getInstance().player ?: return
            mineshaftEntrance = BlockPos.containing(player.x, player.y + 0.5, player.z)
        }
    }

    /** Green over the best slots to dig; yellow when several tie but some slot is less likely. */
    private fun fossilColor(stack: ItemStack, slot: Int, inChest: Boolean, chestName: String): Int {
        if (!OerConfig.fossilSolver || bestCount == 0) return 0
        if (!inChest || !chestName.contains("Fossil Excavator") || !inFossilMenu || isFinished() || candidateSlots.isEmpty()) return 0
        if (slot !in candidateSlots) return 0
        return if (candidateSlots.size > 1 && bestCount != lowestCount) {
            ColorUtils.rgbaToInt(255, 255, 0, 130)
        } else {
            ColorUtils.rgbaToInt(0, 255, 0, 130)
        }
    }

    /** The shapes whose percentage per tile matches the excavator's, or all of them. */
    private fun fossilCandidates(): List<FossilType> {
        val percent = excavationPercent ?: return FossilType.entries
        return FossilType.entries.filter { it.percent == percent }.ifEmpty { FossilType.entries }
    }

    /**
     * Counts, for every undug tile, the placements of the candidate shapes (in every rotation)
     * that cover all fossil found so far and no non-tile; the slots with the most are the
     * candidates (with Avoid Helix and only the Helix left: the fewest, to dodge it). Faster
     * Fossil Solver keeps every slot tied for best.
     */
    private fun solve(grid: Array<IntArray>, types: List<FossilType>) {
        val found = grid.sumOf { row -> row.count { it == 1 } }
        val counts = Array(grid.size) { IntArray(grid[0].size) }
        bestCount = 0
        lowestCount = Int.MAX_VALUE
        val fitting = HashSet<FossilType>()
        for (type in types) {
            if (found > type.tileCount) continue
            for (r in type.rotations.indices) {
                val (rows, cols) = type.rotatedSize(r)
                for (i in 0 until grid.size - rows + 1) {
                    for (j in 0 until grid[0].size - cols + 1) {
                        var blocked = false
                        var uncovered = found
                        for ((x, y) in type.rotations[r]) {
                            val state = grid[x + i][y + j]
                            if (state == -1) {
                                blocked = true
                                break
                            }
                            if (state == 1) uncovered--
                        }
                        if (blocked) continue
                        fitting.add(type)
                        if (uncovered == 0) {
                            for ((x, y) in type.rotations[r]) if (grid[x + i][y + j] == 0) counts[x + i][y + j]++
                        }
                    }
                }
            }
        }
        candidateSlots.clear()
        // OpenExtras checked the first candidate shape here, not the one that fits.
        val avoidHelix = OerConfig.avoidHelix &&
            (types.size == 1 && types[0] == FossilType.HELIX || fitting.size == 1 && types.firstOrNull() == FossilType.HELIX)
        if (avoidHelix) bestCount = Int.MAX_VALUE
        for (l in counts.indices) {
            for (m in counts[0].indices) {
                val count = counts[l][m]
                if (avoidHelix) {
                    if (grid[l][m] != 0) continue
                    lowestCount = minOf(lowestCount, count)
                    if (count < bestCount) {
                        candidateSlots.clear()
                        bestCount = count
                        candidateSlots.add(l * 9 + m)
                    } else if (OerConfig.fasterFossilSolver && count == bestCount) {
                        candidateSlots.add(l * 9 + m)
                    }
                } else {
                    if (count != 0) lowestCount = minOf(lowestCount, count)
                    if (count < bestCount || grid[l][m] != 0) continue
                    if (OerConfig.fasterFossilSolver) {
                        if (count > bestCount) candidateSlots.clear()
                        bestCount = count
                        candidateSlots.add(l * 9 + m)
                    } else if (count > bestCount) {
                        candidateSlots.clear()
                        bestCount = count
                        candidateSlots.add(l * 9 + m)
                    }
                }
            }
        }
    }

    /**
     * The excavator's fossils as rows of tiles ('1' fossil), the percentage of the fossil each
     * tile is, and whether the shape is its own mirror image (then 4 rotations, else 8).
     */
    private enum class FossilType(rows: Array<String>, val percent: String, symmetric: Boolean) {
        CLUBBED_FOSSIL(arrayOf("00000011", "01000011", "10000100", "01111000"), "9.1", false),
        WEBBED_FOSSIL(arrayOf("0001000", "1001001", "0101010", "0011100"), "10", true),
        TUSKED_FOSSIL(arrayOf("00100", "01010", "10000", "01000", "00111"), "12.5", false),
        HELIX(arrayOf("1111", "1001", "1101", "0001", "1111"), "7.1", false),
        UGLY_FOSSIL(arrayOf("011110", "111111", "011110", "001100"), "6.2", true),
        FOOTPRINT_FOSSIL(arrayOf("11000", "00110", "11111", "00110", "11000"), "7.7", true),
        CLAW_FOSSIL(arrayOf("000010", "001111", "010110", "101010", "010100"), "7.7", false),
        SPINE_FOSSIL(arrayOf("001100", "011110", "111111"), "8.3", true),
        ;

        private val height = rows.size
        private val width = rows[0].length

        /** Tiles as (row, column). */
        private val tiles: List<Pair<Int, Int>> =
            (0 until height).flatMap { i -> (0 until width).filter { rows[i][it] == '1' }.map { i to it } }
        val tileCount = tiles.size

        val rotations: List<List<Pair<Int, Int>>> = buildList {
            add(tiles)
            add(tiles.map { (x, y) -> y to height - x - 1 })
            add(tiles.map { (x, y) -> height - x - 1 to width - y - 1 })
            add(tiles.map { (x, y) -> width - y - 1 to x })
            if (!symmetric) {
                add(tiles.map { (x, y) -> y to x })
                add(tiles.map { (x, y) -> x to width - y - 1 })
                add(tiles.map { (x, y) -> width - y - 1 to height - x - 1 })
                add(tiles.map { (x, y) -> height - x - 1 to y })
            }
        }

        /** Rows and columns the shape takes in rotation [i]. */
        fun rotatedSize(i: Int): Pair<Int, Int> =
            if ((i < 4) == (i % 2 == 0)) height to width else width to height
    }
}
