package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.util.RandomSource;

/**
 * Which dominion's strand an opening onto the Shores lands on. Any but the sealed one at the east end, each as likely, until the pilgrims stand to be
 * fought and those whose pilgrim the opener has seen fall grow less likely.
 */
public final class ShoresLanding
{
    public static final int DOMINIONS = 8;
    /** The sealed dominion, at the east end, where no opening lands. */
    public static final int SEALED    = DOMINIONS - 1;

    private ShoresLanding()
    {
    }

    public static int pick(RandomSource random)
    {
        return random.nextInt(SEALED);
    }
}
