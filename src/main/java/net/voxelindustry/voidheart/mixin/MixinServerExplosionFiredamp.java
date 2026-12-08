package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.saltpits.FiredampTile;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An explosion lights any firedamp it reaches.
 */
@Mixin(ServerExplosion.class)
public abstract class MixinServerExplosionFiredamp
{
    @Shadow
    @Final
    private ServerLevel level;

    @Shadow
    public abstract Vec3 center();

    @Shadow
    public abstract float radius();

    @Inject(method = "explode", at = @At("HEAD"))
    private void lightFiredamp(CallbackInfoReturnable<Integer> cir)
    {
        FiredampTile.explosionAt(level, center(), radius());
    }
}
