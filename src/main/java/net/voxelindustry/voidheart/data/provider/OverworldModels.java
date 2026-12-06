package net.voxelindustry.voidheart.data.provider;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Models of the overworld's ley-seared ground: a plain seared face most of the time, now and then one with a short vein, drawn by
 * {@code .claude/tools/overworld_textures.lua}.
 */
final class OverworldModels
{
    /** The plain face first, then the three veined ones. */
    private static final int[] SEARED_WEIGHTS = { 6, 2, 2, 2 };

    private OverworldModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        seared(generator, VoidHeartBlocks.LEY_SEARED_SOIL, "ley_seared_soil");
        seared(generator, VoidHeartBlocks.LEY_SEARED_STONE, "ley_seared_stone");
        seared(generator, VoidHeartBlocks.LEY_SEARED_SAND, "ley_seared_sand");
    }

    private static void seared(BlockModelGenerators generator, Block block, String name)
    {
        var variants = new ArrayList<Weighted<Variant>>();
        Identifier first = null;
        for (int index = 0; index < SEARED_WEIGHTS.length; index++)
        {
            var texture = new Material(Identifier.parse(MODID + ":block/" + name + "_" + index));
            var model = ModelTemplates.CUBE_ALL.createWithSuffix(block, "_" + index, TextureMapping.cube(texture), generator.modelOutput);
            if (first == null)
                first = model;
            variants.add(new Weighted<>(new Variant(model), SEARED_WEIGHTS[index]));
        }
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, new MultiVariant(WeightedList.of(variants))));
        generator.registerSimpleItemModel(block, first);
    }
}
