package net.voxelindustry.voidheart.common.content.cathedral;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.mob.FallenAdept;
import net.voxelindustry.voidheart.common.content.mob.FallenBishop;
import net.voxelindustry.voidheart.common.content.mob.FallenElder;
import net.voxelindustry.voidheart.common.content.mob.FallenNovice;

/**
 * What the broken lancets' light does to the Fallen: one standing in it takes only {@link LightShaftTile#WARD} of the damage dealt to it.
 */
public final class LightShafts
{
    private LightShafts()
    {
    }

    public static boolean isFallen(Entity entity)
    {
        return entity instanceof FallenNovice || entity instanceof FallenAdept || entity instanceof FallenElder || entity instanceof FallenBishop;
    }

    public static boolean shining(Level level, Entity entity)
    {
        for (var shaft : LightShaftTile.near(level, entity.blockPosition()))
        {
            if (shaft.lights(level, entity))
                return true;
        }
        return false;
    }

    /** The damage a creature takes, warded if it is a Fallen standing in the light. */
    public static float warded(Level level, Entity entity, float damage)
    {
        return isFallen(entity) && shining(level, entity) ? damage * LightShaftTile.WARD : damage;
    }
}
