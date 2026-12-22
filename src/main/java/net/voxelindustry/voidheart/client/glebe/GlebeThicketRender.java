package net.voxelindustry.voidheart.client.glebe;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBriar;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeThicketTile;
import net.voxelindustry.voidheart.common.content.glebe.StrainSketch;
import org.jspecify.annotations.Nullable;

import java.util.Random;

import static net.voxelindustry.voidheart.client.glebe.GlebeBrush.*;

/**
 * A root head's thicket: a wall of briars growing out of the ground, its middle columns first, and withering over its last ticks, browning, then sinking
 * as its canes die back from their tips. Its canes are {@link GlebeBriar}'s, in its feed's colour with barbs in its temper's, or blossoms for a strain that
 * mends. About 100 quads a block, gathered each frame, so 1500 for a great plant's fifteen, in world light.
 */
public class GlebeThicketRender implements BlockEntityRenderer<GlebeThicketTile, GlebeThicketRender.State>
{
    /** Ticks a column waits for the one nearer the middle, and blocks a column climbs a tick. */
    private static final float COLUMN_WAIT  = 1;
    private static final float CLIMB        = 0.6F;
    /** Its last ticks, in which it withers, the share of them it browns in, and when its canes start dying back. */
    private static final float WITHER       = 15;
    private static final float BROWNS       = 0.6F;
    private static final float DIES_BACK    = 0.3F;
    /** How unevenly its canes die back, in blocks. */
    private static final float UNEVEN       = 0.35F;
    /** How much of its height it slumps by. */
    private static final double SLUMP       = 0.3;
    private static final int   WITHERED     = 0xFF6B5540;
    /** Its canes are darker than leaves of its feed. */
    private static final int   CANE_SHADE   = 0xFFC4BCC4;
    /** Odds a cane bears a leaf at its bend. */
    private static final float LEAF_ODDS    = 0.6F;

    public static class State extends BlockEntityRenderState
    {
        @Nullable GlebeBrush brush;
    }

    public GlebeThicketRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(GlebeThicketTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var level = tile.getLevel();
        long now = level.getGameTime();
        if (tile.seenAt < 0)
            tile.seenAt = now;
        // One a restart left behind has no end of its own to wither toward
        float left = tile.until() <= 0 ? Float.MAX_VALUE : tile.until() - now - partialTicks;
        var pos = tile.getBlockPos();
        state.brush = new GlebeBrush(cameraPosition, Vec3.atLowerCornerOf(pos));
        boolean alongX = tile.alongX();
        // It dies back from its top down, as it grew, so nothing is left hanging in the air
        int top = tile.up() + 1;
        while (level.getBlockState(pos.above(top - tile.up())).is(GlebeContent.GLEBE_THICKET))
            top++;
        draw(state.brush, new Tangle(pos, alongX, tile.out(), tile.up(), top,
                level.getBlockState(pos.relative(alongX ? Direction.WEST : Direction.NORTH)).is(GlebeContent.GLEBE_THICKET),
                level.getBlockState(pos.relative(alongX ? Direction.EAST : Direction.SOUTH)).is(GlebeContent.GLEBE_THICKET),
                tile.temper(), tile.feed()), now - tile.seenAt + partialTicks, left, state.lightCoords);
    }

    /**
     * One block of a thicket.
     *
     * @param out    how many columns it stands from the thicket's middle
     * @param up     how many blocks over its column's foot
     * @param top    how many blocks its column is tall
     * @param before whether the thicket goes on beside it at its row's lower end
     */
    record Tangle(BlockPos pos, boolean alongX, int out, int up, int top, boolean before, boolean after, Allele temper, Allele feed)
    {
    }

    /** Lays one block's briars so many ticks after its thicket rose and before it falls apart. */
    static void draw(GlebeBrush brush, Tangle tangle, float age, float left, int light)
    {
        float climbed = (age - tangle.out * COLUMN_WAIT) * CLIMB - tangle.up;
        if (climbed <= 0)
            return;
        float withered = Mth.clamp(1 - left / WITHER, 0, 1);
        var pos = tangle.pos;
        var corner = Vec3.atLowerCornerOf(pos);
        boolean alongX = tangle.alongX;
        var canes = GlebeBriar.canes(alongX ? pos.getX() : pos.getZ(), pos.getY(), alongX ? pos.getZ() : pos.getX(), tangle.up + 1 < tangle.top,
                tangle.before, tangle.after);

        float brown = Mth.clamp(withered / BROWNS, 0, 1);
        int feed = GlebeTints.feed(tangle.feed);
        int cane = ARGB.linearLerp(brown, ARGB.multiply(feed, CANE_SHADE), WITHERED);
        int leaf = ARGB.linearLerp(brown, feed, WITHERED);
        int temper = ARGB.linearLerp(brown * 0.7F, StrainSketch.temperColour(tangle.temper), WITHERED);
        boolean mends = tangle.temper == Allele.NOURISHING;
        float dying = Mth.clamp((withered - DIES_BACK) / (1 - DIES_BACK), 0, 1);
        float stands = dying == 0 ? climbed : Math.min(climbed, (tangle.top + UNEVEN) * (1 - dying) - tangle.up);
        double slump = 1 - SLUMP * withered * withered;
        for (var laid : canes)
        {
            var random = new Random(laid.seed());
            float uneven = random.nextFloat() * (dying == 0 ? 0 : UNEVEN);
            double grown = Math.clamp((stands - uneven - laid.from()) / (laid.to() - laid.from()), 0, 1);
            if (grown <= 0)
                continue;
            var points = new Vec3[laid.points().length];
            double whole = 0;
            for (int i = 0; i < points.length; i++)
            {
                var at = laid.points()[i];
                // The whole wall slumps toward its foot, so its blocks still meet
                double y = (tangle.up * 16 + at[1]) * slump * PIXEL - tangle.up;
                points[i] = corner.add((alongX ? at[0] : at[2]) * PIXEL, y, (alongX ? at[2] : at[0]) * PIXEL);
                whole += i == 0 ? 0 : points[i].distanceTo(points[i - 1]);
            }
            double rest = whole * grown;
            for (int i = 1; i < points.length && rest > 0; i++)
            {
                double length = points[i].distanceTo(points[i - 1]);
                brush.cane(points[i - 1], points[i], laid.thick(), rest / length, random.nextDouble() * Math.PI, random.nextInt(16), cane, mends ? null : temper,
                        light);
                rest -= length;
                if (rest <= 0 || i == points.length - 1)
                    continue;
                double heading = random.nextDouble() * Math.PI * 2;
                if (mends)
                    brush.facing(points[i], DOWN[0], temper, light);
                else if (random.nextFloat() < LEAF_ODDS)
                    brush.leaf(points[i], new Vec3(Math.cos(heading) * 0.85, 0.5, Math.sin(heading) * 0.85).normalize(),
                            new Vec3(-Math.sin(heading), 0, Math.cos(heading)), LEAFLET, 0, LEAFLET[3], leaf, light);
            }
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        var brush = state.brush;
        if (brush != null && !brush.quads().isEmpty())
            collector.submitCustomGeometry(poseStack, GlebeBrush.TYPE, brush::draw);
    }
}
