package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.glebe.GlebePotLook;
import net.voxelindustry.voidheart.client.glebe.GlebeStageRender;
import net.voxelindustry.voidheart.client.glebe.GlebeTints;
import net.voxelindustry.voidheart.client.render.state.ShatterForgeRenderState;
import net.voxelindustry.voidheart.client.render.altar.AltarRiftRender;
import net.voxelindustry.voidheart.client.render.altar.RiftTimeline;
import net.voxelindustry.voidheart.client.render.conquest.TableStage;
import net.voxelindustry.voidheart.client.render.conquest.daylight.DaylightStage;
import net.voxelindustry.voidheart.client.render.conquest.factory.LineStage;
import net.voxelindustry.voidheart.client.render.conquest.muster.MusterStage;
import net.voxelindustry.voidheart.client.render.conquest.portal.GateStage;
import net.voxelindustry.voidheart.client.render.state.VoidAltarRenderState;
import net.voxelindustry.voidheart.client.render.rune.ComplexRender;
import net.voxelindustry.voidheart.client.render.overgrowth.MonstranceStageRender;
import net.voxelindustry.voidheart.client.render.star.StarStageRender;
import net.voxelindustry.voidheart.client.scene.ConquestCue;
import net.voxelindustry.voidheart.client.scene.Scene;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.client.scene.SceneView;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Consumer;

/**
 * A scene's stage: real block models and the forge's and altar's real effects, drawn to a texture without any world behind them.
 * <p>
 * Render types: settled blocks go through cutoutMovingBlock so they hide each other with depth, and only blocks arriving or ghosted are translucent.
 * Highlights use GLOW, whose additive overlaps cannot flicker. The stage is redrawn every frame: a face between two settled full blocks is never seen and is
 * left out, so a wide floor costs its top and its rim, a few thousand quads for the widest scene.
 */
public class ScenePictureRender extends PictureInPictureRenderer<ScenePictureRender.State>
{
    private static final int   FULL_BRIGHT    = 15728880;
    private static final int   GHOST_ALPHA    = 150;
    private static final int   GHOST_GLOW     = 60;
    private static final float DROP_HEIGHT    = 0.45F;
    private static final float HIGHLIGHT_LIFT = 0.012F;
    private static final float ITEM_SCALE     = 2.2F;
    private static final float BLOCK_SCALE    = 2.8F;
    // The texture's depth only reaches 1000 pixels either way, which a large screen's blocks could outgrow
    private static final float DEPTH_REACH    = 900;
    private static final float DEPTH_BLOCKS   = 22;
    // How far above what is under it an item still throws a shadow
    private static final float SHADOW_REACH   = 4;
    // A see-through cone leaves blocks this faint, starts this far before its point, and widens this much for each block nearer the viewer
    private static final float SEE_THROUGH_FADE  = 0.82F;
    private static final float SEE_THROUGH_AHEAD = 0.6F;
    private static final float SEE_THROUGH_SLOPE = 0.35F;

    private static final float SHADE_UP    = 1;
    private static final float SHADE_DOWN  = 0.5F;
    private static final float SHADE_Z     = 0.8F;
    private static final float SHADE_X     = 0.62F;

    /**
     * @param blockSize  how many screen units one block takes
     * @param worldTime  the time things that are only alive follow, such as the beam's twist
     * @param glowRgb    the color of highlights
     */
    public record State(Scene scene, SceneFrame frame, SceneView view, float blockSize, float worldTime, int glowRgb, int x0, int y0, int x1, int y1,
                        @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds) implements PictureInPictureRenderState
    {
        public State(Scene scene, SceneFrame frame, SceneView view, float blockSize, float worldTime, int glowRgb, int x0, int y0, int x1, int y1, @Nullable ScreenRectangle scissorArea)
        {
            this(scene, frame, view, blockSize, worldTime, glowRgb, x0, y0, x1, y1, scissorArea, PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea));
        }

        @Override
        public float scale()
        {
            return blockSize;
        }
    }

    private final Map<ItemStack, ItemStackRenderState> items = new HashMap<>();

    private final SceneActorsRender       actors    = new SceneActorsRender();
    private final SceneCreaturesRender    creatures = new SceneCreaturesRender();
    private final SceneCrystalsRender     crystals  = new SceneCrystalsRender();
    private final MonstranceStageRender   flowers   = new MonstranceStageRender();
    private final TableStage              tables    = new TableStage();
    private final GateStage               gates     = new GateStage();
    private final ShatterForgeRenderState beam   = new ShatterForgeRenderState();
    private final VoidAltarRenderState    altar  = new VoidAltarRenderState();
    private static final long             SCENE_RIFT_SEED = 31100L;

    @Override
    public Class<State> getRenderStateClass()
    {
        return State.class;
    }

    @Override
    protected String getTextureLabel()
    {
        return "voidheart scene";
    }

    @Override
    protected float getTranslateY(int height, int guiScale)
    {
        return height / 2F;
    }

    @Override
    protected void renderToTexture(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        var minecraft = Minecraft.getInstance();
        minecraft.gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D);

        // A wide view holds more blocks in depth too, at fewer pixels each
        float pixels = state.blockSize() * minecraft.getWindow().getGuiScale();
        poseStack.scale(1, 1, Math.min(1, DEPTH_REACH / (pixels * Math.max(DEPTH_BLOCKS, state.view().span() * 1.5F))));
        poseStack.mulPose(state.view().matrix());

        conquest(state, poseStack, collector);

        var floor = state.scene().floor().stream().map(place -> new SceneFrame.ShownBlock(place.pos(), place.state(), 1)).toList();
        var faded = faded(state, List.of(floor, state.frame().blocks()));
        var solid = new HashSet<BlockPos>();
        for (var block : floor)
        {
            if (block.state().isSolidRender() && !faded.containsKey(block.pos()))
                solid.add(block.pos());
        }
        for (var block : state.frame().blocks())
        {
            if (block.appear() >= 1 && block.state().isSolidRender() && !faded.containsKey(block.pos()))
                solid.add(block.pos());
        }

        // Fluids have no model, so they are drawn apart, knowing where the same fluid lies to show a pool's outside only
        var fluids = new HashMap<BlockPos, Fluid>();
        for (var blocks : List.of(floor, state.frame().blocks()))
        {
            for (var block : blocks)
            {
                if (block.appear() >= 1 && !block.state().getFluidState().isEmpty())
                    fluids.put(block.pos(), block.state().getFluidState().getType());
            }
        }

        submitBlocks(poseStack, collector, floor, solid, faded);
        submitBlocks(poseStack, collector, state.frame().blocks(), solid, faded);
        submitPots(poseStack, collector, state.frame().pots());
        SceneFluidRender.submit(poseStack, collector, floor, solid, fluids);
        SceneFluidRender.submit(poseStack, collector, state.frame().blocks(), solid, fluids);
        submitGhosts(poseStack, collector, state.frame().ghosts(), state.glowRgb());
        submitHighlights(poseStack, collector, state);
        SceneMarksRender.submit(poseStack, collector, state.frame(), state.view(), shadows(state, floor), state.glowRgb(), state.worldTime());
        submitItems(poseStack, collector, state);
        actors.submit(poseStack, collector, state.frame().actors(), toViewer(state.view()), state.worldTime());
        crystals.submit(poseStack, collector, state.frame(), toViewer(state.view()), state.worldTime());
        for (var nursery : state.frame().nurseries())
            StarStageRender.submit(poseStack, collector, nursery, toViewer(state.view()));
        flowers.submit(poseStack, collector, state.frame().flowers(), FULL_BRIGHT);
        GlebeStageRender.submit(poseStack, collector, state.frame(), List.of(floor, state.frame().blocks()), toViewer(state.view()), FULL_BRIGHT);
        creatures.submit(poseStack, collector, state.frame().creatures(), state.frame().keys(), toViewer(state.view()));
        ComplexRender.submitStaged(poseStack, collector, state.frame().complexes(), state.worldTime());
        SceneRunesRender.submit(poseStack, collector, state.frame(), state.view());
        for (var shown : state.frame().conquest())
            switch (shown.cue())
            {
                case ConquestCue.Line _ -> LineStage.submit(poseStack, collector, shown);
                case ConquestCue.Perch perch -> MusterStage.perch(poseStack, collector, shown, perch);
                case ConquestCue.Skull skull -> MusterStage.skull(poseStack, collector, shown, skull);
                case ConquestCue.Daylight _ -> DaylightStage.submit(poseStack, collector, shown);
                case ConquestCue.Table _, ConquestCue.Door _ ->
                {
                }
            }
        submitEffects(poseStack, collector, state);
        SceneParticlesRender.submit(poseStack, collector, state.frame().particles(), state.view(), state.glowRgb());
    }

    /** What is drawn straight onto the picture: what hides things first, since the blocks that follow are tested against its depth. */
    private void conquest(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        var table = shown(state, ConquestCue.Table.class);
        var door = shown(state, ConquestCue.Door.class);
        var toViewer = toViewer(state.view());
        var stage = poseStack.last().pose();
        tables.prepare(stage, toViewer, table);
        gates.prepare(stage, toViewer, door);
        if (table == null && door == null)
            return;
        pass("Scene conquest", pass ->
        {
            tables.under(pass);
            gates.under(pass);
        });
        if (table != null)
            tables.submit(poseStack, collector, toViewer, table);
        if (door != null)
            beyond(door, poseStack, collector, toViewer);
    }

    private void beyond(SceneFrame.ShownConquest door, PoseStack poseStack, SubmitNodeCollector collector, Vector3f toViewer)
    {
        gates.submit(poseStack, collector, toViewer, door);
        for (var body : ((ConquestCue.Door) door.cue()).beyond())
        {
            var shown = door.creature(body);
            var image = shown == null ? null : gates.image(shown.pos());
            if (image == null)
                continue;
            poseStack.pushPose();
            poseStack.mulPose(image);
            // Flattened as it is, its light would all come from the front
            poseStack.last().pose().normalize3x3(poseStack.last().normal());
            creatures.submit(poseStack, collector, List.of(shown.at(Vec3.ZERO)), List.of(), toViewer);
            poseStack.popPose();
        }
    }

    private static SceneFrame.@Nullable ShownConquest shown(State state, Class<? extends ConquestCue> kind)
    {
        return state.frame().conquest().stream().filter(shown -> kind.isInstance(shown.cue())).findFirst().orElse(null);
    }

    private void pass(String name, Consumer<RenderPass> draw)
    {
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> name, textureView, Optional.empty(), depthTextureView, OptionalDouble.empty()))
        {
            RenderSystem.bindDefaultUniforms(pass);
            draw.accept(pass);
        }
    }

    /** Once all else is drawn. */
    @Override
    protected void blitTexture(State state, GuiRenderState gui)
    {
        if (shown(state, ConquestCue.Table.class) != null)
            pass("Scene conquest over", tables::over);
        super.blitTexture(state, gui);
    }

    @Override
    public void close()
    {
        tables.close();
        gates.close();
        super.close();
    }

    /**
     * How far each settled block between the viewer and a see-through point has faded: those whose middle lies in the cone that opens from the point
     * towards the viewer, starting a little before the point so that the face it sits on stays.
     */
    static Map<BlockPos, Float> faded(State state, List<List<SceneFrame.ShownBlock>> stages)
    {
        var faded = new HashMap<BlockPos, Float>();
        if (state.frame().seeThroughs().isEmpty())
            return faded;
        var viewer = toViewer(state.view());
        for (var blocks : stages)
        {
            for (var block : blocks)
            {
                if (block.appear() < 1)
                    continue;
                float most = 0;
                for (var through : state.frame().seeThroughs())
                {
                    if (inCone(block.pos(), through.focus(), through.radius(), viewer))
                        most = Math.max(most, through.amount());
                }
                if (most > 0)
                    faded.merge(block.pos(), most, Math::max);
            }
        }
        return faded;
    }

    static boolean inCone(BlockPos pos, Vec3 focus, float radius, Vector3f viewer)
    {
        double rx = pos.getX() + 0.5 - focus.x;
        double ry = pos.getY() + 0.5 - focus.y;
        double rz = pos.getZ() + 0.5 - focus.z;
        double along = rx * viewer.x() + ry * viewer.y() + rz * viewer.z();
        if (along < SEE_THROUGH_AHEAD)
            return false;
        double px = rx - viewer.x() * along;
        double py = ry - viewer.y() * along;
        double pz = rz - viewer.z() * along;
        double width = radius + along * SEE_THROUGH_SLOPE;
        return px * px + py * py + pz * pz < width * width;
    }

    /**
     * The stage's depth runs negative towards the viewer.
     */
    static org.joml.Vector3f toViewer(SceneView view)
    {
        return new org.joml.Matrix4f(view.matrix()).invert().transformDirection(new org.joml.Vector3f(0, 0, -1)).normalize();
    }

    /**
     * Where each item's shadow falls: on the highest block under it, so that an item in the air can be told from one lying further back.
     */
    private static List<float[]> shadows(State state, List<SceneFrame.ShownBlock> floor)
    {
        if (state.frame().items().isEmpty())
            return List.of();

        var tops = new HashMap<Long, List<SceneFrame.ShownBlock>>();
        for (var blocks : List.of(floor, state.frame().blocks()))
        {
            for (var block : blocks)
                tops.computeIfAbsent(BlockPos.asLong(block.pos().getX(), 0, block.pos().getZ()), key -> new ArrayList<>()).add(block);
        }

        var shadows = new ArrayList<float[]>();
        for (var item : state.frame().items())
        {
            var under = tops.get(BlockPos.asLong((int) Math.floor(item.x()), 0, (int) Math.floor(item.z())));
            if (under == null)
                continue;

            double ground = Double.NEGATIVE_INFINITY;
            for (var block : under)
            {
                double top = block.pos().getY() + block.state().getShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO).max(Direction.Axis.Y);
                if (top <= item.y() + 0.01 && top > ground)
                    ground = top;
            }
            if (item.y() - ground <= SHADOW_REACH)
                shadows.add(new float[] { (float) item.x(), (float) ground, (float) item.z() });
        }
        return shadows;
    }

    static int shaded(Direction direction, int alpha)
    {
        float shade = switch (direction)
        {
            case UP -> SHADE_UP;
            case DOWN -> SHADE_DOWN;
            case NORTH, SOUTH -> SHADE_Z;
            case EAST, WEST -> SHADE_X;
        };
        return ARGB.color(alpha, (int) (255 * shade), (int) (255 * shade), (int) (255 * shade));
    }

    private static void putModel(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, BlockState state, QuadInstance instance, int alpha)
    {
        putModel(pose, buffer, state, instance, alpha, 0);
    }

    /**
     * @param hidden the sides, as a mask of direction ordinals, where a full block stands against this full block
     */
    private static void putModel(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, BlockState state, QuadInstance instance, int alpha, int hidden)
    {
        putModel(pose, buffer, state, instance, alpha, hidden, false);
    }

    /** @param wilted whether it is a potted plant gone brown */
    private static void putModel(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, BlockState state, QuadInstance instance, int alpha, int hidden,
                                 boolean wilted)
    {
        // What its own renderer draws has no model, and asking for one gives the missing model's checkered cube
        if (state.getRenderShape() != net.minecraft.world.level.block.RenderShape.MODEL)
            return;

        for (var quad : ForgePreviewRender.quadsOf(state))
        {
            if ((hidden & 1 << quad.direction().ordinal()) != 0)
                continue;
            instance.setColor(ARGB.multiply(shaded(quad.direction(), alpha), wilted && quad.materialInfo().isTinted() ? GlebeTints.wilted(quad.materialInfo().tintIndex()) : tint(state, quad)));
            buffer.putBakedQuad(pose, quad, instance);
        }
    }

    /** The colour a tinted face takes away from any biome, such as a spruce's evergreen leaves; white for the rest. */
    private static int tint(BlockState state, net.minecraft.client.resources.model.geometry.BakedQuad quad)
    {
        if (!quad.materialInfo().isTinted())
            return -1;
        var source = net.minecraft.client.Minecraft.getInstance().getBlockColors().getTintSource(state, quad.materialInfo().tintIndex());
        return source == null ? -1 : ARGB.opaque(source.color(state));
    }

    private static int hiddenSides(SceneFrame.ShownBlock block, Set<BlockPos> solid)
    {
        if (!solid.contains(block.pos()))
            return 0;

        int hidden = 0;
        for (var direction : Direction.values())
        {
            if (solid.contains(block.pos().relative(direction)))
                hidden |= 1 << direction.ordinal();
        }
        return hidden;
    }

    private static QuadInstance instance()
    {
        var instance = new QuadInstance();
        instance.setLightCoords(FULL_BRIGHT);
        instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        return instance;
    }

    /** Potted cuttings, each laid as its entity's renderer lays it. */
    private static void submitPots(PoseStack poseStack, SubmitNodeCollector collector, List<Scene.Pot> pots)
    {
        if (pots.isEmpty())
            return;
        var instance = instance();
        collector.submitCustomGeometry(poseStack, RenderTypes.cutoutMovingBlock(), (pose, buffer) ->
        {
            var local = new PoseStack();
            local.last().set(pose);
            for (var pot : pots)
            {
                var foot = GlebePotLook.foot(pot.pos(), pot.against());
                local.pushPose();
                local.translate(foot.x, foot.y, foot.z);
                GlebePotLook.lay(local, pot.against(), pot.plant(), pot.wilted(), GlebePotLook.turn(pot.pos()), 0, (laid, part) ->
                        putModel(laid.last(), buffer, GlebePotLook.block(part, pot.plant()), instance, 255, 0, pot.wilted()));
                local.popPose();
            }
        });
    }

    private static void submitBlocks(PoseStack poseStack, SubmitNodeCollector collector, List<SceneFrame.ShownBlock> blocks, Set<BlockPos> solid,
                                     Map<BlockPos, Float> faded)
    {
        var instance = instance();
        // Faded blocks hide the faces they share with each other, so a faded wall reads as one pane rather than a stack of glass cubes
        var fadedSolid = new HashSet<BlockPos>();
        for (var block : blocks)
        {
            if (faded.containsKey(block.pos()) && block.state().isSolidRender())
                fadedSolid.add(block.pos());
        }
        collector.submitCustomGeometry(poseStack, RenderTypes.cutoutMovingBlock(), (pose, buffer) ->
        {
            var local = new PoseStack();
            local.last().set(pose);
            for (var block : blocks)
            {
                if (block.appear() < 1 || faded.containsKey(block.pos()))
                    continue;
                local.pushPose();
                local.translate(block.pos().getX(), block.pos().getY(), block.pos().getZ());
                putModel(local.last(), buffer, block.state(), instance, 255, hiddenSides(block, solid));
                local.popPose();
            }
        });
        collector.submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) ->
        {
            var local = new PoseStack();
            local.last().set(pose);
            for (var block : blocks)
            {
                var fade = faded.get(block.pos());
                if (fade != null)
                {
                    local.pushPose();
                    local.translate(block.pos().getX(), block.pos().getY(), block.pos().getZ());
                    putModel(local.last(), buffer, block.state(), instance, (int) (255 * (1 - SEE_THROUGH_FADE * fade)), hiddenSides(block, fadedSolid));
                    local.popPose();
                    continue;
                }
                if (block.appear() >= 1)
                    continue;
                float eased = 1 - (1 - block.appear()) * (1 - block.appear()) * (1 - block.appear());
                local.pushPose();
                local.translate(block.pos().getX(), block.pos().getY() + DROP_HEIGHT * (1 - eased), block.pos().getZ());
                putModel(local.last(), buffer, block.state(), instance, (int) (255 * eased));
                local.popPose();
            }
        });
    }

    /**
     * Shrunk the way the forge's own preview shrinks full blocks, so that what the scene shows is what the player will see.
     * The world's light lifts those ghosts off the ground in play. Here a glow does, since dark stone would otherwise vanish against a dark floor.
     */
    private static void submitGhosts(PoseStack poseStack, SubmitNodeCollector collector, List<SceneFrame.ShownBlock> ghosts, int glowRgb)
    {
        if (ghosts.isEmpty())
            return;

        var instance = instance();
        collector.submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) ->
        {
            var local = new PoseStack();
            local.last().set(pose);
            for (var ghost : ghosts)
            {
                local.pushPose();
                local.translate(ghost.pos().getX(), ghost.pos().getY(), ghost.pos().getZ());
                if (ghost.state().isSolidRender())
                {
                    local.translate(0.25F, 0.25F, 0.25F);
                    local.scale(0.5F, 0.5F, 0.5F);
                }
                putModel(local.last(), buffer, ghost.state(), instance, (int) (GHOST_ALPHA * ghost.appear()));
                local.popPose();
            }
        });
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            for (var ghost : ghosts)
            {
                int color = ARGB.color((int) (GHOST_GLOW * ghost.appear()), glowRgb);
                float inflate = ghost.state().isSolidRender() ? -0.24F : 0.01F;
                for (var direction : Direction.values())
                {
                    for (var corner : GlowCube.faceCorners(direction, ghost.pos().getX(), ghost.pos().getY(), ghost.pos().getZ(), inflate))
                        buffer.addVertex(pose, corner[0], corner[1], corner[2]).setColor(color);
                }
            }
        });
    }

    private static void submitHighlights(PoseStack poseStack, SubmitNodeCollector collector, State state)
    {
        if (state.frame().highlights().isEmpty())
            return;

        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            for (var highlight : state.frame().highlights())
            {
                int color = ARGB.color((int) (90 * highlight.strength()), state.glowRgb());
                for (var direction : Direction.values())
                {
                    for (var corner : GlowCube.faceCorners(direction, highlight.pos().getX(), highlight.pos().getY(), highlight.pos().getZ(), HIGHLIGHT_LIFT))
                        buffer.addVertex(pose, corner[0], corner[1], corner[2]).setColor(color);
                }
            }
        });
    }

    private void submitItems(PoseStack poseStack, SubmitNodeCollector collector, State state)
    {
        var minecraft = Minecraft.getInstance();
        for (var item : state.frame().items())
        {
            var render = items.computeIfAbsent(item.stack(), stack ->
            {
                var created = new ItemStackRenderState();
                minecraft.getItemModelResolver().updateForTopItem(created, stack, ItemDisplayContext.GROUND, minecraft.level, null, 0);
                return created;
            });

            poseStack.pushPose();
            poseStack.translate(item.x(), item.y(), item.z());
            if (render.usesBlockLight())
            {
                // A block in the hand is a small block: it stands as it will once set down, where facing the viewer would flatten it to one of its sides
                poseStack.scale(BLOCK_SCALE, BLOCK_SCALE, BLOCK_SCALE);
            }
            else
            {
                // Facing the viewer whichever way the camera turned, since a flat item seen edge on teaches nothing
                poseStack.rotate(com.mojang.math.Axis.YP.rotationDegrees(-state.view().yaw()));
                poseStack.rotate(com.mojang.math.Axis.XP.rotationDegrees(state.view().pitch()));
                poseStack.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
            }
            render.submit(poseStack, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }

    private void submitEffects(PoseStack poseStack, SubmitNodeCollector collector, State state)
    {
        var frame = state.frame();
        var scene = state.scene();

        if (scene.beam() != null && frame.beam() > 0)
        {
            beam.worldTime = state.worldTime();
            VoidBeamRender.extractScene(scene.beam().view(), scene.beam().view().collectors(), scene.beam().segments(), frame.forming(), frame.beam(), beam);
            VoidBeamRender.submit(beam, poseStack, collector);
        }

        if (frame.warm() > 0 || frame.cool() > 0)
        {
            // A scene's rite never swallows or closes on a finished craft, so its rift only opens, breathes and closes
            var pose = RiftTimeline.pose(frame.warm(), frame.cool(), frame.cool() == 0, state.worldTime(), -1, -1);
            AltarRiftRender.extractRift(altar, pose, SCENE_RIFT_SEED, state.worldTime(),
                    AltarRiftRender.RIFT_COLOR);
            var facing = Axis.YP.rotationDegrees(-state.view().yaw()).mul(Axis.XP.rotationDegrees(state.view().pitch()));
            AltarRiftRender.submitRift(altar, poseStack, collector, facing);
        }

        var rings = frame.rings();
        if (rings != null && scene.rings() != null)
        {
            var core = scene.rings().core();
            // The viewer looks along the stage's +Z, so the camera lies back along -Z once the view's turn is undone
            var look = new org.joml.Matrix4f(state.view().matrix()).invert().transformDirection(new Vector3f(0, 0, -1));
            poseStack.pushPose();
            poseStack.translate(core.getX(), core.getY(), core.getZ());
            ArmillaryRender.submitRings(poseStack, collector, rings.formation(), rings.angles(), rings.falter(), rings.warmth(), state.worldTime(), FULL_BRIGHT,
                    rings.portal(), scene.rings().portal(), new Vec3(look.x, look.y, look.z));
            poseStack.popPose();
        }
    }
}
