package net.voxelindustry.voidheart.common.content.underway.convoy;

import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.ASSEMBLING;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.COMING_APART;

/**
 * When each piece of the convoy's body tears out of the tunnel's walls and flies home as it assembles: its segments fill from the head back, each
 * segment's pieces one after another, its legs unfold once the hulls are whole and its flesh grows over the joints last. Coming apart plays the same
 * backwards at twice the pace. Times are in ticks of the assembly, from 0 to {@link ConvoyBalance#ASSEMBLING}.
 */
public final class ConvoyAssembly
{
    /** Pieces in each segment's hull, flown home in this order. */
    public static final int PIECES = 7;
    /** How long a piece is in flight. */
    public static final int FLIGHT = 28;
    /** When each segment's first piece tears out, one after the other from the head. */
    private static final int SEGMENT_EVERY = 20;
    private static final int PIECE_EVERY   = 4;
    private static final int JITTER        = 4;
    /** The legs unfold over the last two seconds, and flesh grows over the last one and a half. */
    public static final int LEGS_FROM  = ASSEMBLING - 40;
    public static final int FLESH_FROM = ASSEMBLING - 30;

    private ConvoyAssembly()
    {
    }

    /** @return the tick of the assembly a piece tears out of the wall */
    public static int launch(int segment, int piece)
    {
        return segment * SEGMENT_EVERY + piece * PIECE_EVERY + (int) (hash(segment, piece, 1) * JITTER);
    }

    /** @return how far a piece has flown home, from 0 still in the wall to 1 in its place */
    public static float home(int segment, int piece, float tick)
    {
        float flown = Math.clamp((tick - launch(segment, piece)) / FLIGHT, 0, 1);
        // Torn out fast, settling into place
        return 1 - (1 - flown) * (1 - flown);
    }

    public static float legs(float tick)
    {
        return Math.clamp((tick - LEGS_FROM) / (ASSEMBLING - LEGS_FROM), 0, 1);
    }

    public static float flesh(float tick)
    {
        return Math.clamp((tick - FLESH_FROM) / (ASSEMBLING - FLESH_FROM), 0, 1);
    }

    /** @return the tick of the assembly that coming apart shows, {@code age} ticks into it */
    public static float apart(float age)
    {
        return ASSEMBLING * (1 - Math.clamp(age / COMING_APART, 0, 1));
    }

    /** @return which wall a piece comes out of: 1 or -1 across the segment */
    public static int side(int segment, int piece)
    {
        return hash(segment, piece, 2) < 0.5 ? -1 : 1;
    }

    /** @return how high up the wall a piece comes out, from 0 at the floor to 1 at the hull's top and beyond */
    public static float height(int segment, int piece)
    {
        return 0.2F + hash(segment, piece, 3) * 1.1F;
    }

    /** @return how far along the tunnel from its place a piece comes out, in blocks */
    public static float along(int segment, int piece)
    {
        return (hash(segment, piece, 4) - 0.5F) * 4;
    }

    /** @return how many half turns a piece spins as it flies, signed */
    public static float spin(int segment, int piece)
    {
        return (hash(segment, piece, 5) - 0.5F) * 6;
    }

    /** @return a steady value from 0 to 1 for a piece and a purpose */
    public static float hash(int segment, int piece, int salt)
    {
        int n = segment * 73856093 ^ piece * 19349663 ^ salt * 83492791;
        n = (n ^ (n >>> 13)) * 1274126177;
        return ((n ^ (n >>> 16)) & 0xFFFF) / (float) 0xFFFF;
    }
}
