package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.world.entity.LivingEntity;

/**
 * What an addon's part does to a body. The mod's own parts are told apart through {@link AbominationPart#kind()} where they act, and have none.
 */
public interface PartBehaviour
{
    PartBehaviour NONE = new PartBehaviour()
    {
    };

    /** Tunes the body's numbers, after its frame, blood, form, the mod's own parts and its stops have set them. */
    default AbominationStats stats(AbominationDesign design, AbominationStats stats)
    {
        return stats;
    }

    /** Each tick the body lives, on the server. */
    default void tick(Abomination body)
    {
    }

    /** After a blow of the body's own lands on a creature, on the server. */
    default void struck(Abomination body, LivingEntity target)
    {
    }
}
