package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;

/**
 * The spire a calling breach closes its ribcage into ({@link SpirePlan}). It grows over half a minute once the breach calls with every rib it may grow
 * standing, its blocks the ribs' own bone and sinew, unmineable as theirs are; once whole it throbs on a slow beat, a heartbeat out of its crown and a
 * red glow at its top. A rib broken brings the whole spire down, and it grows again only once every rib stands again.
 */
public final class BreachSpire
{
    // How long it takes to grow whole, how long between its beats, and how far its beat is heard
    public static final int   GROW_TICKS  = 30 * 20;
    public static final int   BEAT_TICKS  = 4 * 20;
    private static final float BEAT_VOLUME = 6F;
    private static final int   GLOW_COLOR  = 0xC0202C;

    private BreachSpire()
    {
    }

    /**
     * Whether a breach should stand its spire now: calling, with every rib it may grow grown and none broken.
     */
    public static boolean due(Breach breach)
    {
        return breach.stage().atLeast(HarvestStage.CALL) && breach.ribs() >= breach.siege().maxRibs() && breach.ribsUnbroken() == breach.ribs();
    }

    /**
     * Grows the spire a step, brings it down, or sounds its beat. Called by the breach's core each tick.
     *
     * @return whether the breach changed
     */
    static boolean tick(ServerLevel level, BlockPos core, Breach breach, boolean hurry)
    {
        var plan = BreachShapes.spire(breach);
        if (!due(breach))
        {
            if (breach.spire() == 0)
                return false;
            fall(level, core, plan, breach.spire());
            breach.setSpire(0);
            return true;
        }
        if (breach.spire() >= plan.size())
        {
            if (Math.floorMod(level.getGameTime() + core.hashCode(), BEAT_TICKS) == 0)
                beat(level, core, plan);
            return false;
        }
        int every = Math.max(1, GROW_TICKS / Math.max(1, plan.size()));
        int rate = hurry ? Integer.MAX_VALUE : level.getGameTime() % every == 0 ? Math.max(1, plan.size() / GROW_TICKS) : 0;
        boolean changed = false;
        for (int laid = 0; laid < rate && breach.spire() < plan.size(); laid++)
        {
            var block = plan.get(breach.spire());
            var pos = core.offset(block.dx(), block.dy(), block.dz());
            if (!level.isLoaded(pos))
                break;
            var current = level.getBlockState(pos);
            if (current.isAir() || current.canBeReplaced() || FleshBlocks.isFlesh(current))
            {
                var state = BreachFleshBlock.at(InvasionContent.ribState(block.part()), pos);
                level.setBlock(pos, state, 3);
                if (laid == 0)
                {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.3, 0.3,
                            0.3, 0.05);
                    if (level.getRandom().nextInt(4) == 0)
                        level.playSound(null, pos, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 0.8F, 0.5F);
                }
            }
            breach.setSpire(breach.spire() + 1);
            changed = true;
        }
        if (breach.spire() >= plan.size() && changed)
            level.playSound(null, core.above(SpirePlan.tearTop() + 4), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 4F, 0.4F);
        return changed;
    }

    /**
     * Whether the spire stands whole, for the tentacle to dock in.
     */
    public static boolean whole(Breach breach)
    {
        return due(breach) && breach.spire() >= BreachShapes.spire(breach).size();
    }

    /**
     * Grows the clamp round a docked tip: sinew over the crown's top, where nothing stands.
     */
    static void clamp(ServerLevel level, BlockPos core, Breach breach)
    {
        for (var block : SpirePlan.clamp(BreachShapes.spire(breach)))
        {
            var pos = core.offset(block.dx(), block.dy(), block.dz());
            if (level.isLoaded(pos) && level.getBlockState(pos).isAir())
                level.setBlock(pos, BreachFleshBlock.at(InvasionContent.ribState(block.part()), pos), 3);
        }
    }

    /**
     * Brings the spire down: every block of it still standing falls away in a shower of bone.
     */
    private static void fall(ServerLevel level, BlockPos core, java.util.List<RibPlan.Block> plan, int standing)
    {
        // The clamp round a docked tip falls with it
        for (var block : SpirePlan.clamp(plan))
        {
            var pos = core.offset(block.dx(), block.dy(), block.dz());
            if (level.isLoaded(pos) && level.getBlockState(pos).is(InvasionContent.RIB_SINEW))
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
        for (int index = 0; index < Math.min(standing, plan.size()); index++)
        {
            var block = plan.get(index);
            var pos = core.offset(block.dx(), block.dy(), block.dz());
            if (!level.isLoaded(pos))
                continue;
            var state = level.getBlockState(pos);
            if (!state.is(InvasionContent.RIB_BONE) && !state.is(InvasionContent.RIB_SINEW))
                continue;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            if (index % 3 == 0)
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.4, 0.4,
                        0.4, 0.1);
        }
        level.playSound(null, core.above(SpirePlan.tearTop() + 2), SoundEvents.SKELETON_DEATH, SoundSource.HOSTILE, 3F, 0.4F);
    }

    /**
     * A beat: a heartbeat out of the crown and a red glow round its top, heard far off.
     */
    private static void beat(ServerLevel level, BlockPos core, java.util.List<RibPlan.Block> plan)
    {
        RibPlan.Block top = null;
        for (var block : plan)
            if (block.dx() == 0 && block.dz() == 0 && (top == null || block.dy() > top.dy()))
                top = block;
        if (top == null)
            return;
        var pos = core.offset(0, top.dy(), 0);
        level.playSound(null, pos, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, BEAT_VOLUME, 0.5F);
        level.sendParticles(new DustParticleOptions(GLOW_COLOR, 2.5F), pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 40, 0.9, 0.6, 0.9, 0.02);
        level.sendParticles(ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 6, 0.6, 0.4, 0.6, 0.01);
    }
}
