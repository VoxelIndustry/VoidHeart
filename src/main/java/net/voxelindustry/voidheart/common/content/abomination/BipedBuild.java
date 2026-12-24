package net.voxelindustry.voidheart.common.content.abomination;

import java.util.Random;

/**
 * Which way an upright body is misshapen, picked by its seed, as is the hand it favours. Kept here rather than with its look, since a server must know
 * which hand holds its weapon.
 */
public enum BipedBuild
{
    /** One huge arm hanging near the ground and one withered, a small head sunk between uneven shoulders. */
    LOPSIDED,
    /** Too tall and too thin, its hands hanging below its knees. */
    STRETCHED,
    /** A barrel of a trunk on short legs, its face low in its chest. */
    TOP_HEAVY;

    private static final long SALT = 0xB1_9ED0_5EEDL;

    public static BipedBuild of(long seed)
    {
        return values()[new Random(seed ^ SALT).nextInt(values().length)];
    }

    /** Whether it holds its weapon in its left hand, which is the huge one on a lopsided body. */
    public static boolean leftHanded(long seed)
    {
        var random = new Random(seed ^ SALT);
        random.nextInt(values().length);
        return random.nextBoolean();
    }
}
