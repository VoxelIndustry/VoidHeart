package net.voxelindustry.voidheart.common.invasion.keep;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.content.research.DiscoveryPlaces;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.energy.FoundationBalance;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaintState;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;

/**
 * Nodes breaking as keeps, and their clocks. Run from the breaches' window on the overworld, so a keep breaks and grows on the same beat as flesh.
 */
public final class Keeps
{
    /** How far over its highest block someone still stands on a keep's ground, as on its roof. */
    private static final int OVER_ROOF = 4;

    private Keeps()
    {
    }

    /**
     * The part of a node's taint held by players who have entered the Underway.
     */
    public static double underwayShare(ServerLevel level, long node)
    {
        var taint = LeyTaintState.get(level);
        var server = level.getServer();
        return taint.ledger().shareOf(node, taint.taint(node), player -> enteredUnderway(server, player));
    }

    public static boolean enteredUnderway(MinecraftServer server, UUID player)
    {
        return KnowledgeState.get(server).of(player).getDiscovered().contains(DiscoveryPlaces.UNDERWAY);
    }

    /**
     * Rolls whether a node about to break breaks as a keep.
     */
    public static boolean breaksAsKeep(ServerLevel level, long node, RandomSource random)
    {
        return KeepTrigger.breaksAsKeep(underwayShare(level, node), random.nextDouble());
    }

    /**
     * Breaks a node as a keep now.
     *
     * @return the keep, or null if the node isn't on the lattice or is already broken, as a keep or as flesh
     */
    public static @Nullable KeepBreach breakNode(ServerLevel level, long node)
    {
        var keeps = KeepState.get(level);
        if (keeps.isBroken(node) || BreachState.get(level).isBroken(node))
            return null;
        var found = LeyTopology.get(level).flatMap(topology -> topology.node(node));
        if (found.isEmpty())
            return null;

        var keep = new KeepBreach(node, found.get().x(), found.get().z(), level.getGameTime(), level.getRandom().nextLong(), 0, 0);
        keeps.add(keep);
        LeyTaintState.get(level).set(node, FoundationBalance.MAX_TAINT);

        var column = new BlockPos(keep.x(), level.getSeaLevel(), keep.z());
        if (level.isPositionEntityTicking(column))
        {
            var ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            level.playSound(null, ground, SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 4, 0.5F);
            level.playSound(null, ground, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 3, 0.4F);
        }
        return keep;
    }

    /**
     * One window of every keep's clock.
     */
    public static void tick(ServerLevel level, double minutes)
    {
        var keeps = KeepState.get(level);
        if (keeps.isEmpty())
            return;
        var taint = LeyTaintState.get(level);
        for (var keep : keeps.all())
        {
            // A broken node stays at its worst for as long as the keep stands, as under a flesh breach
            taint.set(keep.node(), FoundationBalance.MAX_TAINT);
            boolean loaded = level.isPositionEntityTicking(new BlockPos(keep.x(), level.getSeaLevel(), keep.z()));
            keep.setOutposts(KeepOutposts.standing(keeps, keep));
            keep.setProgress(KeepClock.advance(keep.progress(), minutes, loaded, keep.outposts()));
            KeepOutposts.plantDue(level, keep);
        }
        keeps.changed();
    }

    /**
     * Sets a keep's clock to the start of a stage, for review.
     */
    public static void setStage(ServerLevel level, KeepBreach keep, KeepStage stage)
    {
        keep.setProgress(stage.fromMinutes());
        KeepState.get(level).changed();
    }

    public static Optional<KeepBreach> nearest(ServerLevel level, double x, double z)
    {
        return KeepState.get(level).all().stream()
                .min(Comparator.comparingDouble(keep -> sq(keep.x() + 0.5 - x) + sq(keep.z() + 0.5 - z)));
    }

    /**
     * How far into a standing keep someone is: in its top chamber, or within its walls, its apron before its curtain rises, or an outpost's ring; or null
     * outside them all.
     */
    public static @Nullable KeepGround groundUnder(ServerLevel level, Entity entity)
    {
        // Keeps stand in the overworld alone, though their state is read from any level
        if (entity.level().dimension() != Level.OVERWORLD)
            return null;
        var keeps = KeepState.get(level);
        if (keeps.isEmpty())
            return null;
        KeepGround deepest = null;
        for (var keep : keeps.sites())
        {
            if (keep.base() == KeepBreach.NO_BASE || keep.raised() == 0)
                continue;
            double dx = entity.getX() - (keep.x() + 0.5), dz = entity.getZ() - (keep.z() + 0.5);
            int walls = keep.isOutpost() ? KeepPlan.OUTPOST_RING : keep.stage() == KeepStage.KEEP ? KeepPlan.KEEP_HALF + KeepPlan.APRON : KeepPlan.CURTAIN;
            if (Math.max(Math.abs(dx), Math.abs(dz)) > walls + 0.5)
                continue;
            int[] span = keep.plan().span();
            double dy = entity.getY() - keep.base();
            if (dy < span[0] - 1 || dy > span[1] + OVER_ROOF)
                continue;
            if (!keep.isOutpost() && KeepPlan.inChamber(dx, entity.getY() - keep.base(), dz))
                return KeepGround.CHAMBER;
            deepest = KeepGround.WARD;
        }
        return deepest;
    }

    private static double sq(double value)
    {
        return value * value;
    }
}
