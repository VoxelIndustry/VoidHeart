package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.VoidHeart;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The box shown when aiming at a block fits its model: its bounds end where the model does, and seen square on from any side it covers what is drawn and
 * little else. Every state of every block is checked, but for those whose look isn't their block model alone, listed with the reason.
 */
public class BlockOutlineClientTest implements FabricClientGameTest
{
    /** How far the bounds may lie from the model's, in pixels, for trim an outline leaves out. */
    private static final float SLACK = 1.05F;
    /** The most of a block's face that may be drawn outside the outline, and that the outline may cover with nothing drawn, as between a grate's bars. */
    private static final float BARE  = 0.08F;
    private static final float EMPTY = 0.35F;

    private static final int SIZE  = 16;
    private static final int SEEDS = 4;

    /** Crossed sheets and growths, whose texture fills only part of the sheet it is drawn on, and beds of leaves or blisters that vary from one to the next. */
    private static final Set<String> GROWTHS = Set.of("asphodel", "breach_pustule", "crystal_spikes", "drift_algae", "geode_cluster", "giant_tube_worms", "hedge_cross", "lumen_coral",
            "pallid_coral", "perennial_cabbage", "resonant_crystal", "singing_crystal", "snare_root", "snare_tangle", "still_anemone", "still_kelp", "trellis", "violet_coral",
            "void_weed");
    /** Part of these is drawn by a renderer, or hidden by the blocks they are formed with. */
    private static final Set<String> DRAWN = Set.of("abyssal_pane", "armillary_base_side", "armillary_core", "armoury", "beholder", "blood_vat", "build_projector",
            "cell_socket", "censer", "contravoid_pylon", "contravoid_reactor_core", "drop_press", "experience_skull", "frame_press", "grafting_arms", "great_ravenous_storage",
            "gunlayer_rangefinder", "limelight", "meat_proxy", "nursery_kerb", "nursery_mouth", "nursery_rib", "quickening_kiln", "reverse_field_fold", "sarcophagus", "score_drum",
            "void_loom", "well_casing", "well_throat");
    /** Bars and rails, one slab to aim at as vanilla's iron bars and fences are, and flames and fluids. */
    private static final Set<String> SLABS = Set.of("atelier_railing", "gallery_fence", "palatine_fire", "portal_interior", "portcullis", "precentor_grille",
            "rubrum_construct_frame", "toxic_flood", "wound_fire");
    /** Something light or out of reach of the block hangs off them: a rag, a leaning lid, a prism over a beam's way, a chain, arms spread over other blocks. */
    private static final Set<String> TRAILING = Set.of("azurium_lantern", "azurium_pylon", "beam_focus", "breach_artery_drape", "chandelier", "marshal_lamp", "marrowed_organ_pipe",
            "organ_pipe", "pale_sarcophagus", "pale_urn", "sinewed_organ_pipe", "stoker_whistle", "survey_cairn", "survey_stake", "void_armor_base");
    /** Only ever an item. */
    private static final Set<String> ITEMS = Set.of("glebe_pot");

    private static final Pattern FAMILIES = Pattern.compile("glebe_(carpet|stalk|creeper|canopy|trunk|root)|(small|medium|large)_\\w+_bundle");

    private static final List<String> LOOKS = List.of("void_loom", "daedalus_orrery", "daedalus_desk", "daedalus_chandelier", "daedalus_console", "daedalus_remains",
            "daedalus_statue", "underway_bunk_bare", "underway_desk", "theatre_dressing_table", "daedalus_grate", "sarcophagus", "beholder", "ore_cart", "salt_chandelier", "cogitant",
            "medium_azurium_bundle[facing=up]", "alembic", "limelight", "deep_siphon");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            context.runOnClient(BlockOutlineClientTest::checkOutlines);

            for (var look : LOOKS)
            {
                server.runCommand("fill 1 -60 1 3 -57 3 air");
                server.runCommand("setblock 2 -60 2 minecraft:smooth_stone");
                server.runCommand("setblock 2 -59 2 voidheart:" + look);
                aimFrom(context, server, 3.9, -59.4, 0.7, 2.5, -58.7, 2.5, 8);
                context.takeScreenshot("outline-" + look.replaceAll("\\W.*", ""));
            }
        }
    }

    private static void checkOutlines(Minecraft minecraft)
    {
        var misfits = new ArrayList<String>();
        for (var block : BuiltInRegistries.BLOCK)
        {
            var id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(VoidHeart.MODID) || block instanceof WallBlock || isExcused(id.getPath()))
                continue;
            for (var state : block.getStateDefinition().getPossibleStates())
            {
                var misfit = misfit(minecraft, state);
                if (misfit == null)
                    continue;
                misfits.add(state + " " + misfit);
                break;
            }
        }
        expect(misfits.isEmpty(), misfits.size() + " blocks have an outline that doesn't fit their model:\n" + String.join("\n", misfits));
    }

    private static boolean isExcused(String name)
    {
        return GROWTHS.contains(name) || DRAWN.contains(name) || SLABS.contains(name) || TRAILING.contains(name) || ITEMS.contains(name) || FAMILIES.matcher(name).matches()
                || isPlaceGrowth(name);
    }

    /** The films a place grows on its walls, any face of a block at once. */
    private static boolean isPlaceGrowth(String name)
    {
        return BuiltInRegistries.BLOCK.getValue(id(name)) instanceof net.voxelindustry.voidheart.common.content.glebe.PlaceGrowthBlock;
    }

    /** What is wrong with a state's outline, or null if it fits or draws nothing. */
    private static String misfit(Minecraft minecraft, BlockState state)
    {
        if (state.getRenderShape() != RenderShape.MODEL)
            return null;
        var quads = quads(minecraft, state);
        if (quads.isEmpty())
            return null;
        var shape = state.getShape(minecraft.level, new BlockPos(0, 100, 0), CollisionContext.empty());
        if (shape.isEmpty())
            return "draws a model but has no outline";

        var bounds = shape.bounds();
        for (var axis : Direction.Axis.VALUES)
        {
            float low = SIZE;
            float high = 0;
            for (var quad : quads)
            {
                for (int vertex = 0; vertex < 4; vertex++)
                {
                    float at = Mth.clamp((float) axis.choose(quad.position(vertex).x(), quad.position(vertex).y(), quad.position(vertex).z()) * SIZE, 0, SIZE);
                    low = Math.min(low, at);
                    high = Math.max(high, at);
                }
            }
            double from = Mth.clamp(bounds.min(axis) * SIZE, 0, SIZE);
            double to = Mth.clamp(bounds.max(axis) * SIZE, 0, SIZE);
            if (Math.abs(from - low) > SLACK || Math.abs(to - high) > SLACK)
                return "spans " + from + " to " + to + " along " + axis + " but its model " + low + " to " + high;
        }

        var boxes = shape.toAabbs();
        for (var axis : Direction.Axis.VALUES)
        {
            var drawn = new boolean[SIZE * SIZE];
            for (var quad : quads)
                cover(drawn, quad, axis);
            int bare = 0;
            int empty = 0;
            for (int cell = 0; cell < drawn.length; cell++)
            {
                boolean outlined = isOutlined(boxes, axis, cell / SIZE + 0.5, cell % SIZE + 0.5);
                if (drawn[cell] && !outlined)
                    bare++;
                if (outlined && !drawn[cell])
                    empty++;
            }
            if (bare > BARE * drawn.length)
                return "leaves " + bare + " of 256 pixels drawn along " + axis + " outside its outline";
            if (empty > EMPTY * drawn.length)
                return "outlines " + empty + " of 256 pixels along " + axis + " with nothing drawn in them";
        }
        return null;
    }

    private static List<BakedQuad> quads(Minecraft minecraft, BlockState state)
    {
        var quads = new ArrayList<BakedQuad>();
        for (int seed = 0; seed < SEEDS; seed++)
        {
            var parts = new ArrayList<BlockStateModelPart>();
            minecraft.getModelManager().getBlockStateModelSet().get(state).collectParts(RandomSource.create(seed * 7919L), parts);
            for (var part : parts)
            {
                quads.addAll(part.getQuads(null));
                for (var direction : Direction.values())
                    quads.addAll(part.getQuads(direction));
            }
        }
        return quads;
    }

    private static boolean isOutlined(List<AABB> boxes, Direction.Axis along, double u, double v)
    {
        var across = along == Direction.Axis.X ? Direction.Axis.Y : Direction.Axis.X;
        var up = along == Direction.Axis.Z ? Direction.Axis.Y : Direction.Axis.Z;
        for (var box : boxes)
        {
            if (u >= box.min(across) * SIZE && u <= box.max(across) * SIZE && v >= box.min(up) * SIZE && v <= box.max(up) * SIZE)
                return true;
        }
        return false;
    }

    /** Marks the pixels a face covers seen along an axis. */
    private static void cover(boolean[] drawn, BakedQuad quad, Direction.Axis along)
    {
        double[] u = new double[4];
        double[] v = new double[4];
        for (int vertex = 0; vertex < 4; vertex++)
        {
            var at = quad.position(vertex);
            u[vertex] = (along == Direction.Axis.X ? at.y() : at.x()) * SIZE;
            v[vertex] = (along == Direction.Axis.Z ? at.y() : at.z()) * SIZE;
        }
        double area = (u[2] - u[0]) * (v[3] - v[1]) - (u[3] - u[1]) * (v[2] - v[0]);
        // Seen edge on
        if (Math.abs(area) < 0.02)
            return;
        for (int cell = 0; cell < drawn.length; cell++)
        {
            boolean inside = !drawn[cell];
            for (int vertex = 0; vertex < 4 && inside; vertex++)
            {
                int next = (vertex + 1) % 4;
                double side = (u[next] - u[vertex]) * (cell % SIZE + 0.5 - v[vertex]) - (v[next] - v[vertex]) * (cell / SIZE + 0.5 - u[vertex]);
                inside = side * Math.signum(area) >= -1.0E-3;
            }
            if (inside)
                drawn[cell] = true;
        }
    }
}
