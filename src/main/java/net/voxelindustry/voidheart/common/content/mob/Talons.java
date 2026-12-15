package net.voxelindustry.voidheart.common.content.mob;

import net.minecraft.world.entity.Entity;

/**
 * A flyer that seizes its prey and carries it hanging under it, as a ride the prey can't leave by sneaking: only a blow on the flyer lets it go.
 */
public interface Talons
{
    /** Whether this passenger hangs in its talons, rather than riding it. */
    boolean holdsInTalons(Entity passenger);

    /** Whether an entity hangs in the talons of what it rides. */
    static boolean held(Entity entity)
    {
        return entity.getVehicle() instanceof Talons talons && talons.holdsInTalons(entity);
    }
}
