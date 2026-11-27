package net.voxelindustry.voidheart.common.world.atelier;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;

import static net.voxelindustry.voidheart.common.world.atelier.AtelierMaterial.*;

/**
 * Writes the part of an atelier falling in a chunk over the Underway already written there, turned to its site. Until the door and the tube
 * gates work, the door and the vault's gate are blast gates and the lockdown gates stand open.
 */
public final class AtelierWriter
{
    private static final int SECTION = 16;
    private static final int SECTIONS = UnderwayLevels.HEIGHT / SECTION;
    private static final Direction[] FACING = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };

    private static volatile BlockState[] states;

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
                        section.setBlockState(column % SECTION, y, column / SECTION, state(site, plan, px, planY, pz), false);
                    }
                }
            } finally
            {
                section.release();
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
        if (material.isStairs())
            return states[STAIRS_NORTH.ordinal()].setValue(StairBlock.FACING, FACING[site.toWorld(material.climbDirection())]);
        return switch (material)
        {
            case RAILING -> railing(site, plan, x, y, z);
            case TUBE_GATE ->
            {
                for (var gate : plan.gates())
                    if (gate.contains(x, y, z) && gate.lockdown())
                        yield Blocks.AIR.defaultBlockState();
                yield states[TUBE_GATE.ordinal()];
            }
            default -> states[material.ordinal()];
        };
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
        var gate = VoidHeartBlocks.UNDERWAY_BLAST_GATE.defaultBlockState();
        built[AIR.ordinal()] = Blocks.AIR.defaultBlockState();
        built[SHELL.ordinal()] = ashlar;
        built[ASHLAR.ordinal()] = ashlar;
        built[ORRERY_ANCHOR.ordinal()] = ashlar;
        built[FLAGS.ordinal()] = VoidHeartBlocks.ATELIER_FLAGS.defaultBlockState();
        built[PLATE.ordinal()] = VoidHeartBlocks.ATELIER_PLATE.defaultBlockState();
        built[STAR_FLOOR.ordinal()] = VoidHeartBlocks.ATELIER_STAR_FLOOR.defaultBlockState();
        built[STEAM_BED.ordinal()] = VoidHeartBlocks.ATELIER_STEAM_BED.defaultBlockState();
        built[PANEL.ordinal()] = VoidHeartBlocks.ATELIER_PANEL.defaultBlockState();
        built[PIER.ordinal()] = VoidHeartBlocks.ATELIER_PIER.defaultBlockState();
        built[RIB.ordinal()] = brass;
        built[BAND.ordinal()] = brass;
        built[COFFER.ordinal()] = VoidHeartBlocks.ATELIER_COFFER.defaultBlockState();
        built[RAILING.ordinal()] = VoidHeartBlocks.ATELIER_RAILING.defaultBlockState();
        built[PLINTH.ordinal()] = VoidHeartBlocks.ATELIER_PLINTH.defaultBlockState();
        built[DOOR.ordinal()] = gate;
        built[TUBE_GATE.ordinal()] = gate;
        built[LOCK.ordinal()] = VoidHeartBlocks.UNDERWAY_ARMOUR.defaultBlockState();
        var stairs = VoidHeartBlocks.ATELIER_STAIRS.defaultBlockState();
        for (int direction = 0; direction < Compass.COUNT; direction++)
            built[AtelierMaterial.stairs(direction).ordinal()] = stairs.setValue(StairBlock.FACING, FACING[direction]);
        states = built;
    }
}
