package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.Entity;
import net.voxelindustry.voidheart.common.content.fight.TerrainFire;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Lava neither burns a boss nor sets it alight
@Mixin(Entity.class)
public abstract class MixinEntityTerrainFire
{
    @Inject(method = "lavaHurt", at = @At("HEAD"), cancellable = true)
    private void voidheart$terrainFire(CallbackInfo ci)
    {
        if (TerrainFire.shrugsOff((Entity) (Object) this))
            ci.cancel();
    }

    @Inject(method = "lavaIgnite", at = @At("HEAD"), cancellable = true)
    private void voidheart$terrainIgnite(CallbackInfo ci)
    {
        if (TerrainFire.shrugsOff((Entity) (Object) this))
            ci.cancel();
    }
}
