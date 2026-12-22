package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.shores.BlackBloodPoolBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissures;
import net.voxelindustry.voidheart.common.energy.ley.LeyGrowers;
import net.voxelindustry.voidheart.common.invasion.Breaches;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Whether a strain's feed is met where something carrying it stands, by the glebe's own measures: Light and Dark by the light there, Water in rain or
 * water, Ley on a line, in a Verdant field or by a supplied Ley Grower, Void by drawing from the fields round it or, in a pocket, its owner's reserve, Seep where a fissure leaks or
 * by a standing breach's flesh, Carrion where a creature died
 * lately and Blood by black blood. Unlike a glebe's ground it answers in any level, so the deaths it counts are kept here for every level, unsaved, as they last minutes.
 */
public final class GlebeFeeds
{
    /** The void energy a carried strain draws each time it is checked, and the share of it that must come for the feed to be met. */
    public static final long VOID_DRAW = 40;
    static final double VOID_MET = 0.9;
    /**
     * The most deaths a level keeps for the Carrion feed. Expired ones go first, so a death within {@link GlebeBalance#CARRION_TICKS} only drops out
     * once more than this many fell after it in that level within the window, eight a second: a farm's worth, never a fight's.
     */
    private static final int MOST_DEATHS = 1024;

    /** How far from a breach its flesh is still taken for its own, its nexuses' included. */
    private static final double BREACH_RANGE = 256;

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
        return switch (feed.kind())
        {
            case LIGHT -> light(level, pos) >= LevelGlebeGround.LIGHT_FEED;
            case DARK -> light(level, pos) <= LevelGlebeGround.DARK_FEED;
            case WATER -> carrier.isInWaterOrRain();
            case LEY -> LeyTopology.get(level).map(topology -> !topology.attachment(pos.getX(), pos.getZ()).isNone()).orElse(false)
                        || net.voxelindustry.voidheart.common.energy.grid.VoidGrid.inVerdantField(level, pos)
                        || LeyGrowers.supplyAt(level, pos) > 0;
            case VOID -> level.dimension() == net.voxelindustry.voidheart.VoidHeart.VOID_WORLD_KEY ? fromReserve(level, carrier)
                    : drawVoid(level, carrier, pos) >= VOID_DRAW * VOID_MET;
            case SEEP -> VoidFissures.strengthAt(level, pos) > 0 || fleshNear(level, pos);
            case CARRION -> diedNear(level, pos);
            case BLOOD -> poolNear(level, pos) || GlebeState.growsIn(level) && GlebeState.get(level).pouredNear(pos, level.getGameTime());
            default -> false;
        };
    }

    /**
     * Draws a carried strain's Void from the fields round it: standing fields, and worn frames only those of its owner's covenant, as the owner drawing
     * would; with no owner at hand, never a frame walking by.
     */
    private static long drawVoid(ServerLevel level, Entity carrier, BlockPos pos)
    {
        if (carrier instanceof net.minecraft.world.entity.OwnableEntity owned && owned.getOwner() instanceof net.minecraft.world.entity.player.Player owner)
            return VoidEnergy.draw(level, pos, VOID_DRAW, owner);
        return VoidEnergy.drawStanding(level, pos, VOID_DRAW);
    }

    /** How long each carrier has gone fed on its pocket's reserve since it last paid, in ticks of feeding. Not saved: a little is forgiven on a reload. */
    private static final java.util.Map<Entity, int[]> OWED = new java.util.WeakHashMap<>();
    /** How often a carrier's feed is looked at, so each look owes that many ticks of feeding. */
    private static final int LOOK_TICKS = 20;

    /**
     * In a pocket, which has no grid, a Void feed is met from the pocket owner's essence reserve, at a glebe cell's rate: one Void for every
     * {@link GlebeBalance#POCKET_VOID_TICKS} ticks fed. Met while the reserve holds Void.
     */
    private static synchronized boolean fromReserve(ServerLevel level, Entity carrier)
    {
        var owner = net.voxelindustry.voidheart.common.world.VoidPocketState.getVoidPocketState(level).ownerAt(carrier.blockPosition()).orElse(null);
        if (owner == null)
            return false;
        var hoard = net.voxelindustry.voidheart.common.content.hoard.PocketHoard.get(level.getServer()).of(owner);
        if (hoard.reserve().amountOf(net.voxelindustry.voidheart.common.content.essence.EssenceRegistry.VOID) <= 0)
            return false;
        var owed = OWED.computeIfAbsent(carrier, key -> new int[1]);
        owed[0] += LOOK_TICKS;
        if (owed[0] >= GlebeBalance.POCKET_VOID_TICKS)
        {
            owed[0] -= GlebeBalance.POCKET_VOID_TICKS;
            hoard.extractEssence(net.voxelindustry.voidheart.common.content.essence.EssenceRegistry.VOID, 1);
        }
        return true;
    }

    /** Counts a death for the Carrion feed. */
    static synchronized void died(ServerLevel level, BlockPos pos)
    {
        var deaths = DEATHS.computeIfAbsent(level.dimension(), key -> new ArrayDeque<>());
        long now = level.getGameTime();
        // Deaths are kept in the order they fell, so the expired ones lie at the front
        while (!deaths.isEmpty() && (now - deaths.peekFirst().time() > GlebeBalance.CARRION_TICKS || now < deaths.peekFirst().time()))
            deaths.removeFirst();
        deaths.addLast(new Death(pos.immutable(), now));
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

    /** Whether black blood lies pooled near the position, as water does for a Water feed. What the Weeper's Veil spills feeds nothing. */
    static boolean poolNear(ServerLevel level, BlockPos pos)
    {
        int reach = GlebeBalance.BLOOD_POOL_REACH;
        for (var at : BlockPos.betweenClosed(pos.offset(-reach, -1, -reach), pos.offset(reach, 1, reach)))
        {
            if (!level.isLoaded(at))
                continue;
            var state = level.getBlockState(at);
            if (state.is(ShoresContent.BLACK_BLOOD_POOL) && !state.getValue(BlackBloodPoolBlock.SPILLED))
                return true;
        }
        return false;
    }

    /** Whether flesh of a breach that still stands lies near the position. Flesh carried off and set down elsewhere feeds nothing. */
    static boolean fleshNear(ServerLevel level, BlockPos pos)
    {
        int reach = GlebeBalance.FLESH_REACH;
        var breach = level.dimension() == Level.OVERWORLD ? Breaches.nearest(level, pos.getX() + 0.5, pos.getZ() + 0.5) : null;
        if (breach == null)
            return false;
        double dx = pos.getX() - breach.x();
        double dz = pos.getZ() - breach.z();
        if (dx * dx + dz * dz > BREACH_RANGE * BREACH_RANGE)
            return false;
        for (var at : BlockPos.betweenClosed(pos.offset(-reach, -2, -reach), pos.offset(reach, 1, reach)))
        {
            if (level.isLoaded(at) && inGround(level.getBlockState(at)))
                return true;
        }
        return false;
    }

    /** The flesh a breach turns the ground itself into. */
    static boolean inGround(BlockState state)
    {
        return state.is(InvasionContent.BREACH_FLESH) || state.is(InvasionContent.BREACH_GRISTLE) || state.is(InvasionContent.BREACH_BONE);
    }

    private static int light(ServerLevel level, BlockPos pos)
    {
        return Math.max(level.getRawBrightness(pos, 0), level.getRawBrightness(pos.above(), 0));
    }
}
