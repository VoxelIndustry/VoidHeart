package net.voxelindustry.voidheart.common.content.body.bearing;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** How a kind of creature takes somebody with The Bearing. The void's own and every boss never kneel, nor does a beast that wouldn't fight them anyway. */
public enum Manner
{
    NEVER,
    BRIEFLY,
    KNEELS;

    public static Manner of(Mob mob)
    {
        if (mob.is(VoidHeartTags.NEVER_KNEELS) || BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals(MODID))
            return NEVER;
        if (mob.is(VoidHeartTags.KNEELS_BRIEFLY))
            return BRIEFLY;
        return mob instanceof Enemy ? KNEELS : NEVER;
    }

    /** Whether creatures of this kind would fight, and so are held off by The Bearing and roused by a blow. */
    public static boolean fights(Mob mob)
    {
        return mob instanceof Enemy && of(mob) != NEVER;
    }
}
