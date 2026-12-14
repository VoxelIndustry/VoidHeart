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
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.energy.pearl.HangingPearlRender;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.crystal.CrystalCradleBlock;
import net.voxelindustry.voidheart.common.content.crystal.CrystalCradleTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.RunePedestalBlock;
import net.voxelindustry.voidheart.common.content.rune.RunePedestalTile;
import net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceTile;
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
        state.time = level.getGameTime() + partialTicks;
        state.beams.clear();

        var origin = relay.getBlockPos();
        var color = VoidBeamRender.aspectColor(relay.getDisplayedAspect());
        relay.getIncomingStrands(partialTicks).forEach((source, link) ->
                state.beams.add(beam(relative(source, origin), inset(level, source), CENTER, RELAY_INSET, link, color)));
        relay.getOutgoingStrands(partialTicks).forEach((target, link) -> state.beams.add(toward(level, origin, RELAY_INSET, target, link, color)));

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
    public static RelayBeamRender.Beam toward(Level level, BlockPos origin, float originInset, BlockPos target, RavenousRelayTile.Link link, int color)
    {
        var entity = level.getBlockEntity(target);
        if (entity instanceof HangingPearlTile pearl)
            return intoPearl(pearl, origin, originInset, link, color);
        if (entity instanceof VoidAltarTile)
            return intoCatalyst(target, origin, originInset, link, color);
        if (entity instanceof RunePedestalTile pedestal && !pedestal.getHeld().isEmpty())
            return intoItem(target, RunePedestalBlock.FLOAT_HEIGHT, PEDESTAL_REACH, PEDESTAL_THREADS, origin, originInset, link, color);
        // Only into the slate painted in the table's middle: a bare staff or weapon lies along the back edge, leaving the middle empty
        if (entity instanceof GravingTableTile table && GravingTableRender.shownRune(table.laid()) != null)
            return intoItem(target, TABLE_HEIGHT, TABLE_REACH, TABLE_THREADS, origin, originInset, link, color);
        // A cradle is a low basin, so the beam sinks into its floor rather than stopping in the air above it
        if (entity instanceof CrystalCradleTile)
            return beam(CENTER, originInset, relative(target, origin).add(0, CRADLE_FLOOR - 0.5, 0), 0, link, color);
        // A furnace takes it in at the middle of the face turned toward the sender, not wherever the line to its center happens to cross the block
        if (entity instanceof VoidFurnaceTile)
            return beam(CENTER, originInset, faceCenterToward(relative(target, origin)), 0, link, color);
        return beam(CENTER, originInset, relative(target, origin), inset(level, target), link, color);
    }

    /**
     * The middle of the face of a block, given its center, that looks most squarely at the sender standing at {@link #CENTER}.
     */
    private static Vec3 faceCenterToward(Vec3 targetCenter)
    {
        var away = CENTER.subtract(targetCenter);
        var face = Direction.getApproximateNearest(away.x, away.y, away.z);
        return targetCenter.add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
    }

    /**
     * A hung pearl takes its Fiery in through threads sinking into it from around, the beam aimed at where it hangs in its block.
     */
    private static RelayBeamRender.Beam intoPearl(HangingPearlTile pearl, BlockPos origin, float originInset, RavenousRelayTile.Link link, int color)
    {
        var share = pearl.growth().share();
        var hung = HangingPearlRender.center(share);
        var pos = pearl.getBlockPos();
        var center = new Vec3(pos.getX() - origin.getX() + hung.x, pos.getY() - origin.getY() + hung.y, pos.getZ() - origin.getZ() + hung.z);
        var source = CENTER.add(center.subtract(CENTER).normalize().scale(originInset));
        return new RelayBeamRender.Beam(source, center, link.growth(), link.active(), color,
                new RelayBeamRender.Intake(HangingPearlRender.reach(share), PEARL_THREADS, pearl.seed() ^ origin.asLong()));
    }

    /**
     * An altar drinks a rite's essence through the item floating over it, so the beam splits into threads that sink into the catalyst.
     */
    private static RelayBeamRender.Beam intoCatalyst(BlockPos altar, BlockPos origin, float originInset, RavenousRelayTile.Link link, int color)
    {
        return intoItem(altar, CATALYST_HEIGHT, CATALYST_REACH, CATALYST_THREADS, origin, originInset, link, color);
    }

    /**
     * The beam splits into threads that sink into an item held over a block's middle, {@code height} above its floor: an altar's catalyst, the tool a
     * Rune Pedestal charges, or the slate painted on a Graving Table.
     */
    private static RelayBeamRender.Beam intoItem(BlockPos block, double height, float reach, int threads, BlockPos origin, float originInset,
                                                 RavenousRelayTile.Link link, int color)
    {
        var center = new Vec3(block.getX() - origin.getX() + 0.5, block.getY() - origin.getY() + height, block.getZ() - origin.getZ() + 0.5);
        var source = CENTER.add(center.subtract(CENTER).normalize().scale(originInset));
        return new RelayBeamRender.Beam(source, center, link.growth(), link.active(), color,
                new RelayBeamRender.Intake(reach, threads, block.asLong() ^ origin.asLong()));
    }

    private static RelayBeamRender.Beam beam(Vec3 source, float sourceInset, Vec3 target, float targetInset, RavenousRelayTile.Link link, int color)
    {
        var direction = target.subtract(source).normalize();
        return new RelayBeamRender.Beam(source.add(direction.scale(sourceInset)), target.subtract(direction.scale(targetInset)),
                link.growth(), link.active(), color);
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
