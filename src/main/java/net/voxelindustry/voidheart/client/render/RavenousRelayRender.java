package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.energy.fissure.CrackFooting;
import net.voxelindustry.voidheart.client.render.energy.pearl.HangingPearlRender;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.crystal.CrystalCradleBlock;
import net.voxelindustry.voidheart.common.content.crystal.CrystalCradleTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.content.essence.StrandSegments;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.RunePedestalBlock;
import net.voxelindustry.voidheart.common.content.rune.RunePedestalTile;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureTile;
import net.voxelindustry.voidheart.common.energy.pearl.HangingPearlTile;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Beams carrying essence through the relay: from each collector or storage it draws from into its core, and from its
 * core into the next relay, storage, or the collector a Shatter Forge feeds. Into a hung pearl the beam splits into threads, so the pearl is seen
 * drinking it in rather than the beam stopping in the air beside it.
 */
public class RavenousRelayRender implements BlockEntityRenderer<RavenousRelayTile, RavenousRelayRender.State>
{
    private static final Vec3 CENTER = new Vec3(0.5, 0.5, 0.5);

    // Distance from a block center to where a beam leaves or enters it
    private static final float RELAY_INSET     = 0.15F;
    private static final float COLLECTOR_INSET = 0.2F;
    private static final float STORAGE_INSET   = 0.45F;
    private static final double CRADLE_FLOOR   = (CrystalCradleBlock.FLOOR + 0.5) / 16;
    /** Threads the beam splits into to sink into a hung pearl. */
    private static final int   PEARL_THREADS   = 5;
    // Where the catalyst floats over an altar, and how far around it the threads sink in
    private static final double CATALYST_HEIGHT  = 1.25;
    private static final float  CATALYST_REACH   = 0.22F;
    private static final int    CATALYST_THREADS = 4;
    // A Rune Pedestal pours its tanks into the tool floating over it, and a Graving Table charges what lies on its top, so the beam sinks into those
    private static final float  PEDESTAL_REACH   = 0.2F;
    private static final int    PEDESTAL_THREADS = 4;
    private static final double TABLE_HEIGHT     = 1.06;
    private static final float  TABLE_REACH      = 0.3F;
    private static final int    TABLE_THREADS    = 4;
    // Into any other block the beam splits over the face it reaches, kept this far in from the face's edges
    private static final int    FACE_THREADS     = 4;
    private static final double FACE_MARGIN      = 0.8;
    private static final double CRADLE_HALF      = 0.25;
    /** How far along a fissure's crack from its middle threads land at most. */
    private static final float  CRACK_REACH      = 0.45F;

    public static class State extends BlockEntityRenderState
    {
        public final List<RelayBeamRender.Beam> beams = new ArrayList<>();
        public final List<Severed> severed = new ArrayList<>();
        public float time;
    }

    /**
     * A link cut by a block in its way, relative to the relay's corner.
     */
    public record Severed(Vec3 source, Vec3 cut, long seed)
    {
    }

    public RavenousRelayRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(RavenousRelayTile relay, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(relay, state, partialTicks, cameraPosition, breakProgress);

        var level = relay.getLevel();
        state.time = GameClock.looping(level.getGameTime(), partialTicks);
        state.beams.clear();

        var origin = relay.getBlockPos();
        var color = VoidBeamRender.aspectColor(relay.getDisplayedAspect());
        relay.getIncomingStrands(partialTicks).forEach((source, link) ->
        {
            for (var segment : link.segments())
                state.beams.add(beam(relative(source, origin), inset(level, source), CENTER, RELAY_INSET, segment, color));
        });
        relay.getOutgoingStrands(partialTicks).forEach((target, link) ->
        {
            for (var segment : link.segments())
                state.beams.add(toward(level, origin, RELAY_INSET, target, segment, color, partialTicks));
        });

        state.severed.clear();
        relay.severedObstructions().forEach((target, cut) ->
        {
            var local = cut.subtract(origin.getX(), origin.getY(), origin.getZ());
            var source = CENTER.add(local.subtract(CENTER).normalize().scale(RELAY_INSET));
            state.severed.add(new Severed(source, local, target.asLong()));
        });
    }

    /**
     * The beam from a block sending essence into what it feeds, relative to the sender's corner.
     *
     * @param originInset how far from the sender's center the beam leaves it
     */
    public static RelayBeamRender.Beam toward(Level level, BlockPos origin, float originInset, BlockPos target, StrandSegments.Segment segment, int color,
                                              float partialTicks)
    {
        var entity = level.getBlockEntity(target);
        if (entity instanceof HangingPearlTile pearl)
            return intoPearl(pearl, origin, originInset, segment, color);
        if (entity instanceof VoidAltarTile)
            return intoCatalyst(target, origin, originInset, segment, color);
        if (entity instanceof RunePedestalTile pedestal && !pedestal.getHeld().isEmpty())
            return intoItem(target, RunePedestalBlock.FLOAT_HEIGHT, PEDESTAL_REACH, PEDESTAL_THREADS, origin, originInset, segment, color);
        // Only into the slate painted in the table's middle: a bare staff or weapon lies along the back edge, leaving the middle empty
        if (entity instanceof GravingTableTile table && GravingTableRender.shownRune(table.laid()) != null)
            return intoItem(target, TABLE_HEIGHT, TABLE_REACH, TABLE_THREADS, origin, originInset, segment, color);
        // A cradle is a low basin, so the beam spreads over its floor rather than stopping in the air above it
        // A sender below the floor can't see it, so the beam sinks into the cradle's underside as before
        if (entity instanceof CrystalCradleTile)
        {
            var floor = relative(target, origin).add(0, CRADLE_FLOOR - 0.5, 0);
            if (floor.y >= CENTER.y)
                return beam(CENTER, originInset, floor, 0, segment, color);
            return ontoFace(origin, originInset, floor,
                    new RelayBeamRender.Face(new Vec3(0, 1, 0), new Vec3(CRADLE_HALF, 0, 0), new Vec3(0, 0, CRADLE_HALF)), target, segment, color);
        }
        if (entity instanceof VoidFissureTile fissure)
            return intoCrack(fissure, origin, originInset, segment, color, partialTicks);
        // Relays and collectors take it into their core
        if (entity instanceof RavenousRelayTile || entity instanceof RavenousCollectorTile)
            return beam(CENTER, originInset, relative(target, origin), inset(level, target), segment, color);
        return ontoBlockFace(level, origin, originInset, target, segment, color);
    }

    /**
     * Into a machine or store the beam splits over the face of its shape turned toward the sender, skipping a face buried against a full block.
     */
    private static RelayBeamRender.Beam ontoBlockFace(Level level, BlockPos origin, float originInset, BlockPos target, StrandSegments.Segment segment, int color)
    {
        var shape = level.getBlockState(target).getShape(level, target);
        var bounds = shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds();
        var center = bounds.getCenter().add(target.getX() - origin.getX(), target.getY() - origin.getY(), target.getZ() - origin.getZ());
        var away = CENTER.subtract(center);

        Direction best = null;
        var bestDot = 0.0;
        Direction open = null;
        var openDot = 0.0;
        for (var direction : Direction.values())
        {
            var dot = away.x * direction.getStepX() + away.y * direction.getStepY() + away.z * direction.getStepZ();
            if (dot <= 0)
                continue;
            if (best == null || dot > bestDot)
            {
                best = direction;
                bestDot = dot;
            }
            var beside = target.relative(direction);
            if (!level.getBlockState(beside).isCollisionShapeFullBlock(level, beside) && (open == null || dot > openDot))
            {
                open = direction;
                openDot = dot;
            }
        }
        var face = open != null ? open : best;
        if (face == null)
            return beam(CENTER, originInset, relative(target, origin), inset(level, target), segment, color);

        var half = new Vec3(bounds.getXsize() / 2, bounds.getYsize() / 2, bounds.getZsize() / 2);
        var normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        var faceCenter = center.add(normal.multiply(half));
        Vec3 u, v;
        switch (face.getAxis())
        {
            case X ->
            {
                u = new Vec3(0, half.y * FACE_MARGIN, 0);
                v = new Vec3(0, 0, half.z * FACE_MARGIN);
            }
            case Y ->
            {
                u = new Vec3(half.x * FACE_MARGIN, 0, 0);
                v = new Vec3(0, 0, half.z * FACE_MARGIN);
            }
            default ->
            {
                u = new Vec3(half.x * FACE_MARGIN, 0, 0);
                v = new Vec3(0, half.y * FACE_MARGIN, 0);
            }
        }
        return ontoFace(origin, originInset, faceCenter, new RelayBeamRender.Face(normal, u, v), target, segment, color);
    }

    private static RelayBeamRender.Beam ontoFace(BlockPos origin, float originInset, Vec3 faceCenter, RelayBeamRender.Face face, BlockPos target,
                                                 StrandSegments.Segment segment, int color)
    {
        var source = CENTER.add(faceCenter.subtract(CENTER).normalize().scale(originInset));
        return new RelayBeamRender.Beam(source, faceCenter, segment, color,
                RelayBeamRender.Intake.onFace(face, FACE_THREADS, target.asLong() ^ origin.asLong()));
    }

    /**
     * A fissure or wound takes its Contravoid along its crack, the threads coming down onto it from over it wherever the sender stands.
     */
    private static RelayBeamRender.Beam intoCrack(VoidFissureTile fissure, BlockPos origin, float originInset, StrandSegments.Segment segment, int color,
                                                  float partialTicks)
    {
        var pos = fissure.getBlockPos();
        var corner = new Vec3(pos.getX() - origin.getX(), pos.getY() - origin.getY(), pos.getZ() - origin.getZ());
        var points = CrackFooting.points(fissure, FACE_THREADS, CRACK_REACH, partialTicks);
        var middle = points.getFirst().add(points.getLast()).scale(0.5);
        var landings = points.stream().map(point -> point.subtract(middle)).toList();
        var center = corner.add(middle);
        var source = CENTER.add(center.subtract(CENTER).normalize().scale(originInset));
        return new RelayBeamRender.Beam(source, center, segment, color,
                RelayBeamRender.Intake.onPoints(new Vec3(0, 1, 0), landings, pos.asLong() ^ origin.asLong()));
    }

    /**
     * A hung pearl takes its Fiery in through threads sinking into it from around, the beam aimed at where it hangs in its block.
     */
    private static RelayBeamRender.Beam intoPearl(HangingPearlTile pearl, BlockPos origin, float originInset, StrandSegments.Segment segment, int color)
    {
        var share = pearl.growth().share();
        var hung = HangingPearlRender.center(share);
        var pos = pearl.getBlockPos();
        var center = new Vec3(pos.getX() - origin.getX() + hung.x, pos.getY() - origin.getY() + hung.y, pos.getZ() - origin.getZ() + hung.z);
        var source = CENTER.add(center.subtract(CENTER).normalize().scale(originInset));
        return new RelayBeamRender.Beam(source, center, segment, color,
                new RelayBeamRender.Intake(HangingPearlRender.reach(share), PEARL_THREADS, pearl.seed() ^ origin.asLong()));
    }

    /**
     * An altar drinks a rite's essence through the item floating over it, so the beam splits into threads that sink into the catalyst.
     */
    private static RelayBeamRender.Beam intoCatalyst(BlockPos altar, BlockPos origin, float originInset, StrandSegments.Segment segment, int color)
    {
        return intoItem(altar, CATALYST_HEIGHT, CATALYST_REACH, CATALYST_THREADS, origin, originInset, segment, color);
    }

    /**
     * The beam splits into threads that sink into an item held over a block's middle, {@code height} above its floor: an altar's catalyst, the tool a
     * Rune Pedestal charges, or the slate painted on a Graving Table.
     */
    private static RelayBeamRender.Beam intoItem(BlockPos block, double height, float reach, int threads, BlockPos origin, float originInset,
                                                 StrandSegments.Segment segment, int color)
    {
        var center = new Vec3(block.getX() - origin.getX() + 0.5, block.getY() - origin.getY() + height, block.getZ() - origin.getZ() + 0.5);
        var source = CENTER.add(center.subtract(CENTER).normalize().scale(originInset));
        return new RelayBeamRender.Beam(source, center, segment, color,
                new RelayBeamRender.Intake(reach, threads, block.asLong() ^ origin.asLong()));
    }

    private static RelayBeamRender.Beam beam(Vec3 source, float sourceInset, Vec3 target, float targetInset, StrandSegments.Segment segment, int color)
    {
        var direction = target.subtract(source).normalize();
        return new RelayBeamRender.Beam(source.add(direction.scale(sourceInset)), target.subtract(direction.scale(targetInset)), segment, color, null);
    }

    public static float inset(Level level, BlockPos pos)
    {
        return switch (level.getBlockEntity(pos))
        {
            case RavenousRelayTile ignored -> RELAY_INSET;
            case RavenousCollectorTile ignored -> COLLECTOR_INSET;
            case null, default -> STORAGE_INSET;
        };
    }

    private static Vec3 relative(BlockPos pos, BlockPos origin)
    {
        return new Vec3(pos.getX() - origin.getX() + 0.5, pos.getY() - origin.getY() + 0.5, pos.getZ() - origin.getZ() + 0.5);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (!state.severed.isEmpty())
        {
            var camera3 = new org.joml.Vector3f((float) (camera.pos.x - state.blockPos.getX()), (float) (camera.pos.y - state.blockPos.getY()),
                    (float) (camera.pos.z - state.blockPos.getZ()));
            collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
            {
                for (var severed : state.severed)
                    SeveredLinkRender.render(pose, buffer, severed.source(), severed.cut(), camera3, state.time, severed.seed());
            });
        }
        if (state.beams.isEmpty())
            return;

        collector.submitCustomGeometry(poseStack, RenderTypes.beaconBeam(VoidBeamRender.VEIL_TEXTURE, true), (pose, buffer) ->
        {
            for (var beam : state.beams)
                RelayBeamRender.render(pose, buffer, beam, state.time);
        });
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }
}
