package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.BellToll;

/**
 * A Precentor's bell frame's great bell: when it was last tolled, kept and sent to clients, which swing it from that; it strikes three times as it swings
 * and hums as it dies away ({@link BellToll}).
 */
public class GreatBellTile extends BlockEntity
{
    /** How loud a stroke and its hum are: heard across the dominion. */
    private static final float TOLL_VOLUME = 10;
    private static final float HUM_VOLUME  = 6;

    private long tolledAt = BellToll.NEVER;

    public GreatBellTile(BlockPos pos, BlockState state)
    {
        super(ShoresContent.GREAT_BELL_TILE, pos, state);
    }

    public long tolledAt()
    {
        return tolledAt;
    }

    /** Whether it still hangs still from its last toll, so a pull won't swing it. */
    public boolean still(long now)
    {
        return BellToll.still(tolledAt, now);
    }

    /** Swings it from now. */
    public void toll(long now)
    {
        tolledAt = now;
        changed();
    }

    /** Lets it swing again at once, for review. */
    public void hush()
    {
        tolledAt = BellToll.NEVER;
        changed();
    }

    private void changed()
    {
        setChanged();
        if (level != null)
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public void serverTick(ServerLevel level)
    {
        long age = level.getGameTime() - tolledAt;
        var pos = getBlockPos();
        if (BellToll.strikes(age))
            level.playSound(null, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, VoidHeartSounds.GREAT_BELL_TOLL, SoundSource.BLOCKS, TOLL_VOLUME,
                    1);
        if (age == BellToll.LAST + BellToll.STROKE_EVERY / 2)
            level.playSound(null, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, VoidHeartSounds.GREAT_BELL_HUM, SoundSource.BLOCKS, HUM_VOLUME, 1);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries)
    {
        var tag = new CompoundTag();
        tag.putLong("tolled_at", tolledAt);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket()
    {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putLong("tolled_at", tolledAt);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        tolledAt = input.getLongOr("tolled_at", BellToll.NEVER);
    }
}
