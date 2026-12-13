package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Secondary infestations: planting a nexus where a spreader came down, telling untainted land from tainted, and passing what an infestation gathers to
 * its breach.
 */
public final class Infestations
{
    private Infestations()
    {
    }

    /**
     * Plants a nexus in the ground at a spot and starts its infestation, gathering for a breach.
     *
     * @return whether a new infestation started, which it doesn't where one already stands or the ground won't take a nexus
     */
    public static boolean plant(ServerLevel level, BlockPos ground, long node)
    {
        if (InfestationState.get(level).at(ground) != null)
            return false;
        FleshBlocks.replace(level, ground, InvasionContent.FLESH_NEXUS.defaultBlockState());
        if (!level.getBlockState(ground).is(InvasionContent.FLESH_NEXUS))
            return false;
        InfestationState.get(level).add(new InfestationState.Infestation(ground, node, 0));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), ground.getX() + 0.5,
                ground.getY() + 1, ground.getZ() + 0.5, 60, 0.6, 0.4, 0.6, 0.2);
        level.playSound(null, ground, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 2, 0.7F);
        level.playSound(null, ground, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 2, 0.5F);
        return true;
    }

    /**
     * How many infestations a breach holds now. A nexus broken frees its place.
     */
    public static int planted(ServerLevel level, long node)
    {
        return (int) InfestationState.get(level).all().stream().filter(infestation -> infestation.node() == node).count();
    }

    /**
     * Whether a breach may still have a spreader born or a clump of spores dropped: its infestations, the spreaders out seeking, the clumps falling and,
     * unless only those already born count, the cocoons holding one, together short of its stage's cap ({@link SporeRain#cap}).
     */
    public static boolean roomForSpreader(ServerLevel level, long node, boolean countCocoons)
    {
        // A closed breach has none born for it
        var breach = BreachState.get(level).breach(node);
        if (breach == null)
            return false;
        int pending = level.getEntities(InvasionContent.SPREADER, spreader -> spreader.isAlive() && spreader.node() == node).size();
        if (countCocoons)
            pending += level.getEntities(InvasionContent.COCOON, cocoon -> cocoon.isAlive() && cocoon.holdsSpreader() && cocoon.node() == node).size();
        pending += SporeClumps.falling(node);
        return planted(level, node) + pending < SporeRain.cap(breach.stage());
    }

    /**
     * Whether land at a spot is untainted: outside every breach's reach and far from every nexus.
     */
    public static boolean untainted(ServerLevel level, double x, double z)
    {
        List<double[]> breaches = new ArrayList<>();
        for (var breach : BreachState.get(level).all())
            breaches.add(new double[] { breach.x() + 0.5, breach.z() + 0.5, BreachGrowth.reach(breach.ribs()) });
        List<double[]> nexuses = new ArrayList<>();
        for (var infestation : InfestationState.get(level).all())
            nexuses.add(new double[] { infestation.nexus().getX() + 0.5, infestation.nexus().getZ() + 0.5 });
        return SpreaderSeek.untainted(x, z, breaches, nexuses);
    }

    /**
     * Mass an infestation took in, passed on to its breach, which twitches its tear.
     */
    public static void feed(ServerLevel level, long node, float mass)
    {
        var breach = BreachState.get(level).breach(node);
        if (mass <= 0 || breach == null || !breach.isFormed())
            return;
        breach.addMass(mass);
        BreachState.get(level).changed();
        if (level.isLoaded(breach.core()) && level.getBlockEntity(breach.core()) instanceof BreachCoreTile core)
            core.fed(level);
    }

    /**
     * Mass an infestation took in, passed on to its breach unless its artery is cut.
     */
    public static void feedFrom(ServerLevel level, InfestationState.Infestation infestation, float mass)
    {
        if (!infestation.isCut())
            feed(level, infestation.node(), mass);
    }

    /**
     * The nexus at a spot was broken: its infestation stops, though its flesh stays.
     */
    static void lost(ServerLevel level, BlockPos nexus)
    {
        InfestationState.get(level).remove(nexus);
        level.playSound(null, nexus, SoundEvents.WARDEN_DEATH, SoundSource.HOSTILE, 1.5F, 0.8F);
    }
}
