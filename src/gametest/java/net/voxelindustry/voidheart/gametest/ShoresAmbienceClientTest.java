package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.AmbientAdditionsSettings;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresBiomeSource;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Each dominion's own air: over the coast's wind, gusts, bells and drums, the biome of the pilgrim holding it adds its pilgrim's work, and the sealed
 * dominion, with no muster, keeps only the wind and its gusts. Walks every dominion's landing, checks its biome binds that air, and draws every sound
 * the airs name until each file they can pick is found.
 */
public class ShoresAmbienceClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int SOUND_DRAWS         = 64;

    private static final Map<ShoresPilgrim, SoundEvent> AIRS = new EnumMap<>(ShoresPilgrim.class);

    static
    {
        AIRS.put(ShoresPilgrim.WEEPER, VoidHeartSounds.SHORES_WEEPER);
        AIRS.put(ShoresPilgrim.FERRYMAN, VoidHeartSounds.SHORES_FERRYMAN);
        AIRS.put(ShoresPilgrim.LAMPLIGHTER, VoidHeartSounds.SHORES_LAMPLIGHTER);
        AIRS.put(ShoresPilgrim.TALLYMAN, VoidHeartSounds.SHORES_TALLYMAN);
        AIRS.put(ShoresPilgrim.ALMONER, VoidHeartSounds.SHORES_ALMONER);
        AIRS.put(ShoresPilgrim.THURIFER, VoidHeartSounds.SHORES_THURIFER);
        AIRS.put(ShoresPilgrim.PRECENTOR, VoidHeartSounds.SHORES_PRECENTOR);
    }

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            context.runOnClient(ShoresAmbienceClientTest::checkSoundsResolve);
            try
            {
                var heard = new HashSet<ShoresPilgrim>();
                for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
                {
                    server.runCommand("execute as @a run voidheart shores enter " + dominion);
                    context.waitTicks(SETTLE_TICKS);
                    world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                    server.runCommand("gamemode spectator @a");
                    heard.add(checkDominion(context, dominion));
                }
                if (heard.size() != ShoresPilgrim.values().length)
                    throw new AssertionError("Every pilgrim's dominion should have been walked, found " + heard);
            }
            finally
            {
                server.runCommand("execute as @a run voidheart shores leave");
                context.waitTicks(10);
            }
        }
    }

    /** The landing's biome names the pilgrim holding the dominion, and its air must be the coast's with that pilgrim's own added. */
    private static ShoresPilgrim checkDominion(ClientGameTestContext context, int dominion)
    {
        var pilgrim = context.computeOnClient(minecraft ->
        {
            var biome = minecraft.level.getBiome(minecraft.player.blockPosition());
            for (var each : ShoresPilgrim.values())
            {
                if (biome.is(ShoresBiomeSource.key(each)))
                    return each;
            }
            return null;
        });
        if (pilgrim == null)
            throw new AssertionError("Dominion " + dominion + "'s landing should lie in a Shores biome");

        var expected = new ArrayList<SoundEvent>();
        expected.add(VoidHeartSounds.SHORES_GUST);
        if (pilgrim != ShoresPilgrim.SEALED)
        {
            expected.add(VoidHeartSounds.SHORES_BELLS);
            expected.add(VoidHeartSounds.SHORES_DRUMS);
            expected.add(AIRS.get(pilgrim));
        }
        var sounds = context.computeOnClient(minecraft -> minecraft.level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_SOUNDS, minecraft.player.position()));
        var loop = sounds.loop().map(holder -> holder.value()).orElse(null);
        if (loop != VoidHeartSounds.SHORES_WIND)
            throw new AssertionError("The " + pilgrim + "'s dominion should loop the wind, found " + (loop == null ? "none" : loop.location()));
        var additions = sounds.additions().stream().map(AmbientAdditionsSettings::soundEvent).map(holder -> holder.value()).toList();
        if (!additions.equals(expected))
            throw new AssertionError("The " + pilgrim + "'s dominion should add " + names(expected) + ", found " + names(additions));
        return pilgrim;
    }

    private static void checkSoundsResolve(Minecraft minecraft)
    {
        var random = RandomSource.create(17);
        var all = new ArrayList<>(AIRS.values());
        all.addAll(List.of(VoidHeartSounds.SHORES_WIND, VoidHeartSounds.SHORES_GUST, VoidHeartSounds.SHORES_BELLS, VoidHeartSounds.SHORES_DRUMS));
        for (var event : all)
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

    private static List<Identifier> names(List<SoundEvent> events)
    {
        return events.stream().map(SoundEvent::location).toList();
    }
}
