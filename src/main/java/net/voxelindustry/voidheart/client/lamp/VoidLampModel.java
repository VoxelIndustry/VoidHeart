package net.voxelindustry.voidheart.client.lamp;

import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadTransform;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.block.VoidLampBlock;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Void Lamp, its lit sheet moved onto the violet one `.claude/tools/lamp_working.lua` draws while a machine works near it ({@link LampGlow}).
 */
public class VoidLampModel extends WrapperBlockStateModel
{
    /** How many corruptions, from none up, leave a lit lamp some teal, and so have a violet sheet. */
    static final int SHEETS = 5;

    private static final ModelDebugName DEBUG_NAME = () -> "voidheart:VoidLampModel";

    /** What moves a lit lamp's faces onto its violet sheet, by corruption. */
    private static volatile QuadTransform[] violet = {};

    /** The violet sheets by corruption, for the bits a lamp breaks into. */
    private static volatile Material.Baked[] sheets = {};

    public VoidLampModel(BlockStateModel wrapped)
    {
        super(wrapped);
    }

    public static void loadSprites(MaterialBaker materials)
    {
        var loaded = new QuadTransform[SHEETS];
        var baked = new Material.Baked[SHEETS];
        for (int corruption = 0; corruption < SHEETS; corruption++)
        {
            var name = corruption == 0 ? "voidlamp" : "voidlamp_corrupted" + corruption;
            var lit = sheet(materials, name + "_on").sprite();
            baked[corruption] = sheet(materials, name + "_working");
            var working = baked[corruption].sprite();
            float du = working.getU0() - lit.getU0(), dv = working.getV0() - lit.getV0();
            loaded[corruption] = quad ->
            {
                for (int i = 0; i < 4; i++)
                    quad.uv(i, quad.u(i) + du, quad.v(i) + dv);
                return true;
            };
        }
        violet = loaded;
        sheets = baked;
    }

    private static Material.Baked sheet(MaterialBaker materials, String name)
    {
        return materials.get(new Material(Identifier.fromNamespaceAndPath(MODID, "block/lamp/" + name)), DEBUG_NAME);
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> cullTest)
    {
        if (!isViolet(level, pos, state))
        {
            super.emitQuads(emitter, level, pos, state, random, cullTest);
            return;
        }
        emitter.pushTransform(violet[state.getValue(VoidLampBlock.CORRUPTION)]);
        try
        {
            super.emitQuads(emitter, level, pos, state, random, cullTest);
        }
        finally
        {
            emitter.popTransform();
        }
    }

    /** A violet lamp's faces are never kept, or they would be taken for those of the same lamp at rest. */
    @Override
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random)
    {
        return isViolet(level, pos, state) ? null : super.createGeometryKey(level, pos, state, random);
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state)
    {
        return isViolet(level, pos, state) ? sheets[state.getValue(VoidLampBlock.CORRUPTION)] : super.particleMaterial(level, pos, state);
    }

    private static boolean isViolet(BlockAndTintGetter level, BlockPos pos, BlockState state)
    {
        return level != BlockAndTintGetter.EMPTY && LampGlow.turns(state) && LampGlow.reaches(pos);
    }
}
