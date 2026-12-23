package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.screen.TrawlerScreen;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryLayout;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryTile;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.hoard.HoardLedger;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorItem;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.content.trawler.TrawlPartBlock;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerContent;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerCrownBlock;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerCrownTile;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerLayout;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The World Trawler's cage over a formed armillary: an incomplete one shows its missing blocks and what stands in their way, a whole one forms into its
 * ribcage, opens its screen, makes an anchor in its bay and charges it with Contravoid, hangs its filament while the anchor is out, lets hoppers only take
 * from its hold, refuses a stranger, and unforms and drops what it held when broken.
 */
public class TrawlerClientTest implements FabricClientGameTest
{
    private static final BlockPos CORE  = new BlockPos(0, FLAT_FEET, 0);
    private static final BlockPos CROWN = TrawlerLayout.crownOver(CORE);
    /** The north arch, left out at first so the preview shows it. */
    private static final BlockPos ARCH  = CROWN.north();
    /** The east collar, blocked by stone at first so the preview shows it red. */
    private static final BlockPos BLOCKED = CROWN.offset(1, -2, 0);

    private static final int  FORM_TICKS = 40;
    private static final UUID MATE       = UUID.fromString("a1a1a1a1-0000-4000-8000-0000000000d5");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("gamemode creative @a");
                context.waitTicks(20);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                server.runOnServer(TrawlerClientTest::buildArmillary);
                waitFor(context, server, 200, "the armillary under the trawler did not form", minecraft -> armillary(minecraft).isFormed());

                checkPreview(context, server);
                checkForming(context, server);
                checkDrawing(context, server);
                checkScreenAndAnchor(context, server);
                checkFilament(context, server);
                checkHoppers(context, server);
                checkStranger(context, server);
                checkBreaking(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void buildArmillary(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        level.setBlockAndUpdate(CORE.below(3), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        level.setBlockAndUpdate(CORE, VoidHeartBlocks.ARMILLARY_CORE.defaultBlockState());
        for (var part : ArmillaryLayout.base(CORE))
            level.setBlockAndUpdate(part.pos(), part.block().defaultBlockState());
    }

    private static ArmillaryTile armillary(MinecraftServer minecraft)
    {
        return (ArmillaryTile) minecraft.overworld().getBlockEntity(CORE);
    }

    private static TrawlerCrownTile crown(MinecraftServer minecraft)
    {
        return (TrawlerCrownTile) minecraft.overworld().getBlockEntity(CROWN);
    }

    private static void placeCage(MinecraftServer minecraft, boolean leaveGaps)
    {
        var level = minecraft.overworld();
        for (var part : TrawlerLayout.parts())
        {
            var pos = CROWN.offset(part.offset());
            if (leaveGaps && pos.equals(ARCH))
                continue;
            if (leaveGaps && pos.equals(BLOCKED))
            {
                level.setBlockAndUpdate(pos, Blocks.COBBLESTONE.defaultBlockState());
                continue;
            }
            var block = part.kind() == TrawlerLayout.Kind.COLLAR ? TrawlerContent.TRAWL_COLLAR : TrawlerContent.TRAWL_RIB;
            level.setBlockAndUpdate(pos, block.defaultBlockState());
        }
        if (!level.getBlockState(CROWN).is(TrawlerContent.TRAWLER_CROWN))
            level.setBlockAndUpdate(CROWN, TrawlerContent.TRAWLER_CROWN.defaultBlockState());
    }

    /** Looks at the cage from the south, a little below it, with the rings under it in view. */
    private static void aimAtCage(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, CORE.getX() + 0.5, FLAT_FEET, CORE.getZ() + 8.5, CORE.getX() + 0.5, CORE.getY() + 4, CORE.getZ() + 0.5, 20);
    }

    /**
     * Used while a block is missing and another stands in the way, the crown says so and shows the cage it waits for, ghosting the missing arch and
     * marking the cobblestone red.
     */
    private static void checkPreview(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> placeCage(minecraft, true));
        context.waitTicks(FORM_TICKS);
        expect(server.computeOnServer(minecraft -> !crown(minecraft).isFormed()), "a cage missing an arch should not form");

        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            useOn(player(minecraft), CROWN);
        });
        waitForClient(context, 40, "the crown should say its cage is unfinished",
                minecraft -> overlay(minecraft).equals(Component.translatable("voidheart.trawler.problem.incomplete").getString()));
        waitForClient(context, 40, "the crown's preview should reach the client",
                minecraft -> minecraft.level.getBlockEntity(CROWN) instanceof TrawlerCrownTile tile && tile.isPreviewActive());

        hideGui(context, true);
        aimAtCage(context, server);
        context.takeScreenshot("trawler-preview");
        hideGui(context, false);
    }

    /** Filled in, the cage forms: every block takes its piece and the crown its formed shape. */
    private static void checkForming(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().removeBlock(BLOCKED, false);
            placeCage(minecraft, false);
        });
        waitFor(context, server, FORM_TICKS * 2, "a whole cage over a formed armillary should form", minecraft -> crown(minecraft).isFormed());
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getBlockState(CROWN).getValue(TrawlerCrownBlock.FORMED), "the formed crown should show formed");
            for (var part : TrawlerLayout.parts())
            {
                var state = level.getBlockState(CROWN.offset(part.offset()));
                expect(state.getValue(TrawlPartBlock.PART) == TrawlPartBlock.Part.of(part.piece()) && state.getValue(TrawlPartBlock.FACING) == part.facing(),
                        "the block at " + part.offset() + " should show " + part.piece() + " facing " + part.facing() + ", not " + state);
            }
        });
        context.waitTicks(5);

        hideGui(context, true);
        aimAtCage(context, server);
        context.takeScreenshot("trawler-formed");
        aimFrom(context, server, CORE.getX() + 5.5, CORE.getY() + 7, CORE.getZ() + 5.5, CORE.getX() + 0.5, CORE.getY() + 5, CORE.getZ() + 0.5, 20);
        context.takeScreenshot("trawler-formed-above");
        server.runCommand("time set midnight");
        context.waitTicks(5);
        aimAtCage(context, server);
        context.takeScreenshot("trawler-formed-night");
        server.runCommand("time set noon");
        hideGui(context, false);
    }

    /**
     * The plate under the bay lays out what it lacks, from the player's hoard first and then the covenant's once its owner lets them draw on it, keeping
     * bundles grown into a habit and taking the smallest plain one.
     */
    private static void checkDrawing(ClientGameTestContext context, TestServerContext server)
    {
        var gold = ItemVariant.of(VoidHeartItems.RAVENOUS_GOLD_INGOT);
        var pearl = ItemVariant.of(VoidHeartItems.VOID_PEARL);
        var small = ItemVariant.of(CrystalBundles.bundle(CrystalKind.AZURIUM, BundleSize.SMALL));
        var large = ItemVariant.of(CrystalBundles.bundle(CrystalKind.AZURIUM, BundleSize.LARGE));
        var clear = ItemVariant.of(CrystalBundles.bundleItem(CrystalKind.AZURIUM, BundleSize.SMALL, CrystalHabit.CLEAR));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            VoidPocketState.getVoidPocketState(minecraft.overworld()).createPocket(minecraft.getLevel(VoidHeart.VOID_WORLD_KEY), player.getUUID());
            var own = PocketHoard.get(minecraft).of(player.getUUID());
            own.setCoffer(new BlockPos(0, -60, 0), 64);
            own.insert(clear, 1);
            var covenants = Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(MATE, player.getUUID())).done() && covenants.change(book -> book.accept(player.getUUID(), MATE)).done(),
                    "the player should join a mate's covenant");
            var shared = covenantHoard(minecraft);
            shared.setCoffer(new BlockPos(1, -60, 0), 64);
            shared.insert(gold, 10);
            shared.insert(pearl, 10);
            shared.insert(large, 1);
            shared.insert(small, 2);
        });
        aimAtCage(context, server);
        server.runOnServer(minecraft -> useOn(player(minecraft), CROWN));
        waitForClient(context, 40, "the formed crown should open the trawler's screen", minecraft -> minecraft.gui.screen() instanceof TrawlerScreen);
        context.waitTicks(15);
        expectDrawable(context, TrawlerCrownTile.Drawable.NOT_HELD, "without leave to draw, only a bundle with a habit is held");
        pressDraw(context);
        context.takeScreenshot("trawler-screen-draw-lacking");
        server.runOnServer(minecraft -> expect(crown(minecraft).isEmpty(), "nothing should be laid out from a hoard the player may not draw on"));

        // Their own hoard holds a part of it, which is laid out alone
        server.runOnServer(minecraft ->
        {
            var own = PocketHoard.get(minecraft).of(player(minecraft).getUUID());
            own.insert(gold, 1);
            own.insert(pearl, 3);
        });
        context.waitTicks(15);
        expectDrawable(context, TrawlerCrownTile.Drawable.HELD, "the player's own hoard holds a part of it");
        pressDraw(context);
        context.takeScreenshot("trawler-screen-draw-part");
        server.runOnServer(minecraft ->
        {
            var crown = crown(minecraft);
            var own = PocketHoard.get(minecraft).of(player(minecraft).getUUID());
            expect(crown.getItem(TrawlerCrownTile.GOLD).getCount() == 1 && pearlsLaid(crown) == 3 && crown.getItem(TrawlerCrownTile.BUNDLE).isEmpty(),
                    "what the player's own hoard holds should be laid out");
            expect(own.count(gold) == 0 && own.count(pearl) == 0 && own.count(clear) == 1, "the hoard should give what was laid and keep the bundle with a habit");
            expect(covenantHoard(minecraft).count(gold) == 10, "the covenant's hoard should be left alone");
            expect(Covenants.get(minecraft).change(book -> book.allowDrawing(MATE, player(minecraft).getUUID(), true)).done(), "the owner should let the player draw");
        });

        context.waitTicks(15);
        expectDrawable(context, TrawlerCrownTile.Drawable.HELD, "the covenant's hoard holds the rest");
        context.takeScreenshot("trawler-screen-draw-covenant");
        pressDraw(context);
        waitFor(context, server, 40, "the bay should start on an anchor once all is laid out", minecraft -> crown(minecraft).makingProgress() > 0);
        context.waitTicks(15);
        context.takeScreenshot("trawler-screen-draw-done");
        expectDrawable(context, TrawlerCrownTile.Drawable.NOTHING_MISSING, "nothing is missing any more");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var crown = crown(minecraft);
            expect(crown.getItem(TrawlerCrownTile.GOLD).getCount() == TrawlBalance.ANCHOR_GOLD && pearlsLaid(crown) == TrawlBalance.ANCHOR_PEARLS
                   && small.matches(crown.getItem(TrawlerCrownTile.BUNDLE)), "the rest should be laid out, with the smallest bundle");
            var shared = covenantHoard(minecraft);
            expect(shared.count(gold) == 9 && shared.count(pearl) == 9 && shared.count(small) == 1 && shared.count(large) == 1,
                    "the covenant's hoard should give only what was missing");
            var hoard = shared.key().id();
            expect(logged(minecraft, hoard, player.getUUID(), HoardLedger.Kind.TOOK, VoidHeartItems.RAVENOUS_GOLD_INGOT) == 1
                   && logged(minecraft, hoard, player.getUUID(), HoardLedger.Kind.TOOK, VoidHeartItems.VOID_PEARL) == 1
                   && logged(minecraft, hoard, player.getUUID(), HoardLedger.Kind.TOOK, small.getItem()) == 1, "the covenant's log should keep what was taken");

            for (int slot = TrawlerCrownTile.GOLD; slot <= TrawlerCrownTile.BUNDLE; slot++)
                crown.setItem(slot, ItemStack.EMPTY);
            Covenants.get(minecraft).change(book -> book.leave(player.getUUID()));
        });
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);
    }

    private static void pressDraw(ClientGameTestContext context)
    {
        click(context, context.computeOnClient(minecraft -> ((TrawlerScreen) minecraft.gui.screen()).drawCenter()));
        context.waitTicks(10);
    }

    private static void expectDrawable(ClientGameTestContext context, TrawlerCrownTile.Drawable drawable, String why)
    {
        var shown = context.computeOnClient(minecraft -> ((TrawlerScreen) minecraft.gui.screen()).getMenu().drawable());
        expect(shown == drawable, "the plate should show " + drawable + ", not " + shown + ": " + why);
    }

    private static int pearlsLaid(TrawlerCrownTile crown)
    {
        int laid = 0;
        for (int pearl = 0; pearl < TrawlerCrownTile.PEARL_SLOTS; pearl++)
            laid += crown.getItem(TrawlerCrownTile.PEARLS + pearl).getCount();
        return laid;
    }

    private static PocketHoard.Hoard covenantHoard(MinecraftServer minecraft)
    {
        return PocketHoard.get(minecraft).ofCovenant(Covenants.of(minecraft, player(minecraft).getUUID()).orElseThrow().id());
    }

    /**
     * Its owner opens the screen; laid out in the bay, gold, pearls and a bundle become an anchor after a minute, and Contravoid relayed to the crown
     * lights the anchor's rings, one for each thousand.
     */
    private static void checkScreenAndAnchor(ClientGameTestContext context, TestServerContext server)
    {
        aimAtCage(context, server);
        server.runOnServer(minecraft -> useOn(player(minecraft), CROWN));
        waitForClient(context, 40, "the formed crown should open the trawler's screen", minecraft -> minecraft.gui.screen() instanceof TrawlerScreen);
        context.waitTicks(10);
        context.takeScreenshot("trawler-screen-empty");

        server.runOnServer(minecraft ->
        {
            var crown = crown(minecraft);
            crown.setItem(TrawlerCrownTile.GOLD, new ItemStack(VoidHeartItems.RAVENOUS_GOLD_INGOT, TrawlBalance.ANCHOR_GOLD));
            for (int pearl = 0; pearl < TrawlerCrownTile.PEARL_SLOTS; pearl++)
                crown.setItem(TrawlerCrownTile.PEARLS + pearl, new ItemStack(VoidHeartItems.VOID_PEARL));
            crown.setItem(TrawlerCrownTile.BUNDLE, new ItemStack(CrystalBundles.bundle(CrystalKind.AZURIUM, BundleSize.SMALL)));
            crown.setItem(3, new ItemStack(Items.AMETHYST_SHARD, 12));
        });
        waitFor(context, server, 200, "the bay should start making an anchor", minecraft -> crown(minecraft).makingProgress() > 0);
        context.waitTicks(TrawlBalance.ANCHOR_TICKS / 3);
        context.takeScreenshot("trawler-screen-making");

        waitFor(context, server, TrawlBalance.ANCHOR_TICKS * 2, "the bay should make an anchor within two minutes",
                minecraft -> !crown(minecraft).getItem(TrawlerCrownTile.ANCHOR).isEmpty());
        server.runOnServer(minecraft ->
        {
            var crown = crown(minecraft);
            boolean pearlsLeft = false;
            for (int pearl = 0; pearl < TrawlerCrownTile.PEARL_SLOTS; pearl++)
                pearlsLeft |= !crown.getItem(TrawlerCrownTile.PEARLS + pearl).isEmpty();
            expect(crown.getItem(TrawlerCrownTile.GOLD).isEmpty() && !pearlsLeft && crown.getItem(TrawlerCrownTile.BUNDLE).isEmpty(),
                    "making the anchor should use up what the bay held");
            var anchor = crown.getItem(TrawlerCrownTile.ANCHOR);
            expect(crown.isCurrent(anchor), "the new anchor should be the one the trawler answers to");
            expect(TrawlAnchorItem.depth(anchor) == 0, "a new anchor should hold no charge");

            int taken = crown.receive(EssenceRegistry.CONTRAVOID, (int) (TrawlBalance.CONTRAVOID_PER_DEPTH * 2.5));
            expect(taken == (int) (TrawlBalance.CONTRAVOID_PER_DEPTH * 2.5), "the anchor should take Contravoid in the bay, took " + taken);
            expect(TrawlAnchorItem.depth(crown.getItem(TrawlerCrownTile.ANCHOR)) == 2, "two and a half thousand Contravoid should light two rings, lit "
                                                                                         + TrawlAnchorItem.depth(crown.getItem(TrawlerCrownTile.ANCHOR)));
        });
        context.waitTicks(10);
        context.takeScreenshot("trawler-screen-charged");

        server.runCommand("execute as @p at @p run voidheart trawler charge 5");
        server.runOnServer(minecraft -> expect(crown(minecraft).receive(EssenceRegistry.CONTRAVOID, 500) == 0, "a fully charged anchor should take no more"));
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);
    }

    /** Taken from the bay, the anchor is out, and a dark filament hangs from the crown into the rings until it comes back. */
    private static void checkFilament(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var anchor = crown(minecraft).removeItemNoUpdate(TrawlerCrownTile.ANCHOR);
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, anchor);
        });
        waitForClient(context, 40, "the client should see the anchor out",
                minecraft -> minecraft.level.getBlockEntity(CROWN) instanceof TrawlerCrownTile tile && tile.isAnchorOut());

        // Drawing for a new anchor meanwhile warns that the one that is out would die
        server.runOnServer(minecraft ->
        {
            PocketHoard.get(minecraft).of(player(minecraft).getUUID()).insert(ItemVariant.of(VoidHeartItems.VOID_PEARL), 1);
            useOn(player(minecraft), CROWN);
        });
        waitForClient(context, 40, "the trawler's screen should open with its anchor out", minecraft -> minecraft.gui.screen() instanceof TrawlerScreen);
        context.waitTicks(15);
        expectDrawable(context, TrawlerCrownTile.Drawable.HELD, "the hoard holds a pearl for the empty bay");
        context.takeScreenshot("trawler-screen-draw-anchor-out");
        pressDraw(context);
        server.runOnServer(minecraft ->
        {
            expect(pearlsLaid(crown(minecraft)) == 1, "the plate should still lay out a pearl with the anchor out");
            crown(minecraft).setItem(TrawlerCrownTile.PEARLS, ItemStack.EMPTY);
        });
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);

        hideGui(context, true);
        aimFrom(context, server, CORE.getX() + 0.5, CORE.getY() + 1, CORE.getZ() + 5.5, CORE.getX() + 0.5, CORE.getY() + 4, CORE.getZ() + 0.5, 20);
        context.takeScreenshot("trawler-filament");
        server.runCommand("time set midnight");
        context.waitTicks(5);
        context.takeScreenshot("trawler-filament-night");
        server.runCommand("time set noon");
        hideGui(context, false);

        server.runOnServer(minecraft ->
        {
            var anchor = player(minecraft).getMainHandItem().copy();
            expect(TrawlAnchorItem.depth(anchor) == TrawlBalance.MAX_DEPTH, "the anchor taken out should keep its five rings");
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            crown(minecraft).setItem(TrawlerCrownTile.ANCHOR, anchor);
        });
        waitFor(context, server, 20, "an anchor back in the bay should no longer be out", minecraft -> !crown(minecraft).isAnchorOut());
    }

    /** A hopper under the crown empties the hold, and one over it puts nothing in. */
    private static void checkHoppers(ClientGameTestContext context, TestServerContext server)
    {
        var under = CROWN.below();
        var over = CROWN.above();
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(under, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
            level.setBlockAndUpdate(over, Blocks.HOPPER.defaultBlockState());
            ((HopperBlockEntity) level.getBlockEntity(over)).setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        });
        waitFor(context, server, 400, "a hopper under the crown should take the hold's shards",
                minecraft -> crown(minecraft).getItem(3).isEmpty());
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var hopperOver = (HopperBlockEntity) level.getBlockEntity(over);
            expect(hopperOver.getItem(0).getCount() == 4, "a hopper over the crown should put nothing into it");
            var crown = crown(minecraft);
            expect(!crown.getItem(TrawlerCrownTile.ANCHOR).isEmpty(), "a hopper should never take the anchor from the bay");
            level.removeBlock(under, false);
            level.removeBlock(over, false);
        });
    }

    /** Someone the armillary's owner has no covenant with is turned away. */
    private static void checkStranger(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            armillary(minecraft).setOwner(UUID.randomUUID());
            useOn(player(minecraft), CROWN);
        });
        waitForClient(context, 40, "a stranger should be told the trawler is not theirs",
                minecraft -> overlay(minecraft).equals(Component.translatable("voidheart.trawler.not_yours").getString()));
        expect(context.computeOnClient(minecraft -> !(minecraft.gui.screen() instanceof TrawlerScreen)), "a stranger should not open the trawler");
        server.runOnServer(minecraft -> armillary(minecraft).setOwner(player(minecraft).getUUID()));
    }

    /** Breaking a rib unforms the cage; breaking the crown drops it with its anchor. */
    private static void checkBreaking(ClientGameTestContext context, TestServerContext server)
    {
        var rib = CROWN.east();
        server.runOnServer(minecraft -> minecraft.overworld().destroyBlock(rib, true, player(minecraft)));
        waitFor(context, server, FORM_TICKS, "breaking a rib should unform the cage", minecraft -> !crown(minecraft).isFormed());
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(!level.getBlockState(CROWN).getValue(TrawlerCrownBlock.FORMED), "the unformed crown should show loose");
            for (var part : TrawlerLayout.parts())
            {
                var state = level.getBlockState(CROWN.offset(part.offset()));
                if (state.getBlock() instanceof TrawlPartBlock)
                    expect(state.getValue(TrawlPartBlock.PART) == TrawlPartBlock.Part.LOOSE, "the block at " + part.offset() + " should be loose again");
            }
            expect(count(minecraft, rib, TrawlerContent.TRAWL_RIB.asItem()) == 1, "the broken rib should drop itself");

            level.destroyBlock(CROWN, true, player(minecraft));
        });
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            expect(count(minecraft, CROWN, TrawlerContent.TRAWLER_CROWN.asItem()) == 1, "the broken crown should drop itself");
            expect(count(minecraft, CROWN, TrawlerContent.TRAWL_ANCHOR) == 1, "the broken crown should drop the anchor in its bay");
            minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(CROWN).inflate(4)).forEach(ItemEntity::discard);
        });
    }

    private static int count(MinecraftServer minecraft, BlockPos around, net.minecraft.world.item.Item item)
    {
        int count = 0;
        for (var drop : minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(3)))
        {
            if (drop.getItem().is(item))
                count += drop.getItem().getCount();
        }
        return count;
    }
}
