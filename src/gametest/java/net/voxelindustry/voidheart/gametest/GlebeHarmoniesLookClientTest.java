package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.voxelindustry.voidheart.client.glebe.ClientHerbal;
import net.voxelindustry.voidheart.client.screen.HerbalScreen;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.Harmony;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;

import java.util.List;
import java.util.function.Function;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * How harmonies read. Before The Hidden Seed is studied neither the Herbal nor a scion tells of them, though one ripened is kept; studied, the Herbal's
 * third page shows it, the rest dark, a strain ripening with a new one says so over the hotbar, and its scion bears what it does. Then every habit's bloom
 * is captured by day and at night.
 */
public class GlebeHarmoniesLookClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    private static final Genome LANTERN = new Harmony.Chord(Harmony.FALSE_LANTERN, null).strain();
    private static final Genome PRICKLY = Harmony.WINDFALL.chords().stream().filter(chord -> chord.by() == Allele.THORNED).findFirst().orElseThrow().strain();

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                context.waitTicks(5);
                herbal(context, server);
                blooms(context, server);
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void herbal(ClientGameTestContext context, TestServerContext server)
    {
        var lantern = Harmony.FALSE_LANTERN.in(LANTERN);
        server.runOnServer(minecraft ->
        {
            Herbals.planted(player(minecraft), LANTERN, null);
            Herbals.ripened(minecraft, player(minecraft).getUUID(), LANTERN);
        });
        waitForClient(context, 40, "a harmony ripened wasn't kept", minecraft -> ClientHerbal.get().found().contains(lantern));
        expect(!told(context, LANTERN).contains("Lantern"), "a scion told its harmony before The Hidden Seed was studied: " + told(context, LANTERN));
        open(context);
        expect(value(context, HerbalScreen::harmoniesTabMiddle) == null, "the harmonies' page shows before The Hidden Seed is studied");
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));

        server.runCommand("execute as @a run voidheart research grant voidheart:the_hidden_seed");
        waitForClient(context, 60, "the research never reached the client", minecraft -> ClientHerbal.seesHidden());
        expect(told(context, LANTERN).contains("Lantern"), "a scion doesn't tell its harmony once studied: " + told(context, LANTERN));
        expect(told(context, PRICKLY).contains("pull together"), "a scion with a harmony not found yet doesn't hint of it: " + told(context, PRICKLY));

        // Ripened on the ground, a strain with a new one says so
        server.runCommand("fill -2 " + GROUND + " -2 2 " + GROUND + " 2 grass_block");
        tp(server, 0.5, CELL, -5.5);
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            Herbals.planted(player(minecraft), PRICKLY, null);
            state.plant(level, PRICKLY, new BlockPos(0, CELL, 0), player(minecraft).getUUID());
            state.grow(level, 40);
        });
        waitForClient(context, 60, "nothing over the hotbar told of a new harmony", minecraft -> overlay(minecraft).contains("Written in your Herbal"));
        context.takeScreenshot("harmony-overlay");

        var more = List.of(Harmony.WINDFALL.chords().getFirst(), Harmony.WINDFALL.chords().get(1), Harmony.GREAT_BLOOM.chords().getFirst(),
                Harmony.THISTLE.chords().get(3), Harmony.BEZOAR.chords().getFirst(), Harmony.DISTILLATE.chords().get(5), Harmony.LARDER_TRUNK.chords().getFirst());
        server.runOnServer(minecraft ->
        {
            for (var chord : more)
            {
                Herbals.planted(player(minecraft), chord.strain(), null);
                Herbals.ripened(minecraft, player(minecraft).getUUID(), chord.strain());
            }
        });
        waitForClient(context, 40, "the harmonies ripened weren't all written", minecraft -> ClientHerbal.get().found().containsAll(more));

        open(context);
        click(context, value(context, HerbalScreen::harmoniesTabMiddle));
        context.takeScreenshot("harmonies-none-picked");
        click(context, value(context, screen -> screen.harmonyMiddle(Harmony.WINDFALL)));
        context.takeScreenshot("harmonies-windfall");
        click(context, value(context, screen -> screen.harmonyMiddle(Harmony.FALSE_LANTERN)));
        context.takeScreenshot("harmonies-false-lantern");
        click(context, value(context, screen -> screen.harmonyMiddle(Harmony.VESPER_LAMP)));
        context.takeScreenshot("harmonies-unfound");

        // The arrows reach every one, each in view, in the smallest window
        resize(context, 854, 480, 2);
        for (int i = 0; i < Harmony.values().length; i++)
            context.getInput().pressKey(InputConstants.KEY_LEFT);
        for (var harmony : Harmony.values())
        {
            expect(value(context, HerbalScreen::pickedHarmony) == harmony, "the arrows came to " + value(context, HerbalScreen::pickedHarmony) + " and not " + harmony);
            expect(value(context, screen -> screen.inList(screen.harmonyMiddle(harmony))), harmony + " was picked out of view");
            if (harmony == Harmony.DISTILLATE)
                context.takeScreenshot("harmonies-small");
            context.getInput().pressKey(InputConstants.KEY_RIGHT);
        }
        resize(context, 640, 480, 2);
        context.takeScreenshot("harmonies-narrow");
        resize(context, 1920, 1080, 3);
        context.takeScreenshot("harmonies-large");
        resize(context, 1280, 720, 2);
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));

        // Its scion's tooltip as a player reads it, in the pack a survival player opens
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(20, ScionItem.of(Harmony.GREAT_BLOOM.chords().getFirst().strain())));
        context.waitTicks(3);
        context.runOnClient(minecraft -> minecraft.gui.setScreen(new InventoryScreen(minecraft.player)));
        context.waitTicks(3);
        hover(context, new int[] { 320 - 88 + 8 + 2 * 18 + 8, 180 - 83 + 102 + 8 });
        context.takeScreenshot("harmony-scion-tooltip");
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        server.runCommand("gamemode creative @a");
        server.runCommand("clear @a");
        server.runCommand("fill -4 " + CELL + " -4 4 " + (CELL + 1) + " 4 air");
    }

    private static void blooms(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 30.5, CELL + 6, -12.5);
        context.waitTicks(20);
        var habits = new Allele[] { Allele.CARPET, Allele.STALK, Allele.ROOT, Allele.CANOPY, Allele.CREEPER };
        server.runCommand("fill 14 " + GROUND + " -5 58 " + GROUND + " 5 grass_block");
        server.runCommand("fill 53 " + GROUND + " 1 57 " + (CELL + 5) + " 1 dirt");
        server.runCommand("fill 53 " + (CELL + 6) + " -3 57 " + (CELL + 6) + " 1 dirt");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            for (int i = 0; i < habits.length; i++)
            {
                var genome = Genome.pure(habits[i], Allele.SESSILE, Allele.LIGHT, Allele.ESSENCE, Allele.INERT, Allele.YIELDS, Allele.FIXED);
                int y = habits[i] == Allele.ROOT ? GROUND : habits[i] == Allele.CANOPY ? CELL + 2 : habits[i] == Allele.CREEPER ? CELL + 2 : CELL;
                var at = new BlockPos(15 + 10 * i, y, 0);
                expect(state.holds(level, at, habits[i], player(minecraft).getUUID()), "nothing holds a " + habits[i] + " at " + at);
                int id = state.plant(level, genome, at, player(minecraft).getUUID()).id();
                state.grow(level, 160);
                expect(state.glebe().ripe(id).length == 1, "a " + habits[i] + " clump raised " + state.glebe().ripe(id).length + " blooms");
            }
        });
        context.waitTicks(10);
        hideGui(context, true);
        for (var time : new String[] { "noon", "midnight" })
        {
            freezeTime(server, time);
            context.waitTicks(5);
            for (int i = 0; i < habits.length; i++)
            {
                double x = 15.5 + 10 * i;
                double up = habits[i] == Allele.CANOPY ? 1.2 : habits[i] == Allele.CREEPER ? 2.5 : 0.3;
                aimFrom(context, server, x - 1.6, CELL + (habits[i] == Allele.CANOPY ? 0.2 : 1.4), -3.4, x, CELL + up, 0.4);
                context.takeScreenshot("glebe-bloom-" + habits[i].name().toLowerCase(java.util.Locale.ROOT) + "-" + time);
            }
        }
    }

    private static void open(ClientGameTestContext context)
    {
        context.runOnClient(minecraft -> minecraft.gui.setScreen(new HerbalScreen(null)));
        context.waitTicks(3);
    }

    private static <T> T value(ClientGameTestContext context, Function<HerbalScreen, T> read)
    {
        return context.computeOnClient(minecraft -> read.apply((HerbalScreen) minecraft.gui.screen()));
    }

    /** What a strain's scion tells on the client, its lines run together. */
    private static String told(ClientGameTestContext context, Genome strain)
    {
        return context.computeOnClient(minecraft -> String.join(" | ", ScionItem.of(strain)
                .getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL).stream().map(line -> line.getString()).toList()));
    }
}
