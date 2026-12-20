package net.voxelindustry.voidheart.client.shores;

import net.voxelindustry.voidheart.common.content.armor.TideStride;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.shores.ShoresMobRenderers;
import net.voxelindustry.voidheart.client.render.shores.ShoresSkyRender;
import net.voxelindustry.voidheart.client.render.shores.ThroneSightRender;
import net.voxelindustry.voidheart.client.render.shores.HallTideRender;
import net.voxelindustry.voidheart.client.render.shores.CenserSmokeRender;
import net.voxelindustry.voidheart.client.render.shores.FretRender;
import net.voxelindustry.voidheart.client.render.shores.IncenseRender;
import net.voxelindustry.voidheart.client.render.shores.LampDarkRender;
import net.voxelindustry.voidheart.client.render.shores.TideRender;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.ShoresTideEffects;
import net.voxelindustry.voidheart.common.content.shores.mark.BarqueHolds;
import net.voxelindustry.voidheart.common.content.shores.mark.CenserSmokes;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Ferryman;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymanCurrent;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymansOar;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.ThroneVision;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

/**
 * The client's side of the Shores' weather: the clocks as the server last sent them, the tide drawing the player seaward, a Ferryman's current toward
 * it and its hall's tide toward the side walls, the tide's sounds, a swell growing through the minute before it rises and its surf breaking near the front while it is in, the Weeping's rain
 * ({@link WeepingWeather}) and the haze heard parting and closing on the vision over the sea.
 */
public final class ShoresClient
{
    /** How often the swell sounds through its minute, growing louder each time. */
    private static final int   SWELL_EVERY   = 8 * 20;
    private static final float SWELL_QUIET   = 0.25F;
    private static final float SWELL_LOUD    = 1F;
    /** How far inland the swell is still heard, fading to nothing there. */
    private static final int   SWELL_REACH   = ShoresTerrain.WAY;
    /** How near the front a player must be to hear its surf, and how often it breaks. */
    private static final int   SURF_REACH    = 40;
    private static final int   SURF_LEAST    = 50;
    private static final int   SURF_MOST     = 110;
    /** How far off a Ferryman's current may start and still reach the player: down the whole of its hall. */
    private static final double CURRENT_REACH = 64;

    /** How far south of the player the vision's sounds come from, over the sea. */
    private static final int    VISION_SOUND_SOUTH = 12;

    private static ShoresClocks.Times times = ShoresClocks.Times.NONE;
    private static boolean            synced;
    private static int                surfIn;
    /** The last vision whose opening and closing were heard, so each sounds once. */
    private static long               visionOpened = ThroneVision.NONE;
    private static long               visionClosed = ThroneVision.NONE;

    private ShoresClient()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(ShoresClocks.Sync.TYPE, (payload, context) ->
        {
            times = payload.times();
            synced = true;
            ShoresClocks.seenByClient(times);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ShoresClient::forget));
        ClientTickEvents.END_CLIENT_TICK.register(ShoresClient::tick);
        TideRender.register();
        HallTideRender.register();
        net.voxelindustry.voidheart.client.render.shores.BarqueHoldRender.register();
        LampDarkRender.register();
        IncenseRender.register();
        FretRender.register();
        CenserSmokeRender.register();
        WeepingWeather.register();
        ThroneSightRender.register();
        ShoresSkyRender.register();
        ShoresMobRenderers.register();
        TallyHud.register();
        BatonHud.register();
        ReliefReading.register();
        CoffleRopes.register();
        ShoreGulls.register();
        FlotsamCloth.register();
        net.voxelindustry.voidheart.client.render.shores.GullRender.register();
    }

    public static ShoresClocks.Times times()
    {
        return times;
    }

    /** Whether the server has sent its clocks since this connection began, so the tide and rain read from them are its own. */
    public static boolean synced()
    {
        return synced;
    }

    private static void forget()
    {
        times = ShoresClocks.Times.NONE;
        synced = false;
        ShoresClocks.seenByClient(times);
        WeepingWeather.forget();
        BarqueHolds.forget();
        CenserSmokes.forget();
        ShoreGulls.forget();
    }

    /** The tide drawing the player seaward, a Ferryman's current toward it, its hall's tide toward the side walls and a barque's hold's toward its stern. */
    private static void drawn(Minecraft minecraft, LocalPlayer player, double time, boolean wading)
    {
        if (!wading && ShoresTide.inTide(time, player.getY(), player.getZ()) && !player.isSpectator() && !player.getAbilities().flying)
            player.setDeltaMovement(player.getDeltaMovement().add(0, 0, ShoresTideEffects.PULL));
        for (var current : minecraft.level.getEntitiesOfClass(FerrymanCurrent.class, player.getBoundingBox().inflate(CURRENT_REACH)))
        {
            var pull = current.pull(player);
            if (pull != null)
                player.setDeltaMovement(player.getDeltaMovement().add(pull));
        }
        if (wading)
            return;
        for (var ferryman : minecraft.level.getEntitiesOfClass(Ferryman.class, player.getBoundingBox().inflate(CURRENT_REACH)))
        {
            var pull = ferryman.tidePull(player);
            if (pull != null)
                player.setDeltaMovement(player.getDeltaMovement().add(pull));
        }
        var held = BarqueHolds.pullOnClient(player, time);
        if (held != null)
            player.setDeltaMovement(player.getDeltaMovement().add(held));
    }

    /** The haze parting on the vision over the sea, heard as it opens, and its closing. */
    private static void visionSounds(Minecraft minecraft, LocalPlayer player, long gameTime)
    {
        long from = times.visionFrom();
        double age = ThroneVision.age(from, gameTime);
        if (age < 0 || age >= ThroneVision.LENGTH)
            return;
        if (from != visionOpened && age < ThroneVision.PART)
        {
            visionOpened = from;
            minecraft.getSoundManager().play(new SimpleSoundInstance(VoidHeartSounds.SHORES_VISION, SoundSource.AMBIENT, 1, 1, player.getRandom(),
                    player.getX(), player.getY() + VISION_SOUND_SOUTH, player.getZ() + VISION_SOUND_SOUTH));
        }
        if (from != visionClosed && age >= ThroneVision.LENGTH - ThroneVision.CLOSE)
        {
            visionClosed = from;
            minecraft.getSoundManager().play(new SimpleSoundInstance(VoidHeartSounds.SHORES_VISION_CLOSE, SoundSource.AMBIENT, 1, 1, player.getRandom(),
                    player.getX(), player.getY() + VISION_SOUND_SOUTH, player.getZ() + VISION_SOUND_SOUTH));
        }
    }

    private static void tick(Minecraft minecraft)
    {
        var player = minecraft.player;
        if (!synced || player == null || minecraft.level == null || minecraft.isPaused() || minecraft.level.dimension() != VoidShores.WORLD_KEY)
            return;
        WeepingWeather.tick(minecraft.level, player.getX());
        PilgrimBlood.tick(minecraft);
        long gameTime = minecraft.level.getGameTime();
        double time = times.tide(gameTime);

        // The Ferryman's Oar keeps its carrier from every draw of the tide, and bears them over it while they sprint
        FerrymansOar.tickClient(player);
        // A frame wading the shallows on Firmament legs is drawn by no tide, though the Ferryman's current still takes it
        if (!FerrymansOar.undrawn(player))
            drawn(minecraft, player, time, TideStride.wading(player));

        double inland = -player.getZ();
        long tideTime = (long) time;
        if (ShoresTide.swelling(tideTime) && Math.floorMod(ShoresTide.inCycle(tideTime) - (ShoresTide.LOW - ShoresTide.SWELL_LEAD), (long) SWELL_EVERY) == 0
            && inland < SWELL_REACH)
        {
            float into = (float) (ShoresTide.inCycle(tideTime) - (ShoresTide.LOW - ShoresTide.SWELL_LEAD)) / ShoresTide.SWELL_LEAD;
            float volume = Mth.lerp(into, SWELL_QUIET, SWELL_LOUD) * (float) Math.clamp(1 - inland / SWELL_REACH, 0, 1);
            minecraft.getSoundManager().play(new SimpleSoundInstance(VoidHeartSounds.SHORES_SWELL, SoundSource.AMBIENT, volume, 1,
                    player.getRandom(), player.getX(), player.getY(), player.getZ() + 24));
        }

        visionSounds(minecraft, player, gameTime);

        double front = TideRender.front(time, player.getX());
        if (ShoresTide.line(time) > 0 && Math.abs(inland - front) < SURF_REACH && --surfIn <= 0)
        {
            surfIn = Mth.nextInt(player.getRandom(), SURF_LEAST, SURF_MOST);
            double x = player.getX() + player.getRandom().nextGaussian() * 6;
            minecraft.getSoundManager().play(new SimpleSoundInstance(VoidHeartSounds.SHORES_SURF, SoundSource.AMBIENT, 0.8F,
                    0.9F + player.getRandom().nextFloat() * 0.2F, player.getRandom(), x, TideRender.SURFACE, -TideRender.front(time, x)));
        }
    }
}
