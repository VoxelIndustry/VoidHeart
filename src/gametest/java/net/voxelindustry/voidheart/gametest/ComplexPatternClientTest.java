package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.client.screen.PinnedPage;
import net.voxelindustry.voidheart.client.screen.ReadKey;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryTile;
import net.voxelindustry.voidheart.common.content.rune.GravingMenu;
import net.voxelindustry.voidheart.common.content.rune.GravingPrice;
import net.voxelindustry.voidheart.common.content.rune.GravingTableBlock;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneSlateItem;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPattern;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPatterns;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.face.ComplexInscribing;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Item Line pattern pinned from the research that teaches it: its card stands in the world's corner with what it takes, and at the Graving Table says what
 * keeps it from being laid, no tablet, a slate, a price lacking, until a press lays both runes and their edge for the whole price at once. The tablet is then
 * edited as any other, and laid on two barrels it moves what the first holds into the second. An empty tablet lists every pattern taught, those that need a
 * research not done left out, and a click on one shows its card, on a narrow screen too. The Smelter goes on a slate alone.
 */
public class ComplexPatternClientTest implements FabricClientGameTest
{
    private static final int      Y          = FLAT_FEET;
    private static final int      G          = FLAT_GROUND;
    private static final BlockPos TABLE      = new BlockPos(0, Y, 2);
    private static final BlockPos REPOSITORY = new BlockPos(-3, Y, 3);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        int[] window = context.computeOnClient(minecraft -> new int[] { minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(),
                minecraft.options.guiScale().get() });
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        var pins = savePins(context);
        try
        {
            context.runOnClient(minecraft -> PinnedPage.unpin());
            run(context);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            restorePins(context, pins);
            context.getInput().releaseKey(options -> ReadKey.READ);
            resize(context, window[0], window[1], window[2]);
        }
    }

    private void run(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            server.runCommand("tp @a 0.5 " + Y + " 0.5 0 30");
            server.runCommand("execute as @p run voidheart rune forget all");
            resize(context, 1600, 900, 3);

            var line = ComplexPatterns.named("item_line");
            pinFromResearch(context, server, line);
            layLine(context, server, line);
            var tablet = server.computeOnServer(minecraft ->
            {
                var stack = table(minecraft).work().getItem(0).copy();
                table(minecraft).work().setItem(0, ItemStack.EMPTY);
                return stack;
            });
            pickFromTablet(context, server);
            smelterOnSlate(context, server);
            context.setScreen(() -> null);
            runLine(context, server, tablet);
        }
    }

    private static void pinFromResearch(ClientGameTestContext context, TestServerContext server, ComplexPattern line)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = player.level();
            level.setBlockAndUpdate(REPOSITORY, VoidHeartBlocks.KNOWLEDGE_REPOSITORY.defaultBlockState());
            if (level.getBlockEntity(REPOSITORY) instanceof KnowledgeRepositoryTile repository)
                repository.setOwner(player.getUUID());
            Knowledge.bind(minecraft, player.getUUID(), GlobalPos.of(level.dimension(), REPOSITORY));
            var data = Knowledge.of(minecraft, player.getUUID());
            for (var research : List.of("ley_glyphs", "greater_glyphs", "graven_faces", "woven_runes", "supreme_glyphs"))
                if (Knowledge.tree(level.registryAccess()).containsKey(id(research)))
                    data.grant(id(research));
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(REPOSITORY), Direction.UP, REPOSITORY, false));
        });
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof ResearchScreen);
        context.waitTicks(30);
        context.runOnClient(minecraft -> ((ResearchScreen) minecraft.gui.screen()).show(line.teacher()));
        context.waitTicks(10);
        var slot = context.computeOnClient(minecraft -> ((ResearchScreen) minecraft.gui.screen()).unlockPosition(line.id()));
        expect(slot != null, "Woven Runes should show the Item Line among what it gives");
        hover(context, slot);
        context.waitTicks(3);
        context.takeScreenshot("pattern-research");
        click(context, slot);
        expectClient(context, "A click should pin the Item Line", minecraft -> PinnedPage.isPatternPinned(line.id()));
        click(context, slot);
        expectClient(context, "Another click should unpin it", minecraft -> PinnedPage.pinnedPattern() == null);
        click(context, slot);
        for (int press = 0; press < 4 && context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof ResearchScreen); press++)
        {
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
        }
        waitForClient(context, 20, "The research screen should close", minecraft -> minecraft.gui.screen() == null);
        expectClient(context, "Its card should show in the world", minecraft -> PinnedPage.showing());
        context.waitTicks(5);
        context.takeScreenshot("pattern-hud");

        // The read key held over nothing reads the research that teaches it
        context.getInput().holdKey(options -> ReadKey.READ);
        context.waitTicks(20);
        context.getInput().releaseKey(options -> ReadKey.READ);
        waitForClient(context, 40, "The read key should open the pattern's research", minecraft -> minecraft.gui.screen() instanceof ResearchScreen);
        for (int press = 0; press < 4 && context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof ResearchScreen); press++)
        {
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
        }
        waitForClient(context, 20, "The research screen should close again", minecraft -> minecraft.gui.screen() == null);
    }

    private static void layLine(ClientGameTestContext context, TestServerContext server, ComplexPattern line)
    {
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().setBlockAndUpdate(TABLE, RuneContent.GRAVING_TABLE.defaultBlockState());
            table(minecraft).setOwner(player(minecraft).getUUID());
            GravingTableBlock.open(player(minecraft), TABLE);
        });
        waitForClient(context, 40, "The Graving Table's screen should open", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
        context.waitTicks(5);
        expectNote(context, "Lay a blank Graven Tablet", "An empty table should ask for a tablet");
        context.takeScreenshot("pattern-table-empty");

        work(server, new ItemStack(RuneContent.LESSER_SLATE));
        expectNote(context, "A slate can't hold it", "A slate should be refused");
        work(server, new ItemStack(RuneContent.GRAVEN_TABLET));
        expectNote(context, "Lacking", "A missing price should be told");
        expectNote(context, "Heavier", "A player who bears no strain should be told");
        expectClient(context, "Nothing should be laid yet", minecraft -> !screen(minecraft).layReady());
        // A press sent all the same must be refused, not half paid
        server.runOnServer(minecraft ->
        {
            var menu = menu(minecraft);
            expect(!menu.press(player(minecraft), menu.layPattern(line)), "The server should refuse a pattern that can't be paid");
            expect(menu.design().isEmpty(), "A refused pattern should leave the tablet empty");
        });
        server.runOnServer(minecraft -> knowledge(minecraft).attune(3));
        context.waitTicks(10);
        expectClient(context, "Strain should no longer be told", minecraft -> notes(minecraft).stream().noneMatch(note -> note.contains("Heavier")));
        context.takeScreenshot("pattern-table-lacking");

        var price = GravingPrice.of(line.design());
        int slates = price.slates().get(SlateSize.LESSER);
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            inventory.add(new ItemStack(RuneContent.LESSER_SLATE, slates));
            inventory.add(new ItemStack(VoidHeartItems.MEMORIAM_SHARD, price.memoriam() + 1));
            inventory.add(new ItemStack(RuneContent.GRAVING_INK, price.ink() + 1));
        });
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            // Everything but the essence is there, and none of it may be taken
            var menu = menu(minecraft);
            expect(!menu.press(player(minecraft), menu.layPattern(line)), "The server should refuse a pattern short of essence");
            expect(player(minecraft).getInventory().countItem(RuneContent.GRAVING_INK) == price.ink() + 1, "A refused pattern should take no ink");
            table(minecraft).receive(EssenceRegistry.SUFFERING, 1_000);
        });
        waitForClient(context, 40, "With its price at hand it should be ready to lay, got " + context.computeOnClient(ComplexPatternClientTest::notes),
                minecraft -> screen(minecraft).layReady());
        hover(context, context.computeOnClient(minecraft -> screen(minecraft).patternNodePosition(1)));
        expectClient(context, "A rune of the card should say where it goes", minecraft ->
        {
            var node = screen(minecraft).patternNodePosition(1);
            return screen(minecraft).pinTooltip(node[0], node[1]).stream().map(Component::getString).anyMatch(said -> said.contains("Barrel to fill"));
        });
        context.takeScreenshot("pattern-table-ready");

        click(context, context.computeOnClient(minecraft -> screen(minecraft).layPosition()));
        waitForClient(context, 40, "The press should lay the whole pattern on the tablet", minecraft -> line.matches(screen(minecraft).getMenu().design()));
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            expect(inventory.countItem(RuneContent.LESSER_SLATE) == 0, "Laying should take its slates");
            expect(inventory.countItem(VoidHeartItems.MEMORIAM_SHARD) == 1, "Laying should take its memoriam, left " + inventory.countItem(VoidHeartItems.MEMORIAM_SHARD));
            expect(inventory.countItem(RuneContent.GRAVING_INK) == 1, "Laying should take its ink, left " + inventory.countItem(RuneContent.GRAVING_INK));
        });
        expectNote(context, "Sneak-use it on each place", "Once laid the card should say how to lay it in the world");
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(3);
        context.takeScreenshot("pattern-table-laid");

        // It is a tablet as any other: its edge is taken out, and the pattern no longer reads as laid
        server.runOnServer(minecraft ->
        {
            var menu = menu(minecraft);
            var whole = table(minecraft).work().getItem(0).copy();
            expect(menu.press(player(minecraft), GravingMenu.takeNode(1, menu.design())), "A rune of a laid pattern should lift out");
            expect(menu.design().size() == 1, "One rune should be left");
            expect(menu.fit(line) == GravingMenu.PatternFit.HELD, "An edited pattern should no longer read as laid");
            table(minecraft).work().setItem(0, whole);
            menu.setCarried(ItemStack.EMPTY);
        });
        context.waitTicks(5);
    }

    /** An empty tablet's list, wide and narrow, and each pattern's card on the smallest screen. */
    private static void pickFromTablet(ClientGameTestContext context, TestServerContext server)
    {
        context.runOnClient(minecraft -> PinnedPage.unpin());
        work(server, new ItemStack(RuneContent.GRAVEN_TABLET));
        waitForClient(context, 40, "An empty tablet should list the Quarry", minecraft -> screen(minecraft).patternPosition(ComplexPatterns.named("quarry")) != null);
        for (var pattern : ComplexPatterns.all())
            expectClient(context, "An empty tablet should list " + pattern.id(), minecraft -> screen(minecraft).patternPosition(pattern) != null);
        hover(context, position(context, "quarry"));
        context.waitTicks(3);
        context.takeScreenshot("pattern-list");
        // Attunement 3 bears the Crop Farm, with nothing to spare, but not the Quarry
        context.runOnClient(minecraft -> PinnedPage.pinPattern(id("crop_farm")));
        context.waitTicks(3);
        expectClient(context, "The Crop Farm should not be too heavy at attunement 3", minecraft -> notes(minecraft).stream().noneMatch(note -> note.contains("Heavier")));
        click(context, position(context, "quarry"));
        expectNote(context, "Heavier", "The Quarry should be too heavy at attunement 3");
        expectClient(context, "A click on the Quarry should pin it", minecraft -> PinnedPage.isPatternPinned(id("quarry")));
        waitForClient(context, 20, "Its card should show", minecraft -> screen(minecraft).pinShown() && screen(minecraft).patternNodePosition(3) != null);
        context.waitTicks(3);
        context.takeScreenshot("pattern-list-quarry");

        resize(context, 854, 480, 2);
        for (var pattern : ComplexPatterns.all())
        {
            context.waitTicks(3);
            var tab = context.computeOnClient(minecraft -> screen(minecraft).tabbed() ? screen(minecraft).tab(true) : null);
            if (tab != null)
                click(context, new int[] { tab[0] + tab[2] / 2, tab[1] + tab[3] / 2 });
            if (pattern.id().getPath().equals("smelter"))
                context.takeScreenshot("pattern-small-list");
            click(context, position(context, pattern.id().getPath()));
            waitForClient(context, 20, "The card of " + pattern.id() + " should show on a small screen", minecraft -> screen(minecraft).pinShown());
            context.getInput().setCursorPos(2, 2);
            context.waitTicks(3);
            context.takeScreenshot("pattern-small-" + pattern.id().getPath());
        }
        // In creative it is free, and the longest card is the one that says where four runes go
        server.runCommand("gamemode creative @a");
        for (var path : List.of("tree_farm", "crop_farm"))
        {
            work(server, new ItemStack(RuneContent.GRAVEN_TABLET));
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                knowledge(minecraft).attune(5);
                expect(menu(minecraft).press(player(minecraft), menu(minecraft).layPattern(ComplexPatterns.named(path))), "Creative should lay " + path + " for nothing");
            });
            context.runOnClient(minecraft -> PinnedPage.pinPattern(id(path)));
            context.waitTicks(5);
            context.takeScreenshot("pattern-small-laid-" + path);
            // Out in the world with the tablet in hand, the card says how to lay it
            server.runOnServer(minecraft ->
            {
                player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, table(minecraft).work().getItem(0).copy());
                player(minecraft).closeContainer();
            });
            waitForClient(context, 20, "The table's screen should close", minecraft -> minecraft.gui.screen() == null);
            context.waitTicks(5);
            context.takeScreenshot("pattern-hud-laid-" + path);
            server.runOnServer(minecraft ->
            {
                player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                GravingTableBlock.open(player(minecraft), TABLE);
            });
            waitForClient(context, 40, "The Graving Table's screen should open again", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
        }
        server.runCommand("gamemode survival @a");
        resize(context, 1600, 900, 3);
    }

    private static void smelterOnSlate(ClientGameTestContext context, TestServerContext server)
    {
        var smelter = ComplexPatterns.named("smelter");
        work(server, new ItemStack(RuneContent.LESSER_SLATE));
        context.runOnClient(minecraft -> PinnedPage.pinPattern(smelter.id()));
        server.runOnServer(minecraft ->
        {
            player(minecraft).getInventory().add(new ItemStack(RuneContent.GRAVING_INK, 16));
            table(minecraft).receive(EssenceRegistry.FIERY, 1_000);
        });
        context.waitTicks(10);
        waitForClient(context, 40, "The Smelter should be ready to lay on a slate, got " + context.computeOnClient(ComplexPatternClientTest::notes),
                minecraft -> screen(minecraft).layReady());
        click(context, context.computeOnClient(minecraft -> screen(minecraft).layPosition()));
        waitFor(context, server, 40, "The press should grave the Smelter on the slate", minecraft ->
                table(minecraft).work().getItem(0).getItem() instanceof RuneSlateItem slate && smelter.matches(slate.rune(table(minecraft).work().getItem(0))));
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(3);
        context.takeScreenshot("pattern-smelter");
    }

    /** The laid tablet does what its pattern says: the first barrel empties into the second. */
    private static void runLine(ClientGameTestContext context, TestServerContext server, ItemStack tablet)
    {
        var from = new BlockPos(20, G, 0);
        var to = new BlockPos(24, G, 0);
        tp(server, 22.5, Y, 3.5);
        for (var barrel : List.of(from, to))
            server.runCommand("setblock " + barrel.getX() + " " + barrel.getY() + " " + barrel.getZ() + " barrel[facing=up]");
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft ->
        {
            ((BarrelBlockEntity) minecraft.overworld().getBlockEntity(from)).setItem(0, new ItemStack(Items.COPPER_INGOT, 5));
            var player = player(minecraft);
            player.setShiftKeyDown(true);
            // As the card says: each rune in order, then the first again
            for (var barrel : List.of(from, to, from))
                expect(ComplexInscribing.use(player, tablet, barrel, Direction.UP).consumesAction(), "The tablet should be taken on " + barrel);
            player.setShiftKeyDown(false);
            var laid = LaidComplexes.get(minecraft.overworld()).complexes();
            expect(laid.size() == 1 && laid.getFirst().nodes().get(1).faces().getFirst().block().equals(to), "The Item Line should lie on both barrels");
        });
        server.runCommand("gamemode survival @a");
        waitFor(context, server, 400, "The Item Line should carry what the first barrel holds into the second", minecraft ->
                minecraft.overworld().getBlockEntity(to) instanceof BarrelBlockEntity store && store.countItem(Items.COPPER_INGOT) == 5
                && ((BarrelBlockEntity) minecraft.overworld().getBlockEntity(from)).isEmpty());
        server.runOnServer(minecraft -> LaidComplexes.get(minecraft.overworld()).lift(minecraft.overworld(), from, 16));
    }

    private static int[] position(ClientGameTestContext context, String path)
    {
        return context.computeOnClient(minecraft -> screen(minecraft).patternPosition(ComplexPatterns.named(path)));
    }

    private static void work(TestServerContext server, ItemStack stack)
    {
        server.runOnServer(minecraft -> table(minecraft).work().setItem(0, stack.copy()));
    }

    private static void expectNote(ClientGameTestContext context, String part, String message)
    {
        waitForClient(context, 40, message + ", got " + context.computeOnClient(ComplexPatternClientTest::notes),
                minecraft -> notes(minecraft).stream().anyMatch(note -> note.contains(part)));
    }

    private static List<String> notes(Minecraft minecraft)
    {
        return minecraft.gui.screen() instanceof GravingScreen graving ? graving.pinNotes().stream().map(Component::getString).toList() : List.of();
    }

    private static GravingScreen screen(Minecraft minecraft)
    {
        return (GravingScreen) minecraft.gui.screen();
    }

    private static GravingMenu menu(MinecraftServer minecraft)
    {
        return (GravingMenu) player(minecraft).containerMenu;
    }

    private static GravingTableTile table(MinecraftServer minecraft)
    {
        return (GravingTableTile) minecraft.overworld().getBlockEntity(TABLE);
    }
}
