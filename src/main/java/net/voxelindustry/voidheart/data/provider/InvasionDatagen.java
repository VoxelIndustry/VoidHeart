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
import net.voxelindustry.voidheart.common.invasion.ArterySide;
import net.voxelindustry.voidheart.common.invasion.BreachArteryBlock;
import net.voxelindustry.voidheart.common.invasion.BreachArteryDrapeBlock;
import net.voxelindustry.voidheart.common.invasion.BreachCapillaryBlock;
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
        // A worm's belly lining looks as its gristle does, only nothing breaks it
        weighted(generator, net.voxelindustry.voidheart.common.invasion.worm.WormContent.BELLY_LINING, "breach_gristle", 3, 3, 2);
        weighted(generator, InvasionContent.BREACH_MEMBRANE, "breach_membrane", 2, 2, 1);
        weighted(generator, InvasionContent.RIB_SINEW, "rib_sinew", 2, 2, 1);
        weighted(generator, InvasionContent.RIB_BONE, "rib_bone", 2, 2);
        // Keep the weights matching .claude/tools/harvested_ground.lua
        weighted(generator, InvasionContent.HARVESTED_GROUND, "harvested_ground", 3, 3, 2, 1);
        // Keep the weights matching .claude/tools/keep_textures.lua; the first of each is plain voidstone, so stairs and walls of it sit beside them
        weighted(generator, InvasionContent.KEEP_MASONRY, "keep/masonry", 10, 8, 4, 3, 3, 2, 1);
        weighted(generator, InvasionContent.KEEP_PAVING, "keep/paving", 10, 7, 4, 3, 2, 1);
        generator.createRotatedPillarWithHorizontalVariant(InvasionContent.BREACH_TENTACLE, TexturedModel.COLUMN, TexturedModel.COLUMN_HORIZONTAL);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(InvasionContent.BREACH_ACID,
                plainVariant(Identifier.fromNamespaceAndPath(MODID, "block/breach_acid"))));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(InvasionContent.BREACH_CORE,
                plainVariant(Identifier.fromNamespaceAndPath(MODID, "block/breach_core"))));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(InvasionContent.KEEP_TEAR,
                plainVariant(Identifier.fromNamespaceAndPath(MODID, "block/keep_tear"))));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(InvasionContent.STEM_CUT,
                plainVariant(Identifier.fromNamespaceAndPath(MODID, "block/stem_cut"))));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(InvasionContent.OUTPOST_BEACON,
                plainVariant(Identifier.fromNamespaceAndPath(MODID, "block/outpost_beacon"))));
        veins(generator);
        pustules(generator);
        arteries(generator);
        capillaries(generator);
        severedTissue(generator);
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
        loot.dropSelf(InvasionContent.HARVESTED_GROUND);
        loot.dropSelf(InvasionContent.KEEP_MASONRY);
        loot.dropSelf(InvasionContent.KEEP_PAVING);
        loot.add(InvasionContent.BREACH_VEIN, loot.createMultifaceBlockDrops(InvasionContent.BREACH_VEIN, loot.hasShears()));
        // A cut cord is spilled, not gathered
        loot.add(InvasionContent.BREACH_ARTERY, BlockLootSubProvider.noDrop());
        loot.add(InvasionContent.BREACH_ARTERY_DRAPE, BlockLootSubProvider.noDrop());
        loot.add(InvasionContent.BREACH_CAPILLARY, BlockLootSubProvider.noDrop());
        // Its tissue drops by hand, rotted through and cut with a hoe (SeveredTissueBlock.playerDestroy)
        loot.add(InvasionContent.SEVERED_TISSUE, BlockLootSubProvider.noDrop());
    }

    /**
     * An artery: a knot in the middle of its block and an arm out to each of the two sides it joins, the one its mass comes from and the one it flows
     * to, a face or a corner. The texture holds the cord's top running north and south over its upper rows and its flank along its lowest five, so each
     * arm turned to its side shows the cord running its way. An arm to a corner is the arm to the north made as long as the way to a corner and turned
     * an eighth round to the north east, then a quarter at a time. No two pieces share a top: each arm starts where the knot ends, the knot swells a
     * sixteenth over them, and a corner arm, which can't meet the square knot edge to edge, starts inside it under its swell. An arm whose next length
     * lies higher climbs the face of the step on to the ledge, as each drape hanging down a taller one does.
     */
    private static void arteries(BlockModelGenerators generator)
    {
        var texture = Identifier.fromNamespaceAndPath(MODID, "block/breach_artery");
        var knot = Identifier.fromNamespaceAndPath(MODID, "block/breach_artery_knot");
        var arm = Identifier.fromNamespaceAndPath(MODID, "block/breach_artery_arm");
        var slant = Identifier.fromNamespaceAndPath(MODID, "block/breach_artery_slant");
        var climb = Identifier.fromNamespaceAndPath(MODID, "block/breach_artery_climb");
        var climbSlant = Identifier.fromNamespaceAndPath(MODID, "block/breach_artery_climb_slant");
        int height = BreachArteryBlock.HEIGHT, half = BreachArteryBlock.HALF, knotHalf = half + 1;
        float corner = (float) (8 * Math.sqrt(2));
        // Where a corner arm starts from the middle: far enough out that two at a right angle never cross, near enough to stay under the knot's swell
        float slantStart = 3.5F;
        generator.modelOutput.accept(knot, () -> cordModel(texture, new float[] { 8 - knotHalf, 0, 8 - knotHalf },
                new float[] { 8 + knotHalf, BreachArteryBlock.KNOT_HEIGHT, 8 + knotHalf }, 0));
        generator.modelOutput.accept(arm, () -> cordModel(texture, new float[] { 8 - half, 0, 0 }, new float[] { 8 + half, height, 8 - knotHalf }, 0));
        generator.modelOutput.accept(slant, () -> cordModel(texture, new float[] { 8 - half, 0, 8 - corner }, new float[] { 8 + half, height, 8 - slantStart },
                SLANT_ANGLE));
        // From the arm's top against the face to as far over the block above, where the next climb or the ledge's cord takes on
        generator.modelOutput.accept(climb, () -> climbModel(texture, new float[] { 8 - half, height, 0 }, new float[] { 8 + half, 16 + height, height }, 0));
        generator.modelOutput.accept(climbSlant, () -> climbModel(texture, new float[] { 8 - half, height, 8 - corner },
                new float[] { 8 + half, 16 + height, 8 - corner + height }, SLANT_ANGLE));

        var parts = MultiPartGenerator.multiPart(InvasionContent.BREACH_ARTERY).with(plainVariant(knot));
        var drapes = MultiPartGenerator.multiPart(InvasionContent.BREACH_ARTERY_DRAPE);
        for (var side : ArterySide.values())
        {
            var turned = turned(plainVariant(side.isCorner() ? slant : arm), side);
            var climbing = turned(plainVariant(side.isCorner() ? climbSlant : climb), side);
            parts.with(BlockModelGenerators.condition().term(BreachArteryBlock.FLOW, side), turned);
            parts.with(BlockModelGenerators.condition().term(BreachArteryBlock.FROM, side), turned);
            parts.with(BlockModelGenerators.condition().term(BreachArteryBlock.FLOW, side).term(BreachArteryBlock.CLIMBS_FLOW, true), climbing);
            parts.with(BlockModelGenerators.condition().term(BreachArteryBlock.FROM, side).term(BreachArteryBlock.CLIMBS_FROM, true), climbing);
            drapes.with(BlockModelGenerators.condition().term(BreachArteryDrapeBlock.SIDES.get(side), true), climbing);
        }
        generator.blockStateOutput.accept(parts);
        generator.blockStateOutput.accept(drapes);
    }

    private static MultiVariant turned(MultiVariant variant, ArterySide side)
    {
        return switch (side.quarterTurns())
        {
            case 1 -> variant.with(BlockModelGenerators.Y_ROT_90);
            case 2 -> variant.with(BlockModelGenerators.Y_ROT_180);
            case 3 -> variant.with(BlockModelGenerators.Y_ROT_270);
            default -> variant;
        };
    }

    /**
     * A length of cord standing up against the north face: its front, facing into the block, shows the cord's top running up it, its flanks the cord's
     * flank turned upright and its top the flank's end. Its bottom lies on the cord below and isn't drawn. Its back is drawn: a face one's rises over the
     * ledge's edge, and a corner one only meets the step at its edge and stands out past the block's corner into open air.
     */
    private static JsonObject climbModel(Identifier texture, float[] from, float[] to, float angle)
    {
        var faces = new JsonObject();
        faces.add("south", face(new float[] { from[0], 0, to[0], 11 }, 0));
        faces.add("north", face(new float[] { from[0], 0, to[0], 11 }, 0));
        faces.add("east", face(new float[] { 0, 11, 16, 16 }, 90));
        faces.add("west", face(new float[] { 0, 11, 16, 16 }, 90));
        faces.add("up", face(new float[] { from[0], 11, to[0], 16 }, 0));
        var element = new JsonObject();
        element.add("from", vector(from));
        element.add("to", vector(to));
        element.add("faces", faces);
        if (angle != 0)
        {
            var rotation = new JsonObject();
            rotation.add("origin", vector(new float[] { 8, 0, 8 }));
            rotation.addProperty("axis", "y");
            rotation.addProperty("angle", angle);
            element.add("rotation", rotation);
        }
        var elements = new JsonArray();
        elements.add(element);
        var textures = new JsonObject();
        textures.addProperty("particle", texture.toString());
        textures.addProperty("cord", texture.toString());
        var model = new JsonObject();
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonObject face(float[] uv, int rotation)
    {
        var quad = new JsonObject();
        quad.add("uv", vector(uv));
        quad.addProperty("texture", "#cord");
        if (rotation != 0)
            quad.addProperty("rotation", rotation);
        return quad;
    }

    /**
     * A capillary tower's length: a stalk of the breach's tentacle flesh a little over a third of a block thick, or the bulb swelling at its top.
     */
    private static void capillaries(BlockModelGenerators generator)
    {
        var side = Identifier.fromNamespaceAndPath(MODID, "block/breach_tentacle_side");
        var end = Identifier.fromNamespaceAndPath(MODID, "block/breach_tentacle_top");
        var stalk = Identifier.fromNamespaceAndPath(MODID, "block/breach_capillary");
        var bulb = Identifier.fromNamespaceAndPath(MODID, "block/breach_capillary_bulb");
        generator.modelOutput.accept(stalk, () -> boxModel(side, end, new float[] { 5, 0, 5 }, new float[] { 11, 16, 11 }));
        generator.modelOutput.accept(bulb, () -> boxModel(side, end, new float[] { 3, 0, 3 }, new float[] { 13, 12, 13 }));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(InvasionContent.BREACH_CAPILLARY).with(PropertyDispatch.initial(BreachCapillaryBlock.BULB)
                .select(false, plainVariant(stalk))
                .select(true, plainVariant(bulb))));
    }

    /**
     * A severed tentacle's lump at each stage of its rot, drawn by {@code .claude/tools/severed_tissue.lua}. The item shows it fresh.
     */
    private static void severedTissue(BlockModelGenerators generator)
    {
        var dispatch = PropertyDispatch.initial(net.voxelindustry.voidheart.common.invasion.SeveredTissueBlock.ROT);
        for (int rot = 0; rot <= net.voxelindustry.voidheart.common.invasion.SeveredTissueBlock.ROTTED; rot++)
        {
            var texture = Identifier.fromNamespaceAndPath(MODID, "block/severed_tissue_" + rot);
            var model = ModelTemplates.CUBE_ALL.createWithSuffix(InvasionContent.SEVERED_TISSUE, "_" + rot, TextureMapping.cube(new Material(texture)),
                    generator.modelOutput);
            dispatch.select(rot, plainVariant(model));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(InvasionContent.SEVERED_TISSUE).with(dispatch));
        generator.registerSimpleItemModel(InvasionContent.SEVERED_TISSUE, ModelLocationUtils.getModelLocation(InvasionContent.SEVERED_TISSUE, "_0"));
    }

    /**
     * One box, its sides from one texture and its ends from another, each face showing the part of its texture it covers.
     */
    private static JsonObject boxModel(Identifier side, Identifier end, float[] from, float[] to)
    {
        var faces = new JsonObject();
        for (var face : Direction.values())
        {
            float[] uv = switch (face)
            {
                case UP, DOWN -> new float[] { from[0], from[2], to[0], to[2] };
                case NORTH, SOUTH -> new float[] { from[0], 16 - to[1], to[0], 16 - from[1] };
                default -> new float[] { from[2], 16 - to[1], to[2], 16 - from[1] };
            };
            var quad = new JsonObject();
            quad.add("uv", vector(uv));
            quad.addProperty("texture", face.getAxis() == Direction.Axis.Y ? "#end" : "#side");
            faces.add(face.getSerializedName(), quad);
        }
        var element = new JsonObject();
        element.add("from", vector(from));
        element.add("to", vector(to));
        element.add("faces", faces);
        var elements = new JsonArray();
        elements.add(element);
        var textures = new JsonObject();
        textures.addProperty("particle", side.toString());
        textures.addProperty("side", side.toString());
        textures.addProperty("end", end.toString());
        var model = new JsonObject();
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    // The turn about the block's middle that takes an arm pointing north to the north east
    private static final float SLANT_ANGLE = -45;

    /**
     * A box of cord: its top from the texture's upper rows, where the cord runs north and south, its flanks and ends from its lowest five rows; turned
     * about the block's middle by an angle, if one is given.
     */
    private static JsonObject cordModel(Identifier texture, float[] from, float[] to, float angle)
    {
        var faces = new JsonObject();
        for (var side : Direction.values())
        {
            float[] uv = switch (side)
            {
                case UP, DOWN -> new float[] { from[0], Math.max(0, from[2]) * 11 / 16F, to[0], to[2] * 11 / 16F };
                case NORTH, SOUTH -> new float[] { from[0], 16 - to[1], to[0], 16 - from[1] };
                default -> new float[] { Math.max(0, from[2]), 16 - to[1], to[2], 16 - from[1] };
            };
            // Its bottom lies on the ground and never shows
            if (side == Direction.DOWN)
                continue;
            var quad = new JsonObject();
            quad.add("uv", vector(uv));
            quad.addProperty("texture", "#cord");
            faces.add(side.getSerializedName(), quad);
        }
        var element = new JsonObject();
        element.add("from", vector(from));
        element.add("to", vector(to));
        element.add("faces", faces);
        if (angle != 0)
        {
            var rotation = new JsonObject();
            rotation.add("origin", vector(new float[] { 8, 0, 8 }));
            rotation.addProperty("axis", "y");
            rotation.addProperty("angle", angle);
            element.add("rotation", rotation);
        }
        var elements = new JsonArray();
        elements.add(element);
        var textures = new JsonObject();
        textures.addProperty("particle", texture.toString());
        textures.addProperty("cord", texture.toString());
        var model = new JsonObject();
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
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
