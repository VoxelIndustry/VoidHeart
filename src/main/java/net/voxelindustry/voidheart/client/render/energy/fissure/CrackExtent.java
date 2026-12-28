package net.voxelindustry.voidheart.client.render.energy.fissure;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureBalance;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureTile;

/**
 * How large a crack is drawn at a moment, as it tears open, widens and closes.
 *
 * @param half   half its width at its middle
 * @param tear   how far it has torn to its present size, 0 to 1
 * @param closed how far it has drawn shut, 0 to 1
 */
record CrackExtent(float length, float half, float tear, float closed)
{
    static CrackExtent of(VoidFissureTile tile, double time)
    {
        float tear = Mth.clamp((float) (time - tile.tornAt()) / VoidFissureBalance.TEAR_TICKS, 0, 1);
        if (tile.tornAt() == Long.MIN_VALUE)
            tear = 1;
        tear = tear * tear * (3 - 2 * tear);
        float closed = tile.isClosing() ? Mth.clamp((float) (time - tile.closingSince()) / (float) VoidFissureBalance.CLOSE_TICKS, 0, 1) : 0;

        if (tile.isWound())
        {
            var confined = tile.isConfined();
            return new CrackExtent(CrackShape.woundLength(confined) * tear, CrackShape.woundHalf(confined) * tear, tear, closed);
        }
        float width = tile.width();
        float from = tear < 1 ? width - 1 : width;
        return new CrackExtent(Mth.lerp(tear, CrackShape.fissureLength(from), CrackShape.fissureLength(width)),
                Mth.lerp(tear, CrackShape.fissureHalf(from), CrackShape.fissureHalf(width)), tear, closed);
    }
}
