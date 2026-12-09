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
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Shores' blocks. Each surface has several textures drawn by {@code .claude/tools/shores_textures.lua}, and a block takes one at random by the weights
 * below, the same the script draws its sample with.
 */
final class ShoresModels
{
    private ShoresModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        varied(generator, ShoresContent.BONE_SAND, "bone_sand", 10, 10, 3, 1);
        varied(generator, ShoresContent.BLACK_GLASS, "black_glass", 6, 6, 4, 2);
        varied(generator, ShoresContent.ASH_SOIL, "ash_soil", 10, 8, 4, 2);
        varied(generator, ShoresContent.SHORE_ROCK, "shore_rock", 8, 8, 5, 3);
    }

    private static void varied(BlockModelGenerators generator, Block block, String name, int... weights)
    {
        var variants = new ArrayList<Weighted<Variant>>();
        Identifier first = null;
        for (int index = 0; index < weights.length; index++)
        {
            var model = ModelTemplates.CUBE_ALL.createWithSuffix(block, "_" + index,
                    TextureMapping.cube(new Material(Identifier.parse(MODID + ":block/shores/" + name + "_" + index))), generator.modelOutput);
            if (index == 0)
                first = model;
            variants.add(new Weighted<>(new Variant(model), weights[index]));
        }
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, new MultiVariant(WeightedList.of(variants))));
        generator.registerSimpleItemModel(block, first);
    }
}
