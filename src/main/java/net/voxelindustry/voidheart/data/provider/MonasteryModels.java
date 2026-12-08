package net.voxelindustry.voidheart.data.provider;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.monastery.IconPanelBlock;
import net.voxelindustry.voidheart.common.content.monastery.MonasteryContent;

import java.util.ArrayList;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;

/**
 * The blocks of the Windward Monastery, drawn by {@code .claude/tools/monastery_textures.lua}. The netting and the bell yoke are hand-written models.
 * Its stone is laid in several drawings at random by weight, the last of each a rare feature, so a wall or terrace never shows a grid.
 */
final class MonasteryModels
{
    private static final String[] FOUR = { "", "_1", "_2", "_3" };
    private static final String[] TWO = { "", "_1" };

    private MonasteryModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        rock(generator);
        varied(generator, MonasteryContent.PILLAR_FLAGSTONES, FOUR, 8, 7, 7, 1);
        varied(generator, MonasteryContent.WHITEWASH, FOUR, 8, 7, 7, 1);
        varied(generator, MonasteryContent.STAINED_WHITEWASH, TWO, 1, 1);
        varied(generator, MonasteryContent.FLAKING_WHITEWASH, TWO, 1, 1);

        var beam = MonasteryContent.GALLERY_BEAM;
        generator.blockStateOutput.accept(BlockModelGenerators.createAxisAlignedPillarBlock(beam,
                plainVariant(ModelTemplates.CUBE_COLUMN.create(beam, TextureMapping.column(beam), generator.modelOutput))));

        // Crumbling rock is the pillar's rock with its top cracked through, so a careful eye tells it at a terrace's edge
        var crumbling = MonasteryContent.CRUMBLING_ROCK;
        var crumblingModel = ModelTemplates.CUBE_BOTTOM_TOP.create(crumbling, new TextureMapping()
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(crumbling))
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(crumbling, "_top"))
                .put(TextureSlot.BOTTOM, TextureMapping.getBlockTexture(MonasteryContent.PILLAR_ROCK)), generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(crumbling, plainVariant(crumblingModel)));

        var panel = MonasteryContent.ICON_PANEL;
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(panel)
                .with(PropertyDispatch.initial(IconPanelBlock.ICON).generate(icon -> plainVariant(ModelTemplates.CUBE_ORIENTABLE.createWithSuffix(panel, "_" + icon,
                        new TextureMapping()
                                .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(panel, "_" + icon))
                                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(MonasteryContent.GALLERY_PLANKS))
                                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(MonasteryContent.GALLERY_PLANKS)), generator.modelOutput))))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(panel, ModelLocationUtils.getModelLocation(panel, "_0"));

        var netting = MonasteryContent.NETTING;
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(netting, plainVariant(ModelLocationUtils.getModelLocation(netting))));
        generator.registerSimpleItemModel(netting, ModelLocationUtils.getModelLocation(netting));

        // The yoke's beam lies across its wind, drawn for a wind blowing north
        var yoke = MonasteryContent.BELL_YOKE;
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(yoke, plainVariant(ModelLocationUtils.getModelLocation(yoke)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(yoke, ModelLocationUtils.getModelLocation(yoke));
    }

    /** The pillars' rock in four drawings, and its stairs, slab and wall in the first, as a cut face can't show which drawing it came from. */
    private static void rock(BlockModelGenerators generator)
    {
        var rock = MonasteryContent.PILLAR_ROCK;
        var full = varied(generator, rock, FOUR, 8, 7, 7, 1);
        var texture = TextureMapping.getBlockTexture(rock);
        var faces = new TextureMapping().put(TextureSlot.SIDE, texture).put(TextureSlot.TOP, texture).put(TextureSlot.BOTTOM, texture);

        var stairs = MonasteryContent.PILLAR_ROCK_STAIRS;
        var straight = ModelTemplates.STAIRS_STRAIGHT.create(stairs, faces, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createStairs(stairs,
                plainVariant(ModelTemplates.STAIRS_INNER.create(stairs, faces, generator.modelOutput)), plainVariant(straight),
                plainVariant(ModelTemplates.STAIRS_OUTER.create(stairs, faces, generator.modelOutput))));
        generator.registerSimpleItemModel(stairs, straight);

        var slab = MonasteryContent.PILLAR_ROCK_SLAB;
        var bottom = ModelTemplates.SLAB_BOTTOM.create(slab, faces, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSlab(slab, plainVariant(bottom),
                plainVariant(ModelTemplates.SLAB_TOP.create(slab, faces, generator.modelOutput)), full));
        generator.registerSimpleItemModel(slab, bottom);

        var wall = MonasteryContent.PILLAR_ROCK_WALL;
        var wallFaces = new TextureMapping().put(TextureSlot.WALL, texture);
        generator.blockStateOutput.accept(BlockModelGenerators.createWall(wall,
                plainVariant(ModelTemplates.WALL_POST.create(wall, wallFaces, generator.modelOutput)),
                plainVariant(ModelTemplates.WALL_LOW_SIDE.create(wall, wallFaces, generator.modelOutput)),
                plainVariant(ModelTemplates.WALL_TALL_SIDE.create(wall, wallFaces, generator.modelOutput))));
        generator.registerSimpleItemModel(wall, ModelTemplates.WALL_INVENTORY.create(wall, wallFaces, generator.modelOutput));
    }

    /** A cube in one of its drawings at random by weight, showing the first in hand. Returns all of them, for a slab's double. */
    private static MultiVariant varied(BlockModelGenerators generator, Block block, String[] suffixes, int... weights)
    {
        var variants = new ArrayList<Weighted<Variant>>();
        Identifier first = null;
        for (int index = 0; index < suffixes.length; index++)
        {
            var suffix = suffixes[index];
            var model = ModelTemplates.CUBE_ALL.createWithSuffix(block, suffix, TextureMapping.cube(TextureMapping.getBlockTexture(block, suffix)), generator.modelOutput);
            if (first == null)
                first = model;
            variants.add(new Weighted<>(new Variant(model), weights[index]));
        }
        var multi = new MultiVariant(WeightedList.of(variants));
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, multi));
        generator.registerSimpleItemModel(block, first);
        return multi;
    }
}
