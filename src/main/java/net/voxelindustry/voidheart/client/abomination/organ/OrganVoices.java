package net.voxelindustry.voidheart.client.abomination.organ;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganPipes;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * The organs this client hears, each one mixer sounding through one streamed sound. A sound the engine drops while its mixer still has keys to sound,
 * as when its reads fall behind in a stutter, is started again on the same mixer.
 */
public final class OrganVoices
{
    private static final int RETRY_TICKS = 10;

    private static final Map<BlockPos, Organ> ORGANS = new HashMap<>();

    private static final class Organ
    {
        private final OrganMixer mixer = new OrganMixer();

        private @Nullable OrganSound sound;
        private int                  wait;
    }

    private OrganVoices()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(OrganPipes.Payload.TYPE, (payload, context) -> strike(context.client(), payload));
        ClientTickEvents.END_CLIENT_TICK.register(OrganVoices::tick);
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> clear(client));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> clear(client)));
    }

    private static void strike(Minecraft minecraft, OrganPipes.Payload payload)
    {
        var organ = ORGANS.get(payload.organ());
        if (organ == null || organ.mixer.finished())
        {
            if (organ != null && organ.sound != null)
                minecraft.getSoundManager().stop(organ.sound);
            organ = new Organ();
            ORGANS.put(payload.organ(), organ);
        }
        organ.mixer.strike(payload.tick(), payload.ranks(), payload.keys().stream().map(OrganPipes.Key::note).toList());
        if (organ.sound == null)
            play(minecraft, payload.organ(), organ);
    }

    private static void tick(Minecraft minecraft)
    {
        var sounds = minecraft.getSoundManager();
        ORGANS.entrySet().removeIf(entry ->
        {
            var organ = entry.getValue();
            if (organ.mixer.finished())
            {
                if (organ.sound != null)
                    organ.sound.end();
                return true;
            }
            if ((organ.sound == null || !sounds.isActive(organ.sound)) && --organ.wait <= 0)
                play(minecraft, entry.getKey(), organ);
            return false;
        });
    }

    private static void play(Minecraft minecraft, BlockPos console, Organ organ)
    {
        if (organ.sound != null)
            organ.sound.stream().drop();
        organ.sound = new OrganSound(console, new OrganStream(organ.mixer));
        organ.wait = RETRY_TICKS;
        minecraft.getSoundManager().play(organ.sound);
    }

    private static void clear(Minecraft minecraft)
    {
        for (var organ : ORGANS.values())
            if (organ.sound != null)
            {
                organ.sound.stream().drop();
                minecraft.getSoundManager().stop(organ.sound);
            }
        ORGANS.clear();
    }

    /** For tests: whether this client is sounding an organ's pipes, the engine reading them from its mixer. */
    public static boolean sounding(BlockPos console)
    {
        var organ = ORGANS.get(console);
        return organ != null && organ.sound != null && organ.mixer.begun() && Minecraft.getInstance().getSoundManager().isActive(organ.sound);
    }
}
