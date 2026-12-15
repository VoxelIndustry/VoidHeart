package net.voxelindustry.voidheart.api.abomination;

import org.jetbrains.annotations.ApiStatus;

import java.util.Random;

/**
 * The look of an addon's part, registered on the client with {@link net.voxelindustry.voidheart.api.VoidHeartClientRegistrar#abominationBody}: the boxes it
 * adds to a body that has the part, after VoidHeart's own parts are laid out.
 */
@ApiStatus.Experimental
@FunctionalInterface
public interface BodyContributor
{
    /**
     * @param random seeded by the body, so the same body always gets the same boxes; draw from it to vary the part between bodies
     */
    void build(BodyFrame frame, Random random, BodyBuilder body);
}
