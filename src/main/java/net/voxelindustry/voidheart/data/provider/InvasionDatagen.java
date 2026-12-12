package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TexturedModel;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.voxelindustry.voidheart.common.invasion.BreachFleshBlock;
import net.voxelindustry.voidheart.common.invasion.BreachPustuleBlock;
import net.voxelindustry.voidheart.common.invasion.PustuleSacs;
import net.voxelindustry.voidheart.common.invasion.BreachVeinBlock;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.SheetTiling;

import java.util.ArrayList;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A breach's blocks: each takes one of its drawings at random by the weights below, the same ones {@code .claude/tools/breach_textures.lua} draws its
 * samples with, so no stretch of them repeats. Flesh and veins instead show sheets drawn across several blocks ({@link SheetTiling}). The core is drawn
 * only by its renderer, so its hand-written model holds just a particle.
 */
public final class InvasionDatagen
{
    private InvasionDatagen()
    {
    }

    public static void blockModels(BlockModelGenerators generator)
    {
        sheetCube(generator, InvasionContent.BREACH_FLESH, "breach_flesh", SheetTiling.FLESH_WEIGHTS);
        sheetCube(generator, InvasionContent.BREACH_BLOAT, "breach_bloat", SheetTiling.BLOAT_WEIGHTS);
        weighted(generator, InvasionContent.BREACH_GRISTLE, "breach_gristle", 3, 3, 2);
        weighted(generator, InvasionContent.BREACH_BONE, "breach_bone", 3, 3, 2);
        weighted(generator, InvasionContent.BREACH_MEMBRANE, "breach_membrane", 2, 2, 1);
        weighted(generator, InvasionContent.RIB_SINEW, "rib_sinew", 2, 2, 1);
        weighted(generator, InvasionContent.RIB_BONE, "rib_bone", 2, 2);
        generator.createRotatedPillarWithHorizontalVariant(InvasionContent.BREACH_TENTACLE, TexturedModel.COLUMN, TexturedModel.COLUMN_HORIZONTAL);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(InvasionContent.BREACH_ACID,
                plainVariant(Identifier.fromNamespaceAndPath(MODID, "block/breach_acid"))));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(InvasionContent.BREACH_CORE,
                plainVariant(Identifier.fromNamespaceAndPath(MODID, "block/breach_core"))));
        veins(generator);
        pustules(generator);
        generator.createTrivialBlock(InvasionContent.FLESH_NEXUS, TexturedModel.CUBE);
    }

    public static void loot(BlockLootSubProvider loot)
    {
        loot.dropSelf(InvasionContent.BREACH_FLESH);
        loot.dropSelf(InvasionContent.BREACH_BLOAT);
        loot.dropSelf(InvasionContent.BREACH_GRISTLE);
        loot.dropSelf(InvasionContent.BREACH_BONE);
        loot.dropWhenSilkTouch(InvasionContent.BREACH_MEMBRANE);
        loot.dropSelf(InvasionContent.RIB_SINEW);
        loot.dropSelf(InvasionContent.RIB_BONE);
        loot.dropSelf(InvasionContent.BREACH_TENTACLE);
        loot.add(InvasionContent.BREACH_VEIN, loot.createMultifaceBlockDrops(InvasionContent.BREACH_VEIN, loot.hasShears()));
    }

    /**
     * Veins show one network drawn on a sheet {@link SheetTiling#PERIOD} blocks a side: each face against each direction has a model for every part of the
     * sheet, picked by the vein's piece, so the faces of a swath run on into each other. Each such face takes one of the network's drawings at random by
     * {@link SheetTiling#VEIN_WEIGHTS}, which all keep the same block edges.
     */
    private static void veins(BlockModelGenerators generator)
    {
        var block = InvasionContent.BREACH_VEIN;
        var parts = MultiPartGenerator.multiPart(block);
        for (var face : Direction.values())
            for (int column = 0; column < SheetTiling.PERIOD; column++)
                for (int row = 0; row < SheetTiling.PERIOD; row++)
                {
                    var drawings = new ArrayList<Weighted<Variant>>();
                    for (int variant = 0; variant < SheetTiling.VEIN_WEIGHTS.length; variant++)
                    {
                        var model = Identifier.fromNamespaceAndPath(MODID,
                                "block/breach_vein_" + variant + "_" + face.getSerializedName() + "_" + column + "_" + row);
                        var json = veinModel(face, column, row, Identifier.fromNamespaceAndPath(MODID, "block/breach_vein_" + variant));
                        generator.modelOutput.accept(model, () -> json);
                        drawings.add(new Weighted<>(new Variant(model), SheetTiling.VEIN_WEIGHTS[variant]));
                    }
                    var pieces = SheetTiling.piecesShowing(face, column, row);
                    var rest = pieces.subList(1, pieces.size()).toArray(Integer[]::new);
                    parts.with(BlockModelGenerators.condition().term(MultifaceBlock.getFaceProperty(face), true).term(BreachVeinBlock.PIECE, pieces.getFirst(), rest),
                            new MultiVariant(WeightedList.of(drawings)));
                }
        generator.blockStateOutput.accept(parts);

        var item = ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(block.asItem()),
                TextureMapping.layer0(new Material(Identifier.fromNamespaceAndPath(MODID, "block/breach_vein_0"))), generator.modelOutput);
        generator.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(item));
    }

    /**
     * A pus cluster: its bunch of sacs for its stage, swollen when primed, turned to stand out from the side it grew on, over the vein it budded from,
     * which shows its part of the network by the cluster's piece.
     */
    private static void pustules(BlockModelGenerators generator)
    {
        var block = InvasionContent.BREACH_PUSTULE;
        var parts = MultiPartGenerator.multiPart(block);
        // Every bunch through its stages and primed, each list in the same order so a cluster keeps its bunch as it grows
        var bunches = PustuleSacs.BUNCHES;
        var stages = new Identifier[PustuleSacs.STAGES][bunches.size()];
        var primed = new Identifier[bunches.size()];
        for (int index = 0; index < bunches.size(); index++)
        {
            var bunch = bunches.get(index);
            for (int stage = 0; stage < PustuleSacs.STAGES; stage++)
            {
                var texture = Identifier.fromNamespaceAndPath(MODID, "block/breach_pustule_" + (stage < 2 ? "young" : "ripe") + "_" + bunch.palette());
                stages[stage][index] = Identifier.fromNamespaceAndPath(MODID, "block/breach_pustule_" + index + "_" + stage);
                var json = sacModel(bunch.stages().get(stage), texture);
                generator.modelOutput.accept(stages[stage][index], () -> json);
            }
            primed[index] = Identifier.fromNamespaceAndPath(MODID, "block/breach_pustule_" + index + "_primed");
            var primedJson = sacModel(bunch.primed(), Identifier.fromNamespaceAndPath(MODID, "block/breach_pustule_primed_" + bunch.palette()));
            generator.modelOutput.accept(primed[index], () -> primedJson);
        }

        for (var facing : Direction.values())
        {
            var turn = facingTurn(facing);
            for (int stage = 0; stage < PustuleSacs.STAGES; stage++)
                parts.with(BlockModelGenerators.condition().term(BreachPustuleBlock.FACING, facing).term(BreachPustuleBlock.STAGE, stage)
                        .term(BreachPustuleBlock.PRIMED, false), anyOf(stages[stage]).with(turn));
            parts.with(BlockModelGenerators.condition().term(BreachPustuleBlock.FACING, facing).term(BreachPustuleBlock.PRIMED, true),
                    anyOf(primed).with(turn));

            // The vein under it lies against the side it stands on
            var lying = facing.getOpposite();
            for (int column = 0; column < SheetTiling.PERIOD; column++)
                for (int row = 0; row < SheetTiling.PERIOD; row++)
                {
                    var drawings = new ArrayList<Weighted<Variant>>();
                    for (int variant = 0; variant < SheetTiling.VEIN_WEIGHTS.length; variant++)
                        drawings.add(new Weighted<>(new Variant(Identifier.fromNamespaceAndPath(MODID,
                                "block/breach_vein_" + variant + "_" + lying.getSerializedName() + "_" + column + "_" + row)), SheetTiling.VEIN_WEIGHTS[variant]));
                    var pieces = SheetTiling.piecesShowing(lying, column, row);
                    var rest = pieces.subList(1, pieces.size()).toArray(Integer[]::new);
                    parts.with(BlockModelGenerators.condition().term(BreachPustuleBlock.FACING, facing).term(BreachPustuleBlock.PIECE, pieces.getFirst(), rest),
                            new MultiVariant(WeightedList.of(drawings)));
                }
        }
        generator.blockStateOutput.accept(parts);
    }

    private static MultiVariant anyOf(Identifier[] models)
    {
        var variants = new ArrayList<Weighted<Variant>>();
        for (var model : models)
            variants.add(new Weighted<>(new Variant(model), 1));
        return new MultiVariant(WeightedList.of(variants));
    }

    /**
     * Turns a model standing on a floor to stand out from a block the other way, as an amethyst cluster turns.
     */
    private static VariantMutator facingTurn(Direction facing)
    {
        return switch (facing)
        {
            case UP -> BlockModelGenerators.NOP;
            case DOWN -> BlockModelGenerators.X_ROT_180;
            case NORTH -> BlockModelGenerators.X_ROT_90;
            case SOUTH -> BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_180);
            case WEST -> BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_270);
            case EAST -> BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_90);
        };
    }

    /**
     * The sacs as cubes, every face showing the drawing of a sac face its size from the cluster's sheet.
     */
    private static JsonObject sacModel(java.util.List<PustuleSacs.Sac> sacs, Identifier texture)
    {
        var elements = new JsonArray();
        for (var sac : sacs)
        {
            var uv = new JsonArray();
            for (float value : PustuleSacs.uv(sac))
                uv.add(value);
            var faces = new JsonObject();
            for (var side : Direction.values())
            {
                var quad = new JsonObject();
                quad.add("uv", uv);
                quad.addProperty("texture", "#sac");
                if (side == Direction.DOWN && sac.y() == 0)
                    quad.addProperty("cullface", "down");
                faces.add(side.getSerializedName(), quad);
            }
            var element = new JsonObject();
            element.add("from", vector(sac.from()));
            element.add("to", vector(sac.to()));
            element.add("faces", faces);
            elements.add(element);
        }
        var textures = new JsonObject();
        textures.addProperty("particle", texture.toString());
        textures.addProperty("sac", texture.toString());
        var model = new JsonObject();
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /**
     * A full block showing its part of a sheet on every face, by its piece, in one of the sheet's drawings picked at random by weight.
     */
    private static void sheetCube(BlockModelGenerators generator, Block block, String name, int[] weights)
    {
        var models = new Identifier[SheetTiling.PIECES][weights.length];
        for (int piece = 0; piece < SheetTiling.PIECES; piece++)
            for (int variant = 0; variant < weights.length; variant++)
            {
                var model = Identifier.fromNamespaceAndPath(MODID, "block/" + name + "_" + variant + "_" + piece);
                var json = sheetCubeModel(piece, Identifier.fromNamespaceAndPath(MODID, "block/" + name + "_" + variant));
                generator.modelOutput.accept(model, () -> json);
                models[piece][variant] = model;
            }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(BreachFleshBlock.PIECE).generate(piece ->
        {
            var drawings = new ArrayList<Weighted<Variant>>();
            for (int variant = 0; variant < weights.length; variant++)
                drawings.add(new Weighted<>(new Variant(models[piece][variant]), weights[variant]));
            return new MultiVariant(WeightedList.of(drawings));
        })));
        generator.registerSimpleItemModel(block, models[0][0]);
    }

    private static JsonObject sheetCubeModel(int piece, Identifier texture)
    {
        float size = 16F / SheetTiling.PERIOD;
        var faces = new JsonObject();
        for (var side : Direction.values())
        {
            // A side looking one way shows what a vein lying against a block the other way would
            var slice = SheetTiling.slice(side.getOpposite(), piece);
            var uv = new JsonArray();
            uv.add(slice[0] * size);
            uv.add(slice[1] * size);
            uv.add((slice[0] + 1) * size);
            uv.add((slice[1] + 1) * size);
            var quad = new JsonObject();
            quad.add("uv", uv);
            quad.addProperty("texture", "#sheet");
            quad.addProperty("cullface", side.getSerializedName());
            faces.add(side.getSerializedName(), quad);
        }
        var element = new JsonObject();
        element.add("from", vector(new float[] { 0, 0, 0 }));
        element.add("to", vector(new float[] { 16, 16, 16 }));
        element.add("faces", faces);
        var elements = new JsonArray();
        elements.add(element);
        var textures = new JsonObject();
        textures.addProperty("particle", texture.toString());
        textures.addProperty("sheet", texture.toString());
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /**
     * One flat face a tenth of a pixel off the block it lies on, showing a quarter of the sheet each way on both its sides.
     */
    private static JsonObject veinModel(Direction face, int column, int row, Identifier texture)
    {
        float near = 0.1F, far = 15.9F;
        float[] from = { 0, 0, 0 }, to = { 16, 16, 16 };
        int axis = face.getAxis().ordinal();
        from[axis] = to[axis] = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? far : near;

        float size = 16F / SheetTiling.PERIOD;
        var uv = new JsonArray();
        uv.add(column * size);
        uv.add(row * size);
        uv.add((column + 1) * size);
        uv.add((row + 1) * size);
        var faces = new JsonObject();
        for (var side : new Direction[] { face, face.getOpposite() })
        {
            var quad = new JsonObject();
            quad.add("uv", uv);
            quad.addProperty("texture", "#veins");
            faces.add(side.getSerializedName(), quad);
        }
        var element = new JsonObject();
        element.add("from", vector(from));
        element.add("to", vector(to));
        element.add("faces", faces);
        var elements = new JsonArray();
        elements.add(element);

        var textures = new JsonObject();
        textures.addProperty("particle", texture.toString());
        textures.addProperty("veins", texture.toString());
        var model = new JsonObject();
        model.addProperty("ambientocclusion", false);
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonArray vector(float[] values)
    {
        var array = new JsonArray();
        for (float value : values)
            array.add(value);
        return array;
    }

    private static void weighted(BlockModelGenerators generator, Block block, String name, int... weights)
    {
        var variants = new ArrayList<Weighted<Variant>>();
        Identifier first = null;
        for (int index = 0; index < weights.length; index++)
        {
            var model = ModelTemplates.CUBE_ALL.createWithSuffix(block, "_" + index,
                    TextureMapping.cube(new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + name + "_" + index))), generator.modelOutput);
            if (first == null)
                first = model;
            variants.add(new Weighted<>(new Variant(model), weights[index]));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, new MultiVariant(WeightedList.of(variants))));
        generator.registerSimpleItemModel(block, first);
    }
}
