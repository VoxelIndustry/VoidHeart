package net.voxelindustry.voidheart.client.render.altar;

import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;

/**
 * How open a void altar's rift is through a rite, from the altar's own counters alone. While the altar warms, a seam of light runs out from a point to
 * its full length, then its sides part on the void. It breathes while the rite eats, and flares each time it swallows an offering. When the rite is
 * done its sides close in first and its length after, brightening as it goes, and it ends in a flash that throws a ring across the floor.
 */
public final class RiftTimeline
{
    // Ticks of warming the seam takes to reach its length, and the tick its sides start to part
    public static final float SEAM_TICKS = 30;
    public static final float PART_AT    = 22;
    // How far it breathes while open, and over how many ticks
    public static final float BREATH        = 0.07F;
    public static final float BREATH_PERIOD = 46;
    // A swallow widens it for this many ticks
    public static final float FLARE_TICKS = 14;
    public static final float FLARE_OPEN  = 0.3F;
    public static final int   FLARE_HALO  = 1;
    public static final int   HALO        = 2;
    // While closing: the share of the closing its sides take, and when its length starts to go
    public static final float CLOSE_SIDES  = 0.55F;
    public static final float CLOSE_LENGTH = 0.4F;
    public static final float CLOSE_GLOW   = 0.8F;
    // After it closes, the flash and the ring across the floor, in ticks
    public static final float FLASH_TICKS = 8;
    public static final float RING_TICKS  = 22;

    private RiftTimeline()
    {
    }

    /**
     * @param warm         ticks the altar has warmed, partial tick added
     * @param cool         ticks left of its cooling, partial tick taken off
     * @param crafting     whether a rite is under way
     * @param sinceSwallow ticks since the rift last swallowed an offering, negative for never
     * @param sinceClosed  ticks since the rift closed on a finished rite, negative for never
     */
    public static Pose pose(float warm, float cool, boolean crafting, float worldTime, float sinceSwallow, float sinceClosed)
    {
        float flash = sinceClosed >= 0 && sinceClosed < FLASH_TICKS ? 1 - sinceClosed / FLASH_TICKS : 0;
        float ring = sinceClosed >= 0 && sinceClosed < RING_TICKS ? sinceClosed / RING_TICKS : -1;

        // A rite begun while the last one still cools opens its own seam rather than closing the last one's rift
        if (cool > 0 && !crafting)
        {
            float closing = 1 - Math.clamp(cool / VoidAltarTile.COOLING_TIME, 0, 1);
            float open = 1 - easeIn(Math.clamp(closing / CLOSE_SIDES, 0, 1));
            float length = 1 - easeIn(Math.clamp((closing - CLOSE_LENGTH) / (1 - CLOSE_LENGTH), 0, 1));
            return new Pose(length, open, HALO, 1 + CLOSE_GLOW * closing, 0, flash, ring);
        }
        if (!crafting || warm <= 0)
            return new Pose(0, 0, 0, 0, 0, flash, ring);

        float length = easeOut(Math.clamp(warm / SEAM_TICKS, 0, 1));
        float parting = Math.clamp((warm - PART_AT) / (VoidAltarTile.WARMING_TIME - PART_AT), 0, 1);
        float open = parting <= 0 ? 0 : easeOutBack(parting);
        int halo = parting < 0.5F ? HALO - 1 : HALO;
        float glow = 1;
        float pour = 0;

        if (warm >= VoidAltarTile.WARMING_TIME)
        {
            open *= 1 + BREATH * (float) Math.sin(worldTime * 2 * Math.PI / BREATH_PERIOD);
            pour = 1;
        }
        if (sinceSwallow >= 0 && sinceSwallow < FLARE_TICKS)
        {
            float flare = 1 - sinceSwallow / FLARE_TICKS;
            open += FLARE_OPEN * flare;
            halo += Math.round(FLARE_HALO * flare);
            glow += flare * 0.6F;
        }
        return new Pose(length, open, halo, glow, pour, flash, ring);
    }

    static float easeOut(float t)
    {
        float inverse = 1 - t;
        return 1 - inverse * inverse * inverse;
    }

    static float easeIn(float t)
    {
        return t * t * t;
    }

    static float easeOutBack(float t)
    {
        float overshoot = 1.4F;
        float shifted = t - 1;
        return 1 + (overshoot + 1) * shifted * shifted * shifted + overshoot * shifted * shifted;
    }

    /**
     * @param length how much of its length shows
     * @param open   how far its sides have parted, past 1 while it flares
     * @param halo   pixels its glow reaches past the rim
     * @param glow   brightness of its edge, past 1 while it flares or closes
     * @param pour   whether it pours into the catalyst
     * @param flash  the flash it closes in, fading from 1
     * @param ring   how far the ring has crossed the floor, or negative when there is none
     */
    public record Pose(float length, float open, int halo, float glow, float pour, float flash, float ring)
    {
        public boolean visible()
        {
            return length > 0;
        }
    }
}
