package net.voxelindustry.voidheart.compat.rei;

import dev.architectury.utils.GameInstance;
import me.shedaniel.rei.api.common.display.DisplaySerializerRegistry;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;
import me.shedaniel.rei.api.common.registry.display.ServerDisplayRegistry;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.recipe.AltarRecipe;
import net.voxelindustry.voidheart.common.recipe.ShatterForgeRecipe;
import net.voxelindustry.voidheart.common.recipe.AthanorRecipe;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Recipes only exist on the server, displays are built there and synced to REI clients.
 */
public class VoidHeartREICommonPlugin implements REICommonPlugin
{
    @Override
    public void registerDisplaySerializer(DisplaySerializerRegistry registry)
    {
        registry.register(Identifier.fromNamespaceAndPath(MODID, "altar"), AltarRecipeDisplay.SERIALIZER);
        registry.register(Identifier.fromNamespaceAndPath(MODID, "shatter_forge"), ShatterForgeRecipeDisplay.SERIALIZER);
        registry.register(Identifier.fromNamespaceAndPath(MODID, "athanor"), AthanorRecipeDisplay.SERIALIZER);
        registry.register(Identifier.fromNamespaceAndPath(MODID, "apparatus_components"), ApparatusComponentsDisplay.SERIALIZER);
        registry.register(Identifier.fromNamespaceAndPath(MODID, "amalgamation_organ"), OrganMakingDisplay.SERIALIZER);
        registry.register(Identifier.fromNamespaceAndPath(MODID, "soldier_line"), SoldierLineDisplay.SERIALIZER);
        registry.register(Identifier.fromNamespaceAndPath(MODID, "taken_land"), TakenLandDisplay.SERIALIZER);
    }

    @Override
    public void registerDisplays(ServerDisplayRegistry registry)
    {
        registry.beginRecipeFiller(AltarRecipe.class)
                .filterType(VoidHeartRecipes.ALTAR_TYPE)
                .fill(AltarRecipeDisplay::new);

        registry.beginRecipeFiller(ShatterForgeRecipe.class)
                .filterType(VoidHeartRecipes.SHATTER_FORGE_TYPE)
                .fill(ShatterForgeRecipeDisplay::new);

        registry.beginRecipeFiller(AthanorRecipe.class)
                .filterType(VoidHeartRecipes.ATHANOR_TYPE)
                .fill(AthanorRecipeDisplay::new);

        var server = GameInstance.getServer();
        if (server != null)
            TakenLandDisplay.all(server).forEach(registry::add);
    }
}
