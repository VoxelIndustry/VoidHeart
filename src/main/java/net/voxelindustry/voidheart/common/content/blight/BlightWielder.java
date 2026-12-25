package net.voxelindustry.voidheart.common.content.blight;

import net.minecraft.world.entity.LivingEntity;

/** A creature that throws a spear blight of its own, whose hole then takes whom it says rather than whom a player's would. */
public interface BlightWielder
{
    /** Whether the hole draws in and crushes somebody. */
    boolean preysOn(LivingEntity living);

    /** What the thrown spear deals whoever it strikes. */
    float spearDamage();

    /** What each crush of its hole deals. */
    float crush(boolean warp);

    /** The most its hole deals at once as it bursts. */
    float burst();

    /** How hard the hole draws a player in, in blocks a tick each tick. */
    double drag();
}
