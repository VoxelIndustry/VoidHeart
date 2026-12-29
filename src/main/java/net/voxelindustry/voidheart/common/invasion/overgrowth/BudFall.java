package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.util.Mth;

/**
 * How a bud's head comes down once its stem is cut: it drops with its face where it was, tips onto its side as it lands and rolls a little way, then lies
 * browning. Pure.
 *
 * @param up     how high its middle is, in blocks
 * @param tipped how far over it is, in degrees from upright, on its side at 90
 * @param rolled how far it has rolled about its own length, in degrees
 * @param aside  how far that took it, in blocks
 * @param dead   how brown it has gone, from 0 to 1
 */
public record BudFall(float up, float tipped, float rolled, float aside, float dead)
{
    /** How fast it falls, in blocks a tick more each tick, how far it rolls, in degrees, and how long it takes to roll and to brown, in ticks. */
    private static final float DRAWN = 0.05F, ROLLS = 100;
    private static final int   ROLLING = 22, BROWNS = 40;

    public static float rolls(float radius)
    {
        return radius / 16 * ROLLS * Mth.DEG_TO_RAD;
    }

    public static BudFall at(float cut, BudPosture from)
    {
        float lies = from.radius() / 16, high = Math.max(0, from.headUp() - lies);
        float lands = Mth.sqrt(2 * high / DRAWN);
        float up = lies + Math.max(0, high - DRAWN * cut * cut / 2);
        float turned = Math.clamp((cut - lands + 4) / ROLLING, 0, 1);
        // Quick at first, and slower until it lies
        float share = 1 - (1 - turned) * (1 - turned);
        return new BudFall(up, Mth.lerp(Mth.smoothstep(Math.clamp(cut / (lands + 5), 0, 1)), from.bend(), 90), share * ROLLS, share * rolls(from.radius()),
                Math.clamp((cut - lands) / BROWNS, 0, 1));
    }
}
