package net.voxelindustry.voidheart.common.invasion;

import org.jspecify.annotations.Nullable;

/**
 * What a lamprey takes from the sea's plants: the top of a kelp stalk, leaving its root to grow back, seagrass, and the life out of coral, which it leaves
 * dead and barren as a gorger leaves grazed grass. Pure, so it is unit tested; its blocks are named by their ids' paths.
 */
public final class LampreyDiet
{
    private LampreyDiet()
    {
    }

    /**
     * What a lamprey gains from a plant, by its block's id path, or 0 for one it doesn't eat.
     *
     * @param kelpOverKelp whether a kelp top stands on more kelp, so the stalk keeps a root when its top is cropped
     */
    public static float massOf(String path, boolean kelpOverKelp)
    {
        if (path.equals("kelp"))
            return kelpOverKelp ? InvasionBalance.MASS_KELP : 0;
        if (path.equals("seagrass") || path.equals("tall_seagrass"))
            return InvasionBalance.MASS_SEAGRASS;
        return deadCoral(path) != null ? InvasionBalance.MASS_CORAL : 0;
    }

    /**
     * The dead coral a living one is left as, by its block's id path: block, plant, fan and wall fan alike, or null for anything else.
     */
    public static @Nullable String deadCoral(String path)
    {
        if (path.startsWith("dead_") || !path.contains("coral"))
            return null;
        for (var kind : new String[] { "tube", "brain", "bubble", "fire", "horn" })
            if (path.equals(kind + "_coral") || path.equals(kind + "_coral_block") || path.equals(kind + "_coral_fan") || path.equals(kind + "_coral_wall_fan"))
                return "dead_" + path;
        return null;
    }
}
