package net.voxelindustry.voidheart.api.abomination;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import org.jetbrains.annotations.ApiStatus;

/**
 * What a part lets a body do beyond its numbers, on the server. Every method is optional.
 */
@ApiStatus.Experimental
public interface PartAbilities
{
    PartAbilities NONE = new PartAbilities()
    {
    };

    /** Each tick the body lives. */
    default void tick(PathfinderMob body)
    {
    }

    /** After one of the body's own blows lands on a creature. */
    default void struck(PathfinderMob body, LivingEntity target)
    {
    }
}
