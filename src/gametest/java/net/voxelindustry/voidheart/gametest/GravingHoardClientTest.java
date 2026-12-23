package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.scene.Scene;
import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.hoard.HoardLedger;
import net.voxelindustry.voidheart.common.content.hoard.HoardLogs;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.hoard.PocketReserve;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GravingMenu;
import net.voxelindustry.voidheart.common.content.rune.GravingTableBlock;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneGates;
import net.voxelindustry.voidheart.common.content.rune.RunePacking;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexGraph;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Graving Table bound to its placer's hoard: with empty tanks and nothing carried, the owner's glyphs are paid from the pocket's essence reserve and the
 * hoard's ink and shards, while at a table someone else placed the same glyph is refused. At a covenant mate's table, and for runes laid on faces from a
 * slate or a Graven Tablet, what the player's own hoard lacks comes from the covenant's once its owner lets them draw on it, and its log says so.
 */
public class GravingHoardClientTest implements FabricClientGameTest
{
    private static final int      GROUND_Y = -60;
    private static final BlockPos TABLE    = new BlockPos(0, GROUND_Y, 2);
    private static final int      RESERVE  = 600;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                server.runCommand("tp @a 0.5 " + (GROUND_Y + 1) + " 0.5 0 30");
                for (var glyph : new String[] { "fiery", "touch", "searing" })
                    server.runCommand("execute as @p run voidheart rune learn " + glyph);
                server.runOnServer(minecraft ->
                {
                    knowledge(minecraft).attune(1);
                    VoidPocketState.getVoidPocketState(minecraft.overworld()).createPocket(minecraft.getLevel(VoidHeart.VOID_WORLD_KEY), player(minecraft).getUUID());
                    var hoard = hoard(minecraft);
                    hoard.setCoffer(BlockPos.ZERO, 64);
                    hoard.insert(ItemVariant.of(RuneContent.GRAVING_INK), 3);
                    hoard.insert(ItemVariant.of(CrystalBundles.shards(CrystalKind.AZURIUM, 1, CrystalHabit.SEARING)), 2);
                    hoard.reserve().addSlot(new PocketReserve.SlotId(0, 0), EssenceRegistry.FIERY, 1_000, 0);
                    hoard.insertEssence(EssenceRegistry.FIERY, RESERVE);

                    minecraft.overworld().setBlockAndUpdate(TABLE, RuneContent.GRAVING_TABLE.defaultBlockState());
                    table(minecraft).setOwner(player(minecraft).getUUID());
                    table(minecraft).work().setItem(0, new ItemStack(RuneContent.LESSER_SLATE));
                });
                context.waitTicks(10);

                server.runOnServer(minecraft -> GravingTableBlock.open(player(minecraft), TABLE));
                waitForClient(context, 40, "The Graving Table's screen should open", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
                context.waitTicks(5);
                expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).getMenu().linked()), "The owner's screen should show the hoard");

                press(server, Glyph.FIERY, 0, 0);
                press(server, Glyph.TOUCH, 2, 0);
                press(server, Glyph.SEARING, 0, 1);
                server.runOnServer(minecraft ->
                {
                    var rune = menu(minecraft).workStack().getOrDefault(VoidHeartDataComponents.RUNE, Rune.blank(SlateSize.LESSER));
                    expect(rune.has(Glyph.FIERY) && rune.has(Glyph.TOUCH) && rune.has(Glyph.SEARING), "All three glyphs should be paid from the hoard, got " + rune);
                    var hoard = hoard(minecraft);
                    expect(hoard.reserve().amountOf(EssenceRegistry.FIERY) == RESERVE - RuneBalance.ELEMENT_ESSENCE, "Fiery should come from the pocket's reserve");
                    expect(hoard.count(ItemVariant.of(RuneContent.GRAVING_INK)) == 2, "Touch should take one ink from the hoard");
                    expect(hoard.count(ItemVariant.of(CrystalBundles.shards(CrystalKind.AZURIUM, 1, CrystalHabit.SEARING))) == 1,
                            "Searing should take one Searing shard from the hoard");
                });
                waitForClient(context, 40, "The client should see the glyphs paid from the hoard",
                        minecraft -> ((GravingScreen) minecraft.gui.screen()).getMenu().rune().placements().size() == 3);
                context.takeScreenshot("graving-hoard");

                // With room, the hoard's slab stands beside the table: its ink, a plate for each crystal-backed temper, three to a row of four, and the reserve
                resize(context, 1600, 900, 2);
                expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).hoardShown()), "This window should leave room for the hoard's slab");
                context.takeScreenshot("graving-hoard-slab");
                resize(context, 854, 480, 2);

                // Without room for the hoard's slab, its label lists what the hoard holds
                expect(context.computeOnClient(minecraft -> !((GravingScreen) minecraft.gui.screen()).hoardShown()), "This window should leave no room for the hoard's slab");
                double guiScale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
                int[] label = context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).hoardLabelCenter());
                context.getInput().setCursorPos(label[0] * guiScale, label[1] * guiScale);
                context.waitTicks(2);
                context.takeScreenshot("graving-hoard-card");
                context.getInput().setCursorPos(0, 0);
                context.waitTicks(2);

                // Under the hoard the Foresight has less room, and a bare Lesser slate that an armor piece or the body may take shows as either
                expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).foreseen() != null), "The rune should be foreseen under the hoard");
                server.runOnServer(minecraft ->
                {
                    var slate = new ItemStack(RuneContent.LESSER_SLATE);
                    slate.set(VoidHeartDataComponents.RUNE, RunePacking.pack(List.of(Glyph.STILLNESS, Glyph.TOUCH, Glyph.WOUND), RuneCarrier.ARMOR, SlateSize.LESSER,
                            RuneCarrier.ARMOR.largest()));
                    table(minecraft).work().setItem(0, slate);
                });
                waitForClient(context, 40, "The client should see the slate woken by a wound", minecraft ->
                {
                    var rune = ((GravingScreen) minecraft.gui.screen()).getMenu().rune();
                    return rune != null && rune.has(Glyph.WOUND);
                });
                context.waitTicks(3);
                expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).foreseenCarrier() == RuneCarrier.ARMOR),
                        "A bare slate woken by a wound should first be foreseen on armor");
                expect(context.computeOnClient(minecraft -> userWearsChest((GravingScreen) minecraft.gui.screen())), "The film's player should wear the armor piece");
                context.takeScreenshot("graving-hoard-armor");
                click(context, context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).foresightToggleCenter(1)));
                context.waitTicks(3);
                expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).foreseenCarrier() == RuneCarrier.BODY),
                        "The toggle should show the slate as a Graven Mark");
                expect(context.computeOnClient(minecraft -> !userWearsChest((GravingScreen) minecraft.gui.screen())),
                        "The film's player should wear no armor once the slate is shown as a mark");
                context.takeScreenshot("graving-hoard-mark");

                // At a table someone else placed, the hoard is out of reach
                server.runOnServer(minecraft ->
                {
                    player(minecraft).closeContainer();
                    table(minecraft).setOwner(UUID.randomUUID());
                    table(minecraft).work().setItem(0, new ItemStack(RuneContent.LESSER_SLATE));
                    GravingTableBlock.open(player(minecraft), TABLE);
                });
                context.waitTicks(5);
                press(server, Glyph.FIERY, 0, 0);
                server.runOnServer(minecraft ->
                {
                    expect(!menu(minecraft).linked(), "Someone else's table should not reach this player's hoard");
                    expect(menu(minecraft).workStack().getOrDefault(VoidHeartDataComponents.RUNE, Rune.blank(SlateSize.LESSER)).isEmpty(),
                            "Without the hoard, a glyph nothing pays for should be refused");
                    expect(hoard(minecraft).reserve().amountOf(EssenceRegistry.FIERY) == RESERVE - RuneBalance.ELEMENT_ESSENCE, "The reserve should be untouched");
                });

                // At the player's own table, a pocket with no coffer, nothing kept and no vessel shows no hoard panel
                server.runOnServer(minecraft ->
                {
                    player(minecraft).closeContainer();
                    var hoard = hoard(minecraft);
                    hoard.clear();
                    hoard.setCoffer(BlockPos.ZERO, 0);
                    hoard.removeVessel(new PocketReserve.SlotId(0, 0));
                    table(minecraft).setOwner(player(minecraft).getUUID());
                    GravingTableBlock.open(player(minecraft), TABLE);
                });
                waitForClient(context, 40, "The Graving Table's screen should open again", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
                context.waitTicks(5);
                expect(!context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).getMenu().linked()),
                        "A pocket without a hoard should show no hoard panel");
                context.takeScreenshot("graving-hoard-none");

                covenant(context, server);
                faces(server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static final UUID        MATE        = UUID.fromString("a1a1a1a1-0000-4000-8000-0000000000d6");
    private static final ItemVariant INK         = ItemVariant.of(RuneContent.GRAVING_INK);
    private static final int         OWN_RESERVE = 100;

    /** At a mate's table, own hoard first and the covenant's after it, once the covenant's owner lets the player draw. */
    private static void covenant(ClientGameTestContext context, TestServerContext server)
    {
        var shard = ItemVariant.of(CrystalBundles.shards(CrystalKind.AZURIUM, 1, CrystalHabit.SEARING));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.closeContainer();
            var covenants = Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(MATE, player.getUUID())).done() && covenants.change(book -> book.accept(player.getUUID(), MATE)).done(),
                    "The player should join a mate's covenant");
            var own = hoard(minecraft);
            own.setCoffer(BlockPos.ZERO, 64);
            own.reserve().addSlot(new PocketReserve.SlotId(0, 0), EssenceRegistry.FIERY, 1_000, 0);
            own.insertEssence(EssenceRegistry.FIERY, OWN_RESERVE);
            var shared = covenantHoard(minecraft);
            shared.setCoffer(new BlockPos(1, 0, 0), 64);
            shared.insert(INK, 40);
            shared.insert(shard, 2);
            shared.reserve().addSlot(new PocketReserve.SlotId(1, 0), EssenceRegistry.FIERY, 2_000, 0);
            shared.insertEssence(EssenceRegistry.FIERY, 2_000);
            table(minecraft).setOwner(MATE);
            table(minecraft).work().setItem(0, new ItemStack(RuneContent.LESSER_SLATE));
            GravingTableBlock.open(player, TABLE);
        });
        waitForClient(context, 40, "A mate's table should open", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
        context.waitTicks(5);
        expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).getMenu().reserve(Glyph.FIERY)) == OWN_RESERVE,
                "Without leave to draw, only the player's own reserve should show at a mate's table");
        press(server, Glyph.FIERY, 0, 0);
        press(server, Glyph.TOUCH, 2, 0);
        server.runOnServer(minecraft ->
        {
            expect(menu(minecraft).workStack().getOrDefault(VoidHeartDataComponents.RUNE, Rune.blank(SlateSize.LESSER)).isEmpty(),
                    "Without leave to draw, the covenant's hoard should pay for nothing");
            expect(hoard(minecraft).reserve().amountOf(EssenceRegistry.FIERY) == OWN_RESERVE, "A refused glyph should cost nothing");
            expect(Covenants.get(minecraft).change(book -> book.allowDrawing(MATE, player(minecraft).getUUID(), true)).done(), "The owner should let the player draw");
        });
        waitForClient(context, 40, "The screen should count the covenant's hoard once the player may draw on it", minecraft ->
        {
            var menu = ((GravingScreen) minecraft.gui.screen()).getMenu();
            return menu.reserve(Glyph.FIERY) == OWN_RESERVE + 2_000 && menu.hoardInk() == 40 && menu.hoardShards(Glyph.SEARING) == 2;
        });
        context.takeScreenshot("graving-hoard-covenant");
        press(server, Glyph.FIERY, 0, 0);
        press(server, Glyph.TOUCH, 2, 0);
        press(server, Glyph.SEARING, 0, 1);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var rune = menu(minecraft).workStack().getOrDefault(VoidHeartDataComponents.RUNE, Rune.blank(SlateSize.LESSER));
            expect(rune.has(Glyph.FIERY) && rune.has(Glyph.TOUCH) && rune.has(Glyph.SEARING), "All three glyphs should be paid for, got " + rune);
            var shared = covenantHoard(minecraft);
            int fiery = RuneBalance.ELEMENT_ESSENCE - OWN_RESERVE;
            expect(hoard(minecraft).reserve().amountOf(EssenceRegistry.FIERY) == 0, "The player's own reserve should be spent first");
            expect(shared.reserve().amountOf(EssenceRegistry.FIERY) == 2_000 - fiery && shared.count(INK) == 39 && shared.count(shard) == 1,
                    "The covenant's hoard should give the rest");
            expect(loggedInk(minecraft) == 1 && loggedFiery(minecraft) == fiery
                   && logged(minecraft, shared.key().id(), player.getUUID(), HoardLedger.Kind.TOOK, shard.getItem()) == 1, "The covenant's log should keep what was taken");
            player.closeContainer();
        });
        context.waitTicks(3);
    }

    /** A slate, then a tablet of two runes, laid on faces and paid from the covenant's hoard. */
    private static void faces(TestServerContext server)
    {
        server.runCommand("fill 10 " + (GROUND_Y - 1) + " -10 40 " + (GROUND_Y - 1) + " 10 stone");
        server.runOnServer(minecraft ->
        {
            knowledge(minecraft).attune(3);
            knowledge(minecraft).grant(RuneGates.GRAVEN_FACES);
            knowledge(minecraft).grant(id("woven_runes"));
            var player = player(minecraft);
            var laid = LaidComplexes.get(minecraft.overworld());
            player.setShiftKeyDown(true);
            var rune = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.FIERY, Glyph.TOUCH, Glyph.SIGNAL);
            var slate = new ItemStack(RuneContent.LESSER_SLATE);
            slate.set(VoidHeartDataComponents.RUNE, rune);
            player.setItemInHand(InteractionHand.MAIN_HAND, slate);
            int glyphInk = Glyph.TOUCH.shape().size() + Glyph.SIGNAL.shape().size();
            expectPaid(minecraft, "A rune laid from a slate", glyphInk + RuneBalance.FACE_INK, RuneBalance.ELEMENT_ESSENCE, () ->
                    useOn(player, new BlockPos(14, GROUND_Y - 1, 0)));
            expect(laid.complexes().size() == 1, "The slate's rune should be laid");

            var signalled = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.FIERY, Glyph.TOUCH, Glyph.SIGNAL);
            var tablet = new ItemStack(RuneContent.GRAVEN_TABLET);
            tablet.set(VoidHeartDataComponents.RUNE_COMPLEX, new ComplexDesign(List.of(signalled, signalled), List.of(new ComplexGraph.Edge(0, 1))));
            player.setItemInHand(InteractionHand.MAIN_HAND, tablet);
            player.setShiftKeyDown(false);
            var block = new BlockPos(28, GROUND_Y - 1, 0);
            expectPaid(minecraft, "A tablet's ghost", 0, 0, () -> useOn(player, block));
            expectPaid(minecraft, "A complex laid from a tablet", 2 * (glyphInk + RuneBalance.FACE_INK) + RuneBalance.EDGE_INK, 2 * RuneBalance.ELEMENT_ESSENCE,
                    () -> useOn(player, block));
            expect(laid.complexes().size() == 2, "The tablet's complex should be laid");

            // Out of leave again, nothing is paid nor laid
            expect(Covenants.get(minecraft).change(book -> book.allowDrawing(MATE, player.getUUID(), false)).done(), "The owner should take the leave back");
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, slate);
            expectPaid(minecraft, "A rune laid without leave to draw", 0, 0, () -> useOn(player, new BlockPos(20, GROUND_Y - 1, 6)));
            expect(laid.complexes().size() == 2, "Without leave to draw, no rune should be laid");
            player.setShiftKeyDown(false);
        });
    }

    /** Runs a laying, checking what the covenant's hoard gave for it and that its log keeps as much. */
    private static void expectPaid(MinecraftServer minecraft, String what, int ink, int fiery, Runnable laying)
    {
        var shared = covenantHoard(minecraft);
        long inkBefore = shared.count(INK);
        long fieryBefore = shared.reserve().amountOf(EssenceRegistry.FIERY);
        long inkLogged = loggedInk(minecraft);
        long fieryLogged = loggedFiery(minecraft);
        laying.run();
        long inkTaken = inkBefore - shared.count(INK);
        long fieryTaken = fieryBefore - shared.reserve().amountOf(EssenceRegistry.FIERY);
        expect(inkTaken == ink && fieryTaken == fiery, what + " should take " + ink + " ink and " + fiery + " Fiery from the covenant's hoard, took " + inkTaken
                                                       + " and " + fieryTaken);
        expect(loggedInk(minecraft) - inkLogged == ink && loggedFiery(minecraft) - fieryLogged == fiery, what + " should be in the covenant's log");
    }

    private static long loggedInk(MinecraftServer minecraft)
    {
        return logged(minecraft, covenantHoard(minecraft).key().id(), player(minecraft).getUUID(), HoardLedger.Kind.TOOK, RuneContent.GRAVING_INK);
    }

    private static long loggedFiery(MinecraftServer minecraft)
    {
        return HoardLogs.get(minecraft).of(covenantHoard(minecraft).key().id()).stream()
                .flatMap(ledger -> ledger.page(null, Integer.MAX_VALUE).stream())
                .filter(event -> event.member().equals(player(minecraft).getUUID()))
                .flatMap(event -> event.lines().stream())
                .filter(line -> line.kind() == HoardLedger.Kind.TOOK && line.subject().right().filter(essence -> essence == EssenceRegistry.FIERY).isPresent())
                .mapToLong(line -> line.count()).sum();
    }

    private static PocketHoard.Hoard covenantHoard(MinecraftServer minecraft)
    {
        return PocketHoard.get(minecraft).ofCovenant(Covenants.of(minecraft, player(minecraft).getUUID()).orElseThrow().id());
    }

    private static void press(TestServerContext server, Glyph glyph, int x, int y)
    {
        server.runOnServer(minecraft -> menu(minecraft).clickMenuButton(player(minecraft), GravingMenu.placeButton(glyph, x, y, 0)));
    }

    private static PocketHoard.Hoard hoard(MinecraftServer minecraft)
    {
        return PocketHoard.get(minecraft).of(player(minecraft).getUUID());
    }

    private static GravingTableTile table(MinecraftServer minecraft)
    {
        return (GravingTableTile) minecraft.overworld().getBlockEntity(TABLE);
    }

    private static GravingMenu menu(MinecraftServer minecraft)
    {
        return (GravingMenu) player(minecraft).containerMenu;
    }

    /** Whether the film's player stand-in wears something on its chest, as the armor reading dresses it and the mark's does not. */
    private static boolean userWearsChest(GravingScreen screen)
    {
        var scene = screen.foreseen();
        expect(scene != null, "The slate should be foreseen");
        return scene.cues().stream().anyMatch(cue -> cue instanceof Scene.Creature creature && creature.type() == EntityTypes.PLAYER
                                                     && !creature.gear().getOrDefault(EquipmentSlot.CHEST, ItemStack.EMPTY).isEmpty());
    }
}
