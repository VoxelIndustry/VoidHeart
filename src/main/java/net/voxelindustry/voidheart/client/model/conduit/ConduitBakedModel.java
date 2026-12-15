package net.voxelindustry.voidheart.client.model.conduit;

import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.common.block.StateProperties;

public class ConduitBakedModel extends WrapperBlockStateModel
{
    private static final int LIT_COLOR = 0xAAAAAAAA;

    public ConduitBakedModel(BlockStateModel wrapped)
    {
        super(wrapped);
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter blockView, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> cullTest)
    {
        // Drawn before the wrapped model takes its own, so each block keeps its glyphs whether lit or not
        var glyphSeed = random.nextLong();

        emitter.pushTransform(quad ->
        {
            if (quad.tag() != 0)
                return true;

            var facing = quad.nominalFace();
            var sprite = ConduitSpriteManager.getSprite(patternFromBlockState(state, facing), false);

            quad.materialBake(sprite, MutableQuadView.BAKE_LOCK_UV);
            return true;
        });

        super.emitQuads(emitter, blockView, pos, state, random, cullTest);
        emitter.popTransform();

        var lit = state.getValue(BlockStateProperties.LIT);
        for (var facing : Direction.values())
        {
            var pattern = patternFromBlockState(state, facing);
            var glyph = GlyphPick.of(glyphSeed, facing, pattern);

            emitGlyph(emitter, facing, glyph, false);

            if (lit)
            {
                emitter
                        .chunkLayer(ChunkSectionLayer.CUTOUT)
                        .emissive(true)
                        .square(facing, 0, 0, 1, 1, 0)
                        .materialBake(ConduitSpriteManager.getSprite(pattern, true), MutableQuadView.BAKE_LOCK_UV)
                        .cullFace(facing)
                        .color(LIT_COLOR, LIT_COLOR, LIT_COLOR, LIT_COLOR)
                        .tag(1)
                        .emit();

                emitGlyph(emitter, facing, glyph, true);
            }
        }
    }

    /**
     * Lays one glyph of the sheet over the whole face, the window of the sheet it shows shifted so the glyph lands on its slot.
     * Covering the whole face keeps its corners on the face's own, so the overlay can't z-fight it.
     */
    private static void emitGlyph(QuadEmitter emitter, Direction facing, GlyphPick glyph, boolean lit)
    {
        var gx = 13 + 16 * (glyph.index() % 4);
        var gy = 13 + 16 * (glyph.index() / 4);

        // The sheet's pixel under the face's left edge, or its right one when mirrored, and under its top edge
        float left = glyph.mirror() ? gx + glyph.x() + 3 : gx - glyph.x();
        float right = glyph.mirror() ? left - 16 : left + 16;
        float top = gy - glyph.y();
        float bottom = top + 16;

        var n = 1F / ConduitSpriteManager.GLYPH_SHEET_SIZE;
        var color = lit ? LIT_COLOR : -1;

        emitter
                .chunkLayer(ChunkSectionLayer.CUTOUT)
                .emissive(lit)
                .square(facing, 0, 0, 1, 1, 0)
                .uv(0, left * n, top * n)
                .uv(1, left * n, bottom * n)
                .uv(2, right * n, bottom * n)
                .uv(3, right * n, top * n)
                .materialBake(ConduitSpriteManager.getGlyphs(lit), MutableQuadView.BAKE_NORMALIZED)
                .cullFace(facing)
                .color(color, color, color, color)
                .tag(1)
                .emit();
    }

    /**
     * Which glyph a face carries and where: its slot in the face's texture, one of the sheet's glyphs, and whether it is mirrored.
     */
    private record GlyphPick(int x, int y, int index, boolean mirror)
    {
        static GlyphPick of(long seed, Direction facing, int pattern)
        {
            var hash = mix(seed + (facing.ordinal() + 1) * 0x9E3779B97F4A7C15L);
            var slots = ConduitSpriteManager.getGlyphSlots(pattern);
            var slot = slots[(int) Long.remainderUnsigned(hash, slots.length)];
            var index = (int) ((hash >>> 20) % ConduitSpriteManager.GLYPH_COUNT);
            var mirror = ((hash >>> 40) & 1) != 0;
            return new GlyphPick(slot[0], slot[1], index, mirror);
        }

        private static long mix(long z)
        {
            z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
            z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
            return z ^ (z >>> 31);
        }
    }

    private static int patternFromBlockState(BlockState state, Direction facing)
    {
        boolean up = false;
        boolean down = false;
        boolean left = false;
        boolean right = false;

        switch (facing)
        {
            case DOWN ->
            {
                up = StateProperties.isSideConnected(state, Direction.SOUTH);
                down = StateProperties.isSideConnected(state, Direction.NORTH);
                left = StateProperties.isSideConnected(state, Direction.WEST);
                right = StateProperties.isSideConnected(state, Direction.EAST);
            }
            case UP ->
            {
                up = StateProperties.isSideConnected(state, Direction.NORTH);
                down = StateProperties.isSideConnected(state, Direction.SOUTH);
                left = StateProperties.isSideConnected(state, Direction.WEST);
                right = StateProperties.isSideConnected(state, Direction.EAST);
            }
            case NORTH ->
            {
                up = StateProperties.isSideConnected(state, Direction.UP);
                down = StateProperties.isSideConnected(state, Direction.DOWN);
                left = StateProperties.isSideConnected(state, Direction.EAST);
                right = StateProperties.isSideConnected(state, Direction.WEST);
            }
            case SOUTH ->
            {
                up = StateProperties.isSideConnected(state, Direction.UP);
                down = StateProperties.isSideConnected(state, Direction.DOWN);
                left = StateProperties.isSideConnected(state, Direction.WEST);
                right = StateProperties.isSideConnected(state, Direction.EAST);
            }
            case WEST ->
            {
                up = StateProperties.isSideConnected(state, Direction.UP);
                down = StateProperties.isSideConnected(state, Direction.DOWN);
                left = StateProperties.isSideConnected(state, Direction.NORTH);
                right = StateProperties.isSideConnected(state, Direction.SOUTH);
            }
            case EAST ->
            {
                up = StateProperties.isSideConnected(state, Direction.UP);
                down = StateProperties.isSideConnected(state, Direction.DOWN);
                left = StateProperties.isSideConnected(state, Direction.SOUTH);
                right = StateProperties.isSideConnected(state, Direction.NORTH);
            }
        }
        return ConduitSpriteManager.getPatternFor(up, down, left, right);
    }
}
