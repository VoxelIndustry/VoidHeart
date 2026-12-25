package net.voxelindustry.voidheart.client.palatine;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.voxelindustry.voidheart.client.render.palatine.PalatineHorizon;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.HorizonKey;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBreath;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

/**
 * The halls' breath on this client: its phase where the camera stands, which the land's pass and the horizon draw from, held still at one phase while
 * review asks it to be, and the swell sounded as each wave reaches the player, starting a little before so it swells with the light.
 */
public final class PalatineBreathClient
{
    /** Seconds between two readings of the halls' clock past which they are not taken as one stretch, so a jump in game time sounds nothing. */
    private static final double MOST_BETWEEN = 1;

    private static float held = -1;
    private static double lastHeard = Double.NaN;
    private static int swells;

    private PalatineBreathClient()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(HorizonKey.BreathHold.TYPE, (payload, context) -> held = payload.phase());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() ->
        {
            held = -1;
            lastHeard = Double.NaN;
        }));
        ClientTickEvents.END_CLIENT_TICK.register(PalatineBreathClient::tick);
    }

    /** How many swells were sounded, for tests. */
    public static int swells()
    {
        return swells;
    }

    private static boolean inHalls(Minecraft minecraft)
    {
        return minecraft.level != null && minecraft.level.dimension() == VoidPalatine.WORLD_KEY && PalatineHorizon.known();
    }

    /** The phase where the camera stands, or NaN outside the halls. */
    public static double cameraPhase(double x, double z, float partialTick)
    {
        var minecraft = Minecraft.getInstance();
        if (!inHalls(minecraft))
            return Double.NaN;
        if (held >= 0)
            return held;
        return PalatineBreath.phase(PalatineBreath.along(PalatineHorizon.key(), x, z), PalatineBreath.seconds(minecraft.level.getGameTime(), partialTick));
    }

    private static void tick(Minecraft minecraft)
    {
        // Whoever leaves the halls and comes back finds them breathing again
        if (minecraft.level != null && minecraft.level.dimension() != VoidPalatine.WORLD_KEY)
            held = -1;
        var player = minecraft.player;
        if (player == null || !inHalls(minecraft) || held >= 0)
        {
            lastHeard = Double.NaN;
            return;
        }
        double heard = PalatineBreath.seconds(minecraft.level.getGameTime(), 0) + PalatineBreath.SOUND_LEAD;
        double along = PalatineBreath.along(PalatineHorizon.key(), player.getX(), player.getZ());
        if (!Double.isNaN(lastHeard) && heard > lastHeard && heard - lastHeard <= MOST_BETWEEN && PalatineBreath.reaches(along, lastHeard, heard))
        {
            minecraft.getSoundManager().play(SimpleSoundInstance.forAmbientAddition(VoidHeartSounds.PALATINE_BREATH));
            swells++;
        }
        lastHeard = heard;
    }
}
