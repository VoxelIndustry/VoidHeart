package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// A Void Armor wearer crouches lower than a player, so the frame, scaled half again, fits a two-high passage
@Mixin(Avatar.class)
public abstract class MixinAvatarVoidArmor
{
    @ModifyReturnValue(method = "getDefaultDimensions", at = @At("RETURN"))
    private EntityDimensions voidheart$lowCrouch(EntityDimensions dimensions, Pose pose)
    {
        if (pose == Pose.CROUCHING && (Object) this instanceof Player player && ArmorWear.wearing(player))
            return new EntityDimensions(dimensions.width(), ArmorBalance.CROUCH_HEIGHT, ArmorBalance.CROUCH_EYE, dimensions.attachments(), false);
        return dimensions;
    }
}
