package net.voxelindustry.voidheart.client.render.keep;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlock;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlocks;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPiece;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A rising piece's blocks tesselated once, as the chunk mesher would where they will stand: faces between its own blocks culled, shaded by its own
 * shape and lit by the world's light where it lands. Its foundation is never drawn, being under the ground wherever it rises. Replayed each frame
 * through the moving block render types, one translation per block.
 */
final class RisingPieceMesh
{
    record Quad(float x, float y, float z, BakedQuad quad, QuadInstance instance)
    {
    }

    final List<Quad> solid  = new ArrayList<>();
    final List<Quad> cutout = new ArrayList<>();
    private final PoseStack scratch = new PoseStack();

    private RisingPieceMesh()
    {
    }

    /**
     * @param origin where the piece's places are counted from: the tear's column at the courtyard's height
     */
    static RisingPieceMesh build(ClientLevel level, BlockPos origin, KeepPiece piece)
    {
        var mesh = new RisingPieceMesh();
        var view = new PieceView(level, origin, piece);
        var minecraft = Minecraft.getInstance();
        var renderer = new ModelBlockRenderer(minecraft.options.ambientOcclusion().get(), false, minecraft.getBlockColors());
        var models = minecraft.getModelManager().getBlockStateModelSet();
        var pos = new BlockPos.MutableBlockPos();
        for (int at = 0; at < piece.size(); at++)
        {
            var block = KeepBlock.of(piece.codes()[at]);
            if (block == KeepBlock.AIR || block == KeepBlock.FOUNDATION)
                continue;
            int x = piece.x(at), y = piece.y(at), z = piece.z(at);
            pos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
            var state = view.getBlockState(pos);
            if (state.isAir())
                continue;
            var model = models.get(state);
            renderer.tesselateBlock((dx, dy, dz, quad, instance) ->
            {
                var copy = new QuadInstance();
                for (int vertex = 0; vertex < 4; vertex++)
                {
                    copy.setColor(vertex, instance.getColor(vertex));
                    copy.setLightCoords(vertex, instance.getLightCoords(vertex));
                }
                copy.setOverlayCoords(instance.overlayCoords());
                var into = quad.materialInfo().layer() == ChunkSectionLayer.SOLID ? mesh.solid : mesh.cutout;
                into.add(new Quad(dx, dy, dz, quad, copy));
            }, x, y, z, view, pos.immutable(), state, model, state.getSeed(pos));
        }
        return mesh;
    }

    int quads()
    {
        return solid.size() + cutout.size();
    }

    void replay(List<Quad> quads, PoseStack.Pose pose, VertexConsumer buffer)
    {
        scratch.setIdentity();
        scratch.mulPose(pose.pose());
        float x = Float.NaN, y = Float.NaN, z = Float.NaN;
        for (var quad : quads)
        {
            if (quad.x() != x || quad.y() != y || quad.z() != z)
            {
                if (!Float.isNaN(x))
                    scratch.popPose();
                scratch.pushPose();
                x = quad.x();
                y = quad.y();
                z = quad.z();
                scratch.translate(x, y, z);
            }
            buffer.putBakedQuad(scratch.last(), quad.quad(), quad.instance());
        }
        if (!Float.isNaN(x))
            scratch.popPose();
    }

    /** The piece standing where it will land, alone, lit by the world there. */
    private static final class PieceView implements BlockAndTintGetter
    {
        private final ClientLevel                       level;
        private final Long2ObjectOpenHashMap<BlockState> states = new Long2ObjectOpenHashMap<>();
        private final int                               minY;
        private final int                               height;

        PieceView(ClientLevel level, BlockPos origin, KeepPiece piece)
        {
            this.level = level;
            for (int at = 0; at < piece.size(); at++)
            {
                int code = piece.codes()[at];
                if (KeepBlock.of(code) == KeepBlock.AIR)
                    continue;
                int x = origin.getX() + piece.x(at);
                int y = origin.getY() + piece.y(at);
                int z = origin.getZ() + piece.z(at);
                states.put(BlockPos.asLong(x, y, z), KeepBlocks.state(code));
            }
            minY = origin.getY() + piece.bottom() - 1;
            height = piece.top() - piece.bottom() + 3;
        }

        @Override
        public CardinalLighting cardinalLighting()
        {
            return level.cardinalLighting();
        }

        @Override
        public LevelLightEngine getLightEngine()
        {
            return level.getLightEngine();
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver color)
        {
            return level.getBlockTint(pos, color);
        }

        @Override
        public @Nullable BlockEntity getBlockEntity(BlockPos pos)
        {
            return null;
        }

        @Override
        public BlockState getBlockState(BlockPos pos)
        {
            var state = states.get(pos.asLong());
            return state == null ? Blocks.AIR.defaultBlockState() : state;
        }

        @Override
        public FluidState getFluidState(BlockPos pos)
        {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight()
        {
            return height;
        }

        @Override
        public int getMinY()
        {
            return minY;
        }
    }
}
