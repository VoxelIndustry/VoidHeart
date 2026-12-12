package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

/** Where a Gunlayer's rangefinder looks, kept by the client alone: its turn and tilt toward the nearest player, eased a little each tick. */
public class GunlayerRangefinderTile extends BlockEntity
{
    /** How near a player must come before it turns to them. */
    public static final double WATCH_RANGE = 10;
    /** How fast it turns and tilts, in degrees a tick, and how far it tilts at most. */
    private static final float TURN_RATE = 9;
    private static final float TILT_RATE = 5;
    private static final float TILT_MAX = 40;
    /** Where its lenses stand over the block's floor. */
    public static final double HEAD_HEIGHT = 12 / 16.0;

    /** In degrees: its turn from north, clockwise seen from above, and its tilt, up positive. */
    public float yaw;
    public float yawO;
    public float pitch;
    public float pitchO;
    private boolean placed;
    private int watching = -1;

    public GunlayerRangefinderTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.GUNLAYER_RANGEFINDER, pos, state);
    }

    void clientTick(Level level, BlockState state)
    {
        float rest = state.getValue(GunlayerRangefinderBlock.FACING).toYRot() + 180;
        if (!placed)
        {
            placed = true;
            yaw = rest;
            yawO = rest;
        }
        yawO = yaw;
        pitchO = pitch;
        double x = worldPosition.getX() + 0.5;
        double y = worldPosition.getY() + HEAD_HEIGHT;
        double z = worldPosition.getZ() + 0.5;
        Player nearest = level.getNearestPlayer(x, y, z, WATCH_RANGE, player -> !player.isSpectator());
        float wantYaw = rest;
        float wantPitch = 0;
        if (nearest != null)
        {
            double dx = nearest.getX() - x;
            double dz = nearest.getZ() - z;
            double dy = nearest.getEyeY() - y;
            wantYaw = (float) (Mth.atan2(dx, -dz) * Mth.RAD_TO_DEG);
            wantPitch = Mth.clamp((float) (Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG), -TILT_MAX, TILT_MAX);
        }
        int now = nearest != null ? nearest.getId() : -1;
        // It clicks round as it ranges on someone new
        if (now != watching && now >= 0)
            level.playLocalSound(x, y, z, VoidHeartSounds.GUNLAYER_TROPHY_TURN, SoundSource.BLOCKS, 0.5F, 0.9F + level.getRandom().nextFloat() * 0.2F, false);
        watching = now;
        yaw += Mth.clamp(Mth.wrapDegrees(wantYaw - yaw), -TURN_RATE, TURN_RATE);
        pitch += Mth.clamp(wantPitch - pitch, -TILT_RATE, TILT_RATE);
    }
}
