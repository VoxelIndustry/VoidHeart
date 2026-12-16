package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissures;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Whether a strain's feed is met where something carrying it stands, by the glebe's own measures: Light and Dark by the light there, Water in rain or
 * water, Ley on a line or in a Verdant field, Void by drawing from the fields round it, Seep where a fissure leaks and Carrion where a creature died
 * lately. Unlike a glebe's ground it answers in any level, so the deaths it counts are kept here for every level, unsaved, as they last minutes.
 */
public final class GlebeFeeds
{
    /** The void energy a carried strain draws each time it is checked, and the share of it that must come for the feed to be met. */
    public static final long VOID_DRAW = 40;
    static final double VOID_MET = 0.9;
    private static final int MOST_DEATHS = 64;

    private record Death(BlockPos pos, long time)
    {
    }

    private static final Map<ResourceKey<Level>, Deque<Death>> DEATHS = new HashMap<>();

    private GlebeFeeds()
    {
    }

    /** Whether the feed is met where the carrier stands; checking a Void feed draws on the fields round it. */
    public static boolean met(ServerLevel level, Entity carrier, Allele feed)
    {
        var pos = carrier.blockPosition();
        return switch (feed)
        {
            case LIGHT -> light(level, pos) >= LevelGlebeGround.LIGHT_FEED;
            case DARK -> light(level, pos) <= LevelGlebeGround.DARK_FEED;
            case WATER -> carrier.isInWaterOrRain();
            case LEY -> LeyTopology.get(level).map(topology -> !topology.attachment(pos.getX(), pos.getZ()).isNone()).orElse(false)
                        || net.voxelindustry.voidheart.common.energy.grid.VoidGrid.inVerdantField(level, pos);
            case VOID -> VoidEnergy.draw(level, pos, VOID_DRAW) >= VOID_DRAW * VOID_MET;
            case SEEP -> VoidFissures.strengthAt(level, pos) > 0;
            case CARRION -> diedNear(level, pos);
            default -> false;
        };
    }

    /** Counts a death for the Carrion feed. */
    static synchronized void died(ServerLevel level, BlockPos pos)
    {
        var deaths = DEATHS.computeIfAbsent(level.dimension(), key -> new ArrayDeque<>());
        deaths.addLast(new Death(pos.immutable(), level.getGameTime()));
        while (deaths.size() > MOST_DEATHS)
            deaths.removeFirst();
    }

    private static synchronized boolean diedNear(ServerLevel level, BlockPos pos)
    {
        var deaths = DEATHS.get(level.dimension());
        if (deaths == null)
            return false;
        long now = level.getGameTime();
        deaths.removeIf(death -> now - death.time() > GlebeBalance.CARRION_TICKS || now < death.time());
        long reach = (long) GlebeBalance.CARRION_REACH * GlebeBalance.CARRION_REACH;
        for (var death : deaths)
            if (death.pos().distSqr(pos) <= reach)
                return true;
        return false;
    }

    private static int light(ServerLevel level, BlockPos pos)
    {
        return Math.max(level.getRawBrightness(pos, 0), level.getRawBrightness(pos.above(), 0));
    }
}
