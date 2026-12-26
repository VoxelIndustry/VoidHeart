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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.client.screen.PinnedPage;
import net.voxelindustry.voidheart.client.screen.ReadKey;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarLitany;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryTile;
import net.voxelindustry.voidheart.common.content.rune.GravingTableBlock;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.Litany;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Klein Star pinned from its litany's page, which shows the shards its tempers take: its card stands in the world's corner, and beside the Graving Table
 * it lays the litany out on the slate there, saying what keeps it from being graved, a slate too small, glyphs not learned, a missing price, until a press
 * graves it whole. Its glyphs name themselves under the cursor, and on a screen too narrow for its slab it opens from a mark on the table's title.
 */
public class PinnedLitanyClientTest implements FabricClientGameTest
{
    private static final int      GROUND_Y   = -60;
    private static final BlockPos TABLE      = new BlockPos(0, GROUND_Y, 2);
    private static final BlockPos REPOSITORY = new BlockPos(-3, GROUND_Y, 3);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        int[] window = context.computeOnClient(minecraft -> new int[] { minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(),
                minecraft.options.guiScale().get() });
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try
        {
            run(context);
        }
        finally
        {
            context.runOnClient(minecraft ->
            {
                minecraft.options.setCameraType(camera);
                PinnedPage.unpin();
            });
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
            server.runCommand("tp @a 0.5 " + (GROUND_Y + 1) + " 0.5 0 30");
            server.runCommand("execute as @p run voidheart rune forget all");
            resize(context, 1600, 900, 3);

            pinFromPage(context, server);
            expectClient(context, "The Klein Star should be pinned", minecraft -> PinnedPage.isLitanyPinned(KleinStarLitany.ID) && PinnedPage.pinned() == null);
            expectClient(context, "Its card should show in the world", minecraft -> PinnedPage.showing());
            context.waitTicks(5);
            context.takeScreenshot("pinned-litany-hud");

            // The read key held over nothing reads the pinned litany's page again
            readKey(context);
            waitForClient(context, 40, "The read key should open the pinned litany's page", minecraft ->
                    minecraft.gui.screen() instanceof ResearchScreen screen && KleinStarLitany.ID.equals(screen.pageItem()));
            context.takeScreenshot("pinned-litany-read");
            closeResearch(context);

            server.runOnServer(minecraft ->
            {
                minecraft.overworld().setBlockAndUpdate(TABLE, RuneContent.GRAVING_TABLE.defaultBlockState());
                table(minecraft).setOwner(player(minecraft).getUUID());
                table(minecraft).work().setItem(0, new ItemStack(RuneContent.LESSER_SLATE));
            });
            server.runOnServer(minecraft -> GravingTableBlock.open(player(minecraft), TABLE));
            waitForClient(context, 40, "The Graving Table's screen should open", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
            context.waitTicks(5);
            expectNote(context, "Too small", "A Lesser Slate should be too small for the Klein Star");
            expectClient(context, "Nothing should be laid on a slate too small", minecraft -> !screen(minecraft).layReady());
            context.takeScreenshot("pinned-litany-too-small");

            work(server, RuneContent.GREATER_SLATE);
            context.waitTicks(5);
            expectNote(context, "Not yet learned", "Glyphs not learned should be named");
            context.takeScreenshot("pinned-litany-unlearned");

            for (var glyph : List.of("contravoid", "deep", "burst", "still"))
                server.runCommand("execute as @p run voidheart rune learn " + glyph);
            server.runOnServer(minecraft -> knowledge(minecraft).attune(3));
            context.waitTicks(10);
            expectNote(context, "Lacking", "A missing price should be told");
            expectClient(context, "No glyph should be unlearned now", minecraft -> screen(minecraft).pinNotes().stream().noneMatch(note -> note.getString().contains("learned")));
            // Each glyph names itself under the cursor, as the table's own do
            hover(context, context.computeOnClient(minecraft -> screen(minecraft).pinCellPosition(0, 0)));
            expectClient(context, "The glyph at the corner should be named", minecraft ->
            {
                var cell = screen(minecraft).pinCellPosition(0, 0);
                return screen(minecraft).pinTooltip(cell[0], cell[1]).stream().map(Component::getString).anyMatch(line -> line.contains("Contravoid"));
            });
            // Block and Item are learned from research rather than a carving, and count as much
            server.runOnServer(minecraft ->
            {
                knowledge(minecraft).grant(id("graven_faces"));
                Knowledge.sendSnapshot(player(minecraft));
            });
            waitForClient(context, 40, "Once Block is known the glyph should say what it does to blocks", minecraft ->
            {
                var cell = screen(minecraft).pinCellPosition(0, 0);
                return screen(minecraft).pinTooltip(cell[0], cell[1]).contains(Component.translatable("voidheart.foretell.target.block.contravoid")
                        .withStyle(net.minecraft.ChatFormatting.GRAY));
            });
            context.takeScreenshot("pinned-litany-lacking-glyph");
            hover(context, context.computeOnClient(minecraft -> screen(minecraft).pinCrystalPosition()));
            context.takeScreenshot("pinned-litany-lacking-shard");

            server.runOnServer(minecraft ->
            {
                table(minecraft).receive(EssenceRegistry.CONTRAVOID, 1_000);
                var inventory = player(minecraft).getInventory();
                inventory.add(new ItemStack(RuneContent.GRAVING_INK, 16));
                inventory.add(CrystalBundles.shards(CrystalKind.AZURIUM, 1, CrystalHabit.DEEP));
                inventory.add(CrystalBundles.shards(CrystalKind.RUBRUM, 1, CrystalHabit.STILL));
            });
            waitForClient(context, 40, "With its price at hand it should be ready to grave", minecraft -> screen(minecraft).layReady());
            context.takeScreenshot("pinned-litany-ready");
            click(context, context.computeOnClient(minecraft -> screen(minecraft).layPosition()));
            waitForClient(context, 40, "The press should grave the Klein Star on the slate", minecraft ->
                    minecraft.gui.screen() instanceof GravingScreen graving && graving.getMenu().rune() != null
                    && Litany.of(KleinStarLitany.ARRANGEMENT).matches(graving.getMenu().rune()));
            expect(server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(RuneContent.GRAVING_INK) < 16),
                    "Graving should have taken its ink");
            expectNote(context, "Graved on this slate", "The card should say it is graved");
            context.waitTicks(3);
            context.getInput().setCursorPos(2, 2);
            context.takeScreenshot("pinned-litany-laid");

            // Too narrow for its slab, it opens from its mark on the title
            resize(context, 1000, 720, 3);
            context.waitTicks(3);
            var mark = context.computeOnClient(minecraft -> screen(minecraft).pinMarkPosition());
            expect(mark != null, "A narrow screen should show the pin's mark");
            click(context, mark);
            expectClient(context, "The mark should open the card", minecraft -> screen(minecraft).pinShown());
            context.takeScreenshot("pinned-litany-narrow");

            // Its own pin unpins it
            resize(context, 1600, 900, 3);
            context.waitTicks(3);
            // Over nothing in the table's screen, the read key reads it too
            context.getInput().setCursorPos(2, 2);
            readKey(context);
            waitForClient(context, 40, "The read key at the table should open the pinned litany's page", minecraft ->
                    minecraft.gui.screen() instanceof ResearchScreen screen && KleinStarLitany.ID.equals(screen.pageItem()));
            for (int press = 0; press < 4 && context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof ResearchScreen); press++)
            {
                context.getInput().pressKey(InputConstants.KEY_ESCAPE);
                context.waitTicks(5);
            }
            waitForClient(context, 20, "Closing the page should return to the table", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
            context.waitTicks(3);
            click(context, context.computeOnClient(minecraft -> screen(minecraft).pinUnpinPosition()));
            expectClient(context, "The card's pin should unpin it", minecraft -> PinnedPage.pinnedLitany() == null);
            context.setScreen(() -> null);
        }
    }

    private static void pinFromPage(ClientGameTestContext context, TestServerContext server)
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
            data.grant(id("ley_glyphs"));
            data.grant(KleinStarLitany.ID);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(REPOSITORY), Direction.UP, REPOSITORY, false));
        });
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof ResearchScreen);
        context.waitTicks(30);
        context.runOnClient(minecraft -> ((ResearchScreen) minecraft.gui.screen()).show(KleinStarLitany.ID));
        context.waitTicks(10);
        click(context, context.computeOnClient(minecraft -> ((ResearchScreen) minecraft.gui.screen()).unlockPosition(0)));
        expect(KleinStarLitany.ID.equals(context.computeOnClient(minecraft -> ((ResearchScreen) minecraft.gui.screen()).pageItem())),
                "The research should open the Klein Star's page");
        var crystal = context.computeOnClient(minecraft -> ((ResearchScreen) minecraft.gui.screen()).pageCrystalPosition());
        expect(crystal.isPresent(), "The litany's page should show the shards its tempers take");
        hover(context, crystal.get());
        context.takeScreenshot("pinned-litany-page-crystal");
        click(context, context.computeOnClient(minecraft -> ((ResearchScreen) minecraft.gui.screen()).pagePinPosition()));
        context.waitTicks(3);
        context.takeScreenshot("pinned-litany-page-pinned");
        for (int press = 0; press < 4 && context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof ResearchScreen); press++)
        {
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
        }
        waitForClient(context, 20, "The research screen should close", minecraft -> minecraft.gui.screen() == null);
    }

    private static void readKey(ClientGameTestContext context)
    {
        context.getInput().holdKey(options -> ReadKey.READ);
        context.waitTicks(20);
        context.getInput().releaseKey(options -> ReadKey.READ);
        context.waitTicks(3);
    }

    private static void closeResearch(ClientGameTestContext context)
    {
        for (int press = 0; press < 4 && context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof ResearchScreen); press++)
        {
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
        }
        waitForClient(context, 20, "The research screen should close", minecraft -> minecraft.gui.screen() == null);
    }

    private static void work(TestServerContext server, Item slate)
    {
        server.runOnServer(minecraft -> table(minecraft).work().setItem(0, new ItemStack(slate)));
    }

    private static void expectNote(ClientGameTestContext context, String part, String message)
    {
        waitForClient(context, 40, message + ", got " + context.computeOnClient(minecraft -> notes(minecraft)),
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

    private static GravingTableTile table(MinecraftServer minecraft)
    {
        return (GravingTableTile) minecraft.overworld().getBlockEntity(TABLE);
    }
}
