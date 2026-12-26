package net.voxelindustry.voidheart.common.world.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;
import net.voxelindustry.voidheart.common.content.mob.BarnacleNestBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.underway.UnderwayChunkWriter;
import net.voxelindustry.voidheart.common.content.daedalus.ArcCollarBlock;
import net.voxelindustry.voidheart.common.content.daedalus.BulkheadLintelBlock;
import net.voxelindustry.voidheart.common.content.daedalus.BulkheadLintelTile;
import net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornBlock;
import net.voxelindustry.voidheart.common.content.daedalus.RollingStacksTile;
import net.voxelindustry.voidheart.common.content.daedalus.FlightTurntableBlock;
import net.voxelindustry.voidheart.common.content.daedalus.SwingingFlightTile;
import net.voxelindustry.voidheart.common.content.daedalus.StackEndBlock;
import net.voxelindustry.voidheart.common.content.daedalus.StackRailBlock;
import net.voxelindustry.voidheart.common.content.daedalus.CatalogueDrawerBlock;
import net.voxelindustry.voidheart.common.content.daedalus.DaedalusStrongboxBlock;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Writes a chunk straight into its sections at the terrain step, like noise generation does. Nothing generated needs its neighbours, so a chunk costs no feature step, shape update or light beyond its few lamps.
 * The few altars and pillars get their block entities here too, as a feature would have given them, and barnacle nests are grown here since the spawn step may not set blocks.
 * The Underway takes the sections under the districts' floor, written by its own writer first. Its hatch lies in a district's floor and goes through the layer under it, down to its shaft.
 * A shroud gate's parts are one material on the canvas, told apart here by where they stand in the district's gate.
 * Rails are joined to what stands beside them here, as placing them would, reading across the chunk's edge from a strip painted only when a rail reaches it.
 */
final class DaedalusChunkWriter
{
    private static final int SECTION = 16;
    private static final byte AIR = (byte) DaedalusMaterial.AIR.ordinal();
    private static final byte BOUND = (byte) DaedalusMaterial.BOUND.ordinal();
    private static final int HATCH = DaedalusMaterial.HATCH.ordinal();
    private static final int  CACHE = DaedalusMaterial.CACHE.ordinal();
    private static final int SHROUD = DaedalusMaterial.SHROUD.ordinal();
    private static final Map<DaedalusTheme, ResourceKey<LootTable>> CACHE_LOOT = lootByTheme("chests/daedalus_cache/");
    private static final Map<DaedalusTheme, ResourceKey<LootTable>> STRONGBOX_LOOT = lootByTheme("chests/daedalus_strongbox/");
    private static final ThreadLocal<DaedalusCanvas> CANVAS = ThreadLocal.withInitial(() -> new DaedalusCanvas(SECTION, SECTION));
    private static final ThreadLocal<DaedalusCanvas[]> BORDERS = ThreadLocal.withInitial(() -> new DaedalusCanvas[] {
            new DaedalusCanvas(SECTION, 1), new DaedalusCanvas(1, SECTION), new DaedalusCanvas(SECTION, 1), new DaedalusCanvas(1, SECTION) });
    private static final Direction[] FACING = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };
    /** How high over the floor a carriage's crank wheel turns, its label holder just above. */
    private static final int WHEEL_HEIGHT = 1;
    /** The parts of a wall vanilla tests against the block above it, to decide its post and its tall sides. */
    private static final VoxelShape RAIL_POST_TEST = Block.column(2.0, 0.0, 16.0);
    private static final Map<Direction, VoxelShape> RAIL_SIDE_TESTS = Shapes.rotateHorizontal(Block.boxZ(2.0, 16.0, 0.0, 9.0));

    private DaedalusChunkWriter()
    {
    }

    private static Map<DaedalusTheme, ResourceKey<LootTable>> lootByTheme(String folder)
    {
        var tables = new java.util.EnumMap<DaedalusTheme, ResourceKey<LootTable>>(DaedalusTheme.class);
        for (var theme : DaedalusTheme.values())
            tables.put(theme, ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, folder + theme.getSerializedName())));
        return tables;
    }

    /**
     * A cache in a garrison's room is its strongbox, sealed and turned to face across the room; any other is a barrel.
     */
    private static BlockState cache(DistrictPlan plan, BlockState barrel, int x, int y, int z)
    {
        if (DaedalusGarrisons.at(plan, x, y, z) < 0)
            return barrel;
        int i = Math.floorDiv(x - plan.pos.originX(), DistrictPos.CELL);
        var room = plan.room(i, Math.floorDiv(y - 1, DistrictPos.CELL), Math.floorDiv(z - plan.pos.originZ(), DistrictPos.CELL));
        int middle = plan.pos.originX() + (room.minI() + room.maxI() + 1) * DistrictPos.CELL / 2;
        return VoidHeartBlocks.DAEDALUS_STRONGBOX.defaultBlockState()
                .setValue(DaedalusStrongboxBlock.FACING, x < middle ? Direction.EAST : Direction.WEST)
                .setValue(DaedalusStrongboxBlock.SEALED, true);
    }

    static void write(ChunkAccess chunk, long worldSeed)
    {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        var canvas = CANVAS.get();
        canvas.reset(minX, minZ);
        DistrictPlans.paint(worldSeed, canvas);

        var palette = DistrictPos.isInsideDistrict(minX, minZ)
                      ? DaedalusPalette.of(DaedalusTheme.at(DistrictPos.at(minX, minZ)))
                      : DaedalusPalette.chasm();
        var neighbours = new Neighbours(worldSeed, canvas);
        byte[] cells = canvas.cells();
        ShroudGate gate = null;
        var district = DistrictPos.isInsideDistrict(minX, minZ) ? DistrictPlans.get(worldSeed, DistrictPos.at(minX, minZ)) : null;
        UnderwayChunkWriter.write(chunk, worldSeed);
        var sections = chunk.getSections();
        int index = 0;
        for (int sectionIndex = UnderwayChunkWriter.SECTIONS; sectionIndex < sections.length; sectionIndex++)
        {
            var section = sections[sectionIndex];
            int baseY = index / (SECTION * SECTION);
            section.acquire();
            try
            {
                for (int y = 0; y < SECTION; y++)
                {
                    for (int z = 0; z < SECTION; z++)
                    {
                        for (int x = 0; x < SECTION; x++)
                        {
                            int below = index - SECTION * SECTION;
                            int material = cells[index++] & 0xFF;
                            if (baseY + y == 0 && (cells[index - 1 + SECTION * SECTION] & 0xFF) == HATCH)
                                material = HATCH;
                            if (material == AIR)
                                continue;
                            if (material == SHROUD && gate == null)
                                gate = DistrictPlans.get(worldSeed, DistrictPos.at(minX, minZ)).shroudGate();
                            var state = material == SHROUD ? ShroudBlocks.state(gate, minX + x, baseY + y, minZ + z)
                                        : DaedalusPalette.isRail(material)
                                        ? rail(palette, neighbours.railSides(minX + x, baseY + y, minZ + z, palette), canvas, material, minX + x, baseY + y, minZ + z)
                                        : palette.state(material, below >= 0 ? cells[below] & 0xFF : AIR, minX + x, baseY + y, minZ + z);
                            if (material == CACHE && district != null)
                                state = cache(district, state, minX + x, baseY + y, minZ + z);
                            section.setBlockState(x, y, z, state, false);
                            if (state.hasBlockEntity())
                            {
                                var pos = new BlockPos(minX + x, baseY + y, minZ + z);
                                addBlockEntity(chunk, pos, state);
                                if (material == CACHE && district != null && chunk.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity cache)
                                    cache.setLootTable((state.is(VoidHeartBlocks.DAEDALUS_STRONGBOX) ? STRONGBOX_LOOT : CACHE_LOOT).get(district.theme), worldSeed ^ pos.asLong());
                            }
                        }
                    }
                }
            } finally
            {
                section.release();
            }
        }
        primeHeightmaps(chunk, palette);
        if (DistrictPos.isInsideDistrict(minX, minZ))
        {
            var plan = DistrictPlans.get(worldSeed, DistrictPos.at(minX, minZ));
            growNests(chunk, canvas, plan);
            hangBulkheads(chunk, canvas, plan);
            grateIntakes(chunk, plan);
            setHorns(chunk, plan);
            bandColumns(chunk, plan);
            layStacks(chunk, plan);
            setTurntables(chunk, plan);
            setDrawers(chunk, plan);
            growAllicium(chunk, plan);
            growWeeds(chunk, plan);
            spillInk(chunk, plan);
        }
    }

    /**
     * Sets the turntable atop the column of each of a stairwell's swinging flights lying in the chunk, its quarters turned to draw one ring; the
     * north-west one leads the flight and keeps its clock.
     */
    private static void setTurntables(ChunkAccess chunk, DistrictPlan plan)
    {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        for (var flight : DaedalusFlights.inChunk(plan.flights(), minX, minZ))
        {
            for (int east = 0; east < 2; east++)
            {
                for (int south = 0; south < 2; south++)
                {
                    int x = flight.leadX() + east;
                    int z = flight.leadZ() + south;
                    if (x < minX || x >= minX + SECTION || z < minZ || z >= minZ + SECTION)
                        continue;
                    var pos = new BlockPos(x, flight.turntableY(), z);
                    var state = FlightTurntableBlock.quarter(VoidHeartBlocks.FLIGHT_TURNTABLE, east, south);
                    chunk.setBlockState(pos, state, 0);
                    if (state.getValue(FlightTurntableBlock.LEAD))
                    {
                        addBlockEntity(chunk, pos, state);
                        if (chunk.getBlockEntity(pos) instanceof SwingingFlightTile swinging)
                            swinging.lead(flight);
                    }
                }
            }
        }
    }

    /**
     * Lays the rails under each of an archive's bays of rolling stacks lying in the chunk, the first under the bay's lowest corner leading it and keeping
     * its clock, and closes each carriage's ends with panels, the crank wheel's halves at hand height and the label holder's above them.
     */
    private static void layStacks(ChunkAccess chunk, DistrictPlan plan)
    {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        for (var bay : DaedalusStacks.inChunk(plan.stacks(), minX, minZ))
        {
            for (int along = 0; along < bay.length(); along++)
            {
                if (!bay.isRail(along))
                    continue;
                for (int across = 0; across < bay.width(); across++)
                {
                    int x = bay.worldX(across, along);
                    int z = bay.worldZ(across, along);
                    if (x < minX || x >= minX + SECTION || z < minZ || z >= minZ + SECTION)
                        continue;
                    boolean lead = along == 0 && across == 0;
                    var pos = new BlockPos(x, bay.y() - 1, z);
                    var state = StackRailBlock.rail(VoidHeartBlocks.STACK_RAIL, bay, lead);
                    chunk.setBlockState(pos, state, 0);
                    if (lead)
                    {
                        addBlockEntity(chunk, pos, state);
                        if (chunk.getBlockEntity(pos) instanceof RollingStacksTile stacks)
                            stacks.lead(bay);
                    }
                }
            }
            var acrossWay = bay.alongX() ? Direction.SOUTH : Direction.EAST;
            for (int carriage = 0; carriage < bay.carriages(); carriage++)
            {
                for (int side = 0; side < DaedalusStacks.THICK; side++)
                {
                    int across = DaedalusStacks.Bay.carriageAcross(carriage, bay.aisle()) + side;
                    for (int along : new int[] { 0, bay.length() - 1 })
                    {
                        int x = bay.worldX(across, along);
                        int z = bay.worldZ(across, along);
                        if (x < minX || x >= minX + SECTION || z < minZ || z >= minZ + SECTION)
                            continue;
                        var facing = along == 0 ? (bay.alongX() ? Direction.WEST : Direction.NORTH) : (bay.alongX() ? Direction.EAST : Direction.SOUTH);
                        // Whoever faces the panel has its right toward the facing's counter-clockwise side
                        boolean right = (facing.getCounterClockWise() == acrossWay) == (side == 1);
                        for (int up = 0; up < DaedalusStacks.HEIGHT - 1; up++)
                        {
                            var part = up == WHEEL_HEIGHT || up == WHEEL_HEIGHT + 1 ? StackEndBlock.Part.of(up > WHEEL_HEIGHT, right) : StackEndBlock.Part.PLAIN;
                            chunk.setBlockState(new BlockPos(x, bay.y() + up, z), VoidHeartBlocks.STACK_END.defaultBlockState()
                                    .setValue(StackEndBlock.FACING, facing).setValue(StackEndBlock.PART, part), 0);
                        }
                    }
                }
            }
        }
    }

    /**
     * Bands the columns of each of a gallery's arc pairs with collars where they lie in the chunk, one block above the plinth. The first column's lowest
     * corner leads the pair and keeps its clock from where it lies.
     */
    private static void bandColumns(ChunkAccess chunk, DistrictPlan plan)
    {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        for (var pair : DaedalusArcs.inChunk(plan.arcs(), minX, minZ))
        {
            var axis = pair.alongX() ? Direction.Axis.X : Direction.Axis.Z;
            pair.forEachCollar((x, y, z, lead) ->
            {
                if (x < minX || x >= minX + SECTION || z < minZ || z >= minZ + SECTION)
                    return;
                var pos = new BlockPos(x, y, z);
                var state = VoidHeartBlocks.ARC_COLLAR.defaultBlockState().setValue(ArcCollarBlock.LEAD, lead).setValue(ArcCollarBlock.AXIS, axis);
                chunk.setBlockState(pos, state, 0);
                if (lead)
                    addBlockEntity(chunk, pos, state);
            });
        }
    }

    /** Sets each of the catalogue drawers of an archive's Registrar's room lying in the chunk into its wall, its front to the room. */
    private static void setDrawers(ChunkAccess chunk, DistrictPlan plan)
    {
        for (var drawer : DaedalusDrawers.inChunk(plan.drawers(), chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ()))
        {
            var pos = new BlockPos(drawer.x(), drawer.y(), drawer.z());
            var state = VoidHeartBlocks.CATALOGUE_DRAWER.defaultBlockState().setValue(CatalogueDrawerBlock.FACING, FACING[drawer.facing()]);
            chunk.setBlockState(pos, state, 0);
            addBlockEntity(chunk, pos, state);
        }
    }

    /** Grows each allicium bundle of the district lying in the chunk, with the block entity that files its dark once the chunk loads. */
    private static void growAllicium(ChunkAccess chunk, DistrictPlan plan)
    {
        for (var bundle : DaedalusAllicium.inChunk(plan.allicium(), chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ()))
        {
            var pos = new BlockPos(bundle.x(), bundle.y(), bundle.z());
            var state = net.voxelindustry.voidheart.common.content.allicium.AlliciumContent.bundle(bundle.size()).defaultBlockState()
                    .setValue(net.minecraft.world.level.block.AmethystClusterBlock.FACING, net.minecraft.core.Direction.from3DDataValue(bundle.facing()));
            chunk.setBlockState(pos, state, 0);
            addBlockEntity(chunk, pos, state);
        }
    }

    /** Spills the ink trails' stains lying in the chunk, where nothing set before them took the spot. */
    private static void spillInk(ChunkAccess chunk, DistrictPlan plan)
    {
        var pos = new BlockPos.MutableBlockPos();
        for (var stain : DaedalusInkTrail.inChunk(plan.inkTrail(), chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ()))
        {
            pos.set(stain.x(), stain.y(), stain.z());
            if (!chunk.getBlockState(pos).isAir())
                continue;
            var block = switch (stain.size())
            {
                case FAINT -> VoidHeartBlocks.INK_STAIN_FAINT;
                case SPILLED -> VoidHeartBlocks.INK_STAIN;
                case POOLED -> VoidHeartBlocks.INK_STAIN_POOLED;
            };
            var face = net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(net.minecraft.core.Direction.from3DDataValue(stain.face()));
            chunk.setBlockState(pos, block.defaultBlockState().setValue(face, true), 0);
        }
    }

    /** Sprouts the district's wild growth lying in the chunk, where nothing set before it took the spot. */
    private static void growWeeds(ChunkAccess chunk, DistrictPlan plan)
    {
        var growth = DaedalusWeeds.growthOf(plan.theme);
        if (growth == null)
            return;
        var block = net.voxelindustry.voidheart.common.content.glebe.GlebeContent.PLACE_GROWTHS.get(growth);
        var pos = new BlockPos.MutableBlockPos();
        for (var patch : DaedalusWeeds.inChunk(plan.weeds(), chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ()))
        {
            pos.set(patch.x(), patch.y(), patch.z());
            var here = chunk.getBlockState(pos);
            if (patch.wet() ? !here.is(net.minecraft.world.level.block.Blocks.WATER) : !here.isAir())
                continue;
            var face = net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(net.minecraft.core.Direction.from3DDataValue(patch.face()));
            chunk.setBlockState(pos, block.defaultBlockState().setValue(face, true)
                    .setValue(net.minecraft.world.level.block.MultifaceBlock.WATERLOGGED, patch.wet()), 0);
        }
    }

    /** Sets each of a warren's speaking horns lying in the chunk into its wall, its mouth to the passage. */
    private static void setHorns(ChunkAccess chunk, DistrictPlan plan)
    {
        for (var horn : DaedalusHorns.inChunk(plan.horns(), chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ()))
        {
            var pos = new BlockPos(horn.x(), horn.y(), horn.z());
            var state = VoidHeartBlocks.SPEAKING_HORN.defaultBlockState().setValue(SpeakingHornBlock.FACING, FACING[horn.facing()]);
            chunk.setBlockState(pos, state, 0);
            addBlockEntity(chunk, pos, state);
        }
    }

    /**
     * Sets each intake of the district's flooded rooms lying in the chunk in place of the pool's floor under it. It keeps its clock from where it lies.
     */
    private static void grateIntakes(ChunkAccess chunk, DistrictPlan plan)
    {
        for (var intake : DaedalusIntakes.inChunk(plan.intakes(), chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ()))
        {
            var pos = new BlockPos(intake.x(), intake.y(), intake.z());
            var state = VoidHeartBlocks.CISTERN_INTAKE.defaultBlockState();
            chunk.setBlockState(pos, state, 0);
            addBlockEntity(chunk, pos, state);
        }
    }

    /**
     * Sets a lintel over each column of every bulkhead doorway in the chunk, in place of the block that tops it, each with the doorway's clock. The
     * plate is let down by the lintels once the chunk ticks, so a doorway is written open whatever its clock says.
     */
    private static void hangBulkheads(ChunkAccess chunk, DaedalusCanvas canvas, DistrictPlan plan)
    {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        var bulkheads = plan.bulkheads();
        for (var bulkhead : bulkheads.all())
        {
            int cellX = plan.pos.originX() + bulkhead.i() * DistrictPos.CELL;
            int cellZ = plan.pos.originZ() + bulkhead.j() * DistrictPos.CELL;
            if (cellX < minX || cellX >= minX + SECTION || cellZ < minZ || cellZ >= minZ + SECTION)
                continue;
            int[] tallest = { 0 };
            bulkheads.forEachColumn(bulkhead, (x, z, floorY, middle) -> tallest[0] = Math.max(tallest[0], DaedalusBulkheads.openRows(canvas, x, floorY, z)));
            var facing = FACING[bulkhead.direction()];
            bulkheads.forEachColumn(bulkhead, (x, z, floorY, middle) ->
            {
                int rows = DaedalusBulkheads.openRows(canvas, x, floorY, z);
                if (rows <= 0)
                    return;
                var pos = new BlockPos(x, floorY + rows + 1, z);
                var state = VoidHeartBlocks.BULKHEAD_LINTEL.defaultBlockState().setValue(BulkheadLintelBlock.FACING, facing);
                chunk.setBlockState(pos, state, 0);
                addBlockEntity(chunk, pos, state);
                if (chunk.getBlockEntity(pos) instanceof BulkheadLintelTile lintel)
                    lintel.setup(bulkhead.seed(), tallest[0], rows, middle);
            });
        }
    }

    /**
     * A rail joined to the given sides, then shaped by what rests on it as a placed wall is: sides under a solid block stand tall, and the post rises as vanilla raises it.
     */
    private static BlockState rail(DaedalusPalette palette, int sides, DaedalusCanvas canvas, int material, int x, int y, int z)
    {
        var joined = palette.rail(sides);
        var above = palette.state(canvas.raw(x, y + 1, z), material, x, y + 1, z);
        if (above.isAir())
            return joined;
        var aboveShape = above.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).getFaceShape(Direction.DOWN);
        var state = joined;
        for (var direction : FACING)
        {
            var side = WallBlock.PROPERTY_BY_DIRECTION.get(direction);
            if (state.getValue(side) != WallSide.NONE && isCovered(aboveShape, RAIL_SIDE_TESTS.get(direction)))
                state = state.setValue(side, WallSide.TALL);
        }
        return state.setValue(WallBlock.UP, raisesPost(state, above, aboveShape));
    }

    private static boolean raisesPost(BlockState state, BlockState above, VoxelShape aboveShape)
    {
        if (above.getBlock() instanceof WallBlock && above.getValue(WallBlock.UP))
            return true;
        var north = state.getValue(WallBlock.NORTH);
        var east = state.getValue(WallBlock.EAST);
        var south = state.getValue(WallBlock.SOUTH);
        var west = state.getValue(WallBlock.WEST);
        boolean northNone = north == WallSide.NONE;
        boolean eastNone = east == WallSide.NONE;
        boolean southNone = south == WallSide.NONE;
        boolean westNone = west == WallSide.NONE;
        if (northNone && eastNone && southNone && westNone || northNone != southNone || eastNone != westNone)
            return true;
        if (north == WallSide.TALL && south == WallSide.TALL || east == WallSide.TALL && west == WallSide.TALL)
            return false;
        return above.is(BlockTags.WALL_POST_OVERRIDE) || isCovered(aboveShape, RAIL_POST_TEST);
    }

    private static boolean isCovered(VoxelShape aboveShape, VoxelShape test)
    {
        return !Shapes.joinIsNotEmpty(test, aboveShape, BooleanOp.ONLY_FIRST);
    }

    /**
     * What stands round a chunk's rails, from its own canvas or, past its edge, from a strip of the neighbouring chunk painted the first time it is read.
     */
    private static final class Neighbours
    {
        private final long worldSeed;
        private final DaedalusCanvas canvas;
        private final DaedalusCanvas[] borders = BORDERS.get();
        private int painted;

        Neighbours(long worldSeed, DaedalusCanvas canvas)
        {
            this.worldSeed = worldSeed;
            this.canvas = canvas;
        }

        int railSides(int x, int y, int z, DaedalusPalette palette)
        {
            int sides = 0;
            for (int direction = 0; direction < Compass.COUNT; direction++)
            {
                int nx = x + Compass.dx(direction);
                int nz = z + Compass.dz(direction);
                boolean inside = nx >= canvas.minX() && nx <= canvas.maxX() && nz >= canvas.minZ() && nz <= canvas.maxZ();
                int material = inside ? canvas.raw(nx, y, nz) : border(direction).raw(nx, y, nz);
                if (DaedalusPalette.isRail(material) || joins((inside ? palette : paletteAt(nx, nz)).state(material, nx, y, nz), FACING[direction].getOpposite()))
                    sides |= 1 << direction;
            }
            return sides;
        }

        private DaedalusCanvas border(int direction)
        {
            var border = borders[direction];
            if ((painted & 1 << direction) == 0)
            {
                int x = direction == Compass.EAST ? canvas.maxX() + 1 : direction == Compass.WEST ? canvas.minX() - 1 : canvas.minX();
                int z = direction == Compass.SOUTH ? canvas.maxZ() + 1 : direction == Compass.NORTH ? canvas.minZ() - 1 : canvas.minZ();
                border.reset(x, z);
                DistrictPlans.paint(worldSeed, border);
                painted |= 1 << direction;
            }
            return border;
        }

        private static DaedalusPalette paletteAt(int x, int z)
        {
            return DistrictPos.isInsideDistrict(x, z) ? DaedalusPalette.of(DaedalusTheme.at(DistrictPos.at(x, z))) : DaedalusPalette.chasm();
        }

        /**
         * The rule walls place by: other walls, bars, and any sturdy face that isn't one of the few blocks walls shun.
         */
        private static boolean joins(BlockState state, Direction face)
        {
            return state.is(BlockTags.WALLS) || state.getBlock() instanceof IronBarsBlock
                   || !Block.isExceptionForConnection(state) && state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, face);
        }
    }

    private static void growNests(ChunkAccess chunk, DaedalusCanvas canvas, DistrictPlan plan)
    {
        var taken = new HashMap<Integer, Set<Long>>();
        for (var placement : plan.mobs().inChunk(chunk.getPos().x(), chunk.getPos().z()))
        {
            if (placement.mob() != DaedalusMob.BARNACLE_NEST)
                continue;
            var spot = DaedalusMobSpots.find(canvas, plan.pos, placement, taken.computeIfAbsent(DistrictPlan.index(placement.i(), placement.k(), placement.j()), key -> new HashSet<>()));
            if (spot == null)
                continue;
            var pos = new BlockPos(spot.x(), spot.y(), spot.z());
            var state = VoidHeartBlocks.BARNACLE_NEST.defaultBlockState().setValue(BarnacleNestBlock.FACING, Direction.from3DDataValue(spot.surface()));
            chunk.setBlockState(pos, state, 0);
            addBlockEntity(chunk, pos, state);
        }
    }

    private static void addBlockEntity(ChunkAccess chunk, BlockPos pos, BlockState state)
    {
        if (state.getBlock() instanceof EntityBlock block)
        {
            var entity = block.newBlockEntity(pos, state);
            if (entity != null)
                chunk.setBlockEntity(entity);
        }
    }

    /**
     * The ceiling is the top of every column, so these need no scan.
     */
    private static void primeHeightmaps(ChunkAccess chunk, DaedalusPalette palette)
    {
        var ceiling = palette.state(BOUND, 0, 0, 0);
        var oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        var worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        for (int z = 0; z < SECTION; z++)
        {
            for (int x = 0; x < SECTION; x++)
            {
                oceanFloor.update(x, DistrictPos.TOP_Y, z, ceiling);
                worldSurface.update(x, DistrictPos.TOP_Y, z, ceiling);
            }
        }
    }
}
