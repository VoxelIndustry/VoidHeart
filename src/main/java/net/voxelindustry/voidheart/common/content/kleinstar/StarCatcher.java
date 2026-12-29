package net.voxelindustry.voidheart.common.content.kleinstar;

import net.minecraft.world.phys.Vec3;

/** An entity that takes Klein Stars out of the air rather than let them burst on it, see {@link KleinStar#divert} and {@link KleinStar#hurl}. */
public interface StarCatcher
{
    /** @return the middle of what its hand is out for or holds */
    Vec3 hand(float partialTicks);

    /** A star it had come to its hand has reached it. @return whether it takes hold of it, or else it bursts there */
    boolean takes(KleinStar star);

    /** @return whether it still holds a star it took, or else it bursts where it is */
    boolean holds(KleinStar star);
}
