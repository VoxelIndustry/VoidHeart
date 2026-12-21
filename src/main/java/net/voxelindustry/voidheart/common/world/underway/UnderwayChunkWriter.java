package net.voxelindustry.voidheart.common.world.underway;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.storage.loot.LootTable;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.PlaceGrowth;
import net.voxelindustry.voidheart.common.content.underway.UnderwayArrowSignBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayCrateBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayLockerBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayEmbrasureBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayMosaicBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayCellBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayMainBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySurgeDoorBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayPropBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayTrackBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.atelier.AtelierWriter;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusHash;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Writes the Underway into the lowest sections of a Daedalus chunk at the terrain step, straight into the sections as the districts above are.
 * <p>
 * Walls and ceilings are mostly concrete showing the boards it was poured between, floors mostly smooth, with stains and cracks here and there and many more cracks where the region collapsed.
 */
public final class UnderwayChunkWriter
{
    private static final int SECTION = 16;
    /** How many of a chunk's sections, from its lowest, belong to the Underway. */
    public static final int SECTIONS = UnderwayLevels.HEIGHT / SECTION;

    private static final Direction[] FACING = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };
    private static final int PERCENT = 100;
    private static final int RIB_MASK = 7;
    private static final int RIB_AT = 4;
    private static final int WALL_CRACKED = 5;
    private static final int WALL_CRACKED_COLLAPSED = 25;
    private static final int WALL_FORMED = 70;
    private static final int WALL_STAINED = 10;
    private static final int FLOOR_CRACKED = 3;
    private static final int FLOOR_CRACKED_COLLAPSED = 15;
    private static final int FLOOR_STAINED = 12;
    /** Stains spread over patches of this many blocks rather than falling block by block. */
    private static final int STAIN = 3;
    private static final long SALT = 0x554E44455243L;
    /** The canvas reaches a block past the chunk on every side, so what a block takes from its neighbours is the same at the chunk's edge. */
    private static final int MARGIN = 1;
    private static final ThreadLocal<UnderwayCanvas> CANVAS = ThreadLocal.withInitial(() -> new UnderwayCanvas(SECTION + 2 * MARGIN, SECTION + 2 * MARGIN));
    private static BlockState[] props;
    /** A sealed locker and a crate, each facing every compass direction. */
    private static BlockState[] lockers;
    /** Condensate moss on each compass side's wall. */
    private static BlockState[] moss;
    private static BlockState[] crates;
    private static BlockState[] surgeDoors;
    /** What a locker holds by the level it stands on, the deeper the richer. */
    private static final ResourceKey<LootTable>[] LOCKER_LOOT = lockerLoot();
    /** What a locker holds in a fort that was never breached, whatever its level. */
    private static final ResourceKey<LootTable> SEALED_LOCKER_LOOT = loot("chests/underway_locker/sealed");
    private static final ResourceKey<LootTable> CRATE_LOOT = loot("chests/underway_crate");
    /** Each tile of a temple's mosaic, whole then chipped. */
    private static BlockState[] mosaic;
    /** Written last and volatile, so whoever sees it also sees the props. */
    private static volatile BlockState[] materials;

    private UnderwayChunkWriter()
    {
    }

    public static void write(ChunkAccess chunk, long seed)
    {
        if (materials == null)
            prepare();
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        var canvas = CANVAS.get();
        canvas.reset(minX - MARGIN, minZ - MARGIN);
        UnderwayPlans.paint(seed, canvas);
        boolean collapsed = UnderwayNetwork.regionRuin(seed, DistrictPos.at(minX, minZ)) == UnderwayRuin.COLLAPSED;
        // A chunk lies in one district, or in a chasm where no fort stands
        boolean sealed = DistrictPos.isInsideDistrict(minX, minZ) && UnderwayNetwork.ruinAt(seed, DistrictPos.at(minX, minZ)) == UnderwayRuin.SEALED;

        var sections = chunk.getSections();
        for (int index = 0; index < SECTIONS; index++)
        {
            var section = sections[index];
            int baseY = UnderwayLevels.MIN_Y + index * SECTION;
            section.acquire();
            try
            {
                for (int y = 0; y < SECTION; y++)
                {
                    for (int z = 0; z < SECTION; z++)
                    {
                        for (int x = 0; x < SECTION; x++)
                        {
                            var state = state(canvas, minX + x, baseY + y, minZ + z, collapsed, sealed, seed);
                            if (state == null)
                                continue;
                            section.setBlockState(x, y, z, state, false);
                            var material = canvas.get(minX + x, baseY + y, minZ + z);
                            if (material.isCache())
                                stock(chunk, new BlockPos(minX + x, baseY + y, minZ + z), state, material, sealed, seed);
                        }
                    }
                }
            } finally
            {
                section.release();
            }
        }
        AtelierWriter.write(chunk, seed);
    }

    /** Gives a locker or a crate its block entity, holding the loot table it rolls on first opening. */
    private static void stock(ChunkAccess chunk, BlockPos pos, BlockState state, UnderwayMaterial material, boolean sealed, long seed)
    {
        if (!(state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock block) || !(block.newBlockEntity(pos, state) instanceof RandomizableContainerBlockEntity cache))
            return;
        chunk.setBlockEntity(cache);
        ResourceKey<LootTable> loot;
        if (material == UnderwayMaterial.CRATE)
            loot = CRATE_LOOT;
        else
            loot = sealed ? SEALED_LOCKER_LOOT : LOCKER_LOOT[UnderwaySection.at(pos.getY()).ordinal()];
        cache.setLootTable(loot, seed ^ pos.asLong());
    }

    @SuppressWarnings("unchecked")
    private static ResourceKey<LootTable>[] lockerLoot()
    {
        var sections = UnderwaySection.values();
        var tables = new ResourceKey[sections.length];
        for (var section : sections)
            tables[section.ordinal()] = loot("chests/underway_locker/" + section.name().toLowerCase(java.util.Locale.ROOT));
        return tables;
    }

    private static ResourceKey<LootTable> loot(String path)
    {
        return ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, path));
    }

    /** @return the block at a place of the canvas, or null for air */
    private static BlockState state(UnderwayCanvas canvas, int x, int y, int z, boolean collapsed, boolean sealed, long seed)
    {
        var material = canvas.get(x, y, z);
        return switch (material)
        {
            case AIR ->
            {
                var prop = canvas.propAt(x, y, z);
                if (prop != null)
                {
                    var written = props[prop.ordinal() * FACING.length + canvas.propFacing(x, y, z)];
                    if (prop == UnderwayProp.ARROW_SIGN)
                        yield UnderwayArrowSignBlock.written(written, UnderwaySignGuide.at(seed, x, y, z));
                    // A fort's cell cases are armed, but not those the flood has reached
                    if (UnderwayCellBlock.isCell(prop) && isFlooded(canvas, x, y, z))
                        yield written.setValue(UnderwayCellBlock.ARMED, false);
                    // A drowned main holds no steam, whether its section has power or not
                    yield UnderwayMainBlock.isMain(prop) && isFlooded(canvas, x, y, z) ? written.setValue(UnderwayMainBlock.PRESSURE, UnderwayMainBlock.Pressure.SPENT) : written;
                }
                int mossWall = UnderwayMoss.wallSide(canvas, x, y, z);
                if (mossWall >= 0)
                    yield moss[mossWall];
                yield tie(canvas, x, y, z);
            }
            case SHELL -> rib(canvas, x, y, z) ? materials[UnderwayMaterial.STEEL.ordinal()] : concrete(x, y, z, collapsed ? WALL_CRACKED_COLLAPSED : WALL_CRACKED, WALL_FORMED, WALL_STAINED);
            case FLOOR -> concrete(x, y, z, collapsed ? FLOOR_CRACKED_COLLAPSED : FLOOR_CRACKED, 0, FLOOR_STAINED);
            case TRUNK_RAIL_X, TRUNK_RAIL_Z, FEEDER_RAIL_X, FEEDER_RAIL_Z -> materials[material.ordinal()].setValue(UnderwayTrackBlock.WATERLOGGED, canvas.get(x, y + 1, z) == UnderwayMaterial.WATER);
            // Stairs that the flood reaches hold its water rather than a pocket of air
            case STAIRS_NORTH, STAIRS_EAST, STAIRS_SOUTH, STAIRS_WEST -> materials[material.ordinal()].setValue(StairBlock.WATERLOGGED, isFlooded(canvas, x, y, z));
            case DOOR ->
            {
                // A door beside it is the other leaf of the same doorway, not the way through, and it says which way the doorway runs better than the air
                // beside a leaf, which a leaf at a gallery's corner has on two sides
                boolean pairAlongX = canvas.get(x - 1, y, z) == UnderwayMaterial.DOOR || canvas.get(x + 1, y, z) == UnderwayMaterial.DOOR;
                boolean pairAlongZ = canvas.get(x, y, z - 1) == UnderwayMaterial.DOOR || canvas.get(x, y, z + 1) == UnderwayMaterial.DOOR;
                boolean alongX = pairAlongZ || !pairAlongX && (isWayThrough(canvas.get(x - 1, y, z)) || isWayThrough(canvas.get(x + 1, y, z)));
                boolean upper = canvas.get(x, y - 1, z) == UnderwayMaterial.DOOR;
                // The two leaves of a double door hang from its jambs and meet in the middle
                boolean hingeRight = canvas.get(alongX ? x : x + 1, y, alongX ? z - 1 : z) == UnderwayMaterial.DOOR;
                yield materials[material.ordinal()].setValue(DoorBlock.FACING, alongX ? Direction.EAST : Direction.SOUTH).setValue(DoorBlock.HALF, upper ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER)
                        .setValue(DoorBlock.HINGE, hingeRight ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT);
            }
            case LOCKER -> lockers[canvas.propFacing(x, y, z)];
            case CRATE -> crates[canvas.propFacing(x, y, z)];
            case SURGE_DOOR ->
            {
                int facing = canvas.propFacing(x, y, z);
                // Seen from the gallery, the left leaf is the one clockwise of the way the door faces
                var left = FACING[(facing + 1) % FACING.length];
                boolean right = canvas.get(x + left.getStepX(), y, z + left.getStepZ()) == UnderwayMaterial.SURGE_DOOR;
                int row = canvas.get(x, y - 1, z) != UnderwayMaterial.SURGE_DOOR ? 0 : canvas.get(x, y - 2, z) != UnderwayMaterial.SURGE_DOOR ? 1 : 2;
                yield surgeDoors[facing * 2 + (canvas.surgeSweepsClockwise(x, y, z) ? 1 : 0)].setValue(UnderwaySurgeDoorBlock.LEAF, right ? 1 : 0).setValue(UnderwaySurgeDoorBlock.ROW, row);
            }
            case MOSAIC ->
            {
                int tile = canvas.mosaicTile(x, y, z);
                var written = mosaic[tile * 2 + (canvas.isMosaicChipped(x, y, z) ? 1 : 0)];
                // The faithful left their ink on the way through: still wet where the fort was sealed, dried and worn where it fell
                yield MosaicDoor.holdsTile(tile) ? written.setValue(UnderwayMosaicBlock.INK, sealed ? UnderwayMosaicBlock.Ink.FRESH : UnderwayMosaicBlock.Ink.FADED) : written;
            }
            case EMBRASURE ->
            {
                // A guard room's door leaf beside its slit lies in the wall, not on the way the slit looks
                boolean alongX = isWayThrough(canvas.get(x - 1, y, z)) || isWayThrough(canvas.get(x + 1, y, z));
                yield materials[material.ordinal()].setValue(UnderwayEmbrasureBlock.AXIS, alongX ? Direction.Axis.X : Direction.Axis.Z);
            }
            default -> materials[material.ordinal()];
        };
    }

    private static boolean isFlooded(UnderwayCanvas canvas, int x, int y, int z)
    {
        return canvas.get(x, y + 1, z) == UnderwayMaterial.WATER || canvas.get(x - 1, y, z) == UnderwayMaterial.WATER || canvas.get(x + 1, y, z) == UnderwayMaterial.WATER
                || canvas.get(x, y, z - 1) == UnderwayMaterial.WATER || canvas.get(x, y, z + 1) == UnderwayMaterial.WATER;
    }

    private static boolean isWayThrough(UnderwayMaterial material)
    {
        return material.isOpen() && material != UnderwayMaterial.DOOR;
    }

    /** @return ties in the gap between the two rails of a trunk track, or null */
    private static BlockState tie(UnderwayCanvas canvas, int x, int y, int z)
    {
        if (canvas.get(x, y, z - 1) == UnderwayMaterial.TRUNK_RAIL_X && canvas.get(x, y, z + 1) == UnderwayMaterial.TRUNK_RAIL_X)
            return VoidHeartBlocks.UNDERWAY_TRACK_TIE.defaultBlockState().setValue(UnderwayTrackBlock.AXIS, Direction.Axis.X);
        if (canvas.get(x - 1, y, z) == UnderwayMaterial.TRUNK_RAIL_Z && canvas.get(x + 1, y, z) == UnderwayMaterial.TRUNK_RAIL_Z)
            return VoidHeartBlocks.UNDERWAY_TRACK_TIE.defaultBlockState();
        return null;
    }

    /** @return whether an iron rib crosses the stone here: one stands in the middle of every lattice cell, up the walls and across the ceilings */
    static boolean rib(UnderwayCanvas canvas, int x, int y, int z)
    {
        boolean acrossX = (x & RIB_MASK) == RIB_AT;
        boolean acrossZ = (z & RIB_MASK) == RIB_AT;
        if (!acrossX && !acrossZ)
            return false;
        if (canvas.get(x, y - 1, z).isOpen())
            return true;
        return acrossX && (canvas.get(x, y, z - 1).isOpen() || canvas.get(x, y, z + 1).isOpen()) || acrossZ && (canvas.get(x - 1, y, z).isOpen() || canvas.get(x + 1, y, z).isOpen());
    }

    private static BlockState concrete(int x, int y, int z, int cracked, int formed, int stained)
    {
        if (DaedalusHash.pick(DaedalusHash.mix(Math.floorDiv(y, STAIN), Math.floorDiv(x, STAIN), Math.floorDiv(z, STAIN), SALT), PERCENT) < stained)
            return VoidHeartBlocks.UNDERWAY_STAINED_CONCRETE.defaultBlockState();
        int roll = DaedalusHash.pick(DaedalusHash.mix(y, x, z, SALT), PERCENT);
        if (roll < cracked)
            return VoidHeartBlocks.UNDERWAY_CRACKED_CONCRETE.defaultBlockState();
        return (roll < cracked + formed ? VoidHeartBlocks.UNDERWAY_FORMED_CONCRETE : VoidHeartBlocks.UNDERWAY_CONCRETE).defaultBlockState();
    }

    private static synchronized void prepare()
    {
        var all = UnderwayProp.values();
        var propStates = new BlockState[all.length * FACING.length];
        for (var prop : all)
        {
            for (int facing = 0; facing < FACING.length; facing++)
            {
                var state = VoidHeartBlocks.underwayProp(prop).defaultBlockState().setValue(UnderwayPropBlock.FACING, FACING[facing]);
                propStates[prop.ordinal() * FACING.length + facing] = UnderwayCellBlock.isCell(prop) ? state.setValue(UnderwayCellBlock.ARMED, true) : state;
            }
        }
        props = propStates;
        var lockerStates = new BlockState[FACING.length];
        var crateStates = new BlockState[FACING.length];
        for (int facing = 0; facing < FACING.length; facing++)
        {
            lockerStates[facing] = VoidHeartBlocks.UNDERWAY_LOCKER.defaultBlockState().setValue(UnderwayLockerBlock.FACING, FACING[facing]).setValue(UnderwayLockerBlock.SEALED, true);
            crateStates[facing] = VoidHeartBlocks.UNDERWAY_CRATE.defaultBlockState().setValue(UnderwayCrateBlock.FACING, FACING[facing]);
        }
        lockers = lockerStates;
        crates = crateStates;
        var mossStates = new BlockState[FACING.length];
        var mossBlock = GlebeContent.PLACE_GROWTHS.get(PlaceGrowth.CONDENSATE_MOSS);
        for (int facing = 0; facing < FACING.length; facing++)
            mossStates[facing] = mossBlock.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(FACING[facing]), true);
        moss = mossStates;
        var surgeDoorStates = new BlockState[FACING.length * 2];
        for (int facing = 0; facing < FACING.length; facing++)
        {
            for (int sweep = 0; sweep < 2; sweep++)
                surgeDoorStates[facing * 2 + sweep] = VoidHeartBlocks.UNDERWAY_SURGE_DOOR.defaultBlockState().setValue(UnderwaySurgeDoorBlock.FACING, FACING[facing])
                        .setValue(UnderwaySurgeDoorBlock.SWEEPS_CLOCKWISE, sweep == 1);
        }
        surgeDoors = surgeDoorStates;
        var tiles = new BlockState[UnderwayMosaicBlock.TILES * 2];
        for (int tile = 0; tile < UnderwayMosaicBlock.TILES; tile++)
        {
            var whole = VoidHeartBlocks.UNDERWAY_MOSAIC.defaultBlockState().setValue(UnderwayMosaicBlock.TILE, tile);
            tiles[tile * 2] = whole;
            tiles[tile * 2 + 1] = whole.setValue(UnderwayMosaicBlock.CHIPPED, true);
        }
        mosaic = tiles;

        var states = new BlockState[UnderwayMaterial.values().length];
        var armour = VoidHeartBlocks.UNDERWAY_ARMOUR.defaultBlockState();
        var stairs = VoidHeartBlocks.UNDERWAY_STEEL_STAIRS.defaultBlockState();
        var trunk = VoidHeartBlocks.UNDERWAY_TRUNK_RAIL.defaultBlockState();
        var feeder = VoidHeartBlocks.UNDERWAY_FEEDER_RAIL.defaultBlockState();
        states[UnderwayMaterial.ROCK.ordinal()] = VoidHeartBlocks.POCKET_WALL.defaultBlockState();
        states[UnderwayMaterial.PLATFORM.ordinal()] = VoidHeartBlocks.UNDERWAY_FORMED_CONCRETE.defaultBlockState();
        states[UnderwayMaterial.BALLAST.ordinal()] = VoidHeartBlocks.UNDERWAY_BALLAST.defaultBlockState();
        states[UnderwayMaterial.STEEL.ordinal()] = armour;
        states[UnderwayMaterial.COLUMN.ordinal()] = armour;
        var hazard = VoidHeartBlocks.UNDERWAY_HAZARD_ARMOUR.defaultBlockState();
        states[UnderwayMaterial.HAZARD.ordinal()] = hazard;
        states[UnderwayMaterial.HAZARD_X.ordinal()] = hazard.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        states[UnderwayMaterial.HAZARD_Z.ordinal()] = hazard.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        states[UnderwayMaterial.GATE.ordinal()] = VoidHeartBlocks.UNDERWAY_BLAST_GATE.defaultBlockState();
        states[UnderwayMaterial.GRATING.ordinal()] = VoidHeartBlocks.UNDERWAY_GRATING.defaultBlockState();
        for (int direction = 0; direction < FACING.length; direction++)
            states[UnderwayMaterial.stairs(direction).ordinal()] = stairs.setValue(StairBlock.FACING, FACING[direction]);
        states[UnderwayMaterial.TRUNK_RAIL_X.ordinal()] = trunk.setValue(UnderwayTrackBlock.AXIS, Direction.Axis.X);
        states[UnderwayMaterial.TRUNK_RAIL_Z.ordinal()] = trunk;
        states[UnderwayMaterial.FEEDER_RAIL_X.ordinal()] = feeder.setValue(UnderwayTrackBlock.AXIS, Direction.Axis.X);
        states[UnderwayMaterial.FEEDER_RAIL_Z.ordinal()] = feeder;
        states[UnderwayMaterial.DOOR.ordinal()] = VoidHeartBlocks.UNDERWAY_DOOR.defaultBlockState();
        states[UnderwayMaterial.EMBRASURE.ordinal()] = VoidHeartBlocks.UNDERWAY_EMBRASURE.defaultBlockState();
        states[UnderwayMaterial.SHUTTER.ordinal()] = VoidHeartBlocks.UNDERWAY_SHUTTER.defaultBlockState();
        states[UnderwayMaterial.LAMP.ordinal()] = propStates[UnderwayProp.CEILING_LAMP_LIT.ordinal() * FACING.length];
        states[UnderwayMaterial.EMERGENCY_LAMP.ordinal()] = propStates[UnderwayProp.EMERGENCY_LAMP.ordinal() * FACING.length];
        states[UnderwayMaterial.RUBBLE.ordinal()] = VoidHeartBlocks.UNDERWAY_RUBBLE.defaultBlockState();
        states[UnderwayMaterial.WATER.ordinal()] = Blocks.WATER.defaultBlockState();
        states[UnderwayMaterial.VOID.ordinal()] = VoidHeartBlocks.VOIDSTONE_WRITHING.defaultBlockState();
        states[UnderwayMaterial.MOSAIC_BED.ordinal()] = VoidHeartBlocks.UNDERWAY_MOSAIC_BED.defaultBlockState();
        materials = states;
    }
}
