package net.voxelindustry.voidheart.client.palatine;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.voxelindustry.voidheart.client.render.palatine.PalatineHorizon;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.ConfluenceBeat;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBreath;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.List;

/**
 * Which confluences lie round this client's player, worked out from the key off the game's thread as they move, and the sound of the near ones' beat.
 */
public final class ConfluenceBeatClient
{
    /** How far round the player confluences are kept, past what the land draws, and how far they move before they are looked for again. */
    private static final int REACH = 448;
    private static final int MOVED = 96;
    /** How near a confluence's beat is heard, and how loud, which carries it as far. */
    private static final double HEARD = 72;
    private static final float VOLUME = 4.5F;

    private static final PalatineSeeker<ConfluenceBeat.Heart> HEARTS = new PalatineSeeker<>("confluences", REACH, MOVED, ConfluenceBeat::near);
    private static double lastSeconds;

    private ConfluenceBeatClient()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(ConfluenceBeatClient::tick);
    }

    /** The confluences round the player, none until they have been worked out. */
    public static List<ConfluenceBeat.Heart> hearts()
    {
        return HEARTS.found();
    }

    private static void tick(Minecraft minecraft)
    {
        var player = minecraft.player;
        var level = minecraft.level;
        if (player == null || level == null || level.dimension() != VoidPalatine.WORLD_KEY || !PalatineHorizon.known())
            return;
        HEARTS.tick(minecraft);

        double seconds = PalatineBreath.seconds(level.getGameTime(), 0);
        for (var heart : hearts())
        {
            // A clock set back or on rings nothing
            if (seconds > lastSeconds && seconds - lastSeconds < 1 && heart.beats(seconds) != heart.beats(lastSeconds)
                    && player.distanceToSqr(heart.x(), heart.y(), heart.z()) <= HEARD * HEARD)
                level.playLocalSound(heart.x(), heart.y(), heart.z(), VoidHeartSounds.PALATINE_CONFLUENCE_BEAT, SoundSource.AMBIENT, VOLUME, 1, false);
        }
        lastSeconds = seconds;
    }
}
