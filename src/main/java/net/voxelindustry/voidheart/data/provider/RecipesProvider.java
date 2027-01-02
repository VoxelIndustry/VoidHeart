package net.voxelindustry.voidheart.data.provider;

import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricRecipeProvider;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.BlockFamilies;
import net.minecraft.data.BlockFamily;
import net.minecraft.data.BlockFamily.Variant;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.Identifier;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.item.BlockItem;
import net.voxelindustry.steamlayer.recipe.data.RecipeBaseBuilder;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerContent;
import net.voxelindustry.voidheart.common.content.body.BodyContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateContent;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.steamlayer.recipe.ingredient.ItemStackRecipeIngredient;
import net.voxelindustry.steamlayer.recipe.ingredient.ItemStackTransformIngredient;
import net.voxelindustry.steamlayer.recipe.ingredient.ItemTagRecipeIngredient;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.minecraft.core.component.DataComponentPatch;
import net.voxelindustry.voidheart.common.recipe.AltarRecipe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeSapItem;
import net.voxelindustry.voidheart.common.content.glebe.SapTemper;
import net.voxelindustry.voidheart.common.recipe.AthanorRecipe;
import net.voxelindustry.voidheart.common.recipe.ShatterForgeRecipe;
import net.voxelindustry.voidheart.common.content.shatterforge.ForgeOverclock;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionContent;
import net.voxelindustry.voidheart.common.content.theatre.TheatreContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumContent;
import net.voxelindustry.voidheart.common.content.apparatus.ApparatusComponent;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.energy.pearl.PearlContent;
import net.voxelindustry.voidheart.common.energy.superfluid.TesseractItem;
import net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent;
import net.voxelindustry.voidheart.common.content.coalescence.VesselFill;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.research.BoundlessContent;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.data.VoidHeartDataGenerator;
import net.voxelindustry.voidheart.data.energy.EnergyDatagen;
import net.voxelindustry.voidheart.data.energy.EnergyRecipes;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class RecipesProvider extends FabricRecipeProvider
{
    private static final Map<Variant, Offer> STONECUTTING_OFFERERS = Map.of(
            Variant.CUT, RecipeProvider::stonecutterResultFromBase,
            Variant.STAIRS, RecipeProvider::stonecutterResultFromBase,
            Variant.SLAB, (provider, category, output, input) -> provider.stonecutterResultFromBase(category, output, input, 2),
            Variant.WALL, RecipeProvider::stonecutterResultFromBase,
            Variant.POLISHED, RecipeProvider::stonecutterResultFromBase
    );

    public RecipesProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registriesFuture)
    {
        super(output, registriesFuture);
    }

    @Override
    protected RecipeProvider createRecipeProvider(HolderLookup.Provider registries, BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements)
    {
        // SteamLayer recipes hold ItemStacks, which datagen cannot build until item components are bound
        if (!Items.AIR.builtInRegistryHolder().areComponentsBound())
            BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries).forEach(DataComponentInitializers.PendingComponents::apply);

        return new VoidHeartRecipeProvider(recipes, advancements);
    }

    @Override
    public String getName()
    {
        return "VoidHeart Recipes";
    }

    private static class VoidHeartRecipeProvider extends RecipeProvider
    {
        private static final int ALTAR_TIME = 20;
        /**
         * The ender shard rite takes three times a common one, so it stays a fallback beside Endermen and ley veins.
         */
        private static final int ENDER_SHARD_TIME = ALTAR_TIME * 3;
        private static final int SIN_INFUSION_TIME = 40;

        VoidHeartRecipeProvider(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements)
        {
            super(recipes, advancements);
        }

        private void generateFamilyRecipes(BlockFamily family)
        {
            generateRecipes(family, FeatureFlags.VANILLA_SET);
            STONECUTTING_OFFERERS.forEach((variant, offer) ->
            {
                if (family.getVariants().containsKey(variant))
                    offer.accept(this, RecipeCategory.BUILDING_BLOCKS, family.get(variant), family.getBaseBlock());
            });
        }

        /**
         * The rooms of the Daedalus are furnished with these, and players can build with them too. The ruined bookshelf is only found there.
         */
        private void buildDaedalusDecor()
        {
            inlaid(VoidHeartBlocks.BRONZE_INLAID_VOIDSTONE, Items.COPPER_INGOT);
            inlaid(VoidHeartBlocks.IRON_INLAID_VOIDSTONE, Items.IRON_INGOT);

            offerReversibleStoneCuttingRecipe(VoidHeartBlocks.VOIDSTONE_ENGRAVED_GEAR, VoidHeartBlocks.VOIDSTONE_POLISHED);
            offerReversibleStoneCuttingRecipe(VoidHeartBlocks.VOIDSTONE_ENGRAVED_EYE, VoidHeartBlocks.VOIDSTONE_POLISHED);
            offerReversibleStoneCuttingRecipe(VoidHeartBlocks.VOIDSTONE_GLYPHS, VoidHeartBlocks.VOIDSTONE_POLISHED);
            offerReversibleStoneCuttingRecipe(VoidHeartBlocks.VOIDSTONE_STARRED, VoidHeartBlocks.VOIDSTONE_POLISHED);

            cagedLamp(VoidHeartBlocks.CAGED_LAMP_AMBER, Items.GLOWSTONE);
            cagedLamp(VoidHeartBlocks.CAGED_LAMP_TEAL, Items.SEA_LANTERN);
            cagedLamp(VoidHeartBlocks.CAGED_LAMP_PALE, Items.END_ROD);

            rug(VoidHeartBlocks.UMBRAL_RUG, DyeColor.BLACK);
            rug(VoidHeartBlocks.VIOLET_RUG, DyeColor.PURPLE);
            rug(VoidHeartBlocks.TEAL_RUG, DyeColor.CYAN);

            shaped(RecipeCategory.BUILDING_BLOCKS, VoidHeartBlocks.VOIDSTONE_BOOKSHELF)
                    .pattern("VVV").pattern("BBB").pattern("VVV")
                    .define('V', VoidHeartBlocks.VOIDSTONE_POLISHED)
                    .define('B', Items.BOOK)
                    .unlockedBy(getHasName(VoidHeartBlocks.VOIDSTONE_POLISHED), has(VoidHeartBlocks.VOIDSTONE_POLISHED))
                    .save(output);
        }

        /** Laid out as vanilla's anvil is, in a sin metal's blocks and ingots. */
        private void sinAnvil(Block anvil, Block metalBlock, Item ingot)
        {
            shaped(RecipeCategory.DECORATIONS, anvil)
                    .pattern("BBB").pattern(" I ").pattern("III")
                    .define('B', metalBlock)
                    .define('I', ingot)
                    .unlockedBy(getHasName(ingot), has(ingot))
                    .save(output);
        }

        /** Glass leaded with sloth's lead, which a stonecutter cuts into any of the windows. */
        private void buildStainedGlass()
        {
            var leaded = net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassContent.LEADED_GLASS;
            shaped(RecipeCategory.BUILDING_BLOCKS, leaded, 8)
                    .pattern("GGG").pattern("GLG").pattern("GGG")
                    .define('G', Items.GLASS)
                    .define('L', VoidHeartItems.LISTLESS_LEAD_INGOT)
                    .unlockedBy(getHasName(VoidHeartItems.LISTLESS_LEAD_INGOT), has(VoidHeartItems.LISTLESS_LEAD_INGOT))
                    .save(output);
            shaped(RecipeCategory.DECORATIONS, net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassContent.LEADED_GLASS_PANE, 16)
                    .pattern("GGG").pattern("GGG")
                    .define('G', leaded)
                    .unlockedBy(getHasName(leaded), has(leaded))
                    .save(output);
            for (var glass : net.voxelindustry.voidheart.common.content.stainedglass.StainedGlass.ALL)
                stonecutterResultFromBase(RecipeCategory.DECORATIONS, net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassContent.window(glass), leaded);
        }

        private void inlaid(Block inlaid, Item metal)
        {
            shaped(RecipeCategory.BUILDING_BLOCKS, inlaid, 8)
                    .pattern("VVV").pattern("VMV").pattern("VVV")
                    .define('V', VoidHeartBlocks.VOIDSTONE_POLISHED)
                    .define('M', metal)
                    .unlockedBy(getHasName(VoidHeartBlocks.VOIDSTONE_POLISHED), has(VoidHeartBlocks.VOIDSTONE_POLISHED))
                    .save(output);
        }

        private void cagedLamp(Block lamp, Item light)
        {
            shaped(RecipeCategory.BUILDING_BLOCKS, lamp, 2)
                    .pattern("NVN").pattern("VLV").pattern("NVN")
                    .define('N', Items.IRON_NUGGET)
                    .define('V', VoidHeartBlocks.VOIDSTONE_POLISHED)
                    .define('L', light)
                    .unlockedBy(getHasName(light), has(light))
                    .save(output);
        }

        private void rug(Block rug, DyeColor color)
        {
            var wool = Items.WOOL.pick(color);
            shaped(RecipeCategory.DECORATIONS, rug, 3)
                    .pattern("WAW")
                    .define('W', wool)
                    .define('A', Items.AMETHYST_SHARD)
                    .unlockedBy(getHasName(wool), has(wool))
                    .save(output);
        }

        private final AltarDraughts draughts = new AltarDraughts();

        @Override
        public void buildRecipes()
        {
            BlockFamilies.getAllFamilies()
                    .filter(VoidHeartDataGenerator::isVoidHeartFamily)
                    .filter(BlockFamily::shouldGenerateCraftingRecipe)
                    .forEach(this::generateFamilyRecipes);

            offerReversibleStoneCuttingRecipe(VoidHeartBlocks.VOIDSTONE_BRICKS_VERTICAL, VoidHeartBlocks.VOIDSTONE_BRICKS);

            offerReversibleStoneCuttingRecipe(VoidHeartBlocks.VOIDSTONE_TILE, VoidHeartBlocks.VOIDSTONE);
            offerReversibleStoneCuttingRecipe(VoidHeartBlocks.VOIDSTONE_TILE_SMALL, VoidHeartBlocks.VOIDSTONE_TILE);
            offerReversibleStoneCuttingRecipe(VoidHeartBlocks.VOIDSTONE_TILE_SMALL_CARVED, VoidHeartBlocks.VOIDSTONE_TILE);
            offerReversibleStoneCuttingRecipe(VoidHeartBlocks.VOIDSTONE_TILE_SMALL_CHISELED, VoidHeartBlocks.VOIDSTONE_TILE);

            offerReversibleStoneCuttingRecipe(VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_BRICKS);
            offerReversibleStoneCuttingRecipe(VoidHeartBlocks.VOIDSTONE_CHISELED, VoidHeartBlocks.VOIDSTONE_POLISHED);

            offerReversibleStoneCuttingRecipe(VoidHeartBlocks.VOIDSTONE_PILLAR, VoidHeartBlocks.VOIDSTONE);

            for (var block : List.of(VoidHeartBlocks.SUN_SANDSTONE_BRICKS, VoidHeartBlocks.CUT_SUN_SANDSTONE, VoidHeartBlocks.CARVED_SUN_SANDSTONE))
                offerReversibleStoneCuttingRecipe(block, VoidHeartBlocks.SUN_SANDSTONE);
            for (var block : List.of(net.voxelindustry.voidheart.common.content.geode.GeodeContent.NOUVEAU_STONE_BRICKS,
                    net.voxelindustry.voidheart.common.content.geode.GeodeContent.CARVED_NOUVEAU_STONE,
                    net.voxelindustry.voidheart.common.content.geode.GeodeContent.NOUVEAU_STONE_PILLAR,
                    net.voxelindustry.voidheart.common.content.geode.GeodeContent.MOSAIC_TILE))
                offerReversibleStoneCuttingRecipe(block, net.voxelindustry.voidheart.common.content.geode.GeodeContent.NOUVEAU_STONE);
            for (var block : List.of(TheatreContent.PLASTER_PANEL, TheatreContent.GILT_CORNICE, TheatreContent.PLASTER_PILASTER, TheatreContent.PAINTED_CEILING))
                offerReversibleStoneCuttingRecipe(block, TheatreContent.THEATRE_PLASTER);
            offerRavenousGoldNuggets();
            shaped(RecipeCategory.COMBAT, VoidHeartItems.COVENANT_BANNER)
                    .pattern("CCC").pattern("CIC").pattern(" S ")
                    .define('C', VoidHeartItems.PILGRIM_CLOTH)
                    .define('I', RuneContent.GRAVING_INK)
                    .define('S', Items.STICK)
                    .unlockedBy(getHasName(VoidHeartItems.PILGRIM_CLOTH), has(VoidHeartItems.PILGRIM_CLOTH))
                    .save(output);
            // The grapnel: two iron prongs on a shank bound in pilgrim cloth, on a lead for its line
            shaped(RecipeCategory.TOOLS, VoidHeartItems.GRAPNEL)
                    .pattern("I I").pattern(" C ").pattern(" L ")
                    .define('I', Items.IRON_INGOT)
                    .define('C', VoidHeartItems.PILGRIM_CLOTH)
                    .define('L', Items.LEAD)
                    .unlockedBy(getHasName(VoidHeartItems.PILGRIM_CLOTH), has(VoidHeartItems.PILGRIM_CLOTH))
                    .save(output);
            shaped(RecipeCategory.DECORATIONS, ShoresContent.TIDE_GLASS_PANE, 16)
                    .pattern("GGG").pattern("GGG")
                    .define('G', ShoresContent.TIDE_GLASS)
                    .unlockedBy(getHasName(ShoresContent.TIDE_GLASS), has(ShoresContent.TIDE_GLASS))
                    .save(output);
            offerAltarRecipe("tide_lens", VoidHeartItems.TIDE_LENS, ShoresContent.TIDE_GLASS_PANE,
                    ShoresContent.TIDE_GLASS, ShoresContent.TIDE_GLASS, VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.ARROGANT_IRON_INGOT,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD);
            // One way only: a slab is half a pillar, cutting it back would double it
            stonecutterResultFromBase(RecipeCategory.BUILDING_BLOCKS, VoidHeartBlocks.VOIDSTONE_PILLAR_SLAB, VoidHeartBlocks.VOIDSTONE_PILLAR, 2);
            offerReversibleStoneCuttingRecipe(VoidHeartBlocks.VOIDSTONE_PILLAR, VoidHeartBlocks.VOIDSTONE_PILLAR_STAIRS);

            // Voidstone is dear early on, so whatever was cut or crafted from it one for one cuts back into it. Slabs stay out, two
            // of them come from a single block.
            for (var block : List.of(VoidHeartBlocks.VOIDSTONE_STAIRS, VoidHeartBlocks.VOIDSTONE_WALL, VoidHeartBlocks.VOIDSTONE_CHISELED,
                    VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED_STAIRS, VoidHeartBlocks.VOIDSTONE_POLISHED_WALL,
                    VoidHeartBlocks.VOIDSTONE_BRICKS, VoidHeartBlocks.VOIDSTONE_BRICKS_STAIRS, VoidHeartBlocks.VOIDSTONE_BRICKS_WALL,
                    VoidHeartBlocks.VOIDSTONE_BRICKS_VERTICAL, VoidHeartBlocks.VOIDSTONE_BRICKS_CRACKED, VoidHeartBlocks.VOIDSTONE_BRICKS_CRACKED_STAIRS,
                    VoidHeartBlocks.VOIDSTONE_BRICKS_CRACKED_WALL, VoidHeartBlocks.VOIDSTONE_TILE_SMALL, VoidHeartBlocks.VOIDSTONE_TILE_SMALL_STAIRS,
                    VoidHeartBlocks.VOIDSTONE_TILE_SMALL_WALL, VoidHeartBlocks.VOIDSTONE_TILE_SMALL_CARVED, VoidHeartBlocks.VOIDSTONE_TILE_SMALL_CHISELED,
                    VoidHeartBlocks.VOIDSTONE_GLYPHS, VoidHeartBlocks.VOIDSTONE_STARRED, VoidHeartBlocks.VOIDSTONE_ENGRAVED_GEAR,
                    VoidHeartBlocks.VOIDSTONE_ENGRAVED_EYE, VoidHeartBlocks.VOIDSTONE_PILLAR_STAIRS, VoidHeartBlocks.VOIDSTONE_WEATHERED_PILLAR))
                stonecutterResultFromBase(RecipeCategory.BUILDING_BLOCKS, VoidHeartBlocks.VOIDSTONE, block);

            slab(RecipeCategory.BUILDING_BLOCKS, VoidHeartBlocks.VOIDSTONE_PILLAR_SLAB, VoidHeartBlocks.VOIDSTONE_PILLAR);
            stairBuilder(VoidHeartBlocks.VOIDSTONE_PILLAR_STAIRS, Ingredient.of(VoidHeartBlocks.VOIDSTONE_PILLAR))
                    .unlockedBy(getHasName(VoidHeartBlocks.VOIDSTONE_PILLAR), has(VoidHeartBlocks.VOIDSTONE_PILLAR))
                    .save(output);

            cut(RecipeCategory.MISC, VoidHeartBlocks.VOIDSTONE_BRICKS, VoidHeartBlocks.VOIDSTONE_POLISHED);

            nineBlockStorageRecipes(RecipeCategory.MISC, VoidHeartItems.RAVENOUS_GOLD_INGOT, RecipeCategory.BUILDING_BLOCKS, VoidHeartBlocks.RAVENOUS_GOLD_BLOCK);
            nineBlockStorageRecipes(RecipeCategory.MISC, VoidHeartItems.ARROGANT_IRON_INGOT, RecipeCategory.BUILDING_BLOCKS, VoidHeartBlocks.ARROGANT_IRON_BLOCK);
            nineBlockStorageRecipes(RecipeCategory.MISC, VoidHeartItems.SEETHING_STEEL_INGOT, RecipeCategory.BUILDING_BLOCKS, VoidHeartBlocks.SEETHING_STEEL_BLOCK);
            sinAnvil(VoidHeartBlocks.ARROGANT_IRON_ANVIL, VoidHeartBlocks.ARROGANT_IRON_BLOCK, VoidHeartItems.ARROGANT_IRON_INGOT);
            sinAnvil(VoidHeartBlocks.SEETHING_STEEL_ANVIL, VoidHeartBlocks.SEETHING_STEEL_BLOCK, VoidHeartItems.SEETHING_STEEL_INGOT);
            nineBlockStorageRecipes(RecipeCategory.MISC, VoidHeartItems.COVETOUS_COPPER_INGOT, RecipeCategory.BUILDING_BLOCKS, VoidHeartBlocks.COVETOUS_COPPER_BLOCK);
            nineBlockStorageRecipes(RecipeCategory.MISC, VoidHeartItems.LISTLESS_LEAD_INGOT, RecipeCategory.BUILDING_BLOCKS, VoidHeartBlocks.LISTLESS_LEAD_BLOCK);
            // Spilled ore from the Salt Pits' carts gives nuggets, nine to an ingot
            nineBlockStorageRecipesWithCustomPacking(RecipeCategory.MISC, SaltPitsContent.COVETOUS_COPPER_NUGGET, RecipeCategory.MISC, VoidHeartItems.COVETOUS_COPPER_INGOT,
                    "covetous_copper_ingot_from_nuggets", "covetous_copper_ingot");
            for (var cut : List.of(SaltPitsContent.SALT_BRICKS, SaltPitsContent.CUT_SALT, SaltPitsContent.CARVED_SALT, SaltPitsContent.SALT_PILLAR))
                stonecutterResultFromBase(RecipeCategory.BUILDING_BLOCKS, cut, SaltPitsContent.ROCK_SALT);

            uncutSinMetal(VoidHeartBlocks.RAVENOUS_GOLD_BLOCK, VoidHeartBlocks.CUT_RAVENOUS_GOLD, VoidHeartBlocks.CUT_RAVENOUS_GOLD_STAIRS, VoidHeartBlocks.CUT_RAVENOUS_GOLD_SLAB, VoidHeartBlocks.CUT_RAVENOUS_GOLD_WALL);
            uncutSinMetal(VoidHeartBlocks.ARROGANT_IRON_BLOCK, VoidHeartBlocks.CUT_ARROGANT_IRON, VoidHeartBlocks.CUT_ARROGANT_IRON_STAIRS, VoidHeartBlocks.CUT_ARROGANT_IRON_SLAB, VoidHeartBlocks.CUT_ARROGANT_IRON_WALL);
            uncutSinMetal(VoidHeartBlocks.SEETHING_STEEL_BLOCK, VoidHeartBlocks.CUT_SEETHING_STEEL, VoidHeartBlocks.CUT_SEETHING_STEEL_STAIRS, VoidHeartBlocks.CUT_SEETHING_STEEL_SLAB, VoidHeartBlocks.CUT_SEETHING_STEEL_WALL);
            uncutSinMetal(VoidHeartBlocks.COVETOUS_COPPER_BLOCK, VoidHeartBlocks.CUT_COVETOUS_COPPER, VoidHeartBlocks.CUT_COVETOUS_COPPER_STAIRS, VoidHeartBlocks.CUT_COVETOUS_COPPER_SLAB, VoidHeartBlocks.CUT_COVETOUS_COPPER_WALL);
            uncutSinMetal(VoidHeartBlocks.LISTLESS_LEAD_BLOCK, VoidHeartBlocks.CUT_LISTLESS_LEAD, VoidHeartBlocks.CUT_LISTLESS_LEAD_STAIRS, VoidHeartBlocks.CUT_LISTLESS_LEAD_SLAB, VoidHeartBlocks.CUT_LISTLESS_LEAD_WALL);

            smeltingResultFromBase(VoidHeartBlocks.VOIDSTONE_BRICKS_CRACKED, VoidHeartBlocks.VOIDSTONE_BRICKS);
            smeltingResultFromBase(VoidHeartBlocks.VOIDSTONE_WEATHERED_PILLAR, VoidHeartBlocks.VOIDSTONE_PILLAR);

            buildDaedalusDecor();
            buildStainedGlass();

            offerShatterForgeRecipe(Items.GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT);
            offerShatterForgeRecipe(Items.IRON_INGOT, VoidHeartItems.ARROGANT_IRON_INGOT);
            offerShatterForgeRecipe(Items.COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT);
            offerShatterForgeRecipe(Blocks.COBBLESTONE, VoidHeartBlocks.VOIDSTONE);
            offerShatterForgeRecipe(Blocks.DEEPSLATE, VoidHeartBlocks.VOIDSTONE);

            // Tier 1: a single aspect, small structures
            offerShatterForgeRecipe(Blocks.SOUL_SAND, Blocks.SOUL_SOIL, 1, 1, 2, 60, 500, EssenceRegistry.STILLNESS);
            offerShatterForgeRecipe(Blocks.MAGMA_BLOCK, Blocks.OBSIDIAN, 1, 2, 3, 60, 1000, EssenceRegistry.STILLNESS);
            offerShatterForgeRecipe(Items.RAW_IRON, Items.IRON_INGOT, 2, 2, 3, 60, 1000, EssenceRegistry.FIERY);
            // Pride heated into wrath, and a whole block of iron stilled into lead at once, so no two recipes share an input
            offerShatterForgeRecipe(VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT, 1, 2, 3, 60, 1000, EssenceRegistry.FIERY);
            offerShatterForgeRecipe(Blocks.IRON_BLOCK, VoidHeartItems.LISTLESS_LEAD_INGOT, 9, 2, 3, 540, 9000, EssenceRegistry.STILLNESS);
            // The principles of alchemy. Sulfur caves are rare, so gunpowder burns back into the sulfur it was mixed from
            offerShatterForgeRecipe(Blocks.CINNABAR, VoidHeartItems.QUICKSILVER, 2, 2, 3, 60, 1000, EssenceRegistry.FIERY);
            offerShatterForgeRecipe(Items.GUNPOWDER, Items.SULFUR, 1, 1, 2, 60, 500, EssenceRegistry.FIERY);
            offerShatterForgeRecipe(VoidHeartBlocks.ABYSSAL_SILT, VoidHeartItems.SALT, 2, 1, 2, 60, 500, EssenceRegistry.STILLNESS);
            // The Salt Pits' rock salt gives salt as readily as the Still Depths' silt
            offerShatterForgeRecipe(SaltPitsContent.ROCK_SALT, VoidHeartItems.SALT, 2, 1, 2, 60, 500, EssenceRegistry.STILLNESS);

            // Tier 2: mixed aspects, requires a Beam Focus
            offerShatterForgeRecipe(Items.DIAMOND, Items.ECHO_SHARD, 1, 100, 5, 3000, Map.of(EssenceRegistry.STILLNESS, 2, EssenceRegistry.FIERY, 2));
            offerShatterForgeRecipe(Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, 1, 100, 5, 2500, Map.of(EssenceRegistry.STILLNESS, 3, EssenceRegistry.FIERY, 2));
            // Quenched between heat and stillness and set by the void, a whole block of steel hammers down into one plate, for what must bear weight or hold a charge
            offerShatterForgeRecipe(VoidHeartBlocks.SEETHING_STEEL_BLOCK, VoidHeartItems.VOID_HARDENED_PLATE, 1, 100, 5, 3000,
                    Map.of(EssenceRegistry.STILLNESS, 3, EssenceRegistry.FIERY, 3, EssenceRegistry.VOID, 3));

            // Two ingredients, each on a pillar of its own: the shell of the deep made whole around the forge's own echo
            offerShatterForgeRecipe("heart_of_the_sea_from_nautilus_shell_and_echo_shard", List.of(Items.NAUTILUS_SHELL, Items.ECHO_SHARD), Items.HEART_OF_THE_SEA,
                    1, 100, 5, 2500, Map.of(EssenceRegistry.STILLNESS, 4));

            // Tier 3: prestige transmutations, large structures, which draw void energy as they work
            // Salt gone through with Contravoid, which makes a scion Barren
            offerShatterForgeRecipe(VoidHeartItems.SALT, net.voxelindustry.voidheart.common.content.glebe.GlebeContent.FALLOW_SALT, 1, 1, 3, 100, 500,
                    EssenceRegistry.CONTRAVOID);
            offerShatterForgeRecipe(Items.DIAMOND_BLOCK, Items.HEAVY_CORE, 1, 200, 7, 6000, Map.of(EssenceRegistry.STILLNESS, 6, EssenceRegistry.FIERY, 4));

            // Every sin metal at once, with the tide's glass to hold them, fused into one: the heaviest beam any forge is asked for. The glass is listed
            // first, since no other forge recipe takes it and the forge matches the whole set of six
            offerShatterForgeRecipe("vicious_orichalcum_ingot", List.of(ShoresContent.TIDE_GLASS, VoidHeartItems.ARROGANT_IRON_INGOT,
                            VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT),
                    VoidHeartItems.VICIOUS_ORICHALCUM_INGOT, 1, 400, 9, 12000,
                    Map.of(EssenceRegistry.FIERY, 6, EssenceRegistry.STILLNESS, 6, EssenceRegistry.VOID, 4));

            // Forges raised before the conduit columns, and the monoliths they stood between, are made anew in a grid
            shapeless(RecipeCategory.MISC, VoidHeartBlocks.SHATTER_FORGE)
                    .requires(VoidHeartBlocks.OLD_SHATTER_FORGE)
                    .unlockedBy(getHasName(VoidHeartBlocks.OLD_SHATTER_FORGE), has(VoidHeartBlocks.OLD_SHATTER_FORGE))
                    .save(output, MODID + ":graven_shatter_forge_from_shatter_forge");
            shapeless(RecipeCategory.MISC, VoidHeartBlocks.VOID_CONDUIT)
                    .requires(VoidHeartBlocks.VOID_MONOLITH)
                    .unlockedBy(getHasName(VoidHeartBlocks.VOID_MONOLITH), has(VoidHeartBlocks.VOID_MONOLITH))
                    .save(output, MODID + ":void_conduit_from_void_monolith");
            shapeless(RecipeCategory.MISC, VoidHeartBlocks.STELLAR_SHATTER_FORGE)
                    .requires(VoidHeartBlocks.SHATTER_FORGE)
                    .requires(VoidHeartItems.STELLAR_CORONA)
                    .unlockedBy(getHasName(VoidHeartItems.STELLAR_CORONA), has(VoidHeartItems.STELLAR_CORONA))
                    .save(output);

            // Altar: the catalyst sits on the altar, each ingredient on one of the eight pillars
            shieldingApparatus();
            voidArmor();
            chthonianArmor();
            kernacianScorpion();
            sinInfusion();
            offerAltarRecipe("armillary_core", VoidHeartBlocks.ARMILLARY_CORE, Items.COMPASS,
                    VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    VoidHeartItems.OBSIDIAN_SHARD);
            // A lodestone taught to hold to a ley line instead of to north
            offerAltarRecipe("wrought_anchor", VoidHeartBlocks.WROUGHT_ANCHOR, Items.LODESTONE,
                    VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED,
                    VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    VoidHeartItems.VOID_HARDENED_PLATE);
            // A door for the pockets, and the key that links a door of the world to it
            offerAltarRecipe("void_door", VoidHeartBlocks.VOID_DOOR, Items.IRON_DOOR,
                    VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL);
            offerAltarRecipe("void_key", VoidHeartItems.VOID_KEY, Items.TRIPWIRE_HOOK,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT);
            // A void key taught to open a door where there is none: wraith ink to pass through, azurium to carry the fold, and it holds a flexion
            offerAltarRecipe("rift_key", VoidHeartItems.RIFT_KEY, VoidHeartItems.VOID_KEY,
                    VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK,
                    VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL,
                    VoidHeartItems.ENDER_SHARD);
            // A tear kept folded, all of it Daedalus matter: allicium's dark to hold it shut, memoriam to remember where it fell, wraith ink to pass
            offerAltarRecipe("emergency_back_portal", new ItemStack(net.voxelindustry.voidheart.common.content.backportal.BackPortalContent.EMERGENCY_BACK_PORTAL, 2),
                    net.voxelindustry.voidheart.common.content.allicium.AlliciumContent.ALLICIUM_SHARD,
                    VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    VoidHeartItems.WRAITH_INK, VoidHeartItems.VOID_PEARL);
            // A compass that finds where its holder last stood, weighted with the coast's cloth and glass so it holds against the depths' pull
            offerAltarRecipe("travel_anchor", net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchorContent.TRAVEL_ANCHOR, Items.RECOVERY_COMPASS,
                    ShoresContent.TIDE_GLASS, ShoresContent.TIDE_GLASS,
                    VoidHeartItems.PILGRIM_CLOTH, VoidHeartItems.PILGRIM_CLOTH,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    VoidHeartItems.MEMORIAM_SHARD);
            // A pot that keeps what is cut into it alive on glebe sap, far from any glebe
            offerAltarRecipe("glebe_pot", net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_POT, Items.DECORATED_POT,
                    net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_SAP, net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_SAP,
                    VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED,
                    VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.VOID_AMALGAM);
            // Cut in steel to the pattern a Kernacian Core remembers, notched with the shards a Dragoon leaves, and rubrum to carry the hatch's charge
            offerAltarRecipe("underway_key", VoidHeartItems.UNDERWAY_KEY, VoidHeartItems.SEETHING_STEEL_INGOT,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    VoidHeartItems.RUBRUM_SHARD, VoidHeartItems.RUBRUM_SHARD,
                    VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.ARROGANT_IRON_INGOT);
            offerAltarRecipe("cogitant", VoidHeartBlocks.COGITANT, VoidHeartItems.WRIGGLING_BRAIN,
                    VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED,
                    VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD);
            offerAltarRecipe("void_loom", VoidHeartBlocks.VOID_LOOM, Items.LOOM,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED,
                    VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT);
            // The proxy is a Cogitant grown past its cage
            offerAltarRecipe("meat_proxy", VoidHeartBlocks.MEAT_PROXY, VoidHeartBlocks.COGITANT,
                    VoidHeartItems.WRIGGLING_BRAIN, VoidHeartItems.WRIGGLING_BRAIN, VoidHeartItems.WRIGGLING_BRAIN,
                    VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT,
                    VoidHeartItems.ARROGANT_IRON_INGOT,
                    Items.ROTTEN_FLESH, Items.ROTTEN_FLESH);
            // Grafts, eaten to go one step further into the void after the heart
            offerAltarRecipe("void_vein", VoidHeartItems.VOID_VEIN, VoidHeartItems.VOID_AMALGAM,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    Items.REDSTONE, Items.REDSTONE,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD,
                    Items.ROTTEN_FLESH, Items.ROTTEN_FLESH);
            offerAltarRecipe("void_marrow", VoidHeartItems.VOID_MARROW, Items.BONE_BLOCK,
                    VoidHeartItems.WRIGGLING_BRAIN, VoidHeartItems.WRIGGLING_BRAIN,
                    VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT,
                    VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL);
            // The fifth rite, grown around superfluid azurium that weighs nothing, as the levitation module is
            altarAround("skin_of_the_void", new ItemStack(VoidHeartItems.SKIN_OF_THE_VOID), TesseractItem.full(),
                    BoundlessContent.BOUNDLESS_MEMORIAM, CoalescenceContent.coalesced(VesselFill.SUFFERING),
                    Items.PHANTOM_MEMBRANE, Items.PHANTOM_MEMBRANE, VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK,
                    Items.LEATHER, Items.LEATHER);
            // Flesh drunk through with dark, round the darkest thing the world keeps
            offerAltarRecipe("shadow_flesh", VoidHeartItems.SHADOW_FLESH, Items.ECHO_SHARD,
                    VoidHeartItems.WARP_SHARD, VoidHeartItems.VOID_AMALGAM,
                    AlliciumContent.ALLICIUM_SHARD, AlliciumContent.ALLICIUM_SHARD,
                    VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK,
                    HaulContent.FIRSTLIGHT, HaulContent.FIRSTLIGHT);
            // The Avenging Reach, an arm grown at a time, each dearer than the last and each around a catalyst of its own
            offerAltarRecipe("avenging_reach_1", VoidHeartItems.AVENGING_REACH[0], Items.BONE,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    Items.BONE,
                    Items.ROTTEN_FLESH, Items.ROTTEN_FLESH);
            offerAltarRecipe("avenging_reach_2", VoidHeartItems.AVENGING_REACH[1], VoidHeartItems.ARROGANT_IRON_INGOT,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL,
                    VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT,
                    VoidHeartItems.ARROGANT_IRON_INGOT,
                    VoidHeartItems.WRIGGLING_BRAIN, VoidHeartItems.WRIGGLING_BRAIN);
            offerAltarRecipe("avenging_reach_3", VoidHeartItems.AVENGING_REACH[2], VoidHeartItems.WRAITH_INK,
                    VoidHeartItems.WRAITH_INK,
                    VoidHeartItems.RUBRUM_SHARD, VoidHeartItems.RUBRUM_SHARD,
                    VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL);
            offerAltarRecipe("avenging_reach_4", VoidHeartItems.AVENGING_REACH[3], VoidHeartBlocks.MEDIUM_MEMORIAM_BUNDLE,
                    VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK,
                    VoidHeartItems.RUBRUM_SHARD,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL);
            offerAltarRecipe("beam_focus", VoidHeartBlocks.BEAM_FOCUS, Blocks.TINTED_GLASS, VoidHeartBlocks.VOID_CONDUIT,
                    VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD);
            offerAltarRecipe("experience_skull", VoidHeartBlocks.EXPERIENCE_SKULL, VoidHeartBlocks.VOID_SKELETON_HEAD,
                    Items.ROTTEN_FLESH, Items.ROTTEN_FLESH, Items.ROTTEN_FLESH,
                    Items.DIAMOND, Items.DIAMOND,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD);
            offerAltarRecipe("eye_bottle", VoidHeartBlocks.EYE_BOTTLE, Items.GLASS_BOTTLE,
                    VoidHeartItems.VOID_PEARL,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD);
            offerAltarRecipe("inventory_inserter", VoidHeartBlocks.INVENTORY_INSERTER, Blocks.HOPPER, eight(VoidHeartItems.OBSIDIAN_SHARD));
            offerAltarRecipe("ravenous_collector", VoidHeartBlocks.RAVENOUS_COLLECTOR, Items.BUCKET,
                    VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT,
                    VoidHeartBlocks.VOID_CONDUIT, VoidHeartItems.ENDER_SHARD, VoidHeartItems.OBSIDIAN_SHARD);
            // One of the eight blocks of a cube, built with a block of the gold that hungers
            offerAltarRecipe("great_ravenous_storage", VoidHeartBlocks.GREAT_RAVENOUS_STORAGE, VoidHeartItems.OBSIDIAN_SHARD,
                    VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartBlocks.RAVENOUS_GOLD_BLOCK);
            // A vat for one aspect, its pillars rising out of the gold as it fills
            offerAltarRecipe("ravenous_storage", VoidHeartBlocks.RAVENOUS_STORAGE, Blocks.CAULDRON,
                    VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT,
                    VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD);
            // A storage grown to hold six aspects, so it costs about as much gold as six storages
            offerAltarRecipe("ravenous_storage_matrix", VoidHeartBlocks.RAVENOUS_STORAGE_MATRIX, VoidHeartBlocks.RAVENOUS_STORAGE,
                    VoidHeartBlocks.RAVENOUS_GOLD_BLOCK, VoidHeartBlocks.RAVENOUS_GOLD_BLOCK,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED);
            // A network needs several, so a conduit makes two
            offerAltarRecipe("ravenous_relay", new ItemStack(VoidHeartBlocks.RAVENOUS_RELAY, 2), VoidHeartBlocks.VOID_CONDUIT,
                    VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD);
            // The void altar recast in amber, drawing on the experience skulls beside it to mend
            offerAltarRecipe("mending_altar", VoidHeartBlocks.MENDING_ALTAR, VoidHeartBlocks.VOID_ALTAR,
                    Items.DIAMOND, Items.DIAMOND,
                    Items.GLISTERING_MELON_SLICE, Items.GLISTERING_MELON_SLICE,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD);
            offerAltarRecipe("shatter_forge", VoidHeartBlocks.SHATTER_FORGE, Blocks.ANVIL,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD);
            offerAltarRecipe("void_amalgam", VoidHeartItems.VOID_AMALGAM, Items.ENDER_PEARL, eight(VoidHeartItems.OBSIDIAN_SHARD));
            // A star's heart bound in plate and gluttonous gold, a crown for the forge's anvil. Placeholder ingredients until picked from play
            offerAltarRecipe("stellar_corona", VoidHeartItems.STELLAR_CORONA, Items.NETHER_STAR,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE,
                    VoidHeartBlocks.RAVENOUS_GOLD_BLOCK, VoidHeartBlocks.RAVENOUS_GOLD_BLOCK,
                    VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD,
                    Items.ECHO_SHARD, Items.ECHO_SHARD);
            // A wheel of stone wound with azurium, half a ring at a time. Placeholder ingredients until picked from play
            offerAltarRecipe("accretion_ring", new ItemStack(net.voxelindustry.voidheart.common.content.altar.ring.RingContent.ACCRETION_RING, 8), Items.GRINDSTONE,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE,
                    VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED,
                    VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL);
            conquestLineRecipes();
            offerAltarRecipe("void_lamp_from_glowstone", VoidHeartBlocks.VOID_LAMP, Blocks.GLOWSTONE,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD,
                    Items.REDSTONE, Items.REDSTONE, Items.REDSTONE, Items.REDSTONE);
            offerAltarRecipe("void_lamp_from_redstone_lamp", VoidHeartBlocks.VOID_LAMP, Blocks.REDSTONE_LAMP,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD);
            offerAltarRecipe("void_pearl", VoidHeartItems.VOID_PEARL, VoidHeartItems.ENDER_SHARD, eight(VoidHeartItems.OBSIDIAN_SHARD));
            // A slow way to ender shards that never runs dry, for those with no Endermen or veins near: crying obsidian weeps into the shards around it
            offerAltarRecipe("ender_shard", ENDER_SHARD_TIME, new ItemStack(VoidHeartItems.ENDER_SHARD, 2), Items.CRYING_OBSIDIAN, eight(VoidHeartItems.OBSIDIAN_SHARD));
            // Shards fused back into a pearl around a lapis seed, so the slow shard rite above can feed what wants whole pearls
            offerAltarRecipe("ender_pearl", Items.ENDER_PEARL, Items.LAPIS_LAZULI,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD);
            // A plain stick steeped in magma's heat until it burns like a blaze's own, for those who never find a fortress
            offerAltarRecipe("blaze_rod", Items.BLAZE_ROD, Items.STICK,
                    Blocks.MAGMA_BLOCK, Blocks.MAGMA_BLOCK, Blocks.MAGMA_BLOCK, Blocks.MAGMA_BLOCK,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD);
            offerAltarRecipe("voidstone", new ItemStack(VoidHeartBlocks.VOIDSTONE, 8), Blocks.OBSIDIAN,
                    VoidHeartItems.ENDER_SHARD,
                    Blocks.COBBLESTONE, Blocks.COBBLESTONE, Blocks.COBBLESTONE, Blocks.COBBLESTONE, Blocks.COBBLESTONE, Blocks.COBBLESTONE, Blocks.COBBLESTONE);
            // The Shoulder Eye is no longer bound at the altar: it is the first small making played at the Amalgamation Organ

            // Leather strapped around a membrane that remembers flight, with azurium to drink from a pylon's field
            offerAltarRecipe("levitation_belt", new ItemStack(VoidHeartItems.LEVITATION_BELT), Items.FEATHER,
                    Items.LEATHER, Items.LEATHER, Items.FEATHER, Items.PHANTOM_MEMBRANE,
                    VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.OBSIDIAN_SHARD);

            // The membrane again, soaked in what lets a wraith pass through stone
            offerAltarRecipe("wraith_veil", new ItemStack(VoidHeartItems.WRAITH_VEIL), Items.PHANTOM_MEMBRANE,
                    VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.VOID_PEARL);

            // A veil woven wider, with more of the ink and plate to hold it open around a Void Armor frame
            offerAltarRecipe("wraith_pall", new ItemStack(VoidHeartItems.WRAITH_PALL), VoidHeartItems.WRAITH_VEIL,
                    VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE, Items.PHANTOM_MEMBRANE, Items.PHANTOM_MEMBRANE);

            // A cage around folded memoriam, to hold what a pearl presses into matter
            offerAltarRecipe("boundless_vessel", new ItemStack(CoalescenceContent.BOUNDLESS_VESSEL),
                    BoundlessContent.BOUNDLESS_MEMORIAM,
                    VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED,
                    VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT);

            // The fused sins raised through every essence pressed into matter; the altar leaves each vessel empty on its pillar
            offerAltarRecipe("ascended_orichalcum_ingot", new ItemStack(VoidHeartItems.ASCENDED_ORICHALCUM_INGOT), VoidHeartItems.VICIOUS_ORICHALCUM_INGOT,
                    CoalescenceContent.coalesced(VesselFill.STILLNESS), CoalescenceContent.coalesced(VesselFill.FIERY),
                    CoalescenceContent.coalesced(VesselFill.SUFFERING), CoalescenceContent.coalesced(VesselFill.CONTRAVOID),
                    CoalescenceContent.coalesced(VesselFill.VOID), CoalescenceContent.coalesced(VesselFill.OFFERING));

            // A plinth raised round a vessel, to keep one standing under a pearl, raising empty ones and taking full ones down
            offerAltarRecipe("coalescing_plinth", new ItemStack(CoalescenceContent.COALESCING_PLINTH), CoalescenceContent.BOUNDLESS_VESSEL,
                    VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED,
                    VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.MEMORIAM_SHARD);

            // The void blights, drawn from a contraption's design onto a blade the wielder already trusts, around a collapsing pearl's pull, keeping everything set in it
            offerTierRecipe("void_blight_rapier", VoidHeartItems.VOID_BLIGHT_RAPIER, Items.NETHERITE_SWORD,
                    VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK,
                    VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD, PearlContent.COLLAPSING_RUBRUM_PEARL);

            // A reaper's blade: the hoe is the closest thing the world has to a scythe
            offerTierRecipe("void_blight_scythe", VoidHeartItems.VOID_BLIGHT_SCYTHE, Items.NETHERITE_HOE,
                    VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK,
                    VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD, PearlContent.COLLAPSING_RUBRUM_PEARL);

            offerTierRecipe("void_blight_spear", VoidHeartItems.VOID_BLIGHT_SPEAR, Items.NETHERITE_SPEAR,
                    VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK,
                    VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD, PearlContent.COLLAPSING_RUBRUM_PEARL);

            offerTierRecipe("void_blight_crossbow", VoidHeartItems.VOID_BLIGHT_CROSSBOW, Items.CROSSBOW,
                    VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK,
                    VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD, PearlContent.COLLAPSING_RUBRUM_PEARL);

            // The warp blights: a void blight reforged around a shard of what it was forged for, keeping everything set in it
            offerTierRecipe("warp_blight_rapier", VoidHeartItems.WARP_BLIGHT_RAPIER, VoidHeartItems.VOID_BLIGHT_RAPIER,
                    VoidHeartItems.ASCENDED_ORICHALCUM_INGOT, VoidHeartItems.WARP_SHARD, VoidHeartItems.PILGRIM_CLOTH, VoidHeartItems.PILGRIM_CLOTH);
            offerTierRecipe("warp_blight_scythe", VoidHeartItems.WARP_BLIGHT_SCYTHE, VoidHeartItems.VOID_BLIGHT_SCYTHE,
                    VoidHeartItems.ASCENDED_ORICHALCUM_INGOT, VoidHeartItems.WARP_SHARD, VoidHeartItems.BLACK_BLOOD, VoidHeartItems.BLACK_BLOOD);
            offerTierRecipe("warp_blight_spear", VoidHeartItems.WARP_BLIGHT_SPEAR, VoidHeartItems.VOID_BLIGHT_SPEAR,
                    VoidHeartItems.ASCENDED_ORICHALCUM_INGOT, VoidHeartItems.WARP_SHARD, ShoresContent.TIDE_GLASS, ShoresContent.TIDE_GLASS);
            offerTierRecipe("warp_blight_crossbow", VoidHeartItems.WARP_BLIGHT_CROSSBOW, VoidHeartItems.VOID_BLIGHT_CROSSBOW,
                    VoidHeartItems.ASCENDED_ORICHALCUM_INGOT, VoidHeartItems.WARP_SHARD, VoidHeartItems.PILGRIM_CLOTH, VoidHeartItems.PILGRIM_CLOTH);

            // One pylon's core broken up over as many spikes as it will feed for a minute each
            offerAltarRecipe("disruption_spike", new ItemStack(net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent.DISRUPTION_SPIKE, 8),
                    net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent.DISRUPTION_CORE,
                    VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD);

            // A membrane is what lets some things through and not others
            offerAltarRecipe("permeable_barrier_item", VoidHeartItems.PERMEABLE_BARRIER, Blocks.GLASS,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    Blocks.GLASS, Items.PHANTOM_MEMBRANE);

            offerAltarRecipe("malignant_tormenter", VoidHeartBlocks.MALIGNANT_TORMENTER, Blocks.SOUL_SAND,
                    Items.ROTTEN_FLESH, Items.ROTTEN_FLESH, Items.ROTTEN_FLESH, Items.ROTTEN_FLESH,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.RAVENOUS_GOLD_INGOT);

            offerAltarRecipe("athanor", VoidHeartBlocks.ATHANOR, Blocks.BLAST_FURNACE,
                    VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD);

            // Athanor: the base sits in the core, one reagent in each crucible
            offerAthanorRecipe("searing_oil", new ItemStack(VoidHeartItems.SEARING_OIL), Items.GLASS_BOTTLE, 200, Map.of(EssenceRegistry.FIERY, 500),
                    Items.SULFUR, VoidHeartItems.QUICKSILVER);
            offerAthanorRecipe("concussive_oil", new ItemStack(VoidHeartItems.CONCUSSIVE_OIL), Items.GLASS_BOTTLE, 200,
                    Map.of(EssenceRegistry.STILLNESS, 400, EssenceRegistry.FIERY, 100),
                    Items.SULFUR, VoidHeartItems.QUICKSILVER, VoidHeartItems.OBSIDIAN_SHARD);
            offerAthanorRecipe("arcane_oil", new ItemStack(VoidHeartItems.ARCANE_OIL), Items.GLASS_BOTTLE, 200,
                    Map.of(EssenceRegistry.STILLNESS, 250, EssenceRegistry.FIERY, 250),
                    Items.SULFUR, VoidHeartItems.QUICKSILVER, Items.LAPIS_LAZULI);
            offerAthanorRecipe("kernacian_oil", new ItemStack(VoidHeartItems.KERNACIAN_OIL, 4), Items.GLASS_BOTTLE, 300,
                    Map.of(EssenceRegistry.STILLNESS, 500, EssenceRegistry.FIERY, 500),
                    Items.SULFUR, VoidHeartItems.QUICKSILVER, VoidHeartItems.KERNACIAN_CORE);
            offerAthanorRecipe("ember_draught", new ItemStack(VoidHeartItems.EMBER_DRAUGHT), Items.GLASS_BOTTLE, 200, Map.of(EssenceRegistry.FIERY, 300),
                    VoidHeartItems.QUICKSILVER, VoidHeartItems.RUBRUM_SHARD, VoidHeartBlocks.SULFIDE_CRUST);
            offerAthanorRecipe("stillwater", new ItemStack(VoidHeartItems.STILLWATER), Items.GLASS_BOTTLE, 200, Map.of(EssenceRegistry.STILLNESS, 300),
                    VoidHeartItems.QUICKSILVER, VoidHeartBlocks.STILL_KELP, VoidHeartBlocks.STILL_ANEMONE);
            offerAthanorRecipe("bulwark_elixir", new ItemStack(VoidHeartItems.BULWARK_ELIXIR), Items.GLASS_BOTTLE, 240,
                    Map.of(EssenceRegistry.STILLNESS, 200, EssenceRegistry.FIERY, 200),
                    VoidHeartItems.QUICKSILVER, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.OBSIDIAN_SHARD);
            // Black blood is its own base, so no other brew shares it
            offerAthanorRecipe("clotting_draught", new ItemStack(VoidHeartItems.CLOTTING_DRAUGHT), VoidHeartItems.BLACK_BLOOD, 240,
                    Map.of(EssenceRegistry.SUFFERING, 300),
                    VoidHeartItems.QUICKSILVER, Items.GLISTERING_MELON_SLICE);
            offerAthanorRecipe("insight_elixir", new ItemStack(VoidHeartItems.INSIGHT_ELIXIR), Items.GLASS_BOTTLE, 240,
                    Map.of(EssenceRegistry.STILLNESS, 200, EssenceRegistry.FIERY, 200),
                    VoidHeartItems.QUICKSILVER, VoidHeartItems.WRIGGLING_BRAIN, Items.SPIDER_EYE);
            offerAthanorRecipe("clarity_draught", new ItemStack(VoidHeartItems.CLARITY_DRAUGHT), Items.GLASS_BOTTLE, 200, Map.of(EssenceRegistry.STILLNESS, 300),
                    VoidHeartItems.QUICKSILVER, VoidHeartBlocks.GLOW_ALGAE, VoidHeartBlocks.LUMEN_CORAL);

            // The heart binding is done by an onCraft callback registered on this id, see VoidHeartRecipes
            saveAltarRecipe(new AltarRecipe(altarRecipeId("voidheart"), ingredient(VoidHeartItems.VOID_HEART), ALTAR_TIME), VoidHeartItems.VOID_HEART);

            runeRecipes();
            abominationRecipes();

            EnergyDatagen.recipes(energyRecipes());
            draughts.checkAllUsed();
            saveStonecutting();
        }

        /**
         * Cuts are kept as a graph and saved at the end, since the stonecutter only offers one cut at a time: a block cut from polished
         * voidstone must cut from voidstone and bricks too, as vanilla's chiseled stone bricks cut from stone. Stairs, slabs and walls
         * only keep their own cuts, so recovering them doesn't fill their list.
         */
        private final Map<ItemLike, Map<ItemLike, Integer>> stonecuts = new LinkedHashMap<>();
        /** The category each cut result was given, kept for the cuts reached through it. */
        private final Map<ItemLike, RecipeCategory> stonecutCategories = new LinkedHashMap<>();

        @Override
        public void stonecutterResultFromBase(RecipeCategory category, ItemLike result, ItemLike material)
        {
            stonecutterResultFromBase(category, result, material, 1);
        }

        @Override
        public void stonecutterResultFromBase(RecipeCategory category, ItemLike result, ItemLike material, int count)
        {
            var previous = stonecuts.computeIfAbsent(material.asItem(), m -> new LinkedHashMap<>()).put(result.asItem(), count);
            if (previous != null)
                throw new IllegalStateException("Stonecutting " + material + " into " + result + " is given twice");
            stonecutCategories.put(result.asItem(), category);
        }

        private void saveStonecutting()
        {
            stonecuts.forEach((material, direct) ->
            {
                var reached = isShape(material) ? direct : reachableCuts(material);
                reached.forEach((result, count) ->
                        super.stonecutterResultFromBase(stonecutCategories.get(result), result, material, count));
            });
        }

        /**
         * Every block a full block reaches through other full blocks, each at the count its path gives. Cuts are one to one between full
         * blocks, so two paths never disagree unless a recipe would make stone going round.
         */
        private Map<ItemLike, Integer> reachableCuts(ItemLike source)
        {
            var reached = new LinkedHashMap<ItemLike, Integer>();
            var queue = new ArrayDeque<ItemLike>();
            reached.put(source, 1);
            queue.add(source);
            while (!queue.isEmpty())
            {
                var from = queue.poll();
                int fromCount = reached.get(from);
                for (var cut : stonecuts.getOrDefault(from, Map.of()).entrySet())
                {
                    int count = fromCount * cut.getValue();
                    var known = reached.putIfAbsent(cut.getKey(), count);
                    if (known != null && known != count && cut.getKey() != source)
                        throw new IllegalStateException("Stonecutting " + source + " into " + cut.getKey() + " gives " + known + " or " + count);
                    if (known == null && count == 1 && !isShape(cut.getKey()))
                        queue.add(cut.getKey());
                }
            }
            reached.remove(source);
            return reached;
        }

        private static boolean isShape(ItemLike item)
        {
            return item.asItem() instanceof BlockItem blockItem
                    && (blockItem.getBlock() instanceof StairBlock || blockItem.getBlock() instanceof SlabBlock || blockItem.getBlock() instanceof WallBlock);
        }

        private EnergyRecipes energyRecipes()
        {
            var provider = this;
            return new EnergyRecipes()
            {
                @Override
                public RecipeProvider provider()
                {
                    return provider;
                }

                @Override
                public RecipeOutput output()
                {
                    return output;
                }

                @Override
                public void altar(String name, ItemLike output, ItemLike catalyst, ItemLike... ingredients)
                {
                    offerAltarRecipe(name, output, catalyst, ingredients);
                }

                @Override
                public void altarWith(String name, ItemLike output, ItemLike catalyst, ItemStack exact, ItemLike... ingredients)
                {
                    var ingredientList = new ItemStackRecipeIngredient[ingredients.length + 1];
                    ingredientList[0] = new ItemStackRecipeIngredient(exact, true);
                    for (var i = 0; i < ingredients.length; i++)
                        ingredientList[i + 1] = ingredient(ingredients[i]);
                    saveAltarRecipe(new AltarRecipe(altarRecipeId(name), new ItemStackRecipeIngredient(new ItemStack(output), false),
                            ingredient(catalyst), ALTAR_TIME, ingredientList), catalyst);
                }

                @Override
                public void altarTransform(String name, ItemLike output, ItemStack catalyst, ItemLike... ingredients)
                {
                    saveAltarRecipe(new AltarRecipe(altarRecipeId(name), ItemStackTransformIngredient.transmuting(output.asItem()),
                            new ItemStackRecipeIngredient(catalyst, true), ALTAR_TIME, ingredients(ingredients)), catalyst.getItem());
                }

                @Override
                public void shatterForge(ItemLike input, ItemLike output, int outputCount, int time, int monolithCount, int draw, Map<EssenceType, Integer> aspects)
                {
                    offerShatterForgeRecipe(input, output, outputCount, time, monolithCount, draw, aspects);
                }
            };
        }

        private static ItemLike[] eight(ItemLike ingredient)
        {
            return new ItemLike[]{ingredient, ingredient, ingredient, ingredient, ingredient, ingredient, ingredient, ingredient};
        }

        private static Identifier altarRecipeId(String name)
        {
            return Identifier.fromNamespaceAndPath(MODID, "altar/" + name);
        }

        private static ItemStackRecipeIngredient ingredient(ItemLike item)
        {
            return new ItemStackRecipeIngredient(new ItemStack(item), false);
        }

        /**
         * Each larger apparatus is raised from the one before on the altar, and keeps the components set in it. Every component has a catalyst of its own.
         */
        private void shieldingApparatus()
        {
            offerAltarRecipe("lesser_shielding_apparatus", VoidHeartItems.LESSER_SHIELDING_APPARATUS, Items.SHIELD,
                    VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.ARROGANT_IRON_INGOT,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                    VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD);
            offerTierRecipe("greater_shielding_apparatus", VoidHeartItems.GREATER_SHIELDING_APPARATUS, VoidHeartItems.LESSER_SHIELDING_APPARATUS,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL,
                    VoidHeartItems.AZURIUM_SHARD);
            offerTierRecipe("supreme_shielding_apparatus", VoidHeartItems.SUPREME_SHIELDING_APPARATUS, VoidHeartItems.GREATER_SHIELDING_APPARATUS,
                    Items.NETHERITE_INGOT, Items.NETHERITE_INGOT,
                    VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD,
                    VoidHeartItems.RUBRUM_SHARD, VoidHeartItems.RUBRUM_SHARD,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL);

            component(ApparatusComponent.CELL, Items.AMETHYST_SHARD,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD);
            component(ApparatusComponent.BANK, Items.LAPIS_BLOCK,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.ARROGANT_IRON_INGOT);
            component(ApparatusComponent.RESERVOIR, Items.AMETHYST_BLOCK,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.RAVENOUS_GOLD_INGOT);
            component(ApparatusComponent.RESONATOR, Items.NOTE_BLOCK,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT);
            component(ApparatusComponent.CHOIR, Items.JUKEBOX,
                    VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.VOID_PEARL);
            component(ApparatusComponent.QUICKENER, Items.CLOCK,
                    VoidHeartItems.SEETHING_STEEL_INGOT, Items.REDSTONE, Items.REDSTONE, VoidHeartItems.ENDER_SHARD);
            component(ApparatusComponent.HASTENER, Items.COMPARATOR,
                    VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT, Items.REDSTONE, Items.REDSTONE, VoidHeartItems.VOID_PEARL);
            component(ApparatusComponent.EMBER_WARD, Items.MAGMA_CREAM,
                    VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD,
                    Items.BLAZE_POWDER, Items.BLAZE_POWDER);
            component(ApparatusComponent.ARROW_WARD, Items.TARGET,
                    VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.ARROGANT_IRON_INGOT,
                    Items.FEATHER, Items.FEATHER);
            component(ApparatusComponent.BLAST_WARD, Blocks.TNT,
                    VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD,
                    Items.GUNPOWDER, Items.GUNPOWDER, Blocks.OBSIDIAN);
            component(ApparatusComponent.ARCANE_WARD, VoidHeartItems.AZURIUM_SHARD,
                    VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL,
                    Items.LAPIS_LAZULI, Items.LAPIS_LAZULI);
            component(ApparatusComponent.PULSE_CORE, Items.FIRE_CHARGE,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_HARDENED_PLATE,
                    VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD);
            component(ApparatusComponent.BLINK_CORE, Items.CHORUS_FRUIT,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL, VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD);
            component(ApparatusComponent.STASIS_CORE, Items.BLUE_ICE,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT);
            component(ApparatusComponent.MENDING_CORE, Items.GLISTERING_MELON_SLICE,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_HARDENED_PLATE);
            // Made around Wrung memoriam, which remembers harm: only that habit will do
            componentAround(ApparatusComponent.GRUDGE_WARD, CrystalBundles.bundleItem(CrystalKind.MEMORIAM, BundleSize.SMALL, CrystalHabit.WRUNG),
                    VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT,
                    VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL);
        }

        /**
         * The frame is built around a Dragoon's Core, in Void-Hardened Plates and netherite. Its base, a stand that charges it, and its
         * modules each have a catalyst of their own, as the apparatus components do. Every module that bears weight takes a plate for each pair of steel or
         * gold ingots it would otherwise need, save the Rune Mount: Greater Glyphs teaches it to players who may not have the forge.
         */
        private void voidArmor()
        {
            offerAltarRecipe("void_armor", VoidArmorContent.VOID_ARMOR, VoidHeartItems.KERNACIAN_CORE,
                    Items.NETHERITE_INGOT, Items.NETHERITE_INGOT,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE);
            // The same frame around a Core made at the altar
            offerAltarRecipe("void_armor_from_synthetic_core", VoidArmorContent.VOID_ARMOR, VoidHeartItems.SYNTHETIC_KERNACIAN_CORE,
                    Items.NETHERITE_INGOT, Items.NETHERITE_INGOT,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE);
            // A Core made rather than taken: Void pressed into matter, cased in plate, its dark held by allicium, its pull by rubrum, its memory of a
            // body by memoriam
            offerAltarRecipe("synthetic_kernacian_core", VoidHeartItems.SYNTHETIC_KERNACIAN_CORE, CoalescenceContent.coalesced(VesselFill.VOID),
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE,
                    AlliciumContent.ALLICIUM_SHARD, AlliciumContent.ALLICIUM_SHARD,
                    VoidHeartItems.RUBRUM_SHARD, VoidHeartItems.RUBRUM_SHARD,
                    VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD);
            offerAltarRecipe("void_armor_base", VoidArmorContent.VOID_ARMOR_BASE, Items.ARMOR_STAND,
                    VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.ARROGANT_IRON_INGOT,
                    VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT,
                    VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD,
                    VoidHeartItems.RUBRUM_SHARD, VoidHeartItems.RUBRUM_SHARD);

            armorModule(ArmorModule.BATTERY_CELL, RubrumContent.RUBRUM_CELL,
                    VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.RUBRUM_SHARD, VoidHeartItems.RUBRUM_SHARD,
                    VoidHeartItems.AZURIUM_SHARD);
            armorModule(ArmorModule.NIGHT_VISION, Items.SPYGLASS,
                    Items.GOLDEN_CARROT, Items.GOLDEN_CARROT, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.AZURIUM_SHARD);
            armorModule(ArmorModule.SPECTRAL_LENS, Items.ENDER_EYE,
                    VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK, Items.AMETHYST_SHARD, Items.AMETHYST_SHARD,
                    VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.VOID_PEARL);
            armorModule(ArmorModule.EXOSKELETON_POWER, Items.PISTON,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE, AlliciumContent.ALLICIUM_SHARD, AlliciumContent.ALLICIUM_SHARD, VoidHeartItems.RUBRUM_SHARD);
            // The belt's membrane, unpicked into the frame's lacing so the frame can carry itself, around superfluid azurium that weighs nothing
            armorModuleWith(ArmorModule.LEVITATION, VoidHeartItems.LEVITATION_BELT, TesseractItem.full(),
                    Items.PHANTOM_MEMBRANE, Items.PHANTOM_MEMBRANE,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.RUBRUM_SHARD, VoidHeartItems.VOID_PEARL);
            // A collapsing pearl's pull set in the soles, weighted with Stillness pressed into matter
            armorModule(ArmorModule.INERTIAL_ANCHOR, CoalescenceContent.coalesced(VesselFill.STILLNESS),
                    PearlContent.COLLAPSING_RUBRUM_PEARL, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT,
                    VoidHeartItems.VOID_HARDENED_PLATE);
            // Superfluid run down the arm to carry the arc, around Fiery pressed into matter
            armorModuleWith(ArmorModule.ARC_CONDUCTOR, CoalescenceContent.coalesced(VesselFill.FIERY), TesseractItem.full(),
                    VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD,
                    VoidHeartItems.VOID_HARDENED_PLATE);
            // A pylon's bundle carried in the frame's core around a rod to hold its field, fed from superfluid
            armorModuleWith(ArmorModule.WALKING_PYLON, Blocks.END_ROD, TesseractItem.full(),
                    VoidHeartBlocks.LARGE_AZURIUM_BUNDLE, VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE);
            // Memoriam to remember the slate it will hold, as every rune store is made, clamped in steel and wired to the frame's charge
            armorModule(ArmorModule.RUNE_MOUNT, VoidHeartBlocks.SMALL_MEMORIAM_BUNDLE,
                    VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD,
                    VoidHeartItems.RUBRUM_SHARD, RuneContent.GRAVING_INK);
            // A Rune Staff cut down into a gun's breech, with twin steel barrels and memoriam to remember its slate
            armorModule(ArmorModule.ASSAULT_STAFF, RuneContent.RUNE_STAFF,
                    VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.VOID_HARDENED_PLATE,
                    VoidHeartItems.MEMORIAM_SHARD, Items.GUNPOWDER, RuneContent.GRAVING_INK);
            // A conduit draws its strength from the water round it; turned to the void and cased in plate, it breathes the frame's charge in
            armorModule(ArmorModule.VOID_INTAKE, Items.CONDUIT,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_PEARL, VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD,
                    VoidHeartItems.RUBRUM_SHARD, VoidHeartItems.RUBRUM_SHARD);
            // A netherite breastplate cut into hanging plates, wired to the battery with lead and steadied with Stillness so they give up charge, not ground
            armorModule(ArmorModule.ABLATIVE_PLATING, Items.NETHERITE_CHESTPLATE,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE,
                    VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT);
        }

        private void armorModule(ArmorModule module, ItemLike catalyst, ItemLike... ingredients)
        {
            offerAltarRecipe(module.itemName(), VoidArmorContent.MODULES.get(module), catalyst, ingredients);
        }

        /**
         * A module whose pillars must offer one exact stack, components and all, such as a brimming tesseract, beside the plain ingredients.
         */
        private void armorModuleWith(ArmorModule module, ItemLike catalyst, ItemStack exact, ItemLike... ingredients)
        {
            var ingredientList = new ItemStackRecipeIngredient[ingredients.length + 1];
            ingredientList[0] = new ItemStackRecipeIngredient(exact, true);
            for (var i = 0; i < ingredients.length; i++)
                ingredientList[i + 1] = ingredient(ingredients[i]);
            saveAltarRecipe(new AltarRecipe(altarRecipeId(module.itemName()), new ItemStackRecipeIngredient(new ItemStack(VoidArmorContent.MODULES.get(module)), false),
                    ingredient(catalyst), ALTAR_TIME, ingredientList), catalyst);
        }

        /**
         * A module made around one exact catalyst, components and all, such as a brimming tesseract, which the module takes the place of.
         */
        private void armorModuleAround(ArmorModule module, ItemStack catalyst, ItemLike... ingredients)
        {
            altarAround(module.itemName(), new ItemStack(VoidArmorContent.MODULES.get(module)), catalyst, ingredients);
        }

        /**
         * An altar recipe around one exact catalyst, components and all, such as a brimming tesseract, which the output takes the place of.
         */
        private void altarAround(String name, ItemStack output, ItemStack catalyst, ItemLike... ingredients)
        {
            var ingredientList = new ItemStackRecipeIngredient[ingredients.length];
            for (var i = 0; i < ingredients.length; i++)
                ingredientList[i] = ingredient(ingredients[i]);
            saveAltarRecipe(new AltarRecipe(altarRecipeId(name), new ItemStackRecipeIngredient(output, false), new ItemStackRecipeIngredient(catalyst, true), ALTAR_TIME,
                    ingredientList), catalyst.getItem());
        }

        private void component(ApparatusComponent component, ItemLike catalyst, ItemLike... ingredients)
        {
            offerAltarRecipe(component.itemName(), VoidHeartItems.APPARATUS_COMPONENTS.get(component), catalyst, ingredients);
        }

        /**
         * A component made around a catalyst whose components must match, such as a crystal of one habit. The component comes out plain.
         */
        private void componentAround(ApparatusComponent component, ItemStack catalyst, ItemLike... ingredients)
        {
            var ingredientList = new ItemStackRecipeIngredient[ingredients.length];
            for (var i = 0; i < ingredients.length; i++)
                ingredientList[i] = ingredient(ingredients[i]);
            saveAltarRecipe(new AltarRecipe(altarRecipeId(component.itemName()), new ItemStackRecipeIngredient(new ItemStack(VoidHeartItems.APPARATUS_COMPONENTS.get(component)), false),
                    new ItemStackRecipeIngredient(catalyst, true), ALTAR_TIME, ingredientList), catalyst.getItem());
        }

        /**
         * The catalyst is raised to the output item, keeping everything set in it.
         */
        private void offerTierRecipe(String name, ItemLike output, ItemLike catalyst, ItemLike... ingredients)
        {
            saveAltarRecipe(new AltarRecipe(altarRecipeId(name), ItemStackTransformIngredient.transmuting(output.asItem()), ingredient(catalyst), ALTAR_TIME, ingredients(ingredients)), catalyst);
        }

        /**
         * The armour past netherite. Netherite is raised to Chthonian at the smithing table, with a template and a plate made from what the Underway's walkers
         * leave; Chthonian is raised to Firmament at the altar with the Shores' matter. Every step keeps everything set in the piece.
         */
        private void chthonianArmor()
        {
            var salvaged = net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent.SALVAGED_PLATING;
            var plate = net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent.CHTHONIAN_PLATE;
            var template = net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent.CHTHONIAN_UPGRADE_SMITHING_TEMPLATE;
            // The plating listed first, since no other forge recipe takes it: netherite and a void-hardened plate beaten into what the walkers wore
            offerShatterForgeRecipe("chthonian_plate", List.of(salvaged, Items.NETHERITE_INGOT, VoidHeartItems.VOID_HARDENED_PLATE), plate, 1, 200, 7, 6000,
                    Map.of(EssenceRegistry.STILLNESS, 6, EssenceRegistry.FIERY, 4, EssenceRegistry.VOID, 4));
            offerAltarRecipe("chthonian_upgrade_smithing_template", template, salvaged, salvaged, salvaged, VoidHeartItems.SEETHING_STEEL_INGOT,
                    VoidHeartItems.SEETHING_STEEL_INGOT);

            var netherite = Map.of(net.minecraft.world.item.equipment.ArmorType.HELMET, Items.NETHERITE_HELMET,
                    net.minecraft.world.item.equipment.ArmorType.CHESTPLATE, Items.NETHERITE_CHESTPLATE,
                    net.minecraft.world.item.equipment.ArmorType.LEGGINGS, Items.NETHERITE_LEGGINGS,
                    net.minecraft.world.item.equipment.ArmorType.BOOTS, Items.NETHERITE_BOOTS);
            for (var type : net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent.PIECES)
            {
                var chthonian = net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent.CHTHONIAN_ARMOR.get(type);
                var firmament = net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent.FIRMAMENT_ARMOR.get(type);
                net.minecraft.data.recipes.SmithingTransformRecipeBuilder.smithing(Ingredient.of(template), Ingredient.of(netherite.get(type)), Ingredient.of(plate),
                                RecipeCategory.COMBAT, chthonian)
                        .unlocks(getHasName(plate), has(plate))
                        .save(output, MODID + ":chthonian_" + type.getName() + "_smithing");
                offerTierRecipe("firmament_" + type.getName(), firmament, chthonian, VoidHeartItems.VICIOUS_ORICHALCUM_INGOT, VoidHeartItems.PILGRIM_CLOTH,
                        VoidHeartItems.PILGRIM_CLOTH, VoidHeartItems.BLACK_BLOOD);
            }
        }

        /**
         * The Kernacian Scorpion, raised folded from a chassis forged whole, and the dock it stands on. The Core lies on a pillar, taken or made: both kinds
         * are already the catalysts of a Void Armor.
         */
        private void kernacianScorpion()
        {
            offerShatterForgeRecipe("scorpion_chassis", List.of(VoidHeartItems.ASCENDED_ORICHALCUM_INGOT, VoidHeartItems.ASCENDED_ORICHALCUM_INGOT,
                            VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE),
                    ScorpionContent.SCORPION_CHASSIS, 1, 400, 9, 12000, Map.of(EssenceRegistry.FIERY, 6, EssenceRegistry.STILLNESS, 6, EssenceRegistry.VOID, 4));
            // Superfluid to weigh nothing on a wall, a cell for its store, allicium and pistons to move eight legs, and somewhere to sit
            var ingredients = new ItemStackRecipeIngredient[]{new ItemStackRecipeIngredient(TesseractItem.full(), true), ingredient(VoidHeartItems.KERNACIAN_CORE),
                    ingredient(RubrumContent.LARGE_RUBRUM_CELL), ingredient(AlliciumContent.ALLICIUM_SHARD), ingredient(AlliciumContent.ALLICIUM_SHARD),
                    ingredient(Items.PISTON), ingredient(Items.PISTON), ingredient(Items.SADDLE)};
            saveAltarRecipe(new AltarRecipe(altarRecipeId("folded_scorpion"), ingredient(ScorpionContent.FOLDED_SCORPION), ingredient(ScorpionContent.SCORPION_CHASSIS),
                    ALTAR_TIME, ingredients), ScorpionContent.SCORPION_CHASSIS);
            offerAltarRecipe("scorpion_dock", ScorpionContent.DOCK, Items.HEAVY_WEIGHTED_PRESSURE_PLATE,
                    VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD);
        }

        /**
         * A sin metal fused into any infusable weapon at the altar, which keeps its enchantments and takes the sin's temperament. Another sin replaces the
         * first. Ravenous Gold alone goes into pickaxes and shovels. Salt cleanses a weapon or tool of its sin.
         */
        private void sinInfusion()
        {
            for (var sin : Sin.values())
            {
                var ingot = sinIngot(sin);
                var patch = DataComponentPatch.builder().set(VoidHeartDataComponents.SIN, sin).build();
                var recipe = new AltarRecipe(altarRecipeId("sin_infusion_" + sin.getSerializedName()), ItemStackTransformIngredient.patching(patch),
                        new ItemTagRecipeIngredient(VoidHeartTags.SIN_INFUSABLE), SIN_INFUSION_TIME,
                        ingredients(ingot, ingot, ingot, ingot, sinFlask(sin)));
                saveAltarRecipe(recipe, ingot);
            }

            // Only Gluttony goes on tools, where it bites into the blocks beside the one broken
            var ravenousGold = sinIngot(Sin.GLUTTONY);
            var gluttony = DataComponentPatch.builder().set(VoidHeartDataComponents.SIN, Sin.GLUTTONY).build();
            saveAltarRecipe(new AltarRecipe(altarRecipeId("ravenous_digging"), ItemStackTransformIngredient.patching(gluttony),
                    new ItemTagRecipeIngredient(VoidHeartTags.SIN_DIGGABLE), SIN_INFUSION_TIME,
                    ingredients(ravenousGold, ravenousGold, ravenousGold, ravenousGold, sinFlask(Sin.GLUTTONY))), ravenousGold);

            var cleansing = DataComponentPatch.builder().remove(VoidHeartDataComponents.SIN).build();
            saveAltarRecipe(new AltarRecipe(altarRecipeId("sin_cleansing"), ItemStackTransformIngredient.patching(cleansing),
                    new ItemTagRecipeIngredient(VoidHeartTags.SIN_CLEANSABLE), SIN_INFUSION_TIME,
                    ingredients(VoidHeartItems.SALT, VoidHeartItems.SALT, VoidHeartItems.SALT, VoidHeartItems.SALT)), VoidHeartItems.SALT);
        }

        private static ItemLike sinIngot(Sin sin)
        {
            return switch (sin)
            {
                case PRIDE -> VoidHeartItems.ARROGANT_IRON_INGOT;
                case WRATH -> VoidHeartItems.SEETHING_STEEL_INGOT;
                case GLUTTONY -> VoidHeartItems.RAVENOUS_GOLD_INGOT;
                case SLOTH -> VoidHeartItems.LISTLESS_LEAD_INGOT;
                case GREED -> VoidHeartItems.COVETOUS_COPPER_INGOT;
            };
        }

        private static ItemLike sinFlask(Sin sin)
        {
            return switch (sin)
            {
                case PRIDE -> VoidHeartItems.ARROGANT_IRON_FLASK;
                case WRATH -> VoidHeartItems.SEETHING_STEEL_FLASK;
                case GLUTTONY -> VoidHeartItems.RAVENOUS_GOLD_FLASK;
                case SLOTH -> VoidHeartItems.LISTLESS_LEAD_FLASK;
                case GREED -> VoidHeartItems.COVETOUS_COPPER_FLASK;
            };
        }

        private static ItemStackRecipeIngredient[] ingredients(ItemLike... items)
        {
            var ingredients = new ItemStackRecipeIngredient[items.length];
            for (var i = 0; i < items.length; i++)
                ingredients[i] = ingredient(items[i]);
            return ingredients;
        }

        private void offerAltarRecipe(String name, ItemLike output, ItemLike catalyst, ItemLike... ingredients)
        {
            offerAltarRecipe(name, new ItemStack(output), catalyst, ingredients);
        }

        private void offerAltarRecipe(String name, ItemStack output, ItemLike catalyst, ItemLike... ingredients)
        {
            offerAltarRecipe(name, ALTAR_TIME, output, catalyst, ingredients);
        }

        private void offerAltarRecipe(String name, int time, ItemStack output, ItemLike catalyst, ItemLike... ingredients)
        {
            var ingredientList = new ItemStackRecipeIngredient[ingredients.length];
            for (var i = 0; i < ingredients.length; i++)
                ingredientList[i] = ingredient(ingredients[i]);

            saveAltarRecipe(new AltarRecipe(altarRecipeId(name), new ItemStackRecipeIngredient(output, false), ingredient(catalyst), time, ingredientList), catalyst);
        }

        /** A line's stations, each round the plain block it grew from. Placeholder ingredients until picked from play. */
        private void conquestLineRecipes()
        {
            var plate = VoidHeartItems.VOID_HARDENED_PLATE;
            offerAltarRecipe("score_drum", FactoryContent.SCORE_DRUM, Items.LECTERN,
                    plate, plate, AbominationContent.ORGAN_PIPE, AbominationContent.ORGAN_PIPE,
                    VoidHeartItems.PILGRIM_CLOTH, VoidHeartItems.PILGRIM_CLOTH, VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT);
            offerAltarRecipe("frame_press", FactoryContent.FRAME_PRESS, Items.SMITHING_TABLE,
                    plate, plate, Items.PISTON, Items.PISTON,
                    VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT);
            offerAltarRecipe("blood_vat", FactoryContent.BLOOD_VAT, AbominationContent.ORGAN_FONT,
                    plate, plate, VoidHeartItems.BLACK_BLOOD, VoidHeartItems.BLACK_BLOOD,
                    AbominationContent.KNITTED_FLESH_BLOCK, AbominationContent.KNITTED_FLESH_BLOCK, VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT);
            offerAltarRecipe("armoury", FactoryContent.ARMOURY, Items.FLETCHING_TABLE,
                    plate, plate, Items.IRON_CHAIN, Items.IRON_CHAIN,
                    VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.PILGRIM_CLOTH, VoidHeartItems.PILGRIM_CLOTH);
            offerAltarRecipe("grafting_arms", FactoryContent.GRAFTING_ARMS, Items.CRAFTER,
                    plate, plate, VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD,
                    VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT);
            offerAltarRecipe("quickening_kiln", FactoryContent.QUICKENING_KILN, Items.SOUL_CAMPFIRE,
                    plate, plate, VoidHeartItems.RUBRUM_SHARD, VoidHeartItems.RUBRUM_SHARD,
                    AbominationContent.KNEADED_EARTH_BLOCK, AbominationContent.KNEADED_EARTH_BLOCK, VoidHeartItems.PILGRIM_CLOTH, VoidHeartItems.PILGRIM_CLOTH);
            shaped(RecipeCategory.MISC, FactoryContent.HOOK_RAIL, 8)
                    .pattern("LLL").pattern("C C")
                    .define('L', VoidHeartItems.LISTLESS_LEAD_INGOT)
                    .define('C', Items.IRON_CHAIN)
                    .unlockedBy(getHasName(VoidHeartItems.LISTLESS_LEAD_INGOT), has(VoidHeartItems.LISTLESS_LEAD_INGOT))
                    .save(output);
            offerAltarRecipe("skull_perch", MusterContent.PERCH, Items.SKELETON_SKULL,
                    plate, plate, Items.IRON_CHAIN, Items.LEATHER,
                    VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.PILGRIM_CLOTH, VoidHeartItems.PILGRIM_CLOTH);
            offerAltarRecipe("dominion_lens", ConquestContent.DOMINION_LENS, VoidHeartItems.TIDE_LENS,
                    TrawlerContent.WORLD_KERNEL, VoidHeartItems.ASCENDED_ORICHALCUM_INGOT, ShoresContent.TIDE_GLASS, ShoresContent.TIDE_GLASS,
                    VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL);
            offerAltarRecipe("conquest_core", GateContent.CORE, VoidHeartItems.PORTAL_CORE,
                    TrawlerContent.WORLD_KERNEL, TrawlerContent.WORLD_KERNEL, VoidHeartItems.ASCENDED_ORICHALCUM_INGOT, VoidHeartItems.ASCENDED_ORICHALCUM_INGOT,
                    ShoresContent.TIDE_GLASS, ShoresContent.TIDE_GLASS, ShoresContent.TIDE_GLASS, ShoresContent.TIDE_GLASS);
            shaped(RecipeCategory.MISC, MusterContent.WAYMARK, 8)
                    .pattern("C").pattern("S")
                    .define('C', VoidHeartItems.COVETOUS_COPPER_INGOT)
                    .define('S', VoidHeartBlocks.VOIDSTONE_POLISHED_SLAB)
                    .unlockedBy(getHasName(MusterContent.PERCH), has(MusterContent.PERCH))
                    .save(output);
            bodyRecipes();
        }

        /** What a player eats to be more than they were, each paid in the days of worlds hauled in. */
        private void bodyRecipes()
        {
            var light = HaulContent.FIRSTLIGHT;
            offerAltarRecipe("far_hand", BodyContent.FAR_HAND, AbominationContent.CLUTCHING_HAND,
                    light, light, light, light,
                    VoidHeartItems.WRAITH_INK, VoidHeartItems.WRAITH_INK, VoidHeartItems.VOID_AMALGAM, VoidHeartItems.VOID_AMALGAM);
            offerAltarRecipe("shed_skin", BodyContent.SHED_SKIN, Items.RABBIT_HIDE,
                    light, light, light, light,
                    AbominationContent.KNITTED_FLESH, AbominationContent.KNITTED_FLESH, Items.PHANTOM_MEMBRANE, Items.PHANTOM_MEMBRANE);
            offerAltarRecipe("bearing", BodyContent.BEARING, Items.GOLDEN_HELMET,
                    light, light, light, light, light, light,
                    VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.ARROGANT_IRON_INGOT);
            offerAltarRecipe("unfinished_flesh", BodyContent.UNFINISHED_FLESH, AbominationContent.VOID_CLOT, light, light, light, light, light, light, light, light);
        }

        /**
         * Memoriam remembers, so whatever keeps a rune is made with it: shards for a Lesser slate, a bundle for a Greater, a large bundle for a Supreme.
         */
        private void runeRecipes()
        {
            offerAltarRecipe("lesser_slate", new ItemStack(RuneContent.LESSER_SLATE), VoidHeartBlocks.VOIDSTONE_POLISHED_SLAB,
                    VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD);
            offerAltarRecipe("greater_slate", new ItemStack(RuneContent.GREATER_SLATE), VoidHeartItems.MEMORIAM_SHARD,
                    RuneContent.LESSER_SLATE, VoidHeartBlocks.SMALL_MEMORIAM_BUNDLE, VoidHeartItems.MEMORIAM_SHARD,
                    VoidHeartBlocks.VOIDSTONE_POLISHED_SLAB, VoidHeartBlocks.VOIDSTONE_POLISHED_SLAB);
            offerAltarRecipe("supreme_slate", new ItemStack(RuneContent.SUPREME_SLATE), VoidHeartBlocks.LARGE_MEMORIAM_BUNDLE,
                    RuneContent.GREATER_SLATE, VoidHeartBlocks.SMALL_MEMORIAM_BUNDLE, VoidHeartBlocks.SMALL_MEMORIAM_BUNDLE,
                    VoidHeartItems.VOID_PEARL, VoidHeartBlocks.VOIDSTONE_POLISHED_SLAB, VoidHeartBlocks.VOIDSTONE_POLISHED_SLAB);
            // A slate of slates: a Greater slate widened with memoriam enough to remember several runes at once
            offerAltarRecipe("graven_tablet", new ItemStack(RuneContent.GRAVEN_TABLET), RuneContent.GREATER_SLATE,
                    VoidHeartBlocks.SMALL_MEMORIAM_BUNDLE, VoidHeartBlocks.SMALL_MEMORIAM_BUNDLE, VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD,
                    VoidHeartBlocks.VOIDSTONE_POLISHED_SLAB);
            // A rod to carry it and a memoriam core to hold the slate set in it
            offerAltarRecipe("rune_staff", new ItemStack(RuneContent.RUNE_STAFF), Items.BLAZE_ROD,
                    VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.ARROGANT_IRON_INGOT,
                    VoidHeartItems.OBSIDIAN_SHARD);
            // An inscribed Lesser slate made ready for the flesh, keeping its rune; the altar refuses a slate whose rune the body can't carry
            saveAltarRecipe(new AltarRecipe(altarRecipeId("graven_mark"), ItemStackTransformIngredient.transmuting(RuneContent.GRAVEN_MARK),
                    ingredient(RuneContent.LESSER_SLATE), ALTAR_TIME, ingredients(VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD,
                    RuneContent.GRAVING_INK, RuneContent.GRAVING_INK, VoidHeartItems.VOID_AMALGAM)), RuneContent.LESSER_SLATE);
            // The reagent takes any of three inks, each its own recipe since a reagent names a single item
            offerAthanorRecipe("graving_ink", new ItemStack(RuneContent.GRAVING_INK, 4), Items.GLASS_BOTTLE, 200,
                    Map.of(EssenceRegistry.STILLNESS, 200, EssenceRegistry.SUFFERING, 100), Items.INK_SAC, VoidHeartItems.OBSIDIAN_SHARD);
            offerAthanorRecipe("graving_ink_from_glow_ink", new ItemStack(RuneContent.GRAVING_INK, 4), Items.GLASS_BOTTLE, 200,
                    Map.of(EssenceRegistry.STILLNESS, 200, EssenceRegistry.SUFFERING, 100), Items.GLOW_INK_SAC, VoidHeartItems.OBSIDIAN_SHARD);
            offerAthanorRecipe("graving_ink_from_wraith_ink", new ItemStack(RuneContent.GRAVING_INK, 4), Items.GLASS_BOTTLE, 200,
                    Map.of(EssenceRegistry.STILLNESS, 200, EssenceRegistry.SUFFERING, 100), VoidHeartItems.WRAITH_INK, VoidHeartItems.OBSIDIAN_SHARD);
            offerAthanorRecipe("graving_ink_from_sap", new ItemStack(RuneContent.GRAVING_INK, 4), Items.GLASS_BOTTLE, 200,
                    Map.of(EssenceRegistry.STILLNESS, 200, EssenceRegistry.SUFFERING, 100),
                    net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_SAP, VoidHeartItems.OBSIDIAN_SHARD);
            // A glebe's sap wed to the oils' sulfur and quicksilver does to what the coated blade strikes what its strain's temper does
            offerSapOil("rooting_oil", VoidHeartItems.ROOTING_OIL, SapTemper.SNARING, Map.of(EssenceRegistry.STILLNESS, 300, EssenceRegistry.OFFERING, 200));
            offerSapOil("barbed_oil", VoidHeartItems.BARBED_OIL, SapTemper.THORNED, Map.of(EssenceRegistry.SUFFERING, 300, EssenceRegistry.OFFERING, 200));
            offerSapOil("lulling_oil", VoidHeartItems.LULLING_OIL, SapTemper.SOPORIFIC, Map.of(EssenceRegistry.STILLNESS, 400, EssenceRegistry.OFFERING, 100));
            // Sap soured on Suffering, the Grafting Bench's mutagen toward Parasitic; the sap itself is the base, which no other brew starts from
            offerAthanorRecipe("sour_sap", new ItemStack(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.SOUR_SAP),
                    net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_SAP, 200,
                    Map.of(EssenceRegistry.SUFFERING, 150), Items.FERMENTED_SPIDER_EYE);
        }

        private void offerAthanorRecipe(String name, ItemStack output, ItemLike base, int time, Map<EssenceType, Integer> aspects, ItemLike... reagents)
        {
            var reagentStacks = new ItemStack[reagents.length];
            for (var i = 0; i < reagents.length; i++)
                reagentStacks[i] = new ItemStack(reagents[i]);
            offerAthanorRecipe(name, output, base, time, aspects, reagentStacks);
        }

        /** An oil only sap of one temper brews. */
        private void offerSapOil(String name, ItemLike oil, SapTemper temper, Map<EssenceType, Integer> aspects)
        {
            offerAthanorRecipe(name, new ItemStack(oil), Items.GLASS_BOTTLE, 200, aspects,
                    new ItemStack[] { new ItemStack(Items.SULFUR), new ItemStack(VoidHeartItems.QUICKSILVER), GlebeSapItem.keeping(temper) });
        }

        private void offerAthanorRecipe(String name, ItemStack output, ItemLike base, int time, Map<EssenceType, Integer> aspects, ItemStack[] reagentStacks)
        {
            var recipeId = Identifier.fromNamespaceAndPath(MODID, "athanor/" + name);
            new RecipeBaseBuilder(new AthanorRecipe(recipeId, output, new ItemStack(base), time, aspects, reagentStacks), RecipeCategory.MISC)
                    .unlockedBy(getHasName(base), has(base))
                    .save(this.output, recipeId.toString());
        }

        private void saveAltarRecipe(AltarRecipe recipe, ItemLike unlockedBy)
        {
            recipe.withAspects(draughts.of(recipe.getId().getPath().substring("altar/".length())));
            new RecipeBaseBuilder(recipe, RecipeCategory.MISC)
                    .unlockedBy(getHasName(unlockedBy), has(unlockedBy))
                    .save(this.output, recipe.getId().toString());
        }

        /**
         * Dungeons are built of cut sin metal, so what players quarry there crafts back into the plain block, and from it the ingots. Each
         * turns back at the rate the stonecutter cut it, so no metal is made going round.
         */
        private void uncutSinMetal(ItemLike block, ItemLike cut, ItemLike stairs, ItemLike slab, ItemLike wall)
        {
            uncut(block, cut, 1);
            uncut(block, stairs, 1);
            uncut(block, slab, 2);
            uncut(block, wall, 1);
        }

        private void uncut(ItemLike block, ItemLike shape, int count)
        {
            shapeless(RecipeCategory.BUILDING_BLOCKS, block)
                    .requires(shape, count)
                    .unlockedBy(getHasName(shape), has(shape))
                    .save(output, MODID + ":" + getConversionRecipeName(block, shape));
        }

        /**
         * The organ is a lectern of Covetous Copper and Arrogant Iron over a hymnal, footed in Listless Lead, its pipes Covetous Copper and its font
         * polished voidstone round a basin of Ravenous Gold on feet of Seething Steel. Every frame is bound around its form's material at its size's
         * grade, with more of it, bone and the sin metal of its form on the pillars: Ravenous Gold for Flesh, Arrogant Iron for Earth, Seething Steel
         * for Metal. The void that holds it together grows with it, from an obsidian shard to a void pearl to pearls and Void-Hardened Plates.
         */
        private void abominationRecipes()
        {
            shaped(RecipeCategory.MISC, AbominationContent.AMALGAMATION_ORGAN)
                    .pattern("CBC").pattern("ANA").pattern("LVL")
                    .define('C', VoidHeartItems.COVETOUS_COPPER_INGOT)
                    .define('B', Items.BOOK)
                    .define('N', Items.NOTE_BLOCK)
                    .define('A', VoidHeartItems.ARROGANT_IRON_INGOT)
                    .define('L', VoidHeartItems.LISTLESS_LEAD_INGOT)
                    .define('V', VoidHeartItems.VOID_PEARL)
                    .unlockedBy(getHasName(Items.NOTE_BLOCK), has(Items.NOTE_BLOCK))
                    .save(output);
            shaped(RecipeCategory.MISC, AbominationContent.ORGAN_PIPE, 2)
                    .pattern("C C").pattern("C C").pattern("C C")
                    .define('C', VoidHeartItems.COVETOUS_COPPER_INGOT)
                    .unlockedBy(getHasName(VoidHeartItems.COVETOUS_COPPER_INGOT), has(VoidHeartItems.COVETOUS_COPPER_INGOT))
                    .save(output);
            shaped(RecipeCategory.MISC, AbominationContent.ORGAN_FONT)
                    .pattern("V V").pattern("VGV").pattern("SVS")
                    .define('V', VoidHeartBlocks.VOIDSTONE_POLISHED)
                    .define('G', VoidHeartItems.RAVENOUS_GOLD_INGOT)
                    .define('S', VoidHeartItems.SEETHING_STEEL_INGOT)
                    .unlockedBy(getHasName(VoidHeartBlocks.VOIDSTONE_POLISHED), has(VoidHeartBlocks.VOIDSTONE_POLISHED))
                    .save(output);

            // A jar to carry a creature in, corked with wood; a chime of a dark wood post, a copper crook and tubes of Listless Lead
            shaped(RecipeCategory.MISC, AbominationContent.GLASS_JAR)
                    .pattern(" P ").pattern("G G").pattern("GGG")
                    .define('P', ItemTags.PLANKS)
                    .define('G', Items.GLASS)
                    .unlockedBy(getHasName(Items.GLASS), has(Items.GLASS))
                    .save(output);
            shaped(RecipeCategory.MISC, AbominationContent.WIND_CHIME)
                    .pattern("CCN").pattern("L N").pattern("L  ")
                    .define('C', Items.COPPER_INGOT)
                    .define('N', AbominationContent.LISTLESS_LEAD_NUGGET)
                    .define('L', Items.STRIPPED_DARK_OAK_LOG)
                    .unlockedBy(getHasName(AbominationContent.LISTLESS_LEAD_NUGGET), has(AbominationContent.LISTLESS_LEAD_NUGGET))
                    .save(output);

            // A hand bell of the organ's metal on a wooden handle, its clapper a nugget
            shaped(RecipeCategory.TOOLS, AbominationContent.TENDING_BELL)
                    .pattern(" S ").pattern("LLL").pattern(" N ")
                    .define('S', Items.STICK)
                    .define('L', VoidHeartItems.LISTLESS_LEAD_INGOT)
                    .define('N', AbominationContent.LISTLESS_LEAD_NUGGET)
                    .unlockedBy(getHasName(AbominationContent.LISTLESS_LEAD_NUGGET), has(AbominationContent.LISTLESS_LEAD_NUGGET))
                    .save(output);

            // A knot of nerve round an eye cut from the dead, bound in threads and lead
            shaped(RecipeCategory.TOOLS, AbominationContent.INDWELLING_GANGLION)
                    .pattern("SNS").pattern("FEF").pattern("SNS")
                    .define('S', Items.STRING)
                    .define('N', AbominationContent.LISTLESS_LEAD_NUGGET)
                    .define('F', Items.ROTTEN_FLESH)
                    .define('E', AbominationContent.UNLIDDED_EYE)
                    .unlockedBy(getHasName(AbominationContent.UNLIDDED_EYE), has(AbominationContent.UNLIDDED_EYE))
                    .save(output);

            var nugget = AbominationContent.LISTLESS_LEAD_NUGGET;
            var ingot = VoidHeartItems.LISTLESS_LEAD_INGOT;
            shapeless(RecipeCategory.MISC, ingot)
                    .requires(nugget, 9)
                    .unlockedBy(getHasName(nugget), has(nugget))
                    .save(output, MODID + ":listless_lead_ingot_from_nuggets");
            shapeless(RecipeCategory.MISC, nugget, 9)
                    .requires(ingot)
                    .unlockedBy(getHasName(ingot), has(ingot))
                    .save(output);

            var flesh = AbominationContent.frameItem(FrameSize.SMALL, FrameForm.FLESH);
            var earth = AbominationContent.frameItem(FrameSize.SMALL, FrameForm.EARTH);
            var metal = AbominationContent.frameItem(FrameSize.SMALL, FrameForm.METAL);
            var gluttony = VoidHeartItems.RAVENOUS_GOLD_INGOT;
            var pride = VoidHeartItems.ARROGANT_IRON_INGOT;
            var wrath = VoidHeartItems.SEETHING_STEEL_INGOT;
            var pearl = VoidHeartItems.VOID_PEARL;
            var plate = VoidHeartItems.VOID_HARDENED_PLATE;
            offerAltarRecipe("small_flesh_frame", flesh, Items.ROTTEN_FLESH,
                    Items.ROTTEN_FLESH, Items.ROTTEN_FLESH, Items.BONE, Items.STRING, Items.LEATHER, gluttony, gluttony, VoidHeartItems.OBSIDIAN_SHARD);
            offerAltarRecipe("small_earth_frame", earth, Items.CLAY_BALL,
                    Items.CLAY_BALL, Items.CLAY_BALL, Items.BONE, Items.FLINT, VoidHeartBlocks.VOIDSTONE_POLISHED, pride, pride, VoidHeartItems.OBSIDIAN_SHARD);
            offerAltarRecipe("small_metal_frame", metal, nugget,
                    nugget, nugget, Items.BONE, Items.IRON_CHAIN, VoidHeartItems.COVETOUS_COPPER_INGOT, wrath, wrath, VoidHeartItems.OBSIDIAN_SHARD);

            // The second and third ranks: pipes bound in more flesh, the frames' finer grades and their blocks, and the larger frames
            var knitted = AbominationContent.KNITTED_FLESH;
            var kneaded = AbominationContent.KNEADED_EARTH;
            shapeless(RecipeCategory.MISC, knitted)
                    .requires(Items.ROTTEN_FLESH, 3)
                    .requires(Items.STRING)
                    .unlockedBy(getHasName(Items.ROTTEN_FLESH), has(Items.ROTTEN_FLESH))
                    .save(output, MODID + ":knitted_flesh_from_rotten_flesh");
            shapeless(RecipeCategory.MISC, kneaded, 2)
                    .requires(Items.CLAY_BALL, 2)
                    .requires(Items.GRAVEL)
                    .requires(VoidHeartBlocks.ABYSSAL_SILT)
                    .unlockedBy(getHasName(VoidHeartBlocks.ABYSSAL_SILT), has(VoidHeartBlocks.ABYSSAL_SILT))
                    .save(output, MODID + ":kneaded_earth_from_clay");
            nineBlockStorageRecipes(RecipeCategory.MISC, knitted, RecipeCategory.BUILDING_BLOCKS, AbominationContent.KNITTED_FLESH_BLOCK);
            nineBlockStorageRecipes(RecipeCategory.MISC, kneaded, RecipeCategory.BUILDING_BLOCKS, AbominationContent.KNEADED_EARTH_BLOCK);
            shaped(RecipeCategory.MISC, AbominationContent.SINEWED_ORGAN_PIPE, 4)
                    .pattern("PKP").pattern("GKG").pattern("PKP")
                    .define('P', AbominationContent.ORGAN_PIPE)
                    .define('K', knitted)
                    .define('G', VoidHeartItems.RAVENOUS_GOLD_INGOT)
                    .unlockedBy(getHasName(knitted), has(knitted))
                    .save(output);
            shaped(RecipeCategory.MISC, AbominationContent.MARROWED_ORGAN_PIPE, 4)
                    .pattern("PBP").pattern("LHL").pattern("PBP")
                    .define('P', AbominationContent.SINEWED_ORGAN_PIPE)
                    .define('B', Items.BONE_BLOCK)
                    .define('L', ingot)
                    .define('H', VoidHeartItems.VOID_HARDENED_PLATE)
                    .unlockedBy(getHasName(AbominationContent.SINEWED_ORGAN_PIPE), has(AbominationContent.SINEWED_ORGAN_PIPE))
                    .save(output);

            offerAltarRecipe("medium_flesh_frame", AbominationContent.frameItem(FrameSize.MEDIUM, FrameForm.FLESH), knitted,
                    knitted, knitted, Items.BONE, Items.SPIDER_EYE, Items.LEATHER, gluttony, gluttony, pearl);
            offerAltarRecipe("medium_earth_frame", AbominationContent.frameItem(FrameSize.MEDIUM, FrameForm.EARTH), kneaded,
                    kneaded, kneaded, Items.BONE, Items.FLINT, VoidHeartBlocks.VOIDSTONE_POLISHED, pride, pride, pearl);
            offerAltarRecipe("medium_metal_frame", AbominationContent.frameItem(FrameSize.MEDIUM, FrameForm.METAL), ingot,
                    ingot, ingot, Items.BONE, Items.IRON_CHAIN, VoidHeartItems.COVETOUS_COPPER_INGOT, wrath, wrath, pearl);
            offerAltarRecipe("large_flesh_frame", AbominationContent.frameItem(FrameSize.LARGE, FrameForm.FLESH), AbominationContent.KNITTED_FLESH_BLOCK,
                    AbominationContent.KNITTED_FLESH_BLOCK, Items.BONE_BLOCK, gluttony, gluttony, plate, plate, pearl, pearl);
            offerAltarRecipe("large_earth_frame", AbominationContent.frameItem(FrameSize.LARGE, FrameForm.EARTH), AbominationContent.KNEADED_EARTH_BLOCK,
                    AbominationContent.KNEADED_EARTH_BLOCK, Items.BONE_BLOCK, pride, pride, plate, plate, pearl, pearl);
            offerAltarRecipe("large_metal_frame", AbominationContent.frameItem(FrameSize.LARGE, FrameForm.METAL), VoidHeartBlocks.LISTLESS_LEAD_BLOCK,
                    VoidHeartBlocks.LISTLESS_LEAD_BLOCK, Items.BONE_BLOCK, wrath, wrath, plate, plate, pearl, pearl);

            // Wraiths' ink and the coast's cloth and blood, wound over bone; the largest needs a shard of the halls its secret was seen in
            var envy = VoidHeartItems.COVETOUS_COPPER_INGOT;
            var ink = VoidHeartItems.WRAITH_INK;
            var cloth = VoidHeartItems.PILGRIM_CLOTH;
            offerAltarRecipe("small_wraith_frame", AbominationContent.frameItem(FrameSize.SMALL, FrameForm.WRAITH), AbominationContent.WRAITH_WITHERS,
                    ink, ink, cloth, Items.BONE, Items.SOUL_SAND, envy, envy, VoidHeartItems.OBSIDIAN_SHARD);
            offerAltarRecipe("medium_wraith_frame", AbominationContent.frameItem(FrameSize.MEDIUM, FrameForm.WRAITH), cloth,
                    ink, ink, cloth, Items.BONE, Items.SOUL_SAND, envy, envy, pearl);
            offerAltarRecipe("large_wraith_frame", AbominationContent.frameItem(FrameSize.LARGE, FrameForm.WRAITH), VoidHeartItems.BLACK_BLOOD,
                    ink, ink, cloth, Items.BONE_BLOCK, envy, plate, pearl, VoidHeartItems.WARP_SHARD);

            // The bottled bloods, rendered at the athanor from what clots in the deep void's dead and in what falls at the end of its halls
            offerAthanorRecipe("quickened_blood", new ItemStack(AbominationContent.QUICKENED_BLOOD, 2), Items.GLASS_BOTTLE, 300,
                    Map.of(EssenceRegistry.SUFFERING, 400, EssenceRegistry.OFFERING, 200),
                    AbominationContent.VOID_CLOT, Items.ROTTEN_FLESH, Items.SPIDER_EYE);
            offerAthanorRecipe("ichor", new ItemStack(AbominationContent.ICHOR, 6), AbominationContent.QUICKENED_BLOOD, 400,
                    Map.of(EssenceRegistry.SUFFERING, 600, EssenceRegistry.OFFERING, 400),
                    AbominationContent.GILDED_CLOT, Items.GHAST_TEAR, Items.GOLD_INGOT);
        }

        /** The nuggets a fallen chandelier leaves, nine to an ingot and back. */
        private void offerRavenousGoldNuggets()
        {
            var nugget = VoidHeartItems.RAVENOUS_GOLD_NUGGET;
            var ingot = VoidHeartItems.RAVENOUS_GOLD_INGOT;
            shapeless(RecipeCategory.MISC, ingot)
                    .requires(nugget, 9)
                    .unlockedBy(getHasName(nugget), has(nugget))
                    .save(output, MODID + ":ravenous_gold_ingot_from_nuggets");
            shapeless(RecipeCategory.MISC, nugget, 9)
                    .requires(ingot)
                    .unlockedBy(getHasName(ingot), has(ingot))
                    .save(output);
        }

        private void offerReversibleStoneCuttingRecipe(ItemLike output, ItemLike input, int outputCount)
        {
            stonecutterResultFromBase(RecipeCategory.BUILDING_BLOCKS, input, output, outputCount);
            stonecutterResultFromBase(RecipeCategory.BUILDING_BLOCKS, output, input);
        }

        private void offerReversibleStoneCuttingRecipe(ItemLike output, ItemLike input)
        {
            stonecutterResultFromBase(RecipeCategory.BUILDING_BLOCKS, input, output);
            stonecutterResultFromBase(RecipeCategory.BUILDING_BLOCKS, output, input);
        }

        private void offerShatterForgeRecipe(ItemLike input, ItemLike output)
        {
            offerShatterForgeRecipe(input, output, Map.of(), 0);
        }

        private void offerShatterForgeRecipe(ItemLike input, ItemLike output, Map<EssenceType, Integer> aspects, int draw)
        {
            offerShatterForgeRecipe(input, output, 1, 40, 3, draw, aspects);
        }

        private void offerShatterForgeRecipe(ItemLike input, ItemLike output, int outputCount, int aspectAmount, int monolithCount, int time, int draw, EssenceType aspect)
        {
            offerShatterForgeRecipe(input, output, outputCount, time, monolithCount, draw, Map.of(aspect, aspectAmount));
        }

        private void offerShatterForgeRecipe(ItemLike input, ItemLike output, int outputCount, int time, int monolithCount, int draw, Map<EssenceType, Integer> aspects)
        {
            offerShatterForgeRecipe(getConversionRecipeName(output, input), List.of(input), output, outputCount, time, monolithCount, draw, aspects);
        }

        /**
         * @param inputs one ingredient to each source pillar. The largest builds' recipes also draw void energy as they work
         */
        private void offerShatterForgeRecipe(String name, List<ItemLike> inputs, ItemLike output, int outputCount, int time, int monolithCount, int draw,
                                             Map<EssenceType, Integer> aspects)
        {
            var recipeId = Identifier.fromNamespaceAndPath(MODID, "shatterforge/" + name);
            var power = monolithCount >= ForgeOverclock.POWERED_PAIRS ? ForgeOverclock.POWERED_DRAW : 0;

            var recipe = new ShatterForgeRecipe(recipeId, new ItemStackRecipeIngredient(new ItemStack(output, outputCount), false),
                    inputs.stream().map(input -> new ItemStackRecipeIngredient(new ItemStack(input), false)).toList(), time, monolithCount, aspects, draw, power);

            new RecipeBaseBuilder(recipe, RecipeCategory.MISC)
                    .unlockedBy(getHasName(inputs.getFirst()), has(inputs.getFirst()))
                    .save(this.output, recipeId.toString());
        }
    }

    @FunctionalInterface
    public interface Offer
    {
        void accept(RecipeProvider provider, RecipeCategory category, ItemLike output, ItemLike input);
    }
}
