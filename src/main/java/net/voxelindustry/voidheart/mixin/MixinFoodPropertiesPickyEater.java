package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.sin.appetite.Appetites;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Picky eater: food eaten with a Ravenous tool paying it in the hotbar feeds half, unless it is gilded.
 */
@Mixin(FoodProperties.class)
public abstract class MixinFoodPropertiesPickyEater
{
    @WrapOperation(method = "onConsume", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodData;eat(Lnet/minecraft/world/food/FoodProperties;)V"))
    private void voidheart$pickyEater(FoodData food, FoodProperties properties, Operation<Void> original, Level level, LivingEntity user, ItemStack stack,
                                      Consumable consumable)
    {
        original.call(food, user instanceof Player player ? Appetites.fed(player, stack, properties) : properties);
    }
}
