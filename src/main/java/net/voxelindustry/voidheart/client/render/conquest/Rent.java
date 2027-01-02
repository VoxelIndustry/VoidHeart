package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresNoise;

/**
 * Where a territory's ground would tear: a ragged rent through its middle with a branch off one side. Each cell has how far into the rent it is, in cells,
 * below 0 outside it, kept in a byte so that the shader and whatever is drawn round the rent agree to a cell on where it gapes.
 */
final class Rent
{
    /** As {@code war_land.fsh} has them. */
    static final float DEEPEST = 3.6F;
    private static final float RANGE = 16;

    private static final float WIDE          = 2.4F;
    private static final float NARROWS       = 0.13F;
    private static final float RAGGED        = 1.2F;
    private static final float WANDERS       = 7;
    private static final float BRANCH        = 1.4F;
    private static final float BRANCH_SHRINKS = 0.12F;
    private static final float WHOLE_FROM     = 15;

    private Rent()
    {
    }

    static int byteAt(WorldPlan plan, int x, int z)
    {
        int owner = plan.owner(x, z);
        return owner == WorldPlan.OUTSIDE ? 0 : Math.round(Math.clamp(into(plan, owner, x, z) / RANGE + 0.5F, 0, 1) * 255);
    }

    static float depth(int kept)
    {
        return (kept / 255F - 0.5F) * RANGE;
    }

    static boolean gapes(float depth, float open)
    {
        return open > 0 && depth > (1 - open) * DEEPEST;
    }

    private static float into(WorldPlan plan, int territory, int x, int z)
    {
        var middle = plan.territory(territory);
        double way = WarLand.chance(territory, 51, 0) * Math.PI;
        float cos = (float) Math.cos(way);
        float sin = (float) Math.sin(way);
        float offX = x - middle.x();
        float offZ = z - middle.z();
        float small = Math.min(1, (float) Math.sqrt(middle.cells()) / WHOLE_FROM);
        float along = offX * cos + offZ * sin;
        float across = offZ * cos - offX * sin;
        float wanders = (ShoresNoise.smooth(along / 3 + 50, territory * 9, 53) - 0.5F) * WANDERS;
        float wide = Math.max(0, WIDE - Math.abs(along) * NARROWS) * small + ShoresNoise.smooth(along / 2 + 7, territory * 9, 54) * RAGGED * small;
        float branch = across > 0 ? Math.max(0, BRANCH - across * BRANCH_SHRINKS) * small : 0;
        float offBranch = Math.abs(along * 0.5F + across - 1 + (ShoresNoise.smooth(across / 2.5F, territory * 9, 55) - 0.5F) * 6);
        return Math.max(wide - Math.abs(across - wanders), branch - offBranch);
    }
}
