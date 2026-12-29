package net.voxelindustry.voidheart.client.shadowflesh;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.shadowflesh.ShadowFlesh;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * The rush of a cloud of Shadow Flesh, following it and swelling with its speed, gone soon after the cloud is.
 */
final class ShadowRushSound extends AbstractTickableSoundInstance
{
    private static final float  LOUDEST    = 0.5F;
    private static final double FULL_SPEED = 0.55;
    private static final float  EASE       = 0.2F;
    private static final float  SILENT     = 0.01F;

    private final Player player;

    private ShadowRushSound(Player player)
    {
        super(VoidHeartSounds.SHADOW_FLESH_RUSH, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.player = player;
        looping = true;
        volume = SILENT;
        follow();
    }

    static ShadowRushSound play(Minecraft minecraft, Player player)
    {
        var rush = new ShadowRushSound(player);
        minecraft.getSoundManager().play(rush);
        return rush;
    }

    /** Whether this rush is still this very player's, and swells again by itself if they are a cloud once more. */
    boolean follows(Player player)
    {
        return this.player == player && !isStopped();
    }

    @Override
    public void tick()
    {
        boolean cloud = !player.isRemoved() && !player.isInvisible() && ShadowFlesh.isCloud(player);
        double speed = Math.sqrt(player.distanceToSqr(player.xo, player.yo, player.zo));
        float target = cloud ? LOUDEST * (float) Math.min(1, speed / FULL_SPEED) : 0;
        volume = Mth.lerp(EASE, volume, target);
        if (!cloud && volume < SILENT)
        {
            stop();
            return;
        }
        follow();
    }

    private void follow()
    {
        x = player.getX();
        y = player.getY() + player.getBbHeight() / 2;
        z = player.getZ();
    }
}
