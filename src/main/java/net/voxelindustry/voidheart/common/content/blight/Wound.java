package net.voxelindustry.voidheart.common.content.blight;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

/**
 * The punctures one rapier's wielder left in one target. Nothing ticks it: how many are still open is worked out from the time of the last hit, so the
 * server and every client agree on when each one closes without being told.
 *
 * @param slits      oldest first
 * @param lastHit    game time of the last puncture
 * @param lockedTill game time until which no puncture lands, after an Unseaming
 * @param warp       whether the last puncture came from a warp blight's rapier, which then unseams sooner. Which punctures run on when their foe dies is
 *                   kept on each slit.
 */
public record Wound(List<Slit> slits, long lastHit, long lockedTill, boolean warp)
{
    /** How many counted hits unseam the target. */
    public static final int  HITS        = 7;
    /** How many unseam it once a warp blight's rapier struck last. */
    public static final int  WARP_HITS   = BlightBalance.WARP_RAPIER_HITS;
    /** How long they all stay open after the last hit. */
    public static final long HOLD        = 60;
    /** Then one closes this often, oldest first. */
    public static final long CLOSE_EVERY = 10;
    /** How long after an Unseaming the same wielder can't puncture that target. */
    public static final long LOCKOUT     = 100;

    public static final Wound NONE = new Wound(List.of(), 0, 0, false);

    public static final StreamCodec<ByteBuf, Wound> STREAM_CODEC = StreamCodec.composite(
            Slit.STREAM_CODEC.apply(ByteBufCodecs.list(HITS)), Wound::slits,
            ByteBufCodecs.VAR_LONG, Wound::lastHit,
            ByteBufCodecs.VAR_LONG, Wound::lockedTill,
            ByteBufCodecs.BOOL, Wound::warp,
            Wound::new);

    /**
     * Where a puncture went, in the target's own frame at the time: across its body, up from its feet as a share of its height, and how the slit is turned;
     * and whether a warp blight's rapier left it, so it runs on when its foe dies.
     */
    public record Slit(float side, float height, float depth, float angle, boolean warp)
    {
        public static final StreamCodec<ByteBuf, Slit> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, Slit::side,
                ByteBufCodecs.FLOAT, Slit::height,
                ByteBufCodecs.FLOAT, Slit::depth,
                ByteBufCodecs.FLOAT, Slit::angle,
                ByteBufCodecs.BOOL, Slit::warp,
                Slit::new);

        public Slit(float side, float height, float depth, float angle)
        {
            this(side, height, depth, angle, false);
        }

        public Slit withWarp(boolean warp)
        {
            return warp == this.warp ? this : new Slit(side, height, depth, angle, warp);
        }
    }

    /** How many have closed by then. */
    public int closed(long now)
    {
        long idle = now - lastHit;
        if (idle < HOLD)
            return 0;
        return (int) Math.min(slits.size(), 1 + (idle - HOLD) / CLOSE_EVERY);
    }

    public int open(long now)
    {
        return slits.size() - closed(now);
    }

    /** Those still open, oldest first. */
    public List<Slit> openSlits(long now)
    {
        return slits.subList(closed(now), slits.size());
    }

    /** How many still open a warp blight's rapier left, which run on when their foe dies. */
    public int warpOpen(long now)
    {
        return (int) openSlits(now).stream().filter(Slit::warp).count();
    }

    public boolean isLocked(long now)
    {
        return now < lockedTill;
    }

    /** Whether nothing is left of it worth keeping. */
    public boolean isSpent(long now)
    {
        return open(now) == 0 && !isLocked(now);
    }

    /**
     * @return the wound with one more puncture, or the same one while it is locked
     */
    public Wound hit(Slit slit, long now)
    {
        return hit(slit, now, warp);
    }

    /**
     * @param warp whether this puncture came from a warp blight's rapier, which the wound then counts by
     * @return the wound with one more puncture, or the same one while it is locked. Only the newest punctures it can hold are kept.
     */
    public Wound hit(Slit slit, long now, boolean warp)
    {
        if (isLocked(now))
            return this;
        var kept = new ArrayList<>(openSlits(now));
        kept.add(slit.withWarp(warp));
        while (kept.size() > HITS)
            kept.removeFirst();
        return new Wound(List.copyOf(kept), now, lockedTill, warp);
    }

    /** How many open punctures unseam the target, by the rapier that struck last. */
    public int needed()
    {
        return warp ? WARP_HITS : HITS;
    }

    public boolean isReady(long now)
    {
        return !isLocked(now) && open(now) >= needed();
    }

    /** Every slit spent at once, and the target closed to this wielder for a while. */
    public Wound unseam(long now)
    {
        return new Wound(List.of(), now, now + LOCKOUT, warp);
    }
}
