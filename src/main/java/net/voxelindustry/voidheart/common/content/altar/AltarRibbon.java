package net.voxelindustry.voidheart.common.content.altar;

import org.joml.Vector3fc;

/**
 * A stream the client draws from a pillar or skull up into an altar's rift, along a curve, for as long as the altar eats from it and a little after.
 *
 * @param experience whether it carries experience from a skull rather than an offering from a pillar
 * @param startedAt  game time it began
 * @param endedAt    game time the altar stopped eating from it, or -1 while it still does
 */
public record AltarRibbon(Vector3fc from, Vector3fc first, Vector3fc second, Vector3fc to, boolean experience, long startedAt, long endedAt)
{
    public AltarRibbon ended(long time)
    {
        return endedAt >= 0 ? this : new AltarRibbon(from, first, second, to, experience, startedAt, time);
    }
}
