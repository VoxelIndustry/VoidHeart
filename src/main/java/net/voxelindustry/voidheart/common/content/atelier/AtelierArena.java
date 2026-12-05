package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessFloor;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import org.jspecify.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

/**
 * What the fight with the Kernacian Mess does to its atelier: waking, it shuts the hall's tube gates and drops the balcony's grilles; a reset
 * lifts them and relays the star chart; its fall lifts them for good, opens and lights the vault and the study and stops the orrery.
 */
public final class AtelierArena
{
    private static final Direction[] FACING = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };
    /** The grilles drop a row at a time from the top, or rise from the bottom: so many rows, so many ticks apart. */
    public static final int GRILLE_ROWS = 3, GRILLE_ROW_TICKS = 7;
    /** A puff of dust and a clatter only every so many grilles, so a row reads as one fall. */
    private static final int DUST_EVERY = 4, CLATTER_EVERY = 24;

    private AtelierArena()
    {
    }

    public static @Nullable AtelierSite site(ServerLevel level, BlockPos pos)
    {
        return Ateliers.at(level.getSeed(), DistrictPos.at(pos.getX(), pos.getZ()));
    }

    public static BlockPos world(AtelierSite site, int x, int y, int z)
    {
        return new BlockPos(site.worldX(x, z), UnderwayLevels.MIN_Y + y, site.worldZ(x, z));
    }

    /**
     * Lets a player who fights the Mess back into the hall through a shut gate they stand before from outside, as when they fell and came back. The
     * lattice parts round them and they step through onto the hall's side.
     *
     * @return whether they were let through
     */
    public static boolean letIn(ServerLevel level, AtelierSite site, ServerPlayer player)
    {
        for (var gate : AtelierPlan.get().gates())
        {
            if (!gate.lockdown())
                continue;
            var low = world(site, gate.x0(), gate.y0(), gate.z0());
            var high = world(site, gate.x1(), gate.y1(), gate.z1());
            if (!level.isLoaded(low) || !level.getBlockState(world(site, gate.masterX(), gate.y0(), gate.masterZ())).is(AtelierContent.ATELIER_TUBE_GATE))
                continue;
            double centreX = (low.getX() + high.getX()) / 2.0 + 0.5, centreZ = (low.getZ() + high.getZ()) / 2.0 + 0.5;
            var hall = FACING[site.toWorld(gate.front())];
            double inX = hall.getStepX(), inZ = hall.getStepZ();
            double dx = player.getX() - centreX, dz = player.getZ() - centreZ;
            // How far into the hall they stand, negative outside, and how far along the gate's width
            double inward = dx * inX + dz * inZ;
            double along = dx * -inZ + dz * inX;
            double halfWidth = (Math.abs(high.getX() - low.getX()) + Math.abs(high.getZ() - low.getZ()) + 1) / 2.0;
            if (inward > -0.5 || inward < -LET_IN_REACH || Math.abs(along) > halfWidth || player.getY() < Math.min(low.getY(), high.getY()) - 0.5
                || player.getY() > Math.max(low.getY(), high.getY()))
                continue;
            double toX = centreX + inX * LET_IN_STEP - inZ * along, toZ = centreZ + inZ * LET_IN_STEP + inX * along;
            int floor = Math.min(low.getY(), high.getY());
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1, player.getZ(), 16, 0.3, 0.6, 0.3, 0.1);
            player.teleportTo(level, toX, floor, toZ, Set.of(), player.getYRot(), player.getXRot(), true);
            level.playSound(null, toX, floor, toZ, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.8F, 1.4F);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, toX, floor + 1, toZ, 16, 0.3, 0.6, 0.3, 0.1);
            return true;
        }
        return false;
    }

    /** How far out from a shut hall gate a fighter may stand to be let in, and how far past it they are set down. */
    private static final double LET_IN_REACH = 2.5;
    private static final double LET_IN_STEP  = 1.6;

    public static void lockdown(ServerLevel level, AtelierSite site, boolean shut)
    {
        gates(level, site, true, shut);
        if (level.getBlockEntity(world(site, AtelierPlan.LOCK_X, AtelierPlan.LOCK_Y, AtelierPlan.LOCK_Z)) instanceof AtelierLockTile lock)
        {
            lock.grilles(level.getGameTime(), shut);
            lock.hallGates(level, shut);
        }
        else
            for (int row = 0; row < GRILLE_ROWS; row++)
                grilleRow(level, site, row, shut);
    }

    /**
     * Drops or raises one row of the balcony's grilles, row 0 being the one against the railing, all at once or, while any of it is unloaded,
     * not at all.
     *
     * @return whether the row moved
     */
    public static boolean grilleRow(ServerLevel level, AtelierSite site, int row, boolean shut)
    {
        var grille = VoidHeartBlocks.ATELIER_GRILLE.defaultBlockState();
        int lowest = Integer.MAX_VALUE;
        for (int[] at : AtelierPlan.get().grilles())
            lowest = Math.min(lowest, at[1]);
        for (int[] at : AtelierPlan.get().grilles())
            if (at[1] == lowest + row && !level.isLoaded(world(site, at[0], at[1], at[2])))
                return false;
        int count = 0;
        for (int[] at : AtelierPlan.get().grilles())
        {
            if (at[1] != lowest + row)
                continue;
            var pos = world(site, at[0], at[1], at[2]);
            var state = level.getBlockState(pos);
            boolean moved = shut ? state.isAir() && level.setBlock(pos, grille, Block.UPDATE_ALL)
                    : state.is(VoidHeartBlocks.ATELIER_GRILLE) && level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            if (!moved)
                continue;
            if (count % DUST_EVERY == 0)
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, grille), pos.getX() + 0.5, pos.getY() + (shut ? 0.1 : 0.9), pos.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.05);
            if (count % CLATTER_EVERY == 0)
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.2F, shut ? 0.6F : 0.8F);
            count++;
        }
        return true;
    }

    /** Shuts or opens the hall's tube gates, or else the vault's, and returns how many moved. */
    public static int gates(ServerLevel level, AtelierSite site, boolean hall, boolean shut)
    {
        int moved = 0;
        for (var gate : AtelierPlan.get().gates())
        {
            if (gate.lockdown() != hall)
                continue;
            var master = world(site, gate.masterX(), gate.y0(), gate.masterZ());
            if (!level.isLoaded(master))
                continue;
            boolean isShut = level.getBlockState(master).is(AtelierContent.ATELIER_TUBE_GATE);
            if (shut && !isShut)
            {
                AtelierLattices.place(level, master, (TubeLatticeBlock) AtelierContent.ATELIER_TUBE_GATE, FACING[site.toWorld(gate.front())], true);
                moved++;
            }
            // A gate still on its way is turned back from where it has come to
            else if (isShut && level.getBlockEntity(master) instanceof TubeLatticeTile tile && (shut ? tile.shutAgain(level.getGameTime()) : tile.open(level.getGameTime())))
                moved++;
        }
        return moved;
    }

    /** @return whether every gate of the hall, or else of the vault, is loaded and shut or closing, or open or opening, as asked */
    public static boolean gatesSettled(ServerLevel level, AtelierSite site, boolean hall, boolean shut)
    {
        for (var gate : AtelierPlan.get().gates())
        {
            if (gate.lockdown() != hall)
                continue;
            var master = world(site, gate.masterX(), gate.y0(), gate.masterZ());
            if (!level.isLoaded(master))
                return false;
            boolean opening = level.getBlockEntity(master) instanceof TubeLatticeTile tile && tile.getMotion() == TubeLatticeTile.Motion.OPENING;
            boolean standing = level.getBlockState(master).is(AtelierContent.ATELIER_TUBE_GATE);
            if (shut ? !standing || opening : standing && !opening)
                return false;
        }
        return true;
    }

    /** Clears the wreck a fallen Mess left on the star chart, for a fight laid out again by hand, loading the chart's chunks if need be. */
    public static void clearWreck(ServerLevel level, AtelierSite site)
    {
        var wreck = AtelierContent.prop(AtelierProp.MESS_WRECK);
        int radius = (int) Math.ceil(AtelierPlan.ARENA_RADIUS);
        for (int y = AtelierPlan.FOUNDRY_FLOOR + 1; y <= AtelierPlan.FOUNDRY_FLOOR + 4; y++)
            for (int z = AtelierPlan.CENTRE_Z - radius; z <= AtelierPlan.CENTRE_Z + radius; z++)
                for (int x = AtelierPlan.CENTRE_X - radius; x <= AtelierPlan.CENTRE_X + radius; x++)
                {
                    var pos = world(site, x, y, z);
                    if (level.getBlockState(pos).is(wreck))
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
    }

    public static void relay(ServerLevel level, AtelierSite site)
    {
        for (int z = 0; z < AtelierPlan.LENGTH; z++)
        {
            for (int x = 0; x < AtelierPlan.WIDTH; x++)
            {
                if (!AtelierPlan.onStarFloor(x, z))
                    continue;
                var pos = world(site, x, AtelierPlan.FOUNDRY_FLOOR, z);
                var state = level.getBlockState(pos);
                if (state.getBlock() instanceof AtelierStarFloorBlock && state.getValue(AtelierStarFloorBlock.CRACK) != MessFloor.WHOLE)
                {
                    level.setBlock(pos, state.setValue(AtelierStarFloorBlock.CRACK, MessFloor.WHOLE), Block.UPDATE_CLIENTS);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 4, 0.3, 0.05, 0.3, 0);
                }
            }
        }
    }

    public static void reset(ServerLevel level, AtelierSite site)
    {
        if (level.getBlockEntity(world(site, AtelierPlan.LOCK_X, AtelierPlan.LOCK_Y, AtelierPlan.LOCK_Z)) instanceof AtelierLockTile lock)
            lock.forgetTheFall();
        lockdown(level, site, false);
        relay(level, site);
        if (level.getBlockEntity(orrery(site)) instanceof AtelierOrreryTile orrery)
            orrery.calm();
    }

    public static void fallen(ServerLevel level, AtelierSite site, Set<UUID> witnesses)
    {
        lockdown(level, site, false);
        gates(level, site, false, false);
        if (level.getBlockEntity(orrery(site)) instanceof AtelierOrreryTile orrery)
            orrery.stop(level.getGameTime());
        if (level.getBlockEntity(world(site, AtelierPlan.LOCK_X, AtelierPlan.LOCK_Y, AtelierPlan.LOCK_Z)) instanceof AtelierLockTile lock)
            lock.lightAfterTheFight(level);
        var records = AtelierRecords.get(level);
        if (records != null)
            records.fall(site, witnesses);
    }

    private static BlockPos orrery(AtelierSite site)
    {
        return world(site, AtelierPlan.CENTRE_X, AtelierPlan.ORRERY_Y, AtelierPlan.CENTRE_Z);
    }

    /** Leaves the Mess's wreck centred where it stood, on clear floor only, turned to a {@link Compass} facing. */
    public static void wreck(ServerLevel level, BlockPos middle, int facing)
    {
        var prop = AtelierProp.MESS_WRECK;
        var block = (AtelierPropBlock) AtelierContent.prop(prop);
        int[] centre = prop.turned(prop.width() / 2, prop.depth() / 2, facing);
        for (var piece : prop.pieces())
        {
            int[] at = prop.turned(piece.x(), piece.z(), facing);
            var pos = middle.offset(at[0] - centre[0], piece.y(), at[1] - centre[1]);
            if (!level.getBlockState(pos).canBeReplaced())
                continue;
            var state = block.defaultBlockState().setValue(AtelierPropBlock.FACING, FACING[facing]);
            if (block.pieceProperty() != null)
                state = state.setValue(block.pieceProperty(), piece.index());
            level.setBlock(pos, state, Block.UPDATE_ALL);
        }
    }
}
