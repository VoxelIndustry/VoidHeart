package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.voxelindustry.voidheart.common.content.fight.TerrainFire;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A fire block doesn't set a boss alight either
@Mixin(BaseFireBlock.class)
public abstract class MixinBaseFireBlockTerrainFire
{
    @Inject(method = "fireIgnite", at = @At("HEAD"), cancellable = true)
    private static void voidheart$terrainIgnite(Entity entity, CallbackInfo ci)
    {
        if (TerrainFire.shrugsOff(entity))
            ci.cancel();
    }
}
