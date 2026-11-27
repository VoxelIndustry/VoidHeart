package net.voxelindustry.voidheart.common.content.atelier;

import java.util.ArrayList;
import java.util.List;

/**
 * A door woven of steel tubes from its jambs, lintel and sill, and how it moves. Opening, rows telescope back into the jambs in waves from the
 * middle out, then the upright tubes; a door with a boss keeps its thick middle row and column until the boss splits and they go last.
 * Closing runs it backwards. Pieces are boxes in the lattice's space: x from a jamb, y from the sill, z from back to front.
 */
public final class TubeLattice
{
    public enum Part
    {
        TUBE,
        COLLAR,
        BOSS
    }

    public record Piece(Part part, float x0, float y0, float z0, float x1, float y1, float z1)
    {
    }

    public static final TubeLattice DOOR = new TubeLattice(9, 9, true, 40, 50, 10, 30, 100, 8, 30, 150, 8, 30);
    public static final TubeLattice GATE = new TubeLattice(3, 4, false, 0, 4, 6, 16, 22, 6, 16, 0, 0, 0);

    private static final float   SEGMENTS     = 3;
    private static final float[] RADII        = { 0.19F, 0.16F, 0.13F };
    private static final float[] BIG_RADII    = { 0.3F, 0.26F, 0.22F };
    private static final float   FRONT        = 0.15F;
    /** How far a collar's band stands proud of the tube it clasps, and how wide it is along it. */
    private static final float   COLLAR_PROUD = 0.035F;
    private static final float   COLLAR_HALF  = 0.075F;
    private static final float   BOSS         = 0.6F;
    private static final float   BOSS_DEPTH   = 0.45F;
    private static final float   BOSS_PART    = 0.15F;
    private static final int     JITTER       = 4;

    public final int     width;
    public final int     height;
    public final boolean boss;
    private final int clunk;
    private final int across, acrossStep, acrossSlide;
    private final int upright, uprightStep, uprightSlide;
    private final int split, splitTicks, last;

    private TubeLattice(int width, int height, boolean boss, int clunk, int across, int acrossStep, int acrossSlide, int upright, int uprightStep, int uprightSlide,
                        int split, int splitTicks, int last)
    {
        this.width = width;
        this.height = height;
        this.boss = boss;
        this.clunk = clunk;
        this.across = across;
        this.acrossStep = acrossStep;
        this.acrossSlide = acrossSlide;
        this.upright = upright;
        this.uprightStep = uprightStep;
        this.uprightSlide = uprightSlide;
        this.split = split;
        this.splitTicks = splitTicks;
        this.last = last;
    }

    /** @return the tick the collars unlock opening, or lock closing, with a clunk and a puff of steam */
    public int clunk()
    {
        return clunk;
    }

    public int acrossStart()
    {
        return across;
    }

    public int uprightStart()
    {
        return upright;
    }

    /** @return the tick the boss parts, or -1 for a lattice without one */
    public int splitStart()
    {
        return boss ? split : -1;
    }

    public int duration()
    {
        int end = upright + uprightStep * waves(width) + uprightSlide + JITTER;
        end = Math.max(end, across + acrossStep * waves(height) + acrossSlide + JITTER);
        return boss ? Math.max(end, split + splitTicks + last) : end;
    }

    /** @return the pieces standing at that many ticks into opening: all of them before it starts, none once it is done */
    public List<Piece> pieces(float ticks)
    {
        var pieces = new ArrayList<Piece>();
        if (ticks >= duration())
            return pieces;
        float halfWidth = width / 2F;
        float halfHeight = height / 2F;

        for (int row = 0; row < height; row++)
        {
            boolean big = isMiddle(row, height);
            float y = row + 0.5F;
            for (int side = 0; side < 2; side++)
            {
                float reach = big ? reach(halfWidth, bossStart(), last, ticks) : reach(halfWidth, across + acrossStep * wave(row, height) + jitter(row, side), acrossSlide, ticks);
                tube(pieces, true, side == 0 ? 0 : width, side == 0 ? 1 : -1, y, halfWidth, reach, big);
            }
        }
        for (int column = 0; column < width; column++)
        {
            boolean big = isMiddle(column, width);
            float x = column + 0.5F;
            for (int side = 0; side < 2; side++)
            {
                float reach = big ? reach(halfHeight, bossStart(), last, ticks) : reach(halfHeight, upright + uprightStep * wave(column, width) + jitter(column, side + 2), uprightSlide, ticks);
                tube(pieces, false, side == 0 ? 0 : height, side == 0 ? 1 : -1, x, halfHeight, reach, big);
                // The collars ride the upright tube, so each goes with it once the tube's end draws back past it
                for (int row = 0; row < height; row++)
                {
                    float y = row + 0.5F;
                    boolean lower = y <= halfHeight;
                    if (lower != (side == 0) || boss && big && isMiddle(row, height))
                        continue;
                    float along = lower ? y : height - y;
                    if (reach < along)
                        continue;
                    // Two thin bands clasp the crossing, one round each tube, a touch wider than the segment they hold
                    float upright = radius(big, along, halfHeight) + COLLAR_PROUD;
                    float across = radius(isMiddle(row, height), Math.min(x, width - x), halfWidth) + COLLAR_PROUD;
                    pieces.add(new Piece(Part.COLLAR, x - upright, y - COLLAR_HALF, -FRONT - upright, x + upright, y + COLLAR_HALF, -FRONT + upright));
                    pieces.add(new Piece(Part.COLLAR, x - COLLAR_HALF, y - across, FRONT - across, x + COLLAR_HALF, y + across, FRONT + across));
                }
            }
        }
        if (boss)
            boss(pieces, ticks, halfWidth, halfHeight);
        return pieces;
    }

    /** The boss whole, then parted in four, then its quarters sliding off to the four corners of the frame. */
    private void boss(List<Piece> pieces, float ticks, float centreX, float centreY)
    {
        float part = ticks <= split ? 0 : Math.min(1, (ticks - split) / splitTicks) * BOSS_PART;
        float slide = ease(ticks - bossStart(), last);
        for (int corner = 0; corner < 4; corner++)
        {
            int sx = (corner & 1) == 0 ? -1 : 1;
            int sy = (corner & 2) == 0 ? -1 : 1;
            float travelX = centreX - BOSS / 2, travelY = centreY - BOSS / 2;
            float x = centreX + sx * (part + slide * travelX);
            float y = centreY + sy * (part + slide * travelY);
            pieces.add(new Piece(Part.BOSS, Math.min(x, x + sx * BOSS), Math.min(y, y + sy * BOSS), -BOSS_DEPTH, Math.max(x, x + sx * BOSS), Math.max(y, y + sy * BOSS), BOSS_DEPTH));
        }
    }

    /** One tube from its frame to the middle in three segments, each thinner than the one it slides into; horizontal ones lie in front. */
    private void tube(List<Piece> pieces, boolean horizontal, float from, int direction, float at, float length, float reach, boolean big)
    {
        float[] radii = big ? BIG_RADII : RADII;
        float depth = horizontal ? FRONT : -FRONT;
        for (int segment = 0; segment < SEGMENTS; segment++)
        {
            float start = segment * length / SEGMENTS;
            float end = Math.min((segment + 1) * length / SEGMENTS, reach);
            if (end <= start)
                break;
            float r = radii[segment];
            float a = from + direction * start, b = from + direction * end;
            float low = Math.min(a, b), high = Math.max(a, b);
            if (horizontal)
                pieces.add(new Piece(Part.TUBE, low, at - r, depth - r, high, at + r, depth + r));
            else
                pieces.add(new Piece(Part.TUBE, at - r, low, depth - r, at + r, high, depth + r));
        }
    }

    /** @return the radius of the segment of a tube that lies that far out from its frame */
    private static float radius(boolean big, float along, float length)
    {
        int segment = (int) Math.min(SEGMENTS - 1, Math.floor(along / (length / SEGMENTS)));
        return (big ? BIG_RADII : RADII)[segment];
    }

    /** @return how far a tube reaches from its frame, a third less as each segment slides home, slowing as it seats */
    private static float reach(float length, int start, int slide, float ticks)
    {
        if (ticks <= start)
            return length;
        float progress = (ticks - start) / slide;
        if (progress >= 1)
            return 0;
        float stage = (float) Math.floor(progress * SEGMENTS);
        float within = progress * SEGMENTS - stage;
        float settled = 1 - (1 - within) * (1 - within);
        return length * (1 - (stage + settled) / SEGMENTS);
    }

    private static float ease(float ticks, int over)
    {
        if (ticks <= 0)
            return 0;
        float progress = Math.min(1, ticks / over);
        return progress * progress * (3 - 2 * progress);
    }

    private int bossStart()
    {
        return split + splitTicks;
    }

    private boolean isMiddle(int index, int count)
    {
        return boss && count % 2 == 1 && index == count / 2;
    }

    /** @return which wave a row or column goes in, counted out from the middle, the middle itself left to the boss */
    private int wave(int index, int count)
    {
        int distance = (int) Math.floor(Math.abs(index + 0.5F - count / 2F));
        return boss ? Math.max(0, distance - 1) : distance;
    }

    private int waves(int count)
    {
        return wave(0, count);
    }

    /** @return a few ticks' delay of a tube's own, so a wave does not move as one */
    private static int jitter(int index, int side)
    {
        int hash = index * 7919 + side * 104729;
        hash ^= hash >>> 7;
        return Math.floorMod(hash * 31, JITTER);
    }
}
