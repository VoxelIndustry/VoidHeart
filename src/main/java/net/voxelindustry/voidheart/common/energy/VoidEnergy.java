package net.voxelindustry.voidheart.common.energy;

import net.voxelindustry.voidheart.common.energy.reactor.ReactorScars;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.energy.creative.CreativeSources;
import net.voxelindustry.voidheart.common.content.armor.WalkingPylons;
import net.voxelindustry.voidheart.common.energy.grid.DeepReach;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * The one way machines and sources touch void energy. Amounts are void energy, rates are per tick.
 * <p>
 * Creative void wells answer first, ahead of whichever network is installed, so tests can rely on them before and after the pylons land.
 */
public final class VoidEnergy
{
    private static VoidNetworkProvider provider = VoidNetworkProvider.NONE;

    private VoidEnergy()
    {
    }

    /**
     * What could be drawn at pos this tick, summed over every field covering it. A creative well makes it endless.
     */
    public static long available(ServerLevel level, BlockPos pos)
    {
        return available(level, pos, null);
    }

    /** As {@link #available}, for a player drawing: worn frames walking as pylons feed only their wearer's covenant. */
    public static long available(ServerLevel level, BlockPos pos, net.minecraft.world.entity.player.@org.jspecify.annotations.Nullable Player drawer)
    {
        if (cut(level, pos, drawer))
            return 0;
        long here = availableHere(level, pos);
        return here == Long.MAX_VALUE ? here : Math.min(Long.MAX_VALUE / 2, here + DeepReach.available(level, pos) + WalkingPylons.available(level, pos, drawer));
    }

    /** As {@link #available}, leaving aside worn frames walking as pylons, as {@link #drawStanding} draws. */
    public static long availableStanding(ServerLevel level, BlockPos pos)
    {
        if (ReactorScars.inDeadZone(level, pos))
            return 0;
        long here = availableHere(level, pos);
        return here == Long.MAX_VALUE ? here : Math.min(Long.MAX_VALUE / 2, here + DeepReach.available(level, pos));
    }

    /**
     * What could be drawn at pos from the fields of its own level, leaving aside Deep fields reaching in through portals.
     */
    public static long availableHere(ServerLevel level, BlockPos pos)
    {
        if (CreativeSources.wells(level).covers(pos))
            return Long.MAX_VALUE;
        if (ReactorScars.inDeadZone(level, pos))
            return 0;
        return Math.max(0, provider.available(level, pos));
    }

    /**
     * Takes up to amount from the fields covering pos, then from Deep fields reaching it through portals, then from worn frames walking as pylons, and
     * returns what was taken.
     */
    public static long draw(ServerLevel level, BlockPos pos, long amount)
    {
        return draw(level, pos, amount, null);
    }

    /** As {@link #draw}, for a player drawing: worn frames walking as pylons feed only their wearer's covenant. */
    public static long draw(ServerLevel level, BlockPos pos, long amount, net.minecraft.world.entity.player.@org.jspecify.annotations.Nullable Player drawer)
    {
        if (cut(level, pos, drawer))
            return 0;
        long got = drawStanding(level, pos, amount);
        if (got < amount)
            got += WalkingPylons.draw(level, pos, amount - got, drawer);
        return got;
    }

    /**
     * As {@link #draw}, leaving aside worn frames walking as pylons: for a frame's base, so one frame never charges another.
     */
    public static long drawStanding(ServerLevel level, BlockPos pos, long amount)
    {
        if (ReactorScars.inDeadZone(level, pos))
            return 0;
        long got = drawHere(level, pos, amount);
        if (got < amount)
            got += DeepReach.draw(level, pos, amount - got);
        return got;
    }

    /**
     * Takes up to amount from the fields of pos's own level only, so a draw through a portal never goes on through another.
     */
    public static long drawHere(ServerLevel level, BlockPos pos, long amount)
    {
        if (amount <= 0)
            return 0;
        if (CreativeSources.wells(level).covers(pos))
            return amount;
        if (ReactorScars.inDeadZone(level, pos))
            return 0;
        return Math.clamp(provider.draw(level, pos, amount), 0, amount);
    }

    /**
     * A source at pos pushes up to amount into the network it touches, and gets back what was accepted. A creative well takes any offer.
     */
    public static long offer(ServerLevel level, BlockPos pos, long amount)
    {
        if (amount <= 0)
            return 0;
        if (CreativeSources.wells(level).covers(pos))
            return amount;
        if (ReactorScars.inDeadZone(level, pos))
            return 0;
        return Math.clamp(provider.offer(level, pos, amount), 0, amount);
    }

    /**
     * Names what a draw at pos takes from, so callers can tell whether two draws compete: those whose names don't meet never do. A draw through a Deep
     * field is named by what a draw at the near portal takes from at home, so it meets the draws made there. A creative well takes from no one.
     */
    public static Set<Object> drawsFrom(ServerLevel level, BlockPos pos)
    {
        var names = new HashSet<>(drawsFromHere(level, pos));
        names.addAll(DeepReach.drawsFrom(level, pos));
        return names;
    }

    /**
     * What of {@link #available} only a draw at pos can take, which no other draw competes for. Draws through portals are shared with the near side.
     */
    public static long exclusive(ServerLevel level, BlockPos pos)
    {
        if (CreativeSources.wells(level).covers(pos) || ReactorScars.inDeadZone(level, pos))
            return 0;
        return Math.clamp(provider.exclusive(level, pos), 0, Math.max(0, provider.available(level, pos)));
    }

    /**
     * Names what a draw at pos takes from in its own level, leaving aside Deep fields reaching in through portals.
     */
    public static Set<Object> drawsFromHere(ServerLevel level, BlockPos pos)
    {
        if (CreativeSources.wells(level).covers(pos))
            return Set.of();
        return provider.drawsFrom(level, pos);
    }

    /**
     * Whether a failed reactor cuts this draw off: the spot lies in a dead zone, or the player drawing carries gear its pulse stalled.
     */
    private static boolean cut(ServerLevel level, BlockPos pos, net.minecraft.world.entity.player.@org.jspecify.annotations.Nullable Player drawer)
    {
        return ReactorScars.inDeadZone(level, pos) || drawer != null && drawer.hasEffect(VoidHeartEffects.VOID_STALL);
    }

    public static void install(VoidNetworkProvider provider)
    {
        VoidEnergy.provider = Objects.requireNonNull(provider);
    }

    public static VoidNetworkProvider provider()
    {
        return provider;
    }
}
