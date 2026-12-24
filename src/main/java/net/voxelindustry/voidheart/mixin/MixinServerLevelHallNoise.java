package net.voxelindustry.voidheart.mixin;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperHearing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Every noise is carried to the keepers of the palatine halls too, which hear far past vanilla's listeners
@Mixin(ServerLevel.class)
public class MixinServerLevelHallNoise
{
    @Inject(method = "gameEvent(Lnet/minecraft/core/Holder;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/gameevent/GameEvent$Context;)V", at = @At("HEAD"))
    private void voidheart$carryNoise(Holder<GameEvent> event, Vec3 position, GameEvent.Context context, CallbackInfo ci)
    {
        KeeperHearing.noise((ServerLevel) (Object) this, event, position, context);
    }
}
