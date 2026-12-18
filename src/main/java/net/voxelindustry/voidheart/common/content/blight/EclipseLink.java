package net.voxelindustry.voidheart.common.content.blight;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The mobs one crossbow wielder's bolts have stitched together, in the order they were struck, each held to the one struck before it. Damage any of
 * them takes is shared out to the rest. Kept on the wielder and synced, so clients draw the threads between them.
 *
 * @param members   entity ids, oldest first
 * @param until     the game time it comes apart unless struck again
 * @param shares    the last times damage ran out from a member, newest last, for clients to draw it running along the threads
 * @param warp      whether the last bolt to strike it was the warp crossbow's, which holds more, longer, and runs a killing blow on
 * @param cinchedAt the game time it was last drawn taut by Cinch, or -1
 */
public record EclipseLink(List<Integer> members, long until, List<Share> shares, boolean warp, long cinchedAt)
{
    public static final EclipseLink NONE = new EclipseLink(List.of(), 0, List.of(), false, -1);

    /** How many shares are kept for clients to draw: as many as can still be running along a thread. */
    private static final int SHARES_KEPT = 6;

    /** Damage running out of a member at a game time. */
    public record Share(int from, long at)
    {
        public static final StreamCodec<ByteBuf, Share> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Share::from,
                ByteBufCodecs.VAR_LONG, Share::at,
                Share::new);
    }

    public static final StreamCodec<ByteBuf, EclipseLink> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(BlightBalance.WARP_LINK_MAX)), EclipseLink::members,
            ByteBufCodecs.VAR_LONG, EclipseLink::until,
            Share.STREAM_CODEC.apply(ByteBufCodecs.list(SHARES_KEPT)), EclipseLink::shares,
            ByteBufCodecs.BOOL, EclipseLink::warp,
            ByteBufCodecs.VAR_LONG, EclipseLink::cinchedAt,
            EclipseLink::new);

    public EclipseLink
    {
        members = List.copyOf(members);
        shares = List.copyOf(shares);
    }

    /** A void crossbow's link, never drawn taut. */
    public EclipseLink(List<Integer> members, long until, List<Share> shares)
    {
        this(members, until, shares, false, -1);
    }

    /** The void crossbow's bolt struck a mob. */
    public EclipseLink struck(int target, long now)
    {
        return struck(target, now, false);
    }

    /**
     * A bolt struck a mob: it joins, held to the one struck before it, and the oldest lets go past the most a link holds. Striking one already in it only
     * keeps it together longer. A link left to come apart starts afresh.
     */
    public EclipseLink struck(int target, long now, boolean warp)
    {
        boolean over = isOver(now);
        var kept = new ArrayList<>(over ? List.<Integer>of() : members);
        if (!kept.contains(target))
            kept.add(target);
        while (kept.size() > maxOf(warp))
            kept.removeFirst();
        long lasts = now + (warp ? BlightBalance.WARP_LINK_TICKS : BlightBalance.LINK_TICKS);
        // Struck while drawn taut, it stays together at least until its mobs are let go
        if (!over && isCinching(now))
            lasts = Math.max(lasts, until);
        return new EclipseLink(kept, lasts, over ? List.of() : shares, warp, over ? -1 : cinchedAt);
    }

    /** The most mobs a link holds. */
    public static int maxOf(boolean warp)
    {
        return warp ? BlightBalance.WARP_LINK_MAX : BlightBalance.LINK_MAX;
    }

    public EclipseLink without(int member)
    {
        if (!members.contains(member))
            return this;
        var kept = new ArrayList<>(members);
        kept.remove(Integer.valueOf(member));
        return new EclipseLink(kept, until, shares, warp, cinchedAt);
    }

    /** Damage ran out of a member now. */
    public EclipseLink shared(int from, long now)
    {
        var kept = new ArrayList<>(shares);
        kept.add(new Share(from, now));
        while (kept.size() > SHARES_KEPT)
            kept.removeFirst();
        return new EclipseLink(members, until, kept, warp, cinchedAt);
    }

    /** Drawn taut now: it holds at least until its mobs are let go. */
    public EclipseLink cinched(long now)
    {
        return new EclipseLink(members, Math.max(until, cinchEnds(now)), shares, warp, now);
    }

    /** The game time a Cinch begun at this one lets its mobs go. */
    public static long cinchEnds(long cinchedAt)
    {
        return cinchedAt + BlightBalance.CINCH_PULL_TICKS + BlightBalance.CINCH_BOUND_TICKS;
    }

    /** Whether it is being drawn taut, or holds its mobs bound after. */
    public boolean isCinching(long now)
    {
        return cinchedAt >= 0 && now >= cinchedAt && now < cinchEnds(cinchedAt);
    }

    public boolean isOver(long now)
    {
        return now >= until || members.isEmpty();
    }

    /** Whether damage passes along it: a single mob struck is only waiting for a second. */
    public boolean holds(long now)
    {
        return !isOver(now) && members.size() >= 2;
    }

    public boolean contains(int member)
    {
        return members.contains(member);
    }

    /** The members a member's damage is shared out to. */
    public List<Integer> othersThan(int member)
    {
        return members.stream().filter(other -> other != member).toList();
    }

    /** What each other member takes when one takes this much, never shared again. */
    public static float shareOf(float taken)
    {
        return taken * BlightBalance.LINK_SHARE;
    }

    /**
     * What each other member takes when one loses this much health, with what its blow did past the health it had: a warp link runs a killing blow on
     * whole, so a heavy bolt into a weak member isn't wasted.
     */
    public float shareOf(float lost, float overkill)
    {
        return shareOf(warp ? lost + overkill : lost);
    }

    /** Whether any two members stand too far apart for the link to hold. */
    public static boolean isStretched(List<Vec3> places)
    {
        for (int i = 0; i < places.size(); i++)
            for (int j = i + 1; j < places.size(); j++)
                if (places.get(i).distanceToSqr(places.get(j)) > BlightBalance.LINK_BREAK * BlightBalance.LINK_BREAK)
                    return true;
        return false;
    }
}
