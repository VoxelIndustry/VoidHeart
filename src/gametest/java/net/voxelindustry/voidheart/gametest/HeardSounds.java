package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Listens to what the client plays during a test, to check a machine is heard at each moment of its work. Close it in a finally block, since the
 * client and its sound manager are shared between tests.
 */
final class HeardSounds implements AutoCloseable
{
    private static final int SOUND_DRAWS = 50;

    private final ClientGameTestContext context;
    private final Set<Identifier>       heard    = ConcurrentHashMap.newKeySet();
    private final Map<Identifier, List<Float>> pitches = new ConcurrentHashMap<>();
    private final SoundEventListener    listener = (SoundInstance sound, WeighedSoundEvents events, float range) ->
    {
        heard.add(sound.getIdentifier());
        pitches.computeIfAbsent(sound.getIdentifier(), first -> new CopyOnWriteArrayList<>()).add(sound.getPitch());
    };

    private HeardSounds(ClientGameTestContext context)
    {
        this.context = context;
    }

    /**
     * Starts listening, after checking each sound resolves to files the client has.
     */
    static HeardSounds listen(ClientGameTestContext context, List<SoundEvent> sounds)
    {
        context.runOnClient(minecraft -> checkResolve(minecraft, sounds));
        var log = new HeardSounds(context);
        context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(log.listener));
        return log;
    }

    void expect(List<SoundEvent> sounds, String where)
    {
        var missing = sounds.stream().map(SoundEvent::location).filter(location -> !heard.contains(location)).toList();
        if (!missing.isEmpty())
            throw new AssertionError("Never heard " + missing + " during " + where);
    }

    /** Every time a sound was heard since listening began or it was last forgotten, by its pitch. */
    List<Float> pitches(SoundEvent sound)
    {
        return List.copyOf(pitches.getOrDefault(sound.location(), List.of()));
    }

    void forget()
    {
        heard.clear();
        pitches.clear();
    }

    void waitFor(SoundEvent sound, int ticks, String message)
    {
        // waitFor throws its own bare timeout, which would hide what was never heard
        try
        {
            context.waitFor(minecraft -> heard.contains(sound.location()), ticks);
        }
        catch (AssertionError timedOut)
        {
            throw new AssertionError(message, timedOut);
        }
    }

    @Override
    public void close()
    {
        context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
    }

    private static void checkResolve(Minecraft minecraft, List<SoundEvent> sounds)
    {
        var random = RandomSource.create(11);
        for (var event : sounds)
        {
            var events = minecraft.getSoundManager().getSoundEvent(event.location());
            if (events == null)
                throw new AssertionError("The client does not know the sound " + event.location());
            var files = new HashSet<Identifier>();
            for (int draw = 0; draw < SOUND_DRAWS; draw++)
                files.add(events.getSound(random).getPath());
            for (var file : files)
            {
                if (minecraft.getResourceManager().getResource(file).isEmpty())
                    throw new AssertionError(event.location() + " picks the missing file " + file);
            }
        }
    }
}
