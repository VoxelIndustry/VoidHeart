package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.ReputationEventType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A villager holds no blow against anyone that it was dealt in its sleep, or beating one down to cure it, or waking one a Suitor leads off, would cost whoever did the village. */
@Mixin(Villager.class)
public abstract class MixinVillagerChangeling
{
    @Inject(method = "onReputationEventFrom", at = @At("HEAD"), cancellable = true)
    private void voidheart$sleptThrough(ReputationEventType type, Entity source, CallbackInfo info)
    {
        if (type == ReputationEventType.VILLAGER_HURT && Changelings.asleep((Villager) (Object) this))
            info.cancel();
    }
}
