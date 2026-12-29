package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.DyeColor;
import net.voxelindustry.voidheart.client.glebe.ClientHerbal;
import net.voxelindustry.voidheart.client.screen.HerbalScreen;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import net.voxelindustry.voidheart.common.content.glebe.herbal.MarginNote;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthCommands;

import java.util.HashSet;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What a garden showing Teeming does to those round it: from one lineage on creatures bred beside it bear twins, from two on notes turn up in the Herbal, and
 * from three on it speaks to whoever is near and, once it has bowed all the way, brings its bud up by itself.
 */
public class OvergrowthSignsClientTest implements FabricClientGameTest
{
    private static final int CELL = FLAT_FEET;

    private static final Genome PLAIN  = WildStock.PLAIN;
    /** A graft that hides what no graft proves. */
    private static final Genome HIDING = PLAIN.bent(Allele.WATER).hiding(Allele.SEEP);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        TestWorldSave save;
        int notes;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule random_tick_speed 0");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                hideGui(context, false);
                tpFlying(server, 0.5, CELL, 0.5);
                context.waitTicks(20);

                expect(born(server, EntityTypes.COW, 0) == 1, "a pair bred with no garden near bore more than one");
                run(server, "garden 1");
                context.waitTicks(60);
                twins(context, server);
                silent(context, server);

                run(server, "garden 3");
                context.waitTicks(60);
                notes = notes(context, server);
                voice(context, server);
                bud(context, server);
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
                restoreClient(context, server, saved);
            }
        }
        try (var world = save.open())
        {
            world.getConnection().waitForChunksRender();
            waitForClient(context, 100, "the notes were gone after reopening", minecraft -> ClientHerbal.get().margins().size() == notes);
        }
    }

    private static void run(TestServerContext server, String command)
    {
        server.runCommand("execute as @a at @s run voidheart invasion overgrowth " + command);
    }

    /** How many young a pair bears at some x, bred at once. Takes all of them away. */
    private static int born(TestServerContext server, EntityType<? extends Animal> type, double x)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            Animal mother = spawn(minecraft, type, x, CELL, 1), father = spawn(minecraft, type, x, CELL, 2);
            mother.spawnChildFromBreeding(level, father);
            var all = level.getEntities(type, any -> true);
            int young = (int) all.stream().filter(Animal::isBaby).count();
            all.forEach(Animal::discard);
            return young;
        });
    }

    private static void twins(ClientGameTestContext context, TestServerContext server)
    {
        expect(born(server, EntityTypes.COW, 0) == 2, "a pair bred by a garden bore no twins");
        expect(born(server, EntityTypes.COW, 80) == 1, "a pair bred far from the garden bore twins");

        // The same in all they are, each still one of its own
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int i = 0; i < 12; i++)
            {
                Sheep mother = spawn(minecraft, EntityTypes.SHEEP, 0, CELL, 1), father = spawn(minecraft, EntityTypes.SHEEP, 0, CELL, 2);
                mother.setColor(DyeColor.BLACK);
                father.setColor(DyeColor.LIME);
                mother.spawnChildFromBreeding(level, father);
                var young = level.getEntities(EntityTypes.SHEEP, Sheep::isBaby);
                expect(young.size() == 2, young.size() + " lambs");
                expect(young.get(0).getColor() == young.get(1).getColor(), "twins of two colours");
                expect(!young.get(0).getUUID().equals(young.get(1).getUUID()) && young.get(0).getAge() == young.get(1).getAge(), "twins are one, or of two ages");
                expect(young.get(0).distanceTo(young.get(1)) > 0.1, "twins stand in one another");
                level.getEntities(EntityTypes.SHEEP, any -> true).forEach(Sheep::discard);
            }
        });

        // Of their own accord, foxes in the way only they have
        for (var type : List.<EntityType<? extends Animal>>of(EntityTypes.PIG, EntityTypes.FOX))
        {
            server.runOnServer(minecraft ->
            {
                for (int z = 1; z <= 2; z++)
                    spawn(minecraft, type, 0, CELL, z).setInLoveTime(600);
            });
            waitFor(context, server, 600, "no young of " + type, minecraft -> !minecraft.overworld().getEntities(type, Animal::isBaby).isEmpty());
            context.waitTicks(5);
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntities(type, Animal::isBaby).size()) == 2, "no twins of " + type);
            if (type == EntityTypes.PIG)
            {
                aimFrom(context, server, 0.5, CELL + 3, -1.5, 0.5, CELL, 1.5);
                context.takeScreenshot("signs-twins");
            }
            server.runOnServer(minecraft -> minecraft.overworld().getEntities(type, any -> true).forEach(Animal::discard));
        }
        server.runCommand("kill @e[type=experience_orb]");
        tpFlying(server, 0.5, CELL, 0.5);
    }

    /** One lineage neither writes nor speaks. */
    private static void silent(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "garden roll");
        context.waitTicks(10);
        expectClient(context, "a garden of one lineage wrote", minecraft -> ClientHerbal.get().margins().isEmpty());
        expect(!speaks(context), "a garden of one lineage spoke");
    }

    private static boolean speaks(ClientGameTestContext context)
    {
        return spoken(context) != null;
    }

    private static final List<String> VOICE = List.of("near", "step", "yard", "neighbours", "sleep", "quiet");

    /** Which of its lines stands over the hotbar, or null for something else. */
    private static String spoken(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft ->
        {
            var shown = overlay(minecraft);
            return VOICE.stream().filter(line -> net.minecraft.client.resources.language.I18n.get("voidheart.overgrowth.voice." + line).equals(shown)).findFirst().orElse(null);
        });
    }

    private static int notes(ClientGameTestContext context, TestServerContext server)
    {
        // A plain strain and a graft beside the garden, both its gardener's
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            Herbals.planted(player, PLAIN, null);
            Herbals.grafted(minecraft, player.getUUID(), PLAIN, PLAIN.bent(Allele.WATER), HIDING, null);
            Herbals.planted(player, HIDING, null);
            var state = GlebeState.get(minecraft.overworld());
            state.plant(minecraft.overworld(), PLAIN, free(minecraft, -12), player.getUUID());
            state.plant(minecraft.overworld(), HIDING, free(minecraft, 12), player.getUUID());
        });
        context.waitTicks(60);
        expectClient(context, "the graft's gene was known already", minecraft -> ClientHerbal.get().hidden(HIDING, Locus.FEED, false).gene() == null);

        run(server, "garden roll");
        waitForClient(context, 40, "no note turned up with two lineages", minecraft -> ClientHerbal.get().margins().size() == 1);
        expectClient(context, "the first note isn't by a strain showing it", minecraft ->
        {
            var first = ClientHerbal.get().margins().entrySet().iterator().next();
            return first.getKey().expressed(Locus.STEADINESS) == Allele.TEEMING && first.getValue().line() == MarginNote.Line.ALL_OF_US;
        });
        for (int i = 0; i < 12; i++)
            run(server, "garden note");
        waitForClient(context, 40, "no note by the graft", minecraft -> ClientHerbal.get().margins().containsKey(HIDING));
        expectClient(context, "a note gave nothing away", minecraft -> ClientHerbal.get().margins().get(HIDING).equals(new MarginNote(MarginNote.Line.HIDES, Allele.SEEP))
                && ClientHerbal.get().hidden(HIDING, Locus.FEED, false).gene() == Allele.SEEP);

        var ours = context.computeOnClient(minecraft -> ClientHerbal.get().margins().keySet().iterator().next());
        context.runOnClient(minecraft -> minecraft.gui.setScreen(new HerbalScreen(null)));
        context.waitTicks(3);
        for (int small = 0; small < 2; small++)
        {
            resize(context, small == 0 ? 1280 : 854, small == 0 ? 720 : 480, 2);
            context.waitTicks(3);
            String size = small == 0 ? "" : "-small";
            click(context, place(context, ours));
            aside(context);
            context.takeScreenshot("signs-note-ours" + size);
            click(context, place(context, HIDING));
            context.takeScreenshot("signs-note-hides-hovered" + size);
            aside(context);
            context.takeScreenshot("signs-note-hides" + size);
        }
        resize(context, 1280, 720, 2);
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        return context.computeOnClient(minecraft -> ClientHerbal.get().margins().size());
    }

    private static void aside(ClientGameTestContext context)
    {
        hover(context, new int[] { 4, 200 });
        context.waitTicks(2);
    }

    /** Where nothing grows yet, some way behind the garden's ring at some x. */
    private static BlockPos free(MinecraftServer minecraft, int x)
    {
        var state = GlebeState.get(minecraft.overworld());
        for (int z = 12; z < 20; z++)
            if (state.glebe().cell(new BlockPos(x, CELL, z).asLong()) == null)
                return new BlockPos(x, CELL, z);
        throw new AssertionError("no room beside the garden");
    }

    private static int[] place(ClientGameTestContext context, Genome strain)
    {
        return context.computeOnClient(minecraft -> ((HerbalScreen) minecraft.gui.screen()).strainMiddle(strain));
    }

    private static void voice(ClientGameTestContext context, TestServerContext server)
    {
        // The roll that wrote the first note spoke as well, and leaves whoever heard it in peace a while
        var last = spoken(context);
        expect(last != null, "it didn't speak in a minute in which all odds came up");
        run(server, "garden roll");
        context.waitTicks(5);
        expect(last.equals(spoken(context)), "it spoke again within its peace");
        var said = new HashSet<String>();
        for (int i = 0; i < 12; i++)
        {
            run(server, "garden voice");
            context.waitTicks(5);
            var line = spoken(context);
            expect(line != null, "a garden of three lineages said nothing");
            expect(!line.equals(last), "it said the same twice running");
            said.add(line);
            last = line;
        }
        expect(said.size() >= 3, "it only ever said " + said);
        context.takeScreenshot("signs-voice");
    }

    private static void bud(ClientGameTestContext context, TestServerContext server)
    {
        // A strain that spreads, or no garden of clumps has the ripe cells it takes
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            var strain = OvergrowthCommands.teeming(Allele.CARPET, Allele.NOTHING).bent(Allele.RUNNER);
            int spreading = state.plant(level, strain, free(minecraft, 0), player(minecraft).getUUID()).id();
            state.grow(level, 600, planting -> planting == spreading);
        });
        context.waitTicks(100);
        run(server, "garden roll");
        context.waitTicks(10);
        expect(buds(server) == 0, "a garden budded before it had bowed");
        server.runOnServer(minecraft -> GlebeState.get(minecraft.overworld()).freeBowed(minecraft.overworld(), player(minecraft).blockPosition(), 16000));
        context.waitTicks(20);
        int ripe = server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).gardensReady(minecraft.overworld()).stream().mapToInt(GlebeState.Ready::ripe).sum());
        expect(ripe > 60, "the garden has only " + ripe + " ripe cells showing it");
        run(server, "garden roll");
        context.waitTicks(10);
        expect(buds(server) == 1, "a garden that has bowed with " + ripe + " ripe cells brought up " + buds(server) + " buds");
        expect(overlay(context).equals(context.computeOnClient(minecraft -> net.minecraft.client.resources.language.I18n.get("voidheart.overgrowth.bud.comes"))),
                "nobody was told of it: " + overlay(context));
    }

    private static int buds(TestServerContext server)
    {
        return server.computeOnServer((MinecraftServer minecraft) -> minecraft.overworld().getEntities(InvasionContent.GARDEN_BUD, any -> true).size());
    }
}
