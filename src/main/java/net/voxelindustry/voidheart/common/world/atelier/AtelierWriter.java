package net.voxelindustry.voidheart.common.world.atelier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.atelier.AtelierLockBlock;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPropBlock;
import net.voxelindustry.voidheart.common.content.atelier.TubeLatticeBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayPropBlock;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.common.world.atelier.AtelierMaterial.*;

/**
 * Writes the part of an atelier falling in a chunk over the Underway already written there, turned to its site: its door shut, its lock empty,
 * the vault's gate shut and the gates that close the hall in a fight open.
 */
public final class AtelierWriter
{
    private static final int SECTION = 16;
    private static final int WINDOW_LIGHT = 13;
    private static final int SECTIONS = UnderwayLevels.HEIGHT / SECTION;
    private static final Direction[] FACING = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };

    private static volatile BlockState[] states;
    /** Each prop's blocks by piece and then the way they face in the world. */
    private static BlockState[][][] propStates;
    private static BlockState[][] underwayPropStates;

    private AtelierWriter()
    {
    }

    public static void write(ChunkAccess chunk, long seed)
    {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        if (!DistrictPos.isInsideDistrict(minX, minZ))
            return;
        var site = Ateliers.at(seed, DistrictPos.at(minX, minZ));
        if (site == null)
            return;
        var plan = AtelierPlan.get();
        if (states == null)
            prepare();

        int[] planX = new int[SECTION * SECTION];
        int[] planZ = new int[SECTION * SECTION];
        boolean any = false;
        for (int z = 0; z < SECTION; z++)
        {
            for (int x = 0; x < SECTION; x++)
            {
                int column = z * SECTION + x;
                planX[column] = site.planX(minX + x, minZ + z);
                planZ[column] = site.planZ(minX + x, minZ + z);
                any |= AtelierPlan.inside(planX[column], 0, planZ[column]);
            }
        }
        if (!any)
            return;

        var sections = chunk.getSections();
        var holders = new ArrayList<BlockPos>();
        for (int index = 0; index < SECTIONS; index++)
        {
            var section = sections[index];
            section.acquire();
            try
            {
                for (int y = 0; y < SECTION; y++)
                {
                    int planY = index * SECTION + y;
                    for (int column = 0; column < SECTION * SECTION; column++)
                    {
                        int px = planX[column], pz = planZ[column];
                        if (!AtelierPlan.inside(px, planY, pz))
                            continue;
                        var state = state(site, plan, px, planY, pz);
                        section.setBlockState(column % SECTION, y, column / SECTION, state, false);
                        if (state.hasBlockEntity())
                            holders.add(new BlockPos(minX + column % SECTION, UnderwayLevels.MIN_Y + planY, minZ + column / SECTION));
                    }
                }
            } finally
            {
                section.release();
            }
        }
        for (var pos : holders)
        {
            var state = chunk.getBlockState(pos);
            if (state.getBlock() instanceof EntityBlock block)
            {
                var entity = block.newBlockEntity(pos, state);
                if (entity != null)
                    chunk.setBlockEntity(entity);
            }
        }
    }

    /** @return the block an atelier is generated with at a place of its plan, before the door or gates are worked */
    public static BlockState stateAt(AtelierSite site, int x, int y, int z)
    {
        if (states == null)
            prepare();
        return state(site, AtelierPlan.get(), x, y, z);
    }

    private static BlockState state(AtelierSite site, AtelierPlan plan, int x, int y, int z)
    {
        var material = plan.material(x, y, z);
        if (material == AIR)
        {
            int placed = plan.prop(x, y, z);
            if (placed != AtelierPlan.NO_PROP)
            {
                int facing = site.toWorld(AtelierPlan.propFacing(placed));
                if (AtelierPlan.isUnderwayProp(placed))
                    return underwayPropStates[AtelierPlan.propOrdinal(placed)][facing];
                var state = propStates[AtelierPlan.propOrdinal(placed)][AtelierPlan.propPiece(placed)][facing];
                // Lamps inside the door are dark until the Core's power reaches them
                if (state.hasProperty(AtelierPropBlock.LIT) && !AtelierWaking.outside(z))
                    return state.setValue(AtelierPropBlock.LIT, false);
                return state;
            }
            if (plan.material(x, y - 1, z) == SOIL && AtelierPlan.blooms(x, z))
                return AtelierContent.ASPHODEL.defaultBlockState();
        }
        if (material.isStairs())
            return states[STAIRS_NORTH.ordinal()].setValue(StairBlock.FACING, FACING[site.toWorld(material.climbDirection())]);
        return switch (material)
        {
            case RAILING -> railing(site, plan, x, y, z);
            case DOOR -> lattice(AtelierContent.ATELIER_DOOR, site, AtelierPlan.DOOR_FRONT, x == AtelierPlan.DOOR_MASTER_X && y == AtelierPlan.DOOR_Y0);
            case LOCK -> AtelierContent.ATELIER_LOCK.defaultBlockState().setValue(AtelierLockBlock.FACING, FACING[site.toWorld(AtelierPlan.DOOR_FRONT)]);
            case TUBE_GATE ->
            {
                for (var gate : plan.gates())
                {
                    if (!gate.contains(x, y, z))
                        continue;
                    if (gate.lockdown())
                        yield Blocks.AIR.defaultBlockState();
                    yield lattice(AtelierContent.ATELIER_TUBE_GATE, site, gate.front(), x == gate.masterX() && y == gate.y0() && z == gate.masterZ());
                }
                yield Blocks.AIR.defaultBlockState();
            }
            case WINDOW -> StainedGlassContent.state(AtelierPlan.WINDOW_GLASS, site.toWorld(AtelierPlan.WINDOW_GLASS.facing()), AtelierPlan.WINDOW_GLASS.tileAt(x, y, z));
            default -> states[material.ordinal()];
        };
    }

    private static BlockState lattice(Block block, AtelierSite site, int front, boolean master)
    {
        return block.defaultBlockState().setValue(TubeLatticeBlock.FACING, FACING[site.toWorld(front)]).setValue(TubeLatticeBlock.MASTER, master);
    }

    /** A railing joins whatever railing or wall stands beside it, each side turned from the plan to the world. */
    private static BlockState railing(AtelierSite site, AtelierPlan plan, int x, int y, int z)
    {
        var state = states[RAILING.ordinal()];
        for (int direction = 0; direction < Compass.COUNT; direction++)
        {
            var beside = plan.material(x + Compass.dx(direction), y, z + Compass.dz(direction));
            boolean joins = beside == RAILING || beside != AIR && !beside.isStairs();
            var property = switch (FACING[site.toWorld(direction)])
            {
                case NORTH -> FenceBlock.NORTH;
                case EAST -> FenceBlock.EAST;
                case SOUTH -> FenceBlock.SOUTH;
                default -> FenceBlock.WEST;
            };
            state = state.setValue(property, joins);
        }
        return state;
    }

    private static synchronized void prepare()
    {
        if (states != null)
            return;
        var built = new BlockState[AtelierMaterial.values().length];
        var ashlar = VoidHeartBlocks.ATELIER_ASHLAR.defaultBlockState();
        var brass = VoidHeartBlocks.ATELIER_BRASS.defaultBlockState();
        built[AIR.ordinal()] = Blocks.AIR.defaultBlockState();
        built[SHELL.ordinal()] = ashlar;
        built[ASHLAR.ordinal()] = ashlar;
        built[ORRERY_ANCHOR.ordinal()] = AtelierContent.ATELIER_ORRERY.defaultBlockState();
        built[FLAGS.ordinal()] = VoidHeartBlocks.ATELIER_FLAGS.defaultBlockState();
        built[PLATE.ordinal()] = VoidHeartBlocks.ATELIER_PLATE.defaultBlockState();
        built[STAR_FLOOR.ordinal()] = VoidHeartBlocks.ATELIER_STAR_FLOOR.defaultBlockState();
        built[STEAM_BED.ordinal()] = VoidHeartBlocks.ATELIER_STEAM_BED.defaultBlockState();
        built[PANEL.ordinal()] = VoidHeartBlocks.ATELIER_PANEL.defaultBlockState();
        built[PIER.ordinal()] = VoidHeartBlocks.ATELIER_PIER.defaultBlockState();
        built[RIB.ordinal()] = brass;
        built[BAND.ordinal()] = brass;
        built[COFFER.ordinal()] = VoidHeartBlocks.ATELIER_COFFER.defaultBlockState();
        built[CORNICE.ordinal()] = VoidHeartBlocks.ATELIER_CORNICE.defaultBlockState();
        built[RAILING.ordinal()] = VoidHeartBlocks.ATELIER_RAILING.defaultBlockState();
        built[PLINTH.ordinal()] = VoidHeartBlocks.ATELIER_PLINTH.defaultBlockState();
        built[WINDOW_HOLLOW.ordinal()] = StainedGlassContent.glow(WINDOW_LIGHT);
        built[SOIL.ordinal()] = Blocks.GRASS_BLOCK.defaultBlockState();
        var stairs = VoidHeartBlocks.ATELIER_STAIRS.defaultBlockState();
        for (int direction = 0; direction < Compass.COUNT; direction++)
            built[AtelierMaterial.stairs(direction).ordinal()] = stairs.setValue(StairBlock.FACING, FACING[direction]);
        var props = AtelierProp.values();
        var builtProps = new BlockState[props.length][][];
        for (var prop : props)
        {
            var block = (AtelierPropBlock) AtelierContent.prop(prop);
            builtProps[prop.ordinal()] = new BlockState[prop.pieceCount()][FACING.length];
            for (var piece : prop.pieces())
            {
                for (int facing = 0; facing < FACING.length; facing++)
                {
                    var state = block.defaultBlockState().setValue(AtelierPropBlock.FACING, FACING[facing]);
                    if (block.pieceProperty() != null)
                        state = state.setValue(block.pieceProperty(), piece.index());
                    builtProps[prop.ordinal()][piece.index()][facing] = state;
                }
            }
        }
        var underway = UnderwayProp.values();
        var builtUnderway = new BlockState[underway.length][FACING.length];
        for (var prop : underway)
            for (int facing = 0; facing < FACING.length; facing++)
                builtUnderway[prop.ordinal()][facing] = VoidHeartBlocks.underwayProp(prop).defaultBlockState().setValue(UnderwayPropBlock.FACING, FACING[facing]);
        propStates = builtProps;
        underwayPropStates = builtUnderway;
        states = built;
    }
}
