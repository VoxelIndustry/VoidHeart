package net.voxelindustry.voidheart.data.provider;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.ArrayList;
import java.util.function.IntFunction;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The blocks the Kernacian Atelier is built of. Each surface has several textures drawn by {@code .claude/tools/atelier_textures.lua}, and a
 * block takes one at random by the weights below, the same the script draws its samples with, so no wall or floor repeats.
 */
final class AtelierModels
{
    private AtelierModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        varied(generator, VoidHeartBlocks.ATELIER_ASHLAR, "ashlar", 8, 8, 6, 5, 4, 1);
        varied(generator, VoidHeartBlocks.ATELIER_FLAGS, "flags", 8, 8, 6, 4, 1);
        varied(generator, VoidHeartBlocks.ATELIER_STAR_FLOOR, "star_floor", 1, 1, 1, 1, 1, 1, 1, 1);
        varied(generator, VoidHeartBlocks.ATELIER_PLATE, "plate", 6, 6, 4, 3);
        varied(generator, VoidHeartBlocks.ATELIER_PANEL, "panel", 6, 6, 5, 3);
        varied(generator, VoidHeartBlocks.ATELIER_COFFER, "coffer", 4, 2, 2, 2, 2, 2);
        varied(generator, VoidHeartBlocks.ATELIER_BRASS, "brass", 4, 3, 3);
        cube(generator, VoidHeartBlocks.ATELIER_STEAM_BED, texture("underway/copper_dark"));
        var orrery = ModelTemplates.CUBE_ALL.create(AtelierContent.ATELIER_ORRERY, TextureMapping.cube(texture("atelier/brass_1")), generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(AtelierContent.ATELIER_ORRERY, plainVariant(orrery)));

        var pier = VoidHeartBlocks.ATELIER_PIER;
        var top = texture("atelier/pier_top");
        var pillar = weighted(index -> ModelTemplates.CUBE_COLUMN.createWithSuffix(pier, "_" + index, TextureMapping.column(texture("atelier/pier_" + index), top), generator.modelOutput), 1, 1, 1);
        generator.blockStateOutput.accept(BlockModelGenerators.createAxisAlignedPillarBlock(pier, pillar));
        generator.registerSimpleItemModel(pier, Identifier.parse(MODID + ":block/atelier_pier_0"));

        var plinth = VoidHeartBlocks.ATELIER_PLINTH;
        var plinthModel = ModelTemplates.CUBE_BOTTOM_TOP.create(plinth, new TextureMapping().put(TextureSlot.SIDE, texture("atelier/plinth_side"))
                .put(TextureSlot.TOP, texture("atelier/plinth_top")).put(TextureSlot.BOTTOM, texture("atelier/ashlar_0")), generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(plinth, plainVariant(plinthModel)));
        generator.registerSimpleItemModel(plinth, plinthModel);

        var railing = VoidHeartBlocks.ATELIER_RAILING;
        var brass = TextureMapping.defaultTexture(texture("atelier/brass_0"));
        var post = ModelTemplates.FENCE_POST.create(railing, brass, generator.modelOutput);
        var side = ModelTemplates.FENCE_SIDE.create(railing, brass, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createFence(railing, plainVariant(post), plainVariant(side)));
        generator.registerSimpleItemModel(railing, ModelTemplates.FENCE_INVENTORY.create(railing, brass, generator.modelOutput));

        // The door and gates draw themselves from their master block; their blocks only need a texture for the dust they kick up
        for (var lattice : new Block[] { AtelierContent.ATELIER_DOOR, AtelierContent.ATELIER_TUBE_GATE })
        {
            var particles = ModelTemplates.PARTICLE_ONLY.create(lattice, TextureMapping.particle(texture("atelier/tube")), generator.modelOutput);
            generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(lattice, plainVariant(particles)));
        }
        var lock = AtelierContent.ATELIER_LOCK;
        var lockModel = ModelTemplates.CUBE_ALL.create(lock, TextureMapping.cube(texture("atelier/ashlar_0")), generator.modelOutput);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(lock, plainVariant(lockModel)));

        var stairs = VoidHeartBlocks.ATELIER_STAIRS;
        var tread = texture("atelier/flags_0");
        var treads = new TextureMapping().put(TextureSlot.BOTTOM, tread).put(TextureSlot.TOP, tread).put(TextureSlot.SIDE, tread);
        var straight = ModelTemplates.STAIRS_STRAIGHT.create(stairs, treads, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createStairs(stairs, plainVariant(ModelTemplates.STAIRS_INNER.create(stairs, treads, generator.modelOutput)),
                plainVariant(straight), plainVariant(ModelTemplates.STAIRS_OUTER.create(stairs, treads, generator.modelOutput))));
        generator.registerSimpleItemModel(stairs, straight);
    }

    /** A cube that wears one of a surface's textures at random, by weight, and shows the first in hand. */
    private static void varied(BlockModelGenerators generator, Block block, String name, int... weights)
    {
        var first = new Identifier[1];
        var models = weighted(index ->
        {
            var model = ModelTemplates.CUBE_ALL.createWithSuffix(block, "_" + index, TextureMapping.cube(texture("atelier/" + name + "_" + index)), generator.modelOutput);
            if (index == 0)
                first[0] = model;
            return model;
        }, weights);
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, models));
        generator.registerSimpleItemModel(block, first[0]);
    }

    private static MultiVariant weighted(IntFunction<Identifier> model, int... weights)
    {
        var variants = new ArrayList<Weighted<Variant>>();
        for (int index = 0; index < weights.length; index++)
            variants.add(new Weighted<>(new Variant(model.apply(index)), weights[index]));
        return new MultiVariant(WeightedList.of(variants));
    }

    private static void cube(BlockModelGenerators generator, Block block, Material texture)
    {
        var model = ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(texture), generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, plainVariant(model)));
        generator.registerSimpleItemModel(block, model);
    }

    private static Material texture(String name)
    {
        return new Material(Identifier.parse(MODID + ":block/" + name));
    }
}
