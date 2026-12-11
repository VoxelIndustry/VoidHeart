package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.sin.appetite.Appetites;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A Tempered Ravenous tool wears as if it had one more level of Unbreaking, on the struck block and the bite alike.
 */
@Mixin(ItemStack.class)
public abstract class MixinItemStackTempered
{
    @ModifyReturnValue(method = "processDurabilityChange", at = @At("RETURN"))
    private int tempered(int amount, int requested, ServerLevel level, @Nullable ServerPlayer player)
    {
        return Appetites.tempered(level, (ItemStack) (Object) this, amount);
    }
}
