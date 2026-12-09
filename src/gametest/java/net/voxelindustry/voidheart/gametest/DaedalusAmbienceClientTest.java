package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.AmbientAdditionsSettings;
import net.minecraft.world.attribute.AmbientMoodSettings;
import net.minecraft.world.attribute.AmbientSounds;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.Ambience;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Each Daedalus theme has its own air, and so do the chasms between districts: standing in one, the client's ambient sounds are that place's loop,
 * mood and additions, its loop starts playing, and crossing into a chasm starts the chasm's. Every sound they pick resolves to a file.
 */
public class DaedalusAmbienceClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int ARRIVAL_TICKS = 40;
    private static final int LOOP_TIMEOUT_TICKS = 200;
    // The biome loop's cross fade is 40 ticks
    private static final int LOOP_FADE_TICKS = 60;
    private static final int SOUND_DRAWS = 64;
    // High in the district, clear of its roofs' tiers, where nothing but the biome decides what is heard
    private static final int HEIGHT = DistrictPos.floorY(8) + 2;

    private static final Map<DaedalusTheme, Ambience> BY_THEME = Map.of(
            DaedalusTheme.ARCHIVE, VoidHeartSounds.DAEDALUS_ARCHIVE,
            DaedalusTheme.WARREN, VoidHeartSounds.DAEDALUS_WARREN,
            DaedalusTheme.GALLERY, VoidHeartSounds.DAEDALUS_GALLERY,
            DaedalusTheme.CISTERN, VoidHeartSounds.DAEDALUS_CISTERN,
            DaedalusTheme.STAIRWELL, VoidHeartSounds.DAEDALUS_STAIRWELL,
            DaedalusTheme.WRITHING, VoidHeartSounds.DAEDALUS_WRITHING);

    private static final Set<Identifier> HEARD = ConcurrentHashMap.newKeySet();

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode spectator @a");
            context.waitTicks(20);

            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
            try
            {
                context.runOnClient(DaedalusAmbienceClientTest::checkSoundsResolve);
                for (var theme : DaedalusTheme.values())
                    checkTheme(context, world, server, theme);
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
                server.runCommand("gamemode creative @a");
                server.runCommand("execute as @a run voidheart daedalus leave");
                context.waitTicks(10);
            }
        }
    }

    private static void checkSoundsResolve(Minecraft minecraft)
    {
        var random = RandomSource.create(17);
        var all = new java.util.ArrayList<>(BY_THEME.values());
        all.add(VoidHeartSounds.DAEDALUS_CHASM);
        for (var ambience : all)
        {
            for (var event : new SoundEvent[] { ambience.loop(), ambience.mood(), ambience.additions() })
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

    /**
     * Arrives on the district's bridge, which spans a chasm, then floats into the district: each place's air must be bound and its loop start.
     */
    private static void checkTheme(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, DaedalusTheme theme)
    {
        var district = server.computeOnServer(minecraft -> VoidDaedalus.visit(player(minecraft), theme));
        context.waitTicks(ARRIVAL_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        var onBridge = context.computeOnClient(minecraft -> minecraft.player.blockPosition());
        if (!DistrictPos.isInsideDistrict(onBridge.getX(), onBridge.getZ()))
            expectAir(context, VoidHeartSounds.DAEDALUS_CHASM, "on the bridge to the " + theme + " district");

        var ambience = BY_THEME.get(theme);
        HEARD.clear();
        double middleX = district.originX() + DistrictPos.SIZE / 2.0;
        double middleZ = district.originZ() + DistrictPos.SIZE / 2.0;
        server.runCommand("execute as @a at @s run tp @s " + middleX + " " + HEIGHT + " " + middleZ);
        context.waitTicks(ARRIVAL_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        expectAir(context, ambience, "in the middle of the " + theme + " district");

        // Back out over the chasm beside it, which has its own loop. The chasm's last one fades out first, or it would only fade back in, unheard
        context.waitTicks(LOOP_FADE_TICKS);
        HEARD.clear();
        double chasmX = district.originX() + DistrictPos.SIZE + DistrictPos.CHASM / 2.0;
        server.runCommand("execute as @a at @s run tp @s " + chasmX + " " + HEIGHT + " " + middleZ);
        context.waitTicks(ARRIVAL_TICKS);
        expectAir(context, VoidHeartSounds.DAEDALUS_CHASM, "over the chasm east of the " + theme + " district");
    }

    private static void expectAir(ClientGameTestContext context, Ambience ambience, String where)
    {
        waitForClient(context, LOOP_TIMEOUT_TICKS, "The air " + where + " should be " + ambience.loop().location(), minecraft ->
        {
            AmbientSounds sounds = minecraft.level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_SOUNDS, minecraft.player.position());
            return sounds.loop().map(loop -> loop.value() == ambience.loop()).orElse(false);
        });
        var sounds = context.computeOnClient(minecraft -> minecraft.level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_SOUNDS, minecraft.player.position()));
        var mood = sounds.mood().map(AmbientMoodSettings::soundEvent).map(holder -> holder.value()).orElse(null);
        if (mood != ambience.mood())
            throw new AssertionError("The mood " + where + " should be " + ambience.mood().location() + ", found " + (mood == null ? "none" : mood.location()));
        var additions = sounds.additions().stream().map(AmbientAdditionsSettings::soundEvent).map(holder -> holder.value()).toList();
        if (!additions.equals(java.util.List.of(ambience.additions())))
            throw new AssertionError("The additions " + where + " should be " + ambience.additions().location() + ", found " + additions);
        waitForClient(context, LOOP_TIMEOUT_TICKS, "The loop " + ambience.loop().location() + " should start playing " + where,
                minecraft -> HEARD.contains(ambience.loop().location()));
    }
}
