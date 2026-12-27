package net.voxelindustry.voidheart.client.render.stainedglass;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlass;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassBlock;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassTile;
import net.voxelindustry.voidheart.common.content.stainedglass.WindowLight;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The patch of colour the sun throws through a stained glass window onto whatever the window's light meets: its picture, as sharp as the glass, laid on the tops of blocks
 * and on their sides facing the window. Drawn through {@link VoidHeartRenderTypes#radiant}, which adds to what is lit and writes no depth, so its pieces draw
 * in any order, each a hair off its block so it never fights it. What the light meets is looked for only now and then; each frame lays the picture over what
 * was found, so it moves with the sun. Worst case, the largest window low in the sun: about 300 quads, half of
 * them for the softer picture shown from afar, and nothing at all by night or underground.
 */
public class StainedGlassLightRender implements BlockEntityRenderer<StainedGlassTile, StainedGlassLightRender.State>
{
    /** How much of the glass's colour the light adds. */
    private static final float BRIGHTNESS = 0.7F;
    /** What is left of it in a room as bright as the outdoors, which drowns it. */
    private static final float IN_OPEN = 0.55F;
    /** What rain leaves of it. */
    private static final float IN_RAIN = 0.1F;
    /** How far in from the window it reaches, in blocks, and from where on it fades. */
    private static final double REACH = 14, FADES_FROM = 5;
    /** The least sky light behind the window for the sun to be on it. */
    private static final double OUTDOORS = 10;
    /** Off the lit block, so the two never z-fight. */
    private static final double LIFT = 0.012;
    private static final int LOOK_EVERY = 40;
    private static final int VIEW_DISTANCE = 64;
    /** How far in from a face's corners the places are that say whether light reaches it. */
    private static final double SAMPLE_INSET = 0.2;

    /** From how far off, in blocks, the picture begins to give way to a softer one, whose lead lines don't shimmer, and is all gone. */
    private static final double SHARP_WITHIN = 18, SOFT_FROM = 34;

    private static final Map<StainedGlass, Identifier> TEXTURES = new EnumMap<>(StainedGlass.class);
    private static final Map<StainedGlass, Identifier> FAR_TEXTURES = new EnumMap<>(StainedGlass.class);

    static
    {
        for (var glass : StainedGlass.ALL)
        {
            TEXTURES.put(glass, Identifier.fromNamespaceAndPath(MODID, "textures/misc/stained_glass/" + glass.id() + ".png"));
            FAR_TEXTURES.put(glass, Identifier.fromNamespaceAndPath(MODID, "textures/misc/stained_glass/" + glass.id() + "_far.png"));
        }
    }

    /** A face the light meets, its corners in the window's frame, the way it faces and how much of it the light reaches. */
    private record Face(double[][] corners, Vec3 normal, float reached)
    {
    }

    /** What a window's light was last seen to meet. */
    private static final class Seen
    {
        private long       next = Long.MIN_VALUE;
        private int        inward;
        private float      strength;
        private List<Face> faces = List.of();
    }

    public static class State extends BlockEntityRenderState
    {
        /** Null while no light comes through. */
        private WindowLight.@Nullable Beam beam;
        private StainedGlass               glass;
        private Direction                  facing;
        private float                      strength;
        private List<Face>                 faces = List.of();
        /** From the window's first block. */
        private Vec3                       camera = Vec3.ZERO;
    }

    private final Map<StainedGlassTile, Seen> seen = new WeakHashMap<>();

    public StainedGlassLightRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(StainedGlassTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.beam = null;
        if (!(tile.getLevel() instanceof ClientLevel level) || !(tile.getBlockState().getBlock() instanceof StainedGlassBlock block)
            || !level.dimensionType().hasSkyLight() || level.dimensionType().hasFixedTime())
            return;
        double sun = level.environmentAttributes().getValue(EnvironmentAttributes.SUN_ANGLE, tile.getBlockPos()) * Mth.DEG_TO_RAD;
        if (Math.cos(sun) <= 0)
            return;
        var facing = tile.getBlockState().getValue(StainedGlassBlock.FACING);
        var kept = seen.computeIfAbsent(tile, key -> new Seen());
        long now = level.getGameTime();
        if (now >= kept.next || now < kept.next - 2 * LOOK_EVERY)
        {
            // Windows set side by side take turns to look
            kept.next = now + LOOK_EVERY + Math.floorMod(tile.getBlockPos().hashCode(), LOOK_EVERY / 4);
            look(level, tile.getBlockPos(), block.glass(), facing, sun, kept);
        }
        if (kept.faces.isEmpty())
            return;
        state.beam = WindowLight.beam(sun, facing.get2DDataValue() + 2 & 3, kept.inward);
        state.glass = block.glass();
        state.facing = facing;
        state.strength = kept.strength * Mth.lerp(level.getRainLevel(partialTicks), 1, IN_RAIN);
        state.faces = kept.faces;
        state.camera = cameraPosition.subtract(Vec3.atLowerCornerOf(tile.getBlockPos()));
    }

    private static void look(ClientLevel level, BlockPos corner, StainedGlass glass, Direction facing, double sun, Seen kept)
    {
        kept.faces = List.of();
        double before = skyLight(level, corner, glass, facing, 1), behind = skyLight(level, corner, glass, facing, -1);
        int darker = before <= behind ? 1 : -1;
        WindowLight.Beam beam = null;
        for (int inward : new int[] { darker, -darker })
        {
            if ((inward == 1 ? behind : before) < OUTDOORS)
                continue;
            beam = WindowLight.beam(sun, facing.get2DDataValue() + 2 & 3, inward);
            if (beam != null)
                break;
        }
        if (beam == null)
            return;
        kept.inward = beam.inward();
        kept.strength = BRIGHTNESS * (float) Mth.lerp((beam.inward() == 1 ? before : behind) / 15, 1, IN_OPEN);
        kept.faces = faces(level, corner, glass, facing, beam);
    }

    /** The mean sky light a block before the window, or behind it. */
    private static double skyLight(ClientLevel level, BlockPos corner, StainedGlass glass, Direction facing, int side)
    {
        var right = StainedGlassBlock.right(facing);
        int light = 0;
        for (int tile = 0; tile < glass.tiles(); tile++)
            light += level.getBrightness(LightLayer.SKY, corner.relative(facing, side).relative(right, glass.column(tile)).above(glass.row(tile)));
        return light / (double) glass.tiles();
    }

    private static List<Face> faces(ClientLevel level, BlockPos corner, StainedGlass glass, Direction facing, WindowLight.Beam beam)
    {
        var faces = new ArrayList<Face>();
        var right = StainedGlassBlock.right(facing);
        int inward = beam.inward();
        for (int out = 1; out <= REACH; out++)
        {
            // Blocks the picture falls anywhere on, which slants aside and down with every block it goes in
            int left = Mth.floor(Math.min(beam.drift() * (out - 0.5), beam.drift() * (out + 0.5)));
            int rightmost = Mth.ceil(glass.width() + Math.max(beam.drift() * (out - 0.5), beam.drift() * (out + 0.5)));
            int low = Mth.floor(-beam.fall() * (out + 0.5)) - 1, high = Mth.ceil(glass.height() - beam.fall() * (out - 0.5));
            for (int up = low; up < high; up++)
            {
                for (int across = left; across < rightmost; across++)
                {
                    var pos = corner.relative(facing, out * inward).relative(right, across).above(up);
                    var block = level.getBlockState(pos);
                    if (block.getCollisionShape(level, pos).isEmpty())
                        continue;
                    // As it looks rather than as it stops one, since a fence or a wall stops one half a block over its top
                    for (var box : block.getShape(level, pos).toAabbs())
                    {
                        // The box in the window's frame: how far it runs across, and how near it comes to the window
                        double a0 = along(right, box.minX, box.minZ, box.maxX, box.maxZ, false), a1 = along(right, box.minX, box.minZ, box.maxX, box.maxZ, true);
                        var in = inward == 1 ? facing : facing.getOpposite();
                        double o0 = out - 0.5 + along(in, box.minX, box.minZ, box.maxX, box.maxZ, false);
                        double o1 = out - 0.5 + along(in, box.minX, box.minZ, box.maxX, box.maxZ, true);
                        double top = up + box.maxY + LIFT, near = o0 - LIFT;
                        if (box.maxY < 1 || !level.getBlockState(pos.above()).isSolidRender())
                            add(faces, level, corner, facing, glass, beam, new Vec3(0, 1, 0), new double[][] {
                                    { across + a0, top, o0 }, { across + a1, top, o0 }, { across + a1, top, o1 }, { across + a0, top, o1 } });
                        if (o0 > out - 0.5 || !level.getBlockState(pos.relative(in.getOpposite())).isSolidRender())
                            add(faces, level, corner, facing, glass, beam, in.getOpposite().getUnitVec3(), new double[][] {
                                    { across + a0, up + box.minY, near }, { across + a1, up + box.minY, near }, { across + a1, up + box.maxY, near }, { across + a0, up + box.maxY, near } });
                    }
                }
            }
        }
        return faces;
    }

    /** Where a box within its block begins or ends along a horizontal way. */
    private static double along(Direction way, double x0, double z0, double x1, double z1, boolean end)
    {
        double from = way.getAxis() == Direction.Axis.X ? x0 : z0, to = way.getAxis() == Direction.Axis.X ? x1 : z1;
        if (way.getAxisDirection() == Direction.AxisDirection.POSITIVE)
            return end ? to : from;
        return end ? 1 - from : 1 - to;
    }

    private static void add(List<Face> faces, ClientLevel level, BlockPos corner, Direction facing, StainedGlass glass, WindowLight.Beam beam, Vec3 normal, double[][] corners)
    {
        if (WindowLight.lit(beam, glass, corners).isEmpty())
            return;
        int reached = 0, asked = 0;
        for (int i = 0; i < corners.length; i++)
        {
            double[] near = corners[i], far = corners[(i + 2) % corners.length];
            double across = Mth.lerp(SAMPLE_INSET, near[0], far[0]), up = Mth.lerp(SAMPLE_INSET, near[1], far[1]), out = Mth.lerp(SAMPLE_INSET, near[2], far[2]);
            double fromAcross = beam.sourceAcross(across, out), fromUp = beam.sourceUp(up, out);
            if (fromAcross < 0 || fromAcross > glass.width() || fromUp < 0 || fromUp > glass.height())
                continue;
            asked++;
            // From just clear of the pane, whose own shape would stop it
            double start = Math.min(0.2, out * 0.5);
            var from = world(corner, facing, beam.inward(), fromAcross + beam.drift() * start, fromUp - beam.fall() * start, start);
            var to = world(corner, facing, beam.inward(), across, up, out);
            if (level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS)
                reached++;
        }
        // A face the light only clips a corner of has no place asked after, and takes it as it comes
        float share = asked == 0 ? 0.5F : reached / (float) asked;
        if (share > 0)
            faces.add(new Face(corners, normal, share));
    }

    /** A place in the window's frame, in the world; {@code out} is taken into the lit room, on whichever side of the window it lies. */
    private static Vec3 world(BlockPos corner, Direction facing, int inward, double across, double up, double out)
    {
        var local = local(facing, inward, across, up, out);
        return new Vec3(corner.getX() + local.x, corner.getY() + local.y, corner.getZ() + local.z);
    }

    /** A place in the window's frame, from the lowest corner of the window's first block. */
    private static Vec3 local(Direction facing, int inward, double across, double up, double out)
    {
        var right = StainedGlassBlock.right(facing);
        return new Vec3(0.5 + right.getStepX() * (across - 0.5) + facing.getStepX() * inward * out, up,
                0.5 + right.getStepZ() * (across - 0.5) + facing.getStepZ() * inward * out);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        var beam = state.beam;
        if (beam == null || state.strength * beam.strength() <= 0.01)
            return;
        float strength = (float) (state.strength * beam.strength());
        lay(poseStack, collector, state, beam, strength, false);
        lay(poseStack, collector, state, beam, strength, true);
    }

    private static void lay(PoseStack poseStack, SubmitNodeCollector collector, State state, WindowLight.Beam beam, float strength, boolean far)
    {
        // Kept for the frame's end, by when the state may show another moment
        var glass = state.glass;
        var facing = state.facing;
        var faces = state.faces;
        var camera = state.camera;
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.radiant((far ? FAR_TEXTURES : TEXTURES).get(glass)), (pose, buffer) ->
        {
            for (var face : faces)
            {
                var lit = WindowLight.lit(beam, glass, face.corners());
                if (lit.isEmpty())
                    continue;
                // One share for the whole face, which is at most a block wide
                double distance = local(facing, beam.inward(), face.corners()[0][0], face.corners()[0][1], face.corners()[0][2]).distanceTo(camera);
                float soft = (float) Math.clamp((distance - SHARP_WITHIN) / (SOFT_FROM - SHARP_WITHIN), 0, 1);
                float share = strength * face.reached() * (far ? soft : 1 - soft);
                if (share <= 0)
                    continue;
                for (int i = 1; i + 1 < lit.size(); i += 2)
                {
                    vertex(pose, buffer, glass, facing, beam.inward(), face.normal(), lit.getFirst(), share);
                    vertex(pose, buffer, glass, facing, beam.inward(), face.normal(), lit.get(i), share);
                    vertex(pose, buffer, glass, facing, beam.inward(), face.normal(), lit.get(i + 1), share);
                    vertex(pose, buffer, glass, facing, beam.inward(), face.normal(), lit.get(Math.min(i + 2, lit.size() - 1)), share);
                }
            }
        });
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, StainedGlass glass, Direction facing, int inward, Vec3 normal, double[] point, float strength)
    {
        var at = local(facing, inward, point[0], point[1], point[2]);
        double fade = 1 - Math.clamp((point[2] - FADES_FROM) / (REACH - FADES_FROM), 0, 1);
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
                .setColor(ARGB.color((int) (255 * strength * fade), 255, 255, 255))
                .setUv((float) (point[3] / glass.width()), (float) (1 - point[4] / glass.height()))
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return VIEW_DISTANCE;
    }
}
