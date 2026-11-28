package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
 * What the fight with the Kernacian Mess does to its atelier. Waking, it locks the hall down: tube gates shut the way in and brass grilles drop
 * along the balcony. A reset lifts the lockdown and relays the star chart. Its fall lifts the lockdown for good, opens the vault, lights the vault
 * and the study, brings the orrery to a stop, and leaves the vault a share for each who saw it.
 */
public final class AtelierArena
{
    private static final Direction[] FACING = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };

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

    /** Shuts or opens the hall's tube gates and drops or raises the balcony's grilles. */
    public static void lockdown(ServerLevel level, AtelierSite site, boolean shut)
    {
        gates(level, site, true, shut);
        var grille = VoidHeartBlocks.ATELIER_GRILLE.defaultBlockState();
        boolean any = false;
        for (int[] at : AtelierPlan.get().grilles())
        {
            var pos = world(site, at[0], at[1], at[2]);
            if (!level.isLoaded(pos))
                continue;
            var state = level.getBlockState(pos);
            if (shut && state.isAir())
                any |= level.setBlock(pos, grille, Block.UPDATE_ALL);
            else if (!shut && state.is(VoidHeartBlocks.ATELIER_GRILLE))
                any |= level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        if (any)
        {
            var middle = world(site, AtelierPlan.CENTRE_X, AtelierPlan.GALLERY_FLOOR + 2, AtelierPlan.CENTRE_Z);
            level.playSound(null, middle, shut ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 3, 0.5F);
        }
    }

    /**
     * Shuts or opens tube gates.
     *
     * @param hall the hall's gates, which lock it down, or else the vault's
     * @return how many gates moved
     */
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
            else if (!shut && isShut && level.getBlockEntity(master) instanceof TubeLatticeTile tile && tile.open(level.getGameTime()))
                moved++;
        }
        return moved;
    }

    /** Lays every tile of the star chart whole again. */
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

    /** The fight is laid out again: the lockdown lifts, the star chart is whole and the orrery back to its pace. */
    public static void reset(ServerLevel level, AtelierSite site)
    {
        lockdown(level, site, false);
        relay(level, site);
        if (level.getBlockEntity(orrery(site)) instanceof AtelierOrreryTile orrery)
            orrery.calm();
    }

    /** The Mess has fallen, seen by these players. */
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

    /**
     * Leaves the wreck of the Mess on the floor, its middle where it stood, wherever the floor is clear for it.
     *
     * @param facing the way it faced, as a {@link Compass} direction
     */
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
