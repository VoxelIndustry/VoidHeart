package net.voxelindustry.voidheart.common.content.geode;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;

import java.util.function.BiConsumer;

/**
 * Keeps a singing crystal's song: silent until a player comes within {@link SingingPulse#SING_RANGE}, then humming on its own clock, its light stepping
 * with each hum. On the client it tells the view how strongly the song takes the player.
 */
public class SingingCrystalTile extends TileBase
{
    private static final int CHECK_INTERVAL = 10;
    private static final float HUM_VOLUME = 1.4F;
    private static final float HUM_PITCH_AZURIUM = 0.7F;
    private static final float HUM_PITCH_RUBRUM = 0.55F;

    /** Set by the client, which turns each crystal's song into the sway, blur and muffling of the view. */
    public static BiConsumer<Level, SingingCrystalTile> clientListener = (level, tile) -> { };

    private boolean singing;

    public SingingCrystalTile(BlockPos pos, BlockState state)
    {
        super(GeodeContent.SINGING_TILE, pos, state);
    }

    public long seed()
    {
        return getBlockPos().asLong();
    }

    /** Where its song is heard from: between its two halves. */
    public Vec3 voice()
    {
        return Vec3.atBottomCenterOf(getBlockPos()).add(0, 1, 0);
    }

    void tickServer(ServerLevel level)
    {
        long now = level.getGameTime();
        var pos = getBlockPos();
        if ((now + pos.asLong()) % CHECK_INTERVAL == 0)
        {
            var center = voice();
            singing = level.getNearestPlayer(center.x, center.y, center.z, SingingPulse.SING_RANGE, EntitySelector.NO_SPECTATORS) != null;
        }

        int wanted = singing ? SingingPulse.level(SingingPulse.intensity(SingingPulse.phase(now, seed()))) : 0;
        var state = getBlockState();
        if (state.getValue(SingingCrystalBlock.PULSE) != wanted)
        {
            level.setBlock(pos, state.setValue(SingingCrystalBlock.PULSE, wanted), Block.UPDATE_CLIENTS);
            var upper = level.getBlockState(pos.above());
            if (upper.getBlock() instanceof SingingCrystalBlock)
                level.setBlock(pos.above(), upper.setValue(SingingCrystalBlock.PULSE, wanted), Block.UPDATE_CLIENTS);
        }

        if (singing && SingingPulse.humsAt(now, seed()))
        {
            float pitch = state.getValue(SingingCrystalBlock.CRYSTAL) == GeodeCrystal.AZURIUM ? HUM_PITCH_AZURIUM : HUM_PITCH_RUBRUM;
            level.playSound(null, pos.above(), GeodeContent.SINGING_HUM, SoundSource.BLOCKS, HUM_VOLUME, pitch);
        }
    }

    void tickClient(Level level)
    {
        clientListener.accept(level, this);
    }
}
