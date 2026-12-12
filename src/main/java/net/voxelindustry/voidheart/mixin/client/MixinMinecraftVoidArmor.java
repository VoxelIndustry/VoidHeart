package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.voxelindustry.voidheart.common.content.armor.ArmorHotbar;
import net.voxelindustry.voidheart.common.content.armor.ArmorPayloads;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import org.spongepowered.asm.mixin.Mixin;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Worn, the Void Armor's keys after its racks' switch its sights instead of selecting a slot, a rack's key puts a raised Assault Staff down, and the drop
// key lets nothing go
@Mixin(net.minecraft.client.Minecraft.class)
public abstract class MixinMinecraftVoidArmor
{
    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;setSelectedSlot(I)V"))
    private void voidheart$capabilityKeys(Inventory inventory, int slot, Operation<Void> original)
    {
        if (slot >= ArmorHotbar.RACKS && ArmorWear.wearing(inventory.player))
            ClientPlayNetworking.send(new ArmorPayloads.Capability(slot - ArmorHotbar.RACKS));
        else
        {
            if (AssaultStaff.armed(inventory.player))
                ClientPlayNetworking.send(new ArmorPayloads.Assault(ArmorPayloads.Assault.DISARM));
            original.call(inventory, slot);
        }
    }

    // With the Assault Staff raised, the use key fires it and neither hand reaches the world
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void voidheart$assaultUse(CallbackInfo ci)
    {
        if (voidheart$armed())
            ci.cancel();
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void voidheart$assaultAttack(CallbackInfoReturnable<Boolean> cir)
    {
        if (voidheart$armed())
            cir.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void voidheart$assaultMine(boolean down, CallbackInfo ci)
    {
        if (voidheart$armed())
            ci.cancel();
    }

    private boolean voidheart$armed()
    {
        var player = ((net.minecraft.client.Minecraft) (Object) this).player;
        return player != null && AssaultStaff.armed(player);
    }

    @WrapWithCondition(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;dropItem(Lnet/minecraft/client/player/LocalPlayer;Z)V"))
    private boolean voidheart$keepRack(MultiPlayerGameMode gameMode, LocalPlayer player, boolean all)
    {
        return !ArmorWear.wearing(player);
    }
}
