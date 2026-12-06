package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.rune.face.Carrying;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells the face runes which stack an item they laid gave its items to on merging, and how many, so the rune downstream follows exactly those.
 */
@Mixin(ItemEntity.class)
public class MixinItemEntityCarried
{
    @Unique
    private static int voidheart$giving;

    @Inject(method = "merge(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("HEAD"))
    private static void voidheart$counted(ItemEntity toItem, ItemStack toStack, ItemEntity fromItem, ItemStack fromStack, CallbackInfo callbackInfo)
    {
        voidheart$giving = fromStack.getCount();
    }

    @Inject(method = "merge(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("TAIL"))
    private static void voidheart$merged(ItemEntity toItem, ItemStack toStack, ItemEntity fromItem, ItemStack fromStack, CallbackInfo callbackInfo)
    {
        Carrying.merged(fromItem, toItem, voidheart$giving - fromStack.getCount());
    }
}
