package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;

/**
 * An armoured door of the Underway. A hand opens it, except while its section is locked down: with power and an alarm sounding, it stays shut to visitors until the alarm stops. The fort's own machines still pass.
 */
public class UnderwayDoorBlock extends DoorBlock
{
    public UnderwayDoorBlock(BlockSetType type, Properties properties)
    {
        super(type, properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer visitor && !player.isCreative())
        {
            var security = UnderwaySecurity.of(server);
            var key = UnderwaySecurity.Key.at(pos);
            if (security != null && key != null && security.isLockedDown(server, key))
            {
                visitor.sendOverlayMessage(Component.translatable("voidheart.underway_door.locked"));
                level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 0.5F);
                // The client already swung it and its partner: this puts both leaves back, each half
                resync(level, pos);
                var partner = partner(level, pos, state);
                if (partner != null)
                    resync(level, partner);
                return InteractionResult.SUCCESS;
            }
        }
        var result = super.useWithoutItem(state, level, pos, player, hit);
        // One leaf open leaves less room than a Void Armor's frame takes, so the other swings with it
        var swung = level.getBlockState(pos);
        var partner = partner(level, pos, swung);
        if (partner != null)
            setOpen(player, level, level.getBlockState(partner), partner, isOpen(swung));
        return result;
    }

    /** @return the other leaf of the double door this leaf belongs to, beside it on the side away from its hinge, or null for a single door */
    private @Nullable BlockPos partner(Level level, BlockPos pos, BlockState state)
    {
        if (!state.is(this))
            return null;
        var facing = state.getValue(FACING);
        var side = state.getValue(HINGE) == DoorHingeSide.LEFT ? facing.getClockWise() : facing.getCounterClockWise();
        var beside = pos.relative(side);
        var other = level.getBlockState(beside);
        if (other.is(this) && other.getValue(FACING) == facing && other.getValue(HALF) == state.getValue(HALF) && other.getValue(HINGE) != state.getValue(HINGE))
            return beside;
        return null;
    }

    private static void resync(Level level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        level.sendBlockUpdated(pos, state, state, 3);
        if (state.hasProperty(HALF))
        {
            var half = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
            var halfState = level.getBlockState(half);
            level.sendBlockUpdated(half, halfState, halfState, 3);
        }
    }

    /** A lever or a button swings no leaf during a lockdown either. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, @Nullable Orientation orientation, boolean movedByPiston)
    {
        if (level instanceof ServerLevel server)
        {
            var security = UnderwaySecurity.of(server);
            var key = UnderwaySecurity.Key.at(pos);
            if (security != null && key != null && security.isLockedDown(server, key))
                return;
        }
        super.neighborChanged(state, level, pos, neighbour, orientation, movedByPiston);
    }
}
