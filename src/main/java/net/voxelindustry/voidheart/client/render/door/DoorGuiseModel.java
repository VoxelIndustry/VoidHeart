package net.voxelindustry.voidheart.client.render.door;

import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Every door that can be linked draws, once a Void Key linked it and it has turned on this client, as the void door with its facing, hinge and swing
 * ({@link DoorGuise}). Its block is unchanged, so pictures built against an empty world, its item and its drops stay as they were.
 */
public class DoorGuiseModel extends WrapperBlockStateModel
{
    public DoorGuiseModel(BlockStateModel wrapped)
    {
        super(wrapped);
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter blockView, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> cullTest)
    {
        if (blockView != BlockAndTintGetter.EMPTY && DoorGuise.turns(state) && DoorGuise.showsVoid(DoorGuise.isLower(state) ? pos : pos.below()))
        {
            var guise = DoorGuise.voidStateOf(state);
            Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(guise).emitQuads(emitter, blockView, pos, guise, random, cullTest);
            return;
        }
        super.emitQuads(emitter, blockView, pos, state, random, cullTest);
    }
}
