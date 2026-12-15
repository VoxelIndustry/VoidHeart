package net.voxelindustry.voidheart.common.content.fight;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

/**
 * The fire a player can lay under a boss for free: lava, a fire block and magma. Bosses, and the wardens that shrug off creatures, take none of it and are
 * never set alight by lava; blows and runes of fire still count.
 */
public final class TerrainFire
{
    private TerrainFire()
    {
    }

    public static boolean shrugsOff(Entity entity)
    {
        return entity instanceof PartyBoss || entity.getType().builtInRegistryHolder().is(VoidHeartTags.SHRUGS_OFF_CREATURES);
    }

    public static boolean isTerrainFire(DamageSource source)
    {
        return source.is(DamageTypes.LAVA) || source.is(DamageTypes.IN_FIRE) || source.is(DamageTypes.HOT_FLOOR);
    }
}
