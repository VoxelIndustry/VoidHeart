package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/** A smithing recipe a research names gives nothing until the player has studied it, as the crafting table does. */
@Mixin(SmithingMenu.class)
public abstract class MixinSmithingMenuResearch
{
    @ModifyExpressionValue(method = "createResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;"))
    private <T extends RecipeHolder<?>> Optional<T> refuseLockedRecipe(Optional<T> found)
    {
        if (found.isPresent() && ((ItemCombinerMenuAccessor) this).voidheart$player() instanceof ServerPlayer player
            && !Knowledge.canUse(player, found.get().id().identifier()))
            return Optional.empty();
        return found;
    }
}
