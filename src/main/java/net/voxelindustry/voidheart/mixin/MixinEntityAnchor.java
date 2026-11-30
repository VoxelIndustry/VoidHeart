package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.InertialAnchor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An inertial anchor holds its frame against a blast's push, on the server and on the wearer's own client, which the blast's packet pushes as well.
 */
@Mixin(Entity.class)
public abstract class MixinEntityAnchor
{
    @Inject(method = "pushFromExplosion", at = @At("HEAD"), cancellable = true)
    private void voidheart$anchorHoldsBlast(Vec3 push, CallbackInfo info)
    {
        if (push.lengthSqr() > 1E-8 && InertialAnchor.holds((Entity) (Object) this))
            info.cancel();
    }
}
