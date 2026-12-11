package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.AmbientAdditionsSettings;
import net.minecraft.world.attribute.AmbientMoodSettings;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.voxelindustry.voidheart.common.content.underway.SecurityBalance;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.voxelindustry.voidheart.common.energy.storage.RubrumBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayFort;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNode;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPropSpot;
import net.voxelindustry.voidheart.common.world.underway.UnderwayRuin;
import net.voxelindustry.voidheart.common.world.underway.UnderwaySection;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Underway has its own air: standing in a fort, the client's ambient sounds are its loop, mood and additions, and its loop starts playing. A dark
 * section is quiet; given a cell, its boiler throbs and its breaker cabinet hums, and pulled from it they fall quiet again. Every sound picks a file.
 */
public class UnderwayAmbienceClientTest implements FabricClientGameTest
{
    private static final int SEARCH = 12;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int LOOP_TIMEOUT_TICKS = 200;
    private static final int SOUND_DRAWS = 64;
    /** Longer than a whole round of the hum, so every machine near the player has had its beat. */
    private static final int HUM_ROUND = SecurityBalance.HUM_EVERY + 40;

    private static final Set<Identifier> HEARD = ConcurrentHashMap.newKeySet();

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode spectator @a");
            context.waitTicks(20);

            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
            try
            {
                context.runOnClient(UnderwayAmbienceClientTest::checkSoundsResolve);

                var fort = server.computeOnServer(minecraft -> findStation(VoidDaedalus.level(minecraft).getSeed()));
                var boiler = spot(fort, UnderwayProp.BOILER);
                var section = UnderwaySection.at(boiler.y());
                var cabinet = fort.cabinet(section);
                var key = new UnderwaySecurity.Key(fort.pos().x(), fort.pos().z(), section);
                var boilerAt = at(fort, boiler);
                var cabinetAt = at(fort, cabinet);
                System.out.println("[UnderwayAmbience] " + fort.node() + " under " + fort.pos() + ": its boiler at " + boilerAt.toShortString() + " and its " + section
                        + " cabinet at " + cabinetAt.toShortString());

                int x0 = fort.pos().originX();
                int z0 = fort.pos().originZ();
                server.runCommand("execute in voidheart:daedalus run forceload add " + x0 + " " + z0 + " " + (x0 + DistrictPos.SIZE - 1) + " " + (z0 + DistrictPos.SIZE - 1));
                standAt(server, boilerAt);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                expectAir(context);

                // Dark, the boiler is still
                HEARD.clear();
                context.waitTicks(HUM_ROUND);
                expect(!HEARD.contains(VoidHeartSounds.UNDERWAY_MACHINE_THROB.location()), "A dark section's boiler throbbed");

                // A cell sets it throbbing, and the cabinet humming
                server.runOnServer(minecraft -> UnderwaySecurity.of(VoidDaedalus.level(minecraft)).insertCell(VoidDaedalus.level(minecraft), key, RubrumBalance.CELL_CAPACITY));
                waitForClient(context, HUM_ROUND, "The boiler of a live section never throbbed", minecraft -> HEARD.contains(VoidHeartSounds.UNDERWAY_MACHINE_THROB.location()));
                HEARD.clear();
                standAt(server, cabinetAt);
                waitForClient(context, HUM_ROUND, "The cabinet of a live section never hummed", minecraft -> HEARD.contains(VoidHeartSounds.UNDERWAY_CABINET_HUM.location()));

                // Its cell pulled, it falls quiet
                server.runOnServer(minecraft -> UnderwaySecurity.of(VoidDaedalus.level(minecraft)).removeCell(VoidDaedalus.level(minecraft), key));
                context.waitTicks(5);
                HEARD.clear();
                context.waitTicks(HUM_ROUND);
                expect(!HEARD.contains(VoidHeartSounds.UNDERWAY_CABINET_HUM.location()), "The cabinet hummed on after its cell was pulled");
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
                server.runCommand("execute in voidheart:daedalus run forceload remove all");
                server.runCommand("gamemode creative @a");
                server.runCommand("execute as @a run voidheart daedalus leave");
                context.waitTicks(10);
            }
        }
    }

    private static void checkSoundsResolve(Minecraft minecraft)
    {
        var random = RandomSource.create(17);
        var ambience = VoidHeartSounds.UNDERWAY;
        for (var event : List.of(ambience.loop(), ambience.mood(), ambience.additions(), VoidHeartSounds.UNDERWAY_CABINET_HUM, VoidHeartSounds.UNDERWAY_MACHINE_THROB))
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

    private static void expectAir(ClientGameTestContext context)
    {
        var ambience = VoidHeartSounds.UNDERWAY;
        waitForClient(context, LOOP_TIMEOUT_TICKS, "The air in the Underway should be " + ambience.loop().location(), minecraft ->
                minecraft.level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_SOUNDS, minecraft.player.position()).loop()
                        .map(loop -> loop.value() == ambience.loop()).orElse(false));
        var sounds = context.computeOnClient(minecraft -> minecraft.level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_SOUNDS, minecraft.player.position()));
        SoundEvent mood = sounds.mood().map(AmbientMoodSettings::soundEvent).map(holder -> holder.value()).orElse(null);
        expect(mood == ambience.mood(), "The mood in the Underway should be " + ambience.mood().location() + ", found " + (mood == null ? "none" : mood.location()));
        var additions = sounds.additions().stream().map(AmbientAdditionsSettings::soundEvent).map(holder -> holder.value()).toList();
        expect(additions.equals(List.of(ambience.additions())), "The additions in the Underway should be " + ambience.additions().location() + ", found " + additions);
        waitForClient(context, LOOP_TIMEOUT_TICKS, "The loop " + ambience.loop().location() + " should start playing in the Underway",
                minecraft -> HEARD.contains(ambience.loop().location()));
    }

    private static void standAt(TestServerContext server, BlockPos near)
    {
        server.runCommand("execute in voidheart:daedalus run tp @a " + (near.getX() + 0.5) + " " + (near.getY() + 1) + " " + (near.getZ() + 0.5));
    }

    private static BlockPos at(UnderwayFort fort, UnderwayPropSpot spot)
    {
        return new BlockPos(fort.frame().x(spot.along(), spot.across()), spot.y(), fort.frame().z(spot.along(), spot.across()));
    }

    private static UnderwayPropSpot spot(UnderwayFort fort, UnderwayProp prop)
    {
        return fort.props().stream().filter(spot -> spot.prop() == prop).findFirst().orElseThrow(() -> new AssertionError("The fort under " + fort.pos() + " has no " + prop));
    }

    /** @return the nearest dry station with a boiler, whose cells are not sealed, so a cell gives a section power and pulling it takes it away */
    private static UnderwayFort findStation(long seed)
    {
        for (int radius = 0; radius <= SEARCH; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    var fort = UnderwayPlans.fort(seed, new DistrictPos(x, z));
                    if (fort.node() == UnderwayNode.STATION && fort.ruin() == UnderwayRuin.DRY && fort.props().stream().anyMatch(spot -> spot.prop() == UnderwayProp.BOILER))
                        return fort;
                }
            }
        }
        throw new AssertionError("No dry station with a boiler within " + SEARCH + " districts");
    }
}
