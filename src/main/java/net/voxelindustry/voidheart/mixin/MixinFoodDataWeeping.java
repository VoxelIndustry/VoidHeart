package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;
import net.voxelindustry.voidheart.common.content.oil.Clots;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerPall;
import net.voxelindustry.voidheart.common.content.shores.ShoresWeepingEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Under the Weeping's open sky, or with a Clotting Draught's black blood in them, or under a Pallbearer's pall, a hurt player heals nothing from food, and spends none on trying,
// though hunger still starves them
@Mixin(FoodData.class)
public abstract class MixinFoodDataWeeping
{
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isHurt()Z"))
    private boolean voidheart$weepingWithholds(ServerPlayer player, Operation<Boolean> original)
    {
        return original.call(player) && !ShoresWeepingEffects.withholdsHealing(player) && !Clots.withholdsHealing(player)
                && !PallbearerPall.withholdsHealing(player);
    }
}
