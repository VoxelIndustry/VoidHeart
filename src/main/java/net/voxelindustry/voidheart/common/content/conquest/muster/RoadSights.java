package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.muster.RoadSight.Leg;
import net.voxelindustry.voidheart.common.content.conquest.portal.Gates;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Tells whoever holds a waymark of the roads near them and of the way the next would add. A few ways are looked for a tick, each kept a while. */
public final class RoadSights
{
    private static final int    LOOKS_EVERY = 4, KEPT = 60, KEPT_BLOCKED = 160, FORGOTTEN = 400;
    private static final double SEEN = 48, REACHES = 5;

    private record Link(BlockPos from, BlockPos to)
    {
    }

    private record Known(Leg leg, long at)
    {
        private boolean stale(long now)
        {
            return now - at > (leg.whole() ? KEPT : KEPT_BLOCKED);
        }
    }

    private final Map<Link, Known>     ways = new HashMap<>();
    private final Map<UUID, BlockPos>  last = new HashMap<>();
    private final Map<UUID, RoadSight> told = new HashMap<>();

    /** The mark or perch the next one a player sets goes on from. */
    public @Nullable BlockPos last(Player player)
    {
        return last.get(player.getUUID());
    }

    public void goOn(Player player, BlockPos from)
    {
        last.put(player.getUUID(), from.immutable());
    }

    void tick(ServerLevel level, MusterState state)
    {
        long now = level.getGameTime();
        if (now % LOOKS_EVERY != 0)
            return;
        // Whoever left forgot what they were told, and is told again if they come back
        told.keySet().removeIf(player -> !(level.getPlayerByUUID(player) instanceof ServerPlayer));
        if (level.players().isEmpty())
            return;
        ways.values().removeIf(known -> now - known.at() > FORGOTTEN);
        for (var player : level.players())
        {
            boolean holds = player.isHolding(MusterContent.WAYMARK.asItem());
            if (!holds && !told.containsKey(player.getUUID()))
                continue;
            var sight = holds ? sight(level, state, player) : RoadSight.NONE;
            if (!Objects.equals(told.put(player.getUUID(), sight), sight))
                ServerPlayNetworking.send(player, sight);
            if (!holds)
                told.remove(player.getUUID());
        }
    }

    private RoadSight sight(ServerLevel level, MusterState state, ServerPlayer player)
    {
        var roads = state.roads();
        var legs = new ArrayList<Leg>();
        var set = set(level, player);
        var from = set == null ? null : roads.follows(set, last(player));
        if (from != null)
            legs.add(leg(level, roads, new Link(from, set), true, false));
        boolean looked = from != null;
        for (var link : roads.links().entrySet())
        {
            if (!link.getKey().closerToCenterThan(player.position(), SEEN) && !link.getValue().closerToCenterThan(player.position(), SEEN))
                continue;
            var leg = leg(level, roads, new Link(link.getKey(), link.getValue()), !looked, true);
            looked |= leg != null && ways.get(new Link(link.getKey(), link.getValue())).at() == level.getGameTime();
            if (leg != null)
                legs.add(leg);
        }
        for (var mark : roads.marks())
            if (roads.next(mark) == null && mark.closerToCenterThan(player.position(), SEEN))
                through(level, roads, mark, true, legs);
        if (from != null && roads.next(from) == null)
            through(level, roads, set, false, legs);
        return new RoadSight(legs, Optional.ofNullable(set), Optional.ofNullable(from != null ? from : last(player)));
    }

    /** Shows the way from the end of a road on through the portal near it. */
    private static void through(ServerLevel level, Roads roads, BlockPos mark, boolean laid, List<Leg> legs)
    {
        var gate = Gates.near(level, mark);
        if (gate == null || gate.shape() == null)
            return;
        var shape = gate.shape();
        var from = Vec3.atBottomCenterOf(mark);
        double side = shape.out(from) < 0 ? -1 : 1, before = Crossing.stepsBefore(Musters.walkers(level, roads, mark).width());
        legs.add(new Leg(List.of(from, shape.at(shape.lane(0), 0, side * before), shape.at(shape.lane(0), 0, 0)), gate.foot(), true, laid));
    }

    /** What is known of the way between two, looked for again if it is time to. */
    private @Nullable Leg leg(ServerLevel level, Roads roads, Link link, boolean looks, boolean laid)
    {
        var known = ways.get(link);
        if (looks && (known == null || known.stale(level.getGameTime())))
        {
            var body = Musters.walkers(level, roads, link.from());
            var way = MarchWay.find(new LevelGround(level, body), body.width(), Vec3.atBottomCenterOf(link.from()), Vec3.atBottomCenterOf(link.to()));
            ways.put(link, known = new Known(new Leg(way.points().stream().map(MarchWay.Point::at).toList(), link.to(), way.whole(), laid), level.getGameTime()));
        }
        return known == null ? null : known.leg().laid() == laid ? known.leg() : new Leg(known.leg().points(), known.leg().to(), known.leg().whole(), laid);
    }

    /** Where the one in a player's hand would be set down. */
    private static @Nullable BlockPos set(ServerLevel level, ServerPlayer player)
    {
        if (!(player.pick(REACHES, 1, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK || WaymarkItem.node(level, hit.getBlockPos()) != null)
            return null;
        var pos = level.getBlockState(hit.getBlockPos()).canBeReplaced() ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection());
        return level.getBlockState(pos).canBeReplaced() && MusterContent.WAYMARK.defaultBlockState().canSurvive(level, pos) ? pos : null;
    }
}
