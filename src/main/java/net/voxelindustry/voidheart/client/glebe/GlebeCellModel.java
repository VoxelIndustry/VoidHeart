package net.voxelindustry.voidheart.client.glebe;

import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableMesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadTransform;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Tint;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock;
import net.voxelindustry.voidheart.common.content.glebe.HedgeCrossBlock;
import net.voxelindustry.voidheart.common.content.glebe.Leaning;
import net.voxelindustry.voidheart.common.content.glebe.Lids;
import net.voxelindustry.voidheart.common.content.glebe.StrainSketch;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Predicate;

/**
 * A glebe cell, its leaves painted as its strain's feed has them ({@link GlebeSheets}): its own by its state, the undergrowth round it by the carpet beside
 * it, and a hedge cross's two halves by the two strains it came up between. Of the marks its model bears, one set for every temper, only those of its own
 * strain's are drawn ({@link ShownTempers}). What a Teeming strain bears has a lid on it ({@link GlebeLids}), and the plants of a garden ready for what
 * comes bow to one spot ({@link ShownLeaning}).
 */
public class GlebeCellModel extends WrapperBlockStateModel
{
    /** What is laid over a cell's leaves, gathered while they are drawn: a chunk is drawn on several threads at once, each with its own. */
    private static final ThreadLocal<MutableMesh> OVER = ThreadLocal.withInitial(() -> Renderer.get().mutableMesh());

    /** The most segments of a stalk that stand under another, and where the cane of the one on top ends, in pixels. */
    private static final int   TALLEST  = 3;
    private static final float CANE_TOP = 12;

    public GlebeCellModel(BlockStateModel wrapped)
    {
        super(wrapped);
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> cullTest)
    {
        var over = OVER.get();
        over.clear();
        var lids = GlebeLids.ripe(state) ? ShownTempers.lids(level, pos) : Lids.NONE;
        var harvest = lids == Lids.NONE ? null : new ArrayList<Vector3f[]>();
        var leaning = ShownLeaning.at(level, pos);
        var bowed = leaning == null ? null : bowed(level, pos, state, leaning, cullTest);
        emitter.pushTransform(new Painter(level, pos, state, over, harvest, bowed));
        try
        {
            super.emitQuads(emitter, level, pos, state, random, cullTest);
        }
        finally
        {
            emitter.popTransform();
        }
        if (harvest != null)
        {
            var seat = seat(level, pos, state, harvest, leaning);
            if (seat != null)
                GlebeLids.lay(state, seat, lids == Lids.SHUT, over);
        }
        if (over.size() > 0)
            over.outputTo(emitter);
    }

    /** Where a ripe cell has its eye, or null for one whose shape bears nothing to hold it. */
    @Nullable LidSeat seat(BlockAndTintGetter level, BlockPos pos, BlockState state)
    {
        var leaning = ShownLeaning.at(level, pos);
        var harvest = new ArrayList<Vector3f[]>();
        for (var quad : bowed(level, pos, state, leaning, side -> false))
            if (quad.layer == Tint.YIELD.index)
                harvest.add(quad.corners);
        return seat(level, pos, state, harvest, leaning);
    }

    /** Where it has it, given the faces of what it yields as they are drawn. A husk is worked out from its cell alone, so it bows here. */
    private static @Nullable LidSeat seat(BlockAndTintGetter level, BlockPos pos, BlockState state, List<Vector3f[]> harvest, @Nullable Leaning leaning)
    {
        var seat = GlebeLids.seat(state, pos, harvest);
        return seat == null || leaning == null || GlebeLids.fleshy(state) ? seat : new BowedPlant(leaning, stand(level, pos, state, nearest(state, seat.middle()))).bow(seat);
    }

    static boolean draws(BlockState state)
    {
        return state.getBlock() instanceof GlebeCellBlock || state.getBlock() instanceof GlebeTrunkBlock || state.getBlock() instanceof HedgeCrossBlock;
    }

    /** A face as it is drawn: its corners, in pixels, and what of its plant it is. */
    private record Face(Vector3f[] corners, int layer)
    {
    }

    /** Every face of a cell in the order it is drawn, moved as its plant bows if it does. */
    private List<Face> bowed(BlockAndTintGetter level, BlockPos pos, BlockState state, @Nullable Leaning leaning, Predicate<@Nullable Direction> cullTest)
    {
        var faces = new ArrayList<Face>();
        var none = OVER.get();
        none.clear();
        var emitter = none.emitter();
        emitter.pushTransform(quad ->
        {
            faces.add(new Face(corners(quad), quad.tintIndex()));
            return false;
        });
        try
        {
            super.emitQuads(emitter, level, pos, state, RandomSource.create(state.getSeed(pos)), cullTest);
        }
        finally
        {
            emitter.popTransform();
        }
        if (leaning == null)
            return faces;
        // The carpet's leaves round another plant's foot bow as a carpet's, and a creeper's on every side it clings to as that has it
        var parts = new HashMap<Direction, List<BowedPlant.Quad>>();
        for (var face : faces)
        {
            var held = face.layer == Tint.UNDER.index ? Direction.DOWN : nearest(state, middle(face.corners));
            parts.computeIfAbsent(held, side -> new ArrayList<>())
                    .add(new BowedPlant.Quad(face.corners, face.layer == Tint.FEED.index || face.layer == Tint.UNDER.index || state.getBlock() instanceof HedgeCrossBlock));
        }
        boolean ground = state.is(GlebeContent.GLEBE_CARPET) || state.is(GlebeContent.HEDGE_CROSS);
        parts.forEach((held, quads) ->
        {
            var stand = held == Direction.DOWN && !ground ? BowedPlant.Stand.on(BowedPlant.Hold.GROUND, 0) : stand(level, pos, state, held);
            if (stand != null)
                new BowedPlant(leaning, stand).bow(quads);
        });
        return faces;
    }

    private static Vector3f middle(Vector3f[] corners)
    {
        return new Vector3f(corners[0]).add(corners[1]).add(corners[2]).add(corners[3]).mul(0.25F);
    }

    /** The side of its block a cell is held by at a point of it: a creeper by the nearest of those it clings to. Down is the undergrowth's alone but for a carpet. */
    private static Direction nearest(BlockState state, Vector3f at)
    {
        if (state.is(GlebeContent.GLEBE_CARPET) || state.is(GlebeContent.HEDGE_CROSS))
            return Direction.DOWN;
        if (!state.is(GlebeContent.GLEBE_CREEPER))
            return Direction.UP;
        var nearest = Direction.UP;
        float most = -Float.MAX_VALUE;
        for (var cling : GlebeCreeperBlock.CLINGS)
        {
            float near = (at.x - 8) * cling.getStepX() + (at.y - 8) * cling.getStepY() + (at.z - 8) * cling.getStepZ();
            if (state.getValue(GlebeCreeperBlock.FACES.get(cling)) && near > most)
            {
                most = near;
                nearest = cling;
            }
        }
        return nearest;
    }

    /** How a cell stands, held by a side, or null for a trunk, which doesn't bow. */
    private static BowedPlant.@Nullable Stand stand(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction held)
    {
        boolean ripe = GlebeLids.ripe(state);
        int yield = ripe ? state.getValue(GlebeCellBlock.YIELD) : -1;
        boolean great = yield == GlebeCellBlock.GREAT || yield == GlebeCellBlock.BLOOM;
        boolean head = great || ripe && GlebeCellBlock.yieldOf(state) == Allele.ARMED;
        if (state.is(GlebeContent.GLEBE_TRUNK))
            return null;
        if (state.is(GlebeContent.GLEBE_STALK))
        {
            int under = 0;
            while (under < TALLEST && level.getBlockState(pos.below(under + 1)).is(GlebeContent.GLEBE_STALK))
                under++;
            boolean top = state.getValue(GlebeStalkBlock.TOP);
            return new BowedPlant.Stand(BowedPlant.Hold.STEM, 0, under * GlebeLids.PIXELS, top ? CANE_TOP : Float.MAX_VALUE, head && top, new Vector3f());
        }
        if (state.is(GlebeContent.GLEBE_ROOT))
            return new BowedPlant.Stand(BowedPlant.Hold.SOIL, GlebeLids.PIXELS + (great ? 1 : GlebeFoliage.BULB_HEIGHT[state.getValue(GlebeCellBlock.STAGE)]), 0, 0, head,
                    new Vector3f());
        if (state.is(GlebeContent.GLEBE_CANOPY))
            return new BowedPlant.Stand(BowedPlant.Hold.ROOF, 0, 0, 0, head, new Vector3f());
        if (state.is(GlebeContent.GLEBE_CREEPER))
            return new BowedPlant.Stand(held == Direction.UP ? BowedPlant.Hold.CEILING : BowedPlant.Hold.WALL, 0, 0, 0, head, held.getOpposite().step());
        return new BowedPlant.Stand(BowedPlant.Hold.GROUND, 0, 0, 0, head, new Vector3f());
    }

    private static Vector3f[] corners(MutableQuadView quad)
    {
        var corners = new Vector3f[4];
        for (int i = 0; i < 4; i++)
            corners[i] = quad.copyPos(i, null).mul(GlebeLids.PIXELS);
        return corners;
    }

    /** What a cell looks like hangs on what grows beside it too, so its faces are never kept. */
    @Override
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random)
    {
        return null;
    }

    private static final class Painter implements QuadTransform
    {
        private static final int UNKNOWN = -1;

        private final BlockAndTintGetter level;
        private final BlockPos           pos;
        private final BlockState         state;
        private final MutableMesh        over;
        private final @Nullable List<Vector3f[]> harvest;
        private final @Nullable List<Face> bowed;
        private int                      drawn;
        private int                      under = UNKNOWN;
        private boolean                  told;
        private @Nullable Allele         temper;
        private @Nullable Tint           mark;

        Painter(BlockAndTintGetter level, BlockPos pos, BlockState state, MutableMesh over, @Nullable List<Vector3f[]> harvest,
                @Nullable List<Face> bowed)
        {
            this.bowed = bowed;
            this.over = over;
            this.harvest = harvest;
            this.level = level;
            this.pos = pos;
            this.state = state;
        }

        @Override
        public boolean transform(MutableQuadView quad)
        {
            int layer = quad.tintIndex();
            if (bowed != null && drawn < bowed.size())
            {
                var to = bowed.get(drawn++).corners;
                for (int i = 0; i < 4; i++)
                    quad.pos(i, to[i].x / GlebeLids.PIXELS, to[i].y / GlebeLids.PIXELS, to[i].z / GlebeLids.PIXELS);
            }
            if (layer > GlebeSheets.PAINTED)
                return marks(quad, layer);
            if (harvest != null && layer == Tint.YIELD.index)
                harvest.add(corners(quad));
            boolean hedge = state.hasProperty(HedgeCrossBlock.MOTHER);
            if (layer == Tint.FEED.index)
                GlebeSheets.paint(quad, state.getValue(hedge ? HedgeCrossBlock.MOTHER : GlebeCellBlock.FEED), over);
            else if (layer == Tint.YIELD.index && hedge)
                GlebeSheets.paint(quad, state.getValue(HedgeCrossBlock.FATHER), over);
            else if (layer == Tint.UNDER.index)
            {
                if (under == UNKNOWN)
                    under = GlebeTints.feedBeside(level, pos);
                GlebeSheets.paint(quad, under, over);
            }
            return true;
        }

        /** Leaves out the marks of every temper but the cell's own, which has its colours drawn on it, or an addon's laid over it. */
        private boolean marks(MutableQuadView quad, int layer)
        {
            if (!told)
            {
                told = true;
                temper = ShownTempers.at(level, pos);
                mark = temper == null ? null : Tint.of(temper);
            }
            if (mark == null || mark.index != layer)
                return false;
            quad.tintIndex(GlebeSheets.PAINTED);
            if (mark == Tint.BROUGHT)
                for (int i = 0; i < 4; i++)
                    quad.color(i, ARGB.multiply(quad.color(i), StrainSketch.temperColour(temper)));
            return true;
        }
    }
}
