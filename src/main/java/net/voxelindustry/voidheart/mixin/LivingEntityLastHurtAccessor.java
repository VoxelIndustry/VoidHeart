package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// A hit turned aside still sets the bar later hits in its cooldown must clear, as one that landed would
@Mixin(LivingEntity.class)
public interface LivingEntityLastHurtAccessor
{
    @Accessor("lastHurt")
    float voidheart$getLastHurt();

    @Accessor("lastHurt")
    void voidheart$setLastHurt(float lastHurt);
}
