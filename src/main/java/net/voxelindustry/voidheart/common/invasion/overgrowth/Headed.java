package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.phys.Vec3;

/** What stands on a great stem and is struck at the head on the end of it as well: a {@link GardenBudHead} hangs there for it. */
interface Headed
{
    /** The middle of its head. */
    Vec3 headAt();

    EntityDimensions headSize();

    /** Whether its head is there to be struck. */
    boolean headed();

    /** Whether its head is in the way of whoever walks into it. */
    boolean headSolid();

    /** A blow on its head, the same as one on the rest of it unless it says otherwise. */
    default boolean struckHead(ServerLevel level, DamageSource source, float amount)
    {
        return ((Entity) this).hurtServer(level, source, amount);
    }
}
