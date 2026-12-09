package net.voxelindustry.voidheart.data.provider;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.voxelindustry.voidheart.common.content.voidtemple.PhasingVoidstoneBlock;
import net.voxelindustry.voidheart.common.content.voidtemple.VoidTempleContent;

import java.util.ArrayList;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Void Temple's hazards, drawn by {@code .claude/tools/void_temple_textures.lua}: the breathing vein's pore over the eldritch stone it lies among, the
 * watching monolith's hollow face, which the monolith's renderer fills with its eye, and phasing voidstone solid and fading. The vein's pores and the
 * masonry's seams are turned four ways at random, so a patch never lines up the same mark.
 */
final class VoidTempleModels
{
    private static final String BLOCKS = "block/";

    private VoidTempleModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        breathingVein(generator);
        watchingMonolith(generator);
        phasingVoidstone(generator);
    }

    private static Material texture(String name)
    {
        return new Material(Identifier.fromNamespaceAndPath(MODID, BLOCKS + name));
    }

    private static void breathingVein(BlockModelGenerators generator)
    {
        var block = VoidTempleContent.BREATHING_VEIN;
        var models = new Identifier[2];
        int index = 0;
        for (var top : new String[] { "breathing_vein_top", "breathing_vein_top_offset" })
        {
            var textures = new TextureMapping()
                    .put(TextureSlot.TOP, texture(top))
                    .put(TextureSlot.SIDE, texture("eldritch_voidstone"))
                    .put(TextureSlot.BOTTOM, texture("eldritch_voidstone_top"));
            models[index] = index == 0
                    ? ModelTemplates.CUBE_BOTTOM_TOP.create(block, textures, generator.modelOutput)
                    : ModelTemplates.CUBE_BOTTOM_TOP.createWithSuffix(block, "_offset", textures, generator.modelOutput);
            index++;
        }
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, turned(models)));
        generator.registerSimpleItemModel(block, models[0]);
    }

    /** Facing north before it is turned, like the monoliths it stands among on every other side. */
    private static void watchingMonolith(BlockModelGenerators generator)
    {
        var block = VoidTempleContent.WATCHING_MONOLITH;
        var textures = new TextureMapping()
                .put(TextureSlot.FRONT, texture("watching_monolith_front"))
                .put(TextureSlot.SIDE, texture("monolith/monolith10"))
                .put(TextureSlot.TOP, texture("monolith/monolith09"))
                .put(TextureSlot.BOTTOM, texture("monolith/monolith09"));
        var model = ModelTemplates.CUBE_ORIENTABLE_TOP_BOTTOM.create(block, textures, generator.modelOutput);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(model)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, model);
    }

    /** Gone, the block draws nothing, so it keeps the fading model only to have one. */
    private static void phasingVoidstone(BlockModelGenerators generator)
    {
        var block = VoidTempleContent.PHASING_VOIDSTONE;
        var solid = ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(block), generator.modelOutput);
        var fading = ModelTemplates.CUBE_ALL.createWithSuffix(block, "_fading", TextureMapping.cube(texture("phasing_voidstone_fading")),
                generator.modelOutput);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(PhasingVoidstoneBlock.PHASE).generate(phase -> turned(switch (phase)
                {
                    case SOLID -> solid;
                    case FADING, GONE -> fading;
                }))));
        generator.registerSimpleItemModel(block, solid);
    }

    /**
     * Each model turned each of four ways, all as likely. Every phase of a block offers as many choices, so it keeps its turn as it fades.
     */
    private static MultiVariant turned(Identifier... models)
    {
        var turns = new VariantMutator[] { variant -> variant, BlockModelGenerators.Y_ROT_90, BlockModelGenerators.Y_ROT_180, BlockModelGenerators.Y_ROT_270 };
        var variants = new ArrayList<Weighted<Variant>>();
        for (var model : models)
        {
            for (var turn : turns)
                variants.add(new Weighted<>(turn.apply(new Variant(model)), 1));
        }
        return new MultiVariant(WeightedList.of(variants));
    }
}
