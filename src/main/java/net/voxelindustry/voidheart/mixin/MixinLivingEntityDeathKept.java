package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.gamerules.GameRules;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.backportal.BackPortals;
import net.voxelindustry.voidheart.common.content.chthonian.Firmament;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * What a player keeps through death is set aside at the very start of the death's drops. Grave mods such as Universal Graves empty the inventory just
 * before {@code dropEquipment}, so by then it is too late. Only a death that went through reaches here, so a second heart, a totem or a reincarnation
 * never spends a back portal.
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityDeathKept
{
    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
    private void voidheart$setKeptAside(ServerLevel level, DamageSource source, CallbackInfo info)
    {
        if (!((Object) this instanceof ServerPlayer player))
            return;
        // First, since it gives a Void Armor wearer their own hotbar back, which may hold portals, and takes the racks out of the inventory
        ArmorWear.releaseHotbar(player);
        if (!level.getGameRules().get(GameRules.KEEP_INVENTORY))
            Firmament.stow(player);
        BackPortals.stow(player);
    }
}
