package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.voxelindustry.voidheart.common.content.star.Star;
import net.voxelindustry.voidheart.common.content.star.StarBalance;
import net.voxelindustry.voidheart.common.content.star.StarIgnition;
import net.voxelindustry.voidheart.common.content.star.StarMurmur;
import net.voxelindustry.voidheart.common.content.star.StarTrait;
import net.voxelindustry.voidheart.common.content.star.Stars;
import net.voxelindustry.voidheart.common.content.star.litany.MouthTear;
import net.voxelindustry.voidheart.common.content.star.nursery.KindlingLanceTile;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout;
import net.voxelindustry.voidheart.common.content.star.nursery.NurserySluiceTile;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A star is heard at each moment of its life: its seed's beam lighting, climbing and faltering, its opening, its murmur in each of its voices, what it is fed,
 * the thuds that hurry before it flares, the flare, and it settling after; and a Furious Sun Mouth at each jerk it tears by, bursting out, pouring, searing
 * the wall it lands on and shutting.
 */
public class StarSoundsClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;

    private static final List<SoundEvent> SOUNDS = List.of(VoidHeartSounds.NURSERY_FORMS, VoidHeartSounds.NURSERY_FAILS, VoidHeartSounds.KINDLING_LANCE_FIRES,
            VoidHeartSounds.KINDLING_LANCE_HUM, VoidHeartSounds.KINDLING_LANCE_FALTERS, VoidHeartSounds.STAR_SEEDED, VoidHeartSounds.STAR_KINDLED, VoidHeartSounds.STAR_SWALLOWS,
            VoidHeartSounds.STAR_FLARES, VoidHeartSounds.STAR_LINKED, VoidHeartSounds.STAR_BURNS, VoidHeartSounds.STAR_SEETHES, VoidHeartSounds.STAR_SINGS, VoidHeartSounds.STAR_FED,
            VoidHeartSounds.STAR_TREMBLES, VoidHeartSounds.STAR_SETTLES, VoidHeartSounds.STELLAR_FANG_RISES, VoidHeartSounds.STELLAR_FANG_LEAVES, VoidHeartSounds.STELLAR_FANG_STRIKES,
            VoidHeartSounds.STELLAR_FANG_GUTTERS, VoidHeartSounds.SUN_MOUTH_OPENS, VoidHeartSounds.SUN_MOUTH_TEARS, VoidHeartSounds.SUN_MOUTH_BURSTS, VoidHeartSounds.SUN_MOUTH_POURS,
            VoidHeartSounds.SUN_MOUTH_SEARS, VoidHeartSounds.SUN_MOUTH_SHUTS, VoidHeartSounds.SUN_MOUTH_BREAKS);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try (var heard = HeardSounds.listen(context, SOUNDS))
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runOnServer(minecraft -> knowledge(minecraft).attune(4));

                checkSeed(context, server, heard);
                checkVoices(context, server, heard);
                checkFlare(context, server, heard);
                checkMouth(context, server, heard);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static Star star(MinecraftServer minecraft)
    {
        return Stars.get(minecraft).of(player(minecraft).getUUID());
    }

    private static KindlingLanceTile lance(MinecraftServer minecraft)
    {
        for (var pos : BlockPos.betweenClosed(-14, Y - 2, -30, 14, Y + 10, 14))
        {
            BlockEntity tile = minecraft.overworld().getBlockEntity(pos);
            if (tile instanceof KindlingLanceTile lance)
                return lance;
        }
        throw new AssertionError("Expected a nursery built");
    }

    private static void checkSeed(ClientGameTestContext context, TestServerContext server, HeardSounds heard)
    {
        server.runCommand("execute as @p run tp @s 0.5 " + Y + " 0.5 180 0");
        context.waitTicks(3);
        server.runCommand("execute as @p at @s run voidheart star build");
        server.runCommand("execute as @p at @s run voidheart star seed");
        heard.waitFor(VoidHeartSounds.NURSERY_FORMS, 60, "The nursery formed unheard");
        server.runOnServer(minecraft -> lance(minecraft).setFree(true));
        heard.waitFor(VoidHeartSounds.KINDLING_LANCE_FIRES, 20, "Its beam lit unheard");
        heard.waitFor(VoidHeartSounds.KINDLING_LANCE_HUM, 100, "Its beam never hummed");
        float low = heard.pitches(VoidHeartSounds.KINDLING_LANCE_HUM).getLast();
        server.runOnServer(minecraft -> lance(minecraft).setFree(false));
        heard.waitFor(VoidHeartSounds.KINDLING_LANCE_FALTERS, 20, "Its beam faltered unheard");
        server.runOnServer(minecraft ->
        {
            star(minecraft).kindleTo(0.99, Stars.now(minecraft));
            lance(minecraft).setFree(true);
        });
        heard.forget();
        heard.waitFor(VoidHeartSounds.KINDLING_LANCE_HUM, 100, "Its beam never hummed again");
        expect(heard.pitches(VoidHeartSounds.KINDLING_LANCE_HUM).getLast() > low * 1.4F, "Expected the beam's hum to climb as the seed is kindled");
        heard.waitFor(VoidHeartSounds.STAR_KINDLED, StarBalance.KINDLING_TICKS / 100 + StarIgnition.OPENS + 20, "The star opened unheard");
        expect(heard.pitches(VoidHeartSounds.KINDLING_LANCE_FALTERS).isEmpty(), "Expected a beam that ends in a star not to be heard faltering");
    }

    private static void checkVoices(ClientGameTestContext context, TestServerContext server, HeardSounds heard)
    {
        heard.waitFor(VoidHeartSounds.STAR_BURNS, StarMurmur.MURMURS_EVERY + 10, "An even star never murmured");
        for (var voice : new double[] { 1, -1 })
        {
            heard.forget();
            server.runOnServer(minecraft -> star(minecraft).setTrait(StarTrait.VOICE, voice));
            heard.waitFor(voice > 0 ? VoidHeartSounds.STAR_SEETHES : VoidHeartSounds.STAR_SINGS, StarMurmur.MURMURS_EVERY + 10, "A star of voice " + voice + " never murmured so");
            expect(heard.pitches(VoidHeartSounds.STAR_BURNS).isEmpty(), "Expected it to murmur in one voice alone");
        }
    }

    /** Fed by all four sluices without a pause, as four relay routes would. */
    private static void checkFlare(ClientGameTestContext context, TestServerContext server, HeardSounds heard)
    {
        server.runOnServer(minecraft -> knowledge(minecraft).grant(KindlingLanceTile.BREEDING));
        heard.forget();
        int ticks = 0;
        while (heard.pitches(VoidHeartSounds.STAR_FLARES).isEmpty() && ticks++ < 400)
        {
            server.runOnServer(minecraft ->
            {
                var lance = lance(minecraft).getBlockPos();
                for (var side : Direction.Plane.HORIZONTAL)
                    if (minecraft.overworld().getBlockEntity(lance.offset(NurseryLayout.part(NurseryLayout.Kind.SLUICE, 1).offset(side))) instanceof NurserySluiceTile sluice)
                        sluice.receive(EssenceRegistry.FIERY, StarBalance.SLUICE_PASSES);
            });
            context.waitTick();
        }
        heard.expect(List.of(VoidHeartSounds.STAR_FED, VoidHeartSounds.STAR_TREMBLES, VoidHeartSounds.STAR_FLARES), "a star overfed for " + ticks + " ticks");
        var thuds = heard.pitches(VoidHeartSounds.STAR_TREMBLES);
        System.out.println("STAR flared after " + ticks + " ticks of four sluices, thudding " + thuds);
        expect(thuds.size() > 8 && thuds.getLast() > thuds.getFirst() * 1.4F, "Expected its thuds to hurry and climb, heard " + thuds);
        heard.forget();
        heard.waitFor(VoidHeartSounds.STAR_SETTLES, StarBalance.FLARE_TICKS + 20, "It settled unheard");
        expect(heard.pitches(VoidHeartSounds.STAR_TREMBLES).isEmpty(), "Expected no thud once it has flared");
    }

    private static void checkMouth(ClientGameTestContext context, TestServerContext server, HeardSounds heard)
    {
        server.runCommand("gamemode survival @a");
        server.runCommand("execute as @p run voidheart rune litany learn voidheart:furious_sun_mouth");
        FuriousSunMouthClientTest.reset(context, server);
        FuriousSunMouthClientTest.wall(server, 10);
        heard.forget();
        FuriousSunMouthClientTest.cast(context, server, 0.5, Y + 1.6, 9.5);
        heard.waitFor(VoidHeartSounds.SUN_MOUTH_BURSTS, 80, "It burst out unheard");
        heard.expect(List.of(VoidHeartSounds.SUN_MOUTH_OPENS), "a mouth opening");
        expect(heard.pitches(VoidHeartSounds.SUN_MOUTH_TEARS).size() == MouthTear.jerks(), "Expected each jerk heard once, heard " + heard.pitches(VoidHeartSounds.SUN_MOUTH_TEARS));
        heard.waitFor(VoidHeartSounds.SUN_MOUTH_SHUTS, 150, "It shut unheard");
        heard.expect(List.of(VoidHeartSounds.SUN_MOUTH_POURS, VoidHeartSounds.SUN_MOUTH_SEARS), "a mouth pouring on a wall");
    }
}
