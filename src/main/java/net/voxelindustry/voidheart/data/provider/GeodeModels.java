package net.voxelindustry.voidheart.data.provider;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.geode.GeodeClusterBlock;
import net.voxelindustry.voidheart.common.content.geode.GeodeContent;
import net.voxelindustry.voidheart.common.content.geode.GeodeCrystal;
import net.voxelindustry.voidheart.common.content.geode.SingingCrystalBlock;

import java.util.ArrayList;
import java.util.EnumMap;

import static net.minecraft.client.data.models.BlockModelGenerators.condition;
import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The blocks of the Geode Reliquary, drawn by {@code .claude/tools/geode_textures.lua}. Surfaces with several drawings take one at random by weight,
 * so no facade repeats; crystals are crosses turned to the face they grow from.
 */
final class GeodeModels
{
    private GeodeModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        varied(generator, GeodeContent.NOUVEAU_STONE, new String[] { "", "_1" }, 3, 1);
        bricks(generator);
        varied(generator, GeodeContent.CARVED_NOUVEAU_STONE, new String[] { "", "_1", "_2", "_3" }, 3, 2, 2, 1);
        generator.blockStateOutput.accept(BlockModelGenerators.createAxisAlignedPillarBlock(GeodeContent.NOUVEAU_STONE_PILLAR,
                plainVariant(ModelTemplates.CUBE_COLUMN.create(GeodeContent.NOUVEAU_STONE_PILLAR, TextureMapping.column(GeodeContent.NOUVEAU_STONE_PILLAR),
                        generator.modelOutput))));
        varied(generator, GeodeContent.GREEN_BRONZE, new String[] { "", "_1" }, 4, 1);
        varied(generator, GeodeContent.MOSAIC_TILE, new String[] { "", "_1", "_2", "_3" }, 10, 10, 1, 1);
        generator.createTrivialCube(GeodeContent.BROKEN_MOSAIC_TILE);
        varied(generator, GeodeContent.GEODE_RIND, new String[] { "", "_1", "_banded" }, 6, 6, 1);
        varied(generator, GeodeContent.CANOPY_GLASS, new String[] { "", "_cracked" }, 6, 1);
        pane(generator);

        cluster(generator);
        resonant(generator);
        singing(generator);
        spikes(generator);
    }

    /** Bricks in three drawings, and their stairs, slab and wall in the first, as a slab's cut face can't show which drawing it came from. */
    private static void bricks(BlockModelGenerators generator)
    {
        var bricks = GeodeContent.NOUVEAU_STONE_BRICKS;
        var full = varied(generator, bricks, new String[] { "", "_1", "_2" }, 6, 1, 1);
        var texture = TextureMapping.getBlockTexture(bricks);
        var faces = new TextureMapping().put(TextureSlot.SIDE, texture).put(TextureSlot.TOP, texture).put(TextureSlot.BOTTOM, texture);

        var stairs = GeodeContent.NOUVEAU_STONE_BRICK_STAIRS;
        var straight = ModelTemplates.STAIRS_STRAIGHT.create(stairs, faces, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createStairs(stairs,
                plainVariant(ModelTemplates.STAIRS_INNER.create(stairs, faces, generator.modelOutput)), plainVariant(straight),
                plainVariant(ModelTemplates.STAIRS_OUTER.create(stairs, faces, generator.modelOutput))));
        generator.registerSimpleItemModel(stairs, straight);

        var slab = GeodeContent.NOUVEAU_STONE_BRICK_SLAB;
        var bottom = ModelTemplates.SLAB_BOTTOM.create(slab, faces, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSlab(slab, plainVariant(bottom),
                plainVariant(ModelTemplates.SLAB_TOP.create(slab, faces, generator.modelOutput)), full));
        generator.registerSimpleItemModel(slab, bottom);

        var wall = GeodeContent.NOUVEAU_STONE_BRICK_WALL;
        var wallFaces = new TextureMapping().put(TextureSlot.WALL, texture);
        generator.blockStateOutput.accept(BlockModelGenerators.createWall(wall,
                plainVariant(ModelTemplates.WALL_POST.create(wall, wallFaces, generator.modelOutput)),
                plainVariant(ModelTemplates.WALL_LOW_SIDE.create(wall, wallFaces, generator.modelOutput)),
                plainVariant(ModelTemplates.WALL_TALL_SIDE.create(wall, wallFaces, generator.modelOutput))));
        generator.registerSimpleItemModel(wall, ModelTemplates.WALL_INVENTORY.create(wall, wallFaces, generator.modelOutput));
    }

    /** A pane of canopy glass, laid as vanilla's stained panes are. */
    private static void pane(BlockModelGenerators generator)
    {
        var glass = GeodeContent.CANOPY_GLASS;
        var pane = GeodeContent.CANOPY_GLASS_PANE;
        var mapping = TextureMapping.pane(glass, pane).forceAllTranslucent();
        var post = plainVariant(ModelTemplates.STAINED_GLASS_PANE_POST.create(pane, mapping, generator.modelOutput));
        var side = plainVariant(ModelTemplates.STAINED_GLASS_PANE_SIDE.create(pane, mapping, generator.modelOutput));
        var sideAlt = plainVariant(ModelTemplates.STAINED_GLASS_PANE_SIDE_ALT.create(pane, mapping, generator.modelOutput));
        var noSide = plainVariant(ModelTemplates.STAINED_GLASS_PANE_NOSIDE.create(pane, mapping, generator.modelOutput));
        var noSideAlt = plainVariant(ModelTemplates.STAINED_GLASS_PANE_NOSIDE_ALT.create(pane, mapping, generator.modelOutput));
        generator.registerSimpleItemModel(pane.asItem(), generator.createFlatItemModelWithBlockTexture(pane.asItem(), glass));
        generator.blockStateOutput.accept(MultiPartGenerator.multiPart(pane)
                .with(post)
                .with(condition().term(BlockStateProperties.NORTH, true), side)
                .with(condition().term(BlockStateProperties.EAST, true), side.with(BlockModelGenerators.Y_ROT_90))
                .with(condition().term(BlockStateProperties.SOUTH, true), sideAlt)
                .with(condition().term(BlockStateProperties.WEST, true), sideAlt.with(BlockModelGenerators.Y_ROT_90))
                .with(condition().term(BlockStateProperties.NORTH, false), noSide)
                .with(condition().term(BlockStateProperties.EAST, false), noSideAlt)
                .with(condition().term(BlockStateProperties.SOUTH, false), noSideAlt.with(BlockModelGenerators.Y_ROT_90))
                .with(condition().term(BlockStateProperties.WEST, false), noSide.with(BlockModelGenerators.Y_ROT_270)));
    }

    /** Each crystal's plain cluster, and the habits it may be found in; a habit it never takes shows the plain one. */
    private static void cluster(BlockModelGenerators generator)
    {
        var block = GeodeContent.GEODE_CLUSTER;
        var plain = new EnumMap<GeodeCrystal, MultiVariant>(GeodeCrystal.class);
        for (var crystal : GeodeCrystal.values())
            plain.put(crystal, cross(generator, block, "_" + crystal.getSerializedName()));
        var dispatch = PropertyDispatch.initial(GeodeClusterBlock.CRYSTAL, GeodeClusterBlock.HABIT).generate((crystal, habit) ->
                crystal.foundHabits().contains(habit) ? cross(generator, block, "_" + crystal.getSerializedName() + "_" + habit.getSerializedName()) : plain.get(crystal));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch).with(BlockModelGenerators.ROTATIONS_COLUMN_WITH_FACING));
        generator.registerSimpleItemModel(block.asItem(), generator.createFlatItemModelWithBlockTexture(block.asItem(), block, "_azurium"));
    }

    private static void resonant(BlockModelGenerators generator)
    {
        var block = GeodeContent.RESONANT_CRYSTAL;
        var dispatch = PropertyDispatch.initial(GeodeClusterBlock.CRYSTAL).generate(crystal -> cross(generator, block, "_" + crystal.getSerializedName()));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch).with(BlockModelGenerators.ROTATIONS_COLUMN_WITH_FACING));
        generator.registerSimpleItemModel(block.asItem(), generator.createFlatItemModelWithBlockTexture(block.asItem(), block, "_azurium"));
    }

    /** Each half of a singing crystal in its three steps of light, as its hum swells. */
    private static void singing(BlockModelGenerators generator)
    {
        var block = GeodeContent.SINGING_CRYSTAL;
        var dispatch = PropertyDispatch.initial(SingingCrystalBlock.CRYSTAL, SingingCrystalBlock.HALF, SingingCrystalBlock.PULSE).generate((crystal, half, pulse) ->
                cross(generator, block, "_" + crystal.getSerializedName() + (half == DoubleBlockHalf.LOWER ? "_lower_" : "_upper_") + pulse));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block.asItem(), generator.createFlatItemModelWithBlockTexture(block.asItem(), block, "_azurium_upper_0"));
    }

    private static void spikes(BlockModelGenerators generator)
    {
        var block = GeodeContent.CRYSTAL_SPIKES;
        var dispatch = PropertyDispatch.initial(GeodeClusterBlock.CRYSTAL).generate(crystal -> cross(generator, block, "_" + crystal.getSerializedName()));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block.asItem(), generator.createFlatItemModelWithBlockTexture(block.asItem(), block, "_azurium"));
    }

    private static MultiVariant cross(BlockModelGenerators generator, Block block, String suffix)
    {
        return plainVariant(ModelTemplates.CROSS.createWithSuffix(block, suffix, TextureMapping.cross(TextureMapping.getBlockTexture(block, suffix)),
                generator.modelOutput));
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
