package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.glebe.ClientHerbal;
import net.voxelindustry.voidheart.client.screen.GraftingBenchScreen;
import net.voxelindustry.voidheart.client.screen.HerbalScreen;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GraftingBenchTile;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Origin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Herbal writes itself: a weed cut, a scion planted and a graft made each come into it on the player's own client. Opened from the hand, a strain is
 * named by typing, and its scions, its cells in Jade and the player's mates all bear the name, through a parting too. A mate's Herbal is read beside the
 * player's own, telling whose each strain and gene is, for as long as they stand together. The bench opens it and is gone back
 * to, shows what may come of two parents, and tells what they hide once a graft has proved it. A reload keeps all of it. Every scion's icon is its plant.
 */
public class GlebeHerbalClientTest implements FabricClientGameTest
{
    private static final int  CELL = FLAT_FEET;
    private static final UUID MATE = new UUID(5, 6);
    private static final UUID AWAY = new UUID(7, 8);

    /** Shows light and hides ley, which only a graft can tell. */
    private static final Genome STRAIN = Genome.carrying(new Allele[] { CARPET, RUNNER, LIGHT, GLOW, INERT, YIELDS, FIXED }, LEY);

    /** What only the mate grew, and what only they bred. */
    private static final Genome THEIRS = Genome.pure(STALK, SPORE, SEEP, SAP, SNARING, HOLDS, FIXED);
    private static final Genome BRED   = Genome.pure(ROOT, RHIZOME, CARRION, SPORES, SNARING, HOLDS, FIXED);

    /** What a mate away since before Herbals were kept had planted. */
    private static final Genome PLANTED = Genome.pure(CREEPER, RUNNER, WATER, NOTHING, INERT, YIELDS, FIXED);
    private static final BlockPos FAR   = new BlockPos(-6, CELL, 0);

    private static final BlockPos BENCH = new BlockPos(6, CELL, 0);
    private static final BlockPos SOWN  = new BlockPos(0, CELL, 0);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        TestWorldSave save;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                context.waitTicks(5);
                cutAndPlant(context, server);
                name(context, server);
                mates(context, server);
                bench(context, server);
                pages(context, server);
                icons(context, server);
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
            waitForClient(context, 100, "after reopening the strain had lost its name", minecraft -> "Pale Runner".equals(ClientHerbal.nameOf(STRAIN)));
            expectClient(context, "after reopening the Herbal had forgotten what the strain hides",
                    minecraft -> ClientHerbal.get().hidden(STRAIN, Locus.FEED, false).gene() == LEY && ClientHerbal.get().grown().containsKey(STRAIN));
        }
    }

    private static void cutAndPlant(ClientGameTestContext context, TestServerContext server)
    {
        expectClient(context, "a new gardener's Herbal wasn't blank", minecraft -> ClientHerbal.get().met().isEmpty() && ClientHerbal.get().grown().isEmpty());
        tp(server, 0.5, CELL, -3.5);
        server.runCommand("setblock 3 " + CELL + " 0 voidheart:void_weed");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE));
            useOn(player(minecraft), new BlockPos(3, CELL, 0));
        });
        waitForClient(context, 40, "a cut weed's genes weren't written", minecraft -> ClientHerbal.get().met().containsKey(CARPET));
        expectClient(context, "a weed's gene wasn't met on a weed", minecraft ->
                ClientHerbal.get().met().get(CARPET).equals(Origin.wild(WildStock.Source.WEED)) && ClientHerbal.get().grown().isEmpty());
        server.runCommand("kill @e[type=item]");

        // Planted through the player's own hands
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ScionItem.of(STRAIN)));
        aimFrom(context, server, SOWN.getX() + 0.5, CELL, SOWN.getZ() - 1.5, SOWN.getX() + 0.5, CELL, SOWN.getZ() + 0.5);
        rightClick(context);
        waitForClient(context, 40, "a planted strain wasn't written", minecraft -> ClientHerbal.get().grown().containsKey(STRAIN));
        expectClient(context, "a plain scion's hidden gene was told", minecraft -> ClientHerbal.get().hidden(STRAIN, Locus.FEED, false).gene() == null
                && !ClientHerbal.get().met().containsKey(LEY));
    }

    private static void name(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.HERBAL)));
        context.waitTicks(3);
        rightClick(context);
        waitForClient(context, 40, "the Herbal never opened from the hand", minecraft -> minecraft.gui.screen() instanceof HerbalScreen);
        context.waitTicks(3);
        context.takeScreenshot("herbal-first-strain");
        click(context, herbal(context, HerbalScreen::nameMiddle));
        context.getInput().typeChars("Pale Runner");
        context.takeScreenshot("herbal-naming");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        waitForClient(context, 40, "the name typed never came back from the server", minecraft -> "Pale Runner".equals(ClientHerbal.nameOf(STRAIN)));
        context.waitTicks(2);
        context.takeScreenshot("herbal-named");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        waitForClient(context, 20, "the Herbal didn't close", minecraft -> minecraft.gui.screen() == null);
        expectClient(context, "a scion of the strain doesn't bear its name", minecraft -> ScionItem.of(STRAIN).getHoverName().getString().equals("Pale Runner Scion"));

        JadeSeen.cellData = null;
        aimFrom(context, server, SOWN.getX() + 0.5, CELL, SOWN.getZ() - 1.5, SOWN.getX() + 0.5, CELL + 0.1, SOWN.getZ() + 0.5);
        context.waitFor(minecraft -> JadeSeen.cellData != null && "Pale Runner".equals(JadeSeen.cellData.getStringOr("name", "")), 400);
        context.waitTicks(5);
        context.takeScreenshot("herbal-jade");
    }

    private static void mates(ClientGameTestContext context, TestServerContext server)
    {
        expect(!"Pale Runner".equals(called(server, MATE)), "a stranger sees the strain's name");
        server.runOnServer(minecraft -> Herbals.get(minecraft).of(MATE).grow(THEIRS, false));
        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            var covenants = Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(self, MATE)).done() && covenants.change(book -> book.accept(MATE, self)).done(), "no covenant was founded");
        });
        expect("Pale Runner".equals(called(server, MATE)), "a mate calls the strain " + called(server, MATE));
        shared(context, server);
        unwritten(context, server);

        // A mate's later name is everyone's, and stays so once they part
        server.runOnServer(minecraft ->
        {
            Herbals.get(minecraft).of(MATE).name(STRAIN, "Dusk Runner", minecraft.overworld().getGameTime() + 1);
            expect(Covenants.get(minecraft).change(book -> book.eject(player(minecraft).getUUID(), MATE)).done(), "the mate could not be sent away");
        });
        waitForClient(context, 40, "the mate's name for the strain was lost with them", minecraft -> "Dusk Runner".equals(ClientHerbal.nameOf(STRAIN)));
        waitForClient(context, 40, "the mate's Herbal stayed once they parted", minecraft -> ClientHerbal.get().grown().keySet().equals(Set.of(STRAIN))
                && !ClientHerbal.get().met().containsKey(SEEP) && ClientHerbal.meeter(CARRION) == null);
        context.waitTicks(2);
        server.runOnServer(minecraft -> Herbals.rename(player(minecraft), STRAIN, "Pale Runner"));
        waitForClient(context, 40, "the strain could not be renamed", minecraft -> "Pale Runner".equals(ClientHerbal.nameOf(STRAIN)));
        expect("Dusk Runner".equals(called(server, MATE)), "after parting a name given by one changed the other's to " + called(server, MATE));
    }

    /** What the mate had grown before they stood together and what they write since, both read in the player's own book and named by them. */
    private static void shared(ClientGameTestContext context, TestServerContext server)
    {
        waitForClient(context, 40, "a mate's strain never came into the Herbal", minecraft -> ClientHerbal.get().grown().containsKey(THEIRS) && ClientHerbal.get().met().containsKey(SEEP));
        server.runOnServer(minecraft -> Herbals.grafted(minecraft, MATE, BRED, BRED, BRED, null));
        waitForClient(context, 40, "what a mate wrote since never came", minecraft -> ClientHerbal.get().met().containsKey(CARRION));
        expectClient(context, "whose each strain and gene is was told wrong", minecraft -> ClientHerbal.grower(THEIRS) != null && ClientHerbal.grower(STRAIN) == null
                && ClientHerbal.meeter(SEEP) != null && ClientHerbal.meeter(CARRION) != null && ClientHerbal.meeter(CARPET) == null);

        context.runOnClient(minecraft -> minecraft.gui.setScreen(new HerbalScreen(null)));
        context.waitTicks(3);
        click(context, herbal(context, screen -> screen.strainMiddle(THEIRS)));
        hover(context, new int[] { 200, 200 });
        context.takeScreenshot("herbal-mate-strain");
        click(context, herbal(context, HerbalScreen::nameMiddle));
        context.getInput().typeChars("Fen Reed");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        waitFor(context, server, 40, "a mate's strain could not be named", minecraft -> "Fen Reed".equals(Herbals.nameOf(minecraft, MATE, THEIRS)));
        click(context, herbal(context, screen -> screen.tabMiddle(true)));
        click(context, herbal(context, screen -> screen.geneMiddle(SEEP)));
        context.takeScreenshot("herbal-mate-gene");
        click(context, herbal(context, screen -> screen.tabMiddle(false)));
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> !Herbals.get(minecraft).of(player(minecraft).getUUID()).grown().containsKey(THEIRS)), "a mate's strain was written in the player's own Herbal");
    }

    /** A mate who planted before Herbals were kept and never came back since: theirs is started from what they planted, for the player to read. */
    private static void unwritten(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            GlebeState.get(minecraft.overworld()).plant(minecraft.overworld(), PLANTED, FAR, AWAY);
            var self = player(minecraft).getUUID();
            var covenants = Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(self, AWAY)).done() && covenants.change(book -> book.accept(AWAY, self)).done(), "the one away could not join");
        });
        waitForClient(context, 40, "what a mate away planted before Herbals never came into it", minecraft -> ClientHerbal.get().grown().containsKey(PLANTED));
        expectClient(context, "a mate's strain left when another joined", minecraft -> ClientHerbal.get().grown().containsKey(THEIRS));
        server.runCommand("setblock " + FAR.getX() + " " + FAR.getY() + " " + FAR.getZ() + " air");
        server.runOnServer(minecraft -> expect(Covenants.get(minecraft).change(book -> book.eject(player(minecraft).getUUID(), AWAY)).done(), "the one away could not be sent away"));
        waitForClient(context, 40, "the Herbal of one sent away stayed", minecraft -> !ClientHerbal.get().grown().containsKey(PLANTED));
    }

    private static void bench(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + BENCH.getX() + " " + BENCH.getY() + " " + BENCH.getZ() + " voidheart:grafting_bench");
        tp(server, BENCH.getX() + 0.5, CELL, BENCH.getZ() - 2.5);
        server.runOnServer(minecraft ->
        {
            var tile = tile(minecraft);
            tile.setItem(GraftingBenchTile.MOTHER, ScionItem.of(STRAIN));
            tile.setItem(GraftingBenchTile.FATHER, ScionItem.of(STRAIN));
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            useOn(player(minecraft), BENCH);
        });
        waitForClient(context, 100, "the bench's screen never opened", minecraft -> minecraft.gui.screen() instanceof GraftingBenchScreen);
        context.waitTicks(5);
        context.takeScreenshot("herbal-bench-unknown");

        press(context, "Herbal");
        waitForClient(context, 20, "the bench's plate didn't open the Herbal", minecraft -> minecraft.gui.screen() instanceof HerbalScreen);
        context.waitTicks(3);
        press(context, "Back");
        waitForClient(context, 20, "the Herbal didn't go back to the bench", minecraft -> minecraft.gui.screen() instanceof GraftingBenchScreen);
        expect(server.computeOnServer(minecraft -> player(minecraft).containerMenu != player(minecraft).inventoryMenu), "reading the Herbal closed the bench");

        // The strain crossed with itself shows what it hides one graft in four; written for whoever pressed Graft
        press(context, "Graft");
        int[] grafts = { 0 };
        waitFor(context, server, 60 * GlebeBalance.GRAFT_TICKS, "sixty grafts never showed what both parents hide", minecraft ->
        {
            var tile = tile(minecraft);
            tile.receive(EssenceRegistry.OFFERING, tile.spaceFor(EssenceRegistry.OFFERING));
            for (int slot = GraftingBenchTile.OUTPUT; slot < GraftingBenchTile.OUTPUT + GraftingBenchTile.OUTPUTS; slot++)
            {
                var child = tile.getItem(slot);
                if (child.isEmpty())
                    continue;
                grafts[0] += child.getCount();
                if (ScionItem.genome(child).expressed(Locus.FEED) == LEY)
                    return true;
                tile.setItem(slot, ItemStack.EMPTY);
            }
            return false;
        });
        System.out.println("[GlebeHerbal] the hidden gene showed after " + grafts[0] + " grafts");
        waitForClient(context, 40, "a child showing what neither parent showed proved nothing", minecraft ->
                ClientHerbal.get().hidden(STRAIN, Locus.FEED, false).gene() == LEY && ClientHerbal.get().met().get(LEY) != null);
        context.waitTicks(3);
        context.takeScreenshot("herbal-bench-deduced");
        server.runOnServer(minecraft ->
        {
            tile(minecraft).setItem(GraftingBenchTile.MOTHER, ScionItem.of(WildStock.cut(WildStock.Source.GILT_CLOVER, new SplittableRandom(2))));
            tile(minecraft).setItem(GraftingBenchTile.FATHER, ScionItem.of(WildStock.cut(WildStock.Source.BLOOD_RUSHES, new SplittableRandom(5))));
        });
        context.waitTicks(5);
        context.takeScreenshot("herbal-bench-far-parents");
        // Over the first plant that may come, and over what a parent may hide
        hover(context, new int[] { 434, 218 });
        context.takeScreenshot("herbal-bench-may-come-hovered");
        hover(context, new int[] { 200, 153 });
        context.takeScreenshot("herbal-bench-gene-hovered");
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        context.waitTicks(3);
    }

    private static void pages(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @p at @s run voidheart glebe herbal fill");
        waitForClient(context, 60, "the Herbal wasn't filled", minecraft -> ClientHerbal.get().grown().size() > 20);
        context.runOnClient(minecraft -> minecraft.gui.setScreen(new HerbalScreen(null)));
        context.waitTicks(3);
        click(context, herbal(context, screen -> screen.strainMiddle(STRAIN)));
        context.takeScreenshot("herbal-strains");
        var graft = context.computeOnClient(minecraft -> ClientHerbal.get().grown().entrySet().stream()
                .filter(grown -> grown.getValue().where() == Origin.Where.GRAFT).reduce((first, second) -> second).orElseThrow().getKey());
        click(context, herbal(context, screen -> screen.strainMiddle(graft)));
        context.takeScreenshot("herbal-graft");

        click(context, herbal(context, screen -> screen.tabMiddle(true)));
        click(context, herbal(context, screen -> screen.geneMiddle(LEY)));
        context.takeScreenshot("herbal-gene-met");
        expectClient(context, "every gene was met, so none shows dark", minecraft -> !ClientHerbal.get().met().containsKey(BLOOD));
        click(context, herbal(context, screen -> screen.geneMiddle(BLOOD)));
        context.takeScreenshot("herbal-gene-unmet");

        // The smallest window the game plays in, and a wide one
        resize(context, 854, 480, 2);
        context.takeScreenshot("herbal-genes-small");
        // More strains show it than its row has places
        click(context, herbal(context, screen -> screen.geneMiddle(LIGHT)));
        hover(context, herbal(context, screen -> screen.geneMiddle(WATER)));
        context.getInput().scroll(-20);
        context.waitTicks(2);
        context.takeScreenshot("herbal-genes-small-scrolled");
        click(context, herbal(context, screen -> screen.tabMiddle(false)));
        context.takeScreenshot("herbal-strains-small");
        // Where a weed grows, at its longest, runs past the lines beside its sketch and is read whole by hovering them
        var moss = WildStock.cut(WildStock.Source.DUST_MOSS, new SplittableRandom(3));
        server.runOnServer(minecraft ->
        {
            Herbals.cut(player(minecraft), moss, Origin.wild(WildStock.Source.DUST_MOSS));
            Herbals.planted(player(minecraft), moss, null);
        });
        waitForClient(context, 40, "a cut and planted moss wasn't written", minecraft -> ClientHerbal.get().grown().containsKey(moss));
        context.runOnClient(minecraft -> minecraft.gui.setScreen(new HerbalScreen(null)));
        context.waitTicks(3);
        click(context, herbal(context, screen -> screen.strainMiddle(moss)));
        context.takeScreenshot("herbal-wild-small");
        var beside = herbal(context, HerbalScreen::nameMiddle);
        hover(context, new int[] { beside[0], beside[1] + 20 });
        context.takeScreenshot("herbal-wild-small-hovered");
        keys(context);
        lookalikes(context, server);
        resize(context, 1920, 1080, 3);
        context.takeScreenshot("herbal-strains-large");
        resize(context, 1280, 720, 2);
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        context.waitTicks(3);
    }

    /** The arrows alone reach every strain and every gene, each in view as it is picked in the smallest window, and leave the name being typed alone. */
    private static void keys(ClientGameTestContext context)
    {
        Function<HerbalScreen, Genome> strain = HerbalScreen::pickedStrain;
        walk(context, InputConstants.KEY_LEFT, strain, HerbalScreen::strainMiddle);
        var strains = walk(context, InputConstants.KEY_RIGHT, strain, HerbalScreen::strainMiddle);
        expect(new HashSet<>(strains).size() == strains.size() && context.computeOnClient(minecraft -> ClientHerbal.get().grown().keySet().equals(new HashSet<>(strains))),
                "the right arrow went over " + strains.size() + " strains and not each one once");
        context.takeScreenshot("herbal-keys-last-strain");
        walk(context, InputConstants.KEY_UP, strain, HerbalScreen::strainMiddle);
        var down = walk(context, InputConstants.KEY_DOWN, strain, HerbalScreen::strainMiddle);
        int columns = strains.indexOf(down.get(1)) - strains.indexOf(down.get(0));
        expect(down.size() == Math.ceilDiv(strains.size(), columns), "the down arrow stopped at " + down.size() + " rows of " + strains.size() + " strains " + columns + " wide");

        var before = herbalValue(context, strain);
        click(context, herbal(context, HerbalScreen::nameMiddle));
        context.getInput().pressKey(InputConstants.KEY_LEFT);
        context.getInput().pressKey(InputConstants.KEY_UP);
        expect(before.equals(herbalValue(context, strain)), "an arrow pressed while naming a strain picked another");
        context.getInput().pressKey(InputConstants.KEY_RETURN);

        click(context, herbal(context, screen -> screen.tabMiddle(true)));
        Function<HerbalScreen, Allele> gene = HerbalScreen::pickedGene;
        walk(context, InputConstants.KEY_LEFT, gene, HerbalScreen::geneMiddle);
        var every = Arrays.stream(Locus.values()).flatMap(locus -> Allele.bred(locus).stream()).toList();
        var genes = walk(context, InputConstants.KEY_RIGHT, gene, HerbalScreen::geneMiddle);
        expect(genes.equals(every), "the right arrow went over the genes as " + genes);
        context.takeScreenshot("herbal-keys-last-gene");
        var up = walk(context, InputConstants.KEY_UP, gene, HerbalScreen::geneMiddle);
        expect(up.stream().map(one -> one.locus).distinct().count() == Locus.values().length, "the up arrow skipped a kind of gene: " + up);
        expect(walk(context, InputConstants.KEY_DOWN, gene, HerbalScreen::geneMiddle).size() == up.size(), "the down arrow went over other rows than the up arrow");
        click(context, herbal(context, screen -> screen.tabMiddle(false)));
    }

    /** Presses a key until it picks nothing new, each pick being wholly in view, and tells them all with the one it began on. */
    private static <T> List<T> walk(ClientGameTestContext context, int key, Function<HerbalScreen, T> picked,
                                    BiFunction<HerbalScreen, T, int[]> middle)
    {
        var walked = new ArrayList<T>();
        walked.add(herbalValue(context, picked));
        while (walked.size() < 200)
        {
            context.getInput().pressKey(key);
            var now = herbalValue(context, picked);
            expect(herbalValue(context, screen ->
            {
                var at = middle.apply(screen, now);
                return screen.inList(new int[] { at[0], at[1] - 8 }) && screen.inList(new int[] { at[0], at[1] + 8 });
            }), "an arrow picked " + now + " out of view");
            if (now.equals(walked.getLast()))
                return walked;
            walked.add(now);
        }
        throw new AssertionError("an arrow never came to the end of the page");
    }

    /** Two strains showing the named one's genes, one hiding another gene and one unsteady, read apart from it and from each other. */
    private static void lookalikes(ClientGameTestContext context, TestServerContext server)
    {
        var hides = Genome.carrying(new Allele[] { CARPET, RUNNER, LIGHT, GLOW, INERT, YIELDS, FIXED }, SEEP);
        var drifts = Genome.carrying(new Allele[] { CARPET, RUNNER, LIGHT, GLOW, INERT, YIELDS, DRIFTING }, LEY);
        server.runOnServer(minecraft ->
        {
            Herbals.planted(player(minecraft), hides, null);
            Herbals.planted(player(minecraft), drifts, null);
        });
        waitForClient(context, 40, "the lookalikes weren't written", minecraft -> ClientHerbal.get().grown().containsKey(drifts));
        expectClient(context, "a strain showing another's genes isn't numbered after it", minecraft ->
                ClientHerbal.lookalikes().place(STRAIN) == 1 && ClientHerbal.lookalikes().place(hides) > 1);
        expectClient(context, "strains differing in steadiness alone aren't told apart by it", minecraft ->
                ClientHerbal.lookalikes().bySteadiness(hides) && ClientHerbal.lookalikes().bySteadiness(drifts));
        resize(context, 1280, 720, 2);
        context.runOnClient(minecraft -> minecraft.gui.setScreen(new HerbalScreen(null)));
        context.waitTicks(3);
        click(context, herbal(context, screen -> screen.strainMiddle(hides)));
        context.takeScreenshot("herbal-lookalikes");
    }

    private static void icons(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("clear @a");
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            int slot = 0;
            for (var source : WildStock.Source.values())
                if (slot < 35)
                    inventory.setItem(slot++, ScionItem.of(WildStock.cut(source, new SplittableRandom(slot))));
            inventory.setItem(slot, new ItemStack(GlebeContent.HERBAL));
            inventory.setItem(slot + 1, new ItemStack(GlebeContent.SCION));
        });
        context.waitTicks(3);
        context.runOnClient(minecraft -> minecraft.gui.setScreen(new InventoryScreen(minecraft.player)));
        context.waitTicks(3);
        context.takeScreenshot("herbal-scions-in-slots");
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));

        // In the hand, on the ground and in a frame
        tp(server, -8.5, CELL, 0.5);
        server.runCommand("fill -14 " + CELL + " 5 -4 " + (CELL + 3) + " 5 smooth_stone");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            int x = -11;
            for (var source : new WildStock.Source[] { WildStock.Source.STILL_KELP, WildStock.Source.LUMEN_CORAL, WildStock.Source.GILT_CLOVER, WildStock.Source.BRINE_WORT })
            {
                var stack = ScionItem.of(WildStock.cut(source, new SplittableRandom(x)));
                var frame = new net.minecraft.world.entity.decoration.ItemFrame(level, new BlockPos(x, CELL + 1, 4), net.minecraft.core.Direction.NORTH);
                frame.setItem(stack);
                level.addFreshEntity(frame);
                var dropped = new ItemEntity(level, x + 0.5, CELL + 0.2, 2.5, stack.copy(), 0, 0, 0);
                dropped.setNeverPickUp();
                level.addFreshEntity(dropped);
                x++;
            }
        });
        aimFrom(context, server, -9, CELL, 0.2, -9, CELL + 1, 4);
        for (int slot : new int[] { 0, 5 })
        {
            context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(slot));
            context.waitTicks(15);
            context.takeScreenshot("herbal-scions-in-hand-" + slot);
        }
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(3);
        context.takeScreenshot("herbal-scion-third-person");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runCommand("kill @e[type=item]");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(SOWN).inflate(30)).isEmpty()), "items were left lying");
    }

    private static String called(TestServerContext server, UUID player)
    {
        return server.computeOnServer(minecraft -> String.valueOf(Herbals.nameOf(minecraft, player, STRAIN)));
    }

    private static int[] herbal(ClientGameTestContext context, Function<HerbalScreen, int[]> place)
    {
        return herbalValue(context, place);
    }

    private static <T> T herbalValue(ClientGameTestContext context, Function<HerbalScreen, T> value)
    {
        return context.computeOnClient(minecraft -> value.apply((HerbalScreen) minecraft.gui.screen()));
    }

    /** Clicks the plate with this text for real. */
    private static void press(ClientGameTestContext context, String text)
    {
        click(context, context.computeOnClient(minecraft -> minecraft.gui.screen().children().stream()
                .filter(child -> child instanceof AbstractWidget widget && widget.getMessage().getString().equals(text)).map(child -> (AbstractWidget) child)
                .map(widget -> new int[] { widget.getX() + widget.getWidth() / 2, widget.getY() + widget.getHeight() / 2 }).findFirst()
                .orElseThrow(() -> new AssertionError("no plate says " + text))));
    }

    private static GraftingBenchTile tile(MinecraftServer minecraft)
    {
        return (GraftingBenchTile) minecraft.overworld().getBlockEntity(BENCH);
    }
}
