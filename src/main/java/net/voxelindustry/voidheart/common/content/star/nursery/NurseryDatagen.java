package net.voxelindustry.voidheart.common.content.star.nursery;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.abysswell.WellDatagen;
import net.voxelindustry.voidheart.common.content.abysswell.WellGeometry.Box;
import net.voxelindustry.voidheart.common.content.abysswell.WellLayout;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumContent;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.energy.pearl.PearlContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.data.energy.EnergyRecipes;

import java.util.HashMap;
import java.util.List;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Datagen hand-off for the nursery, called through EnergyDatagen by each provider. Rerun runDatagen after changing it or {@link NurseryGeometry}, whose
 * boxes each formed block's model is written from, in the north quarter; the blockstate turns it.
 */
public final class NurseryDatagen
{
    /** The mouth's surface over an empty void, over a seed and over a star. */
    private static final String[] SURFACES = { "well_dark", "nursery_mouth_seed", "nursery_mouth_star" };

    private NurseryDatagen()
    {
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        part(generators, NurseryContent.NURSERY_KERB, NurseryLayout.KERBS);
        part(generators, NurseryContent.NURSERY_SLUICE, 1);
        part(generators, NurseryContent.NURSERY_RIB, NurseryLayout.RIBS);

        var lance = ModelLocationUtils.getModelLocation(NurseryContent.KINDLING_LANCE);
        generators.modelOutput.accept(lance, () -> WellDatagen.model(NurseryGeometry.lance()));
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(NurseryContent.KINDLING_LANCE, plainVariant(lance)));
        mouth(generators);
    }

    /** A block of the nursery: a plain cube while loose, and its piece turned to its quarter's side once it forms. */
    private static void part(BlockModelGenerators generators, Block block, int spots)
    {
        var part = (NurseryPartBlock) block;
        var loose = ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(block), generators.modelOutput);
        var dispatch = PropertyDispatch.initial(part.spot(), NurseryPartBlock.FACING);
        for (var side : Direction.Plane.HORIZONTAL)
            dispatch.select(0, side, plainVariant(loose));
        for (int spot = 1; spot <= spots; spot++)
        {
            int at = spot;
            var model = ModelLocationUtils.getModelLocation(block, "_" + spot);
            generators.modelOutput.accept(model, () -> WellDatagen.model(NurseryGeometry.piece(part.kind(), at)));
            for (var side : Direction.Plane.HORIZONTAL)
                dispatch.select(spot, side, turned(model, side));
        }
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
    }

    /** The mouth's blocks, those alike sharing a model. */
    private static void mouth(BlockModelGenerators generators)
    {
        var block = NurseryContent.NURSERY_MOUTH;
        var dispatch = PropertyDispatch.initial(NurseryMouthBlock.SPOT, NurseryMouthBlock.GLOW);
        for (int glow = 0; glow < SURFACES.length; glow++)
        {
            var surface = SURFACES[glow];
            var alike = new HashMap<List<Box>, Identifier>();
            for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
            {
                var piece = NurseryGeometry.mouthPiece(spot);
                var model = alike.get(piece);
                if (model == null)
                {
                    model = ModelLocationUtils.getModelLocation(block, "_" + glow + "_" + spot);
                    alike.put(piece, model);
                    generators.modelOutput.accept(model, () ->
                    {
                        var json = WellDatagen.model(piece);
                        json.getAsJsonObject("textures").addProperty("glass", MODID + ":block/" + surface);
                        return json;
                    });
                }
                dispatch.select(spot, glow, plainVariant(model));
            }
        }
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        // Nobody holds it, but it is an item all the same and an item wants a model
        ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + SURFACES[0]))), generators.modelOutput);
    }

    private static MultiVariant turned(Identifier model, Direction side)
    {
        return switch (WellLayout.turns(side))
        {
            case 1 -> plainVariant(model).with(BlockModelGenerators.Y_ROT_90);
            case 2 -> plainVariant(model).with(BlockModelGenerators.Y_ROT_180);
            case 3 -> plainVariant(model).with(BlockModelGenerators.Y_ROT_270);
            default -> plainVariant(model);
        };
    }

    public static void itemModels(ItemModelGenerators generators)
    {
        generators.generateFlatItem(NurseryContent.STAR_SEED, ModelTemplates.FLAT_ITEM);
    }

    /**
     * Dressed voidstone, the Shores' glass and the forge's plates for the ring and its ribs; the lance is made round a Beam Focus and the seed round an
     * ingot of Ascended Orichalcum, neither of which starts any other rite.
     */
    public static void recipes(EnergyRecipes recipes)
    {
        var provider = recipes.provider();
        var output = recipes.output();
        var voidstone = VoidHeartBlocks.VOIDSTONE_POLISHED;
        var glass = ShoresContent.BLACK_GLASS;
        var metal = VoidHeartItems.ASCENDED_ORICHALCUM_INGOT;
        var plate = VoidHeartItems.VOID_HARDENED_PLATE;
        var allicium = AlliciumContent.ALLICIUM_SHARD;
        var tide = ShoresContent.TIDE_GLASS;

        provider.shaped(RecipeCategory.MISC, NurseryContent.NURSERY_KERB, 4)
                .pattern("GGG").pattern("VPV").pattern("VVV")
                .define('V', voidstone)
                .define('G', glass)
                .define('P', plate)
                .unlockedBy(provider.getHasName(plate), provider.has(plate))
                .save(output);
        provider.shaped(RecipeCategory.MISC, NurseryContent.NURSERY_RIB, 4)
                .pattern("V V").pattern("VPV").pattern("V V")
                .define('V', voidstone)
                .define('P', plate)
                .unlockedBy(provider.getHasName(plate), provider.has(plate))
                .save(output);
        provider.shaped(RecipeCategory.MISC, NurseryContent.NURSERY_SLUICE)
                .pattern("VOV").pattern("GRG").pattern("VPV")
                .define('V', voidstone)
                .define('O', metal)
                .define('G', glass)
                .define('R', VoidHeartBlocks.RAVENOUS_RELAY)
                .define('P', plate)
                .unlockedBy(provider.getHasName(metal), provider.has(metal))
                .save(output);
        recipes.altar("kindling_lance", NurseryContent.KINDLING_LANCE, VoidHeartBlocks.BEAM_FOCUS, metal, metal, plate, plate, glass, glass, allicium, allicium);
        recipes.altar("star_seed", NurseryContent.STAR_SEED, metal, PearlContent.COLLAPSING_RUBRUM_PEARL, PearlContent.KINDLED_FRACTAL_SEED,
                allicium, allicium, allicium, tide, tide, tide);
    }

    public static void loot(BlockLootSubProvider loot)
    {
        loot.dropSelf(NurseryContent.NURSERY_KERB);
        loot.dropSelf(NurseryContent.NURSERY_SLUICE);
        loot.dropSelf(NurseryContent.NURSERY_RIB);
        loot.dropSelf(NurseryContent.KINDLING_LANCE);
    }
}
