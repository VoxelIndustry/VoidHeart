package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.RunePedestalTile;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Rune Pedestal, for a survival player: a spent sword laid on it by hand floats there and gains charge from its tank each pour, with the script rising to
 * it; an empty hand takes it back, and breaking the pedestal drops it. A Void rune draws void energy instead. A Rune Staff used on a Ravenous Storage no
 * longer refills from it. Broken and set down again, a pedestal or a Graving Table keeps the essence in its tanks, and Jade names what a pedestal holds.
 */
public class RunePedestalClientTest implements FabricClientGameTest
{
    private static final int      Y        = FLAT_FEET;
    private static final BlockPos PEDESTAL = new BlockPos(-8, Y, 3);
    private static final BlockPos VOIDED   = new BlockPos(8, Y, 3);
    private static final BlockPos WELL     = new BlockPos(8, FLAT_GROUND - 1, 3);
    private static final BlockPos STORAGE  = new BlockPos(0, Y, 12);
    private static final int      TANK     = 1_000;

    private static final Rune VOID_TOUCH = new Rune(SlateSize.LESSER, List.of(new Placement(Glyph.VOID, 0, 0, 0), new Placement(Glyph.TOUCH, 2, 0, 0)));
    private static final Rune FIERY_BOLT = new Rune(SlateSize.LESSER, List.of(new Placement(Glyph.FIERY, 0, 0, 0), new Placement(Glyph.BOLT, 0, 2, 0)));

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                server.runOnServer(minecraft -> knowledge(minecraft).attune(3));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                essencePour(context, server);
                voidPour(context, server);
                relayThreads(context, server);
                staffOnStorage(context, server);
                keptEssence(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void essencePour(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.TOUCH, Glyph.STRIKE);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(PEDESTAL, RuneContent.RUNE_PEDESTAL.defaultBlockState());
            expect(pedestal(minecraft, PEDESTAL).receive(EssenceRegistry.FIERY, TANK) == TANK, "The pedestal's tank should take Fiery essence");
            giveSpent(minecraft, new ItemStack(Items.IRON_SWORD), rune);
        });

        // Laid by hand, the sword leaves the hand and floats over the pedestal
        aimAt(context, server, PEDESTAL);
        rightClick(context);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).getMainHandItem().isEmpty(), "Laying the sword should take it from the hand");
            expect(pedestal(minecraft, PEDESTAL).getHeld().has(VoidHeartDataComponents.RUNE), "The pedestal should hold the sword");
        });

        // Each pour adds its share and drains the tank by as much
        waitFor(context, server, RuneBalance.PEDESTAL_POUR_TICKS * 3, "The pedestal should pour into the spent sword",
                minecraft -> heldCharge(minecraft, PEDESTAL) > 0);
        int first = server.computeOnServer(minecraft -> heldCharge(minecraft, PEDESTAL));
        waitFor(context, server, RuneBalance.PEDESTAL_POUR_TICKS * 3, "The pedestal should keep pouring",
                minecraft -> heldCharge(minecraft, PEDESTAL) > first);
        server.runOnServer(minecraft ->
        {
            int charge = heldCharge(minecraft, PEDESTAL);
            expect(charge % RuneBalance.PEDESTAL_POUR == 0 && charge >= 2 * RuneBalance.PEDESTAL_POUR,
                    "Each pour should add " + RuneBalance.PEDESTAL_POUR + ", holds " + charge);
            int stored = pedestal(minecraft, PEDESTAL).stored(EssenceRegistry.FIERY);
            expect(stored == TANK - charge, "The tank should give exactly what was poured, holds " + stored + " after pouring " + charge);
            expect(pedestal(minecraft, PEDESTAL).isPouring(), "The pedestal should say it pours");
        });
        waitForClient(context, 20, "The client should learn the pedestal pours",
                minecraft -> minecraft.level.getBlockEntity(PEDESTAL) instanceof RunePedestalTile tile && tile.isPouring() && !tile.getHeld().isEmpty());

        // Each pour reaches the client, so the ring round the cap follows the charge
        int synced = server.computeOnServer(minecraft -> heldCharge(minecraft, PEDESTAL));
        waitForClient(context, RuneBalance.PEDESTAL_POUR_TICKS * 3, "The client should see the sword's charge grow past " + synced,
                minecraft -> minecraft.level.getBlockEntity(PEDESTAL) instanceof RunePedestalTile tile && RuneHolders.charge(tile.getHeld()) > synced);

        // Close by, the sword floating, the script climbing to it and the ring filling round the cap
        aimFrom(context, server, PEDESTAL.getX() + 0.5, Y, PEDESTAL.getZ() - 1.3, PEDESTAL.getX() + 0.5, Y + 0.75, PEDESTAL.getZ() + 0.5, 4);
        for (int shot = 0; shot < 3; shot++)
        {
            context.takeScreenshot("rune-pedestal-pouring-" + shot);
            context.waitTicks(3);
        }

        // Laying a second sword on the occupied pedestal swaps them, the charged one coming back
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            inventory.setItem(2, charged(new ItemStack(Items.DIAMOND_SWORD), rune, 0));
            inventory.setSelectedSlot(2);
        });
        aimAt(context, server, PEDESTAL);
        rightClick(context);
        server.runOnServer(minecraft ->
        {
            expect(pedestal(minecraft, PEDESTAL).getHeld().is(Items.DIAMOND_SWORD), "The second sword should replace the first on the pedestal");
            var inventory = player(minecraft).getInventory();
            boolean back = false;
            for (int slot = 0; slot < inventory.getContainerSize(); slot++)
                back |= inventory.getItem(slot).is(Items.IRON_SWORD) && RuneHolders.charge(inventory.getItem(slot)) > 0;
            expect(back, "The charged first sword should come back to the inventory");
            expect(inventory.getItem(2).isEmpty(), "The second sword should leave the hand");
        });

        // An empty hand takes it back
        server.runOnServer(minecraft -> player(minecraft).getInventory().setSelectedSlot(1));
        aimAt(context, server, PEDESTAL);
        rightClick(context);
        server.runOnServer(minecraft ->
        {
            expect(pedestal(minecraft, PEDESTAL).getHeld().isEmpty(), "An empty hand should take the sword back");
            var inventory = player(minecraft).getInventory();
            boolean back = false;
            for (int slot = 0; slot < inventory.getContainerSize(); slot++)
                back |= inventory.getItem(slot).is(Items.IRON_SWORD) && RuneHolders.charge(inventory.getItem(slot)) > 0;
            expect(back, "The charged sword should be back in the inventory");
            // Laid again, then the pedestal is broken
            pedestal(minecraft, PEDESTAL).hold(charged(new ItemStack(Items.IRON_SWORD), rune, 0));
        });
        context.waitTicks(2);
        server.runCommand("setblock " + PEDESTAL.getX() + " " + PEDESTAL.getY() + " " + PEDESTAL.getZ() + " air destroy");
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var dropped = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(PEDESTAL).inflate(3));
            expect(dropped.stream().anyMatch(item -> item.getItem().is(Items.IRON_SWORD) && rune.equals(item.getItem().get(VoidHeartDataComponents.RUNE))),
                    "Breaking the pedestal should drop the sword it held, dropped " + dropped.stream().map(ItemEntity::getItem).toList());
        });
        clearScene(server);
    }

    private static void voidPour(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            level.setBlockAndUpdate(VOIDED, RuneContent.RUNE_PEDESTAL.defaultBlockState());
            expect(RuneHolders.element(charged(new ItemStack(Items.IRON_SWORD), VOID_TOUCH, 0)) == Glyph.VOID, "The test rune should be of Void");
            giveSpent(minecraft, new ItemStack(Items.IRON_SWORD), VOID_TOUCH);
        });
        aimAt(context, server, VOIDED);
        rightClick(context);
        expect(server.computeOnServer(minecraft -> !pedestal(minecraft, VOIDED).getHeld().isEmpty()), "The pedestal should hold the Void sword");
        waitFor(context, server, RuneBalance.PEDESTAL_POUR_TICKS * 4, "A Void rune should draw void energy from the well",
                minecraft -> heldCharge(minecraft, VOIDED) >= 2 * RuneBalance.PEDESTAL_POUR);
        aimFrom(context, server, VOIDED.getX() + 0.5, Y, VOIDED.getZ() - 1.3, VOIDED.getX() + 0.5, Y + 0.75, VOIDED.getZ() + 0.5, 4);
        context.takeScreenshot("rune-pedestal-void");
        // From above, the ring round the cap reads as a dial
        aimFrom(context, server, VOIDED.getX() + 0.5, Y + 0.6, VOIDED.getZ() - 1.0, VOIDED.getX() + 0.5, Y + 0.6, VOIDED.getZ() + 0.5, 4);
        context.takeScreenshot("rune-pedestal-ring");
        server.runOnServer(minecraft -> pedestal(minecraft, VOIDED).take());
    }

    private static final BlockPos FED_PEDESTAL = new BlockPos(-8, Y, -10);
    private static final BlockPos FED_TABLE    = new BlockPos(-8, Y, -14);

    /**
     * A relay feeding a pedestal holding a tool, or a Graving Table with a sword on it, splits its beam into threads sinking into the item.
     */
    private static void relayThreads(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.TOUCH, Glyph.STRIKE);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(FED_PEDESTAL, RuneContent.RUNE_PEDESTAL.defaultBlockState());
            pedestal(minecraft, FED_PEDESTAL).hold(charged(new ItemStack(Items.IRON_SWORD), rune, 0));
            essenceForAltar(level, FED_PEDESTAL, EssenceRegistry.FIERY);
            level.setBlockAndUpdate(FED_TABLE, RuneContent.GRAVING_TABLE.defaultBlockState());
            ((GravingTableTile) level.getBlockEntity(FED_TABLE)).work().setItem(0, charged(new ItemStack(Items.IRON_SWORD), rune, 0));
            essenceForAltar(level, FED_TABLE, EssenceRegistry.FIERY);
        });
        // Relays look for what to link every two seconds, then the client grows the strand out
        waitForClient(context, 200, "A relay's strand should reach the pedestal on the client", minecraft -> strandReaches(minecraft, FED_PEDESTAL));
        aimFrom(context, server, FED_PEDESTAL.getX() - 2.5, Y + 0.5, FED_PEDESTAL.getZ() + 2.5, FED_PEDESTAL.getX() - 1.5, Y + 0.8, FED_PEDESTAL.getZ() + 0.5, 4);
        context.takeScreenshot("rune-pedestal-relay-threads");
        waitForClient(context, 200, "A relay's strand should reach the Graving Table on the client", minecraft -> strandReaches(minecraft, FED_TABLE));
        aimFrom(context, server, FED_TABLE.getX() - 2.5, Y + 0.5, FED_TABLE.getZ() + 2.5, FED_TABLE.getX() - 1.5, Y + 0.8, FED_TABLE.getZ() + 0.5, 4);
        context.takeScreenshot("graving-table-relay-threads");
    }

    /**
     * Whether one of the two relays the scene stands, five blocks west of the pedestal and of the table, has grown a strand all the way to the target.
     */
    private static boolean strandReaches(Minecraft minecraft, BlockPos target)
    {
        for (var relay : List.of(FED_PEDESTAL.offset(-5, 0, 0), FED_TABLE.offset(-5, 0, 0)))
            if (minecraft.level.getBlockEntity(relay) instanceof RavenousRelayTile tile)
            {
                var link = tile.getOutgoingStrands(1).get(target);
                if (link != null && link.growth() >= 1)
                    return true;
            }
        return false;
    }

    private static void staffOnStorage(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(STORAGE, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
            ((RavenousStorageTile) level.getBlockEntity(STORAGE)).receive(EssenceRegistry.FIERY, TANK);
            giveSpent(minecraft, new ItemStack(RuneContent.RUNE_STAFF), FIERY_BOLT);
        });
        aimAt(context, server, STORAGE);
        rightClick(context);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            int charge = RuneHolders.charge(player(minecraft).getMainHandItem());
            expect(player(minecraft).getMainHandItem().is(RuneContent.RUNE_STAFF), "The staff should still be in hand");
            expect(charge == 0, "A Ravenous Storage should no longer refill a Rune Staff, it holds " + charge);
            int stored = ((RavenousStorageTile) minecraft.overworld().getBlockEntity(STORAGE)).amountOf(EssenceRegistry.FIERY);
            expect(stored == TANK, "The storage should keep its essence, holds " + stored);
        });
    }

    private static final BlockPos KEPT_PEDESTAL = new BlockPos(-14, Y, 3);
    private static final BlockPos KEPT_TABLE    = new BlockPos(-14, Y, 8);
    private static final int      KEPT_FIERY    = 300;
    private static final int      KEPT_STILL    = 120;

    /**
     * A pedestal and a table with essence in their tanks, broken by the player: each drops itself carrying that essence, and set down again by hand holds
     * it once more.
     */
    private static void keptEssence(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(KEPT_PEDESTAL, RuneContent.RUNE_PEDESTAL.defaultBlockState());
            level.setBlockAndUpdate(KEPT_TABLE, RuneContent.GRAVING_TABLE.defaultBlockState());
            var pedestal = pedestal(minecraft, KEPT_PEDESTAL);
            pedestal.receive(EssenceRegistry.FIERY, KEPT_FIERY);
            pedestal.receive(EssenceRegistry.STILLNESS, KEPT_STILL);
            var table = (GravingTableTile) level.getBlockEntity(KEPT_TABLE);
            table.receive(EssenceRegistry.FIERY, KEPT_FIERY);
            table.receive(EssenceRegistry.STILLNESS, KEPT_STILL);
            player(minecraft).getInventory().clearContent();
        });

        // Jade names both essences the pedestal holds
        hideGui(context, false);
        aimAt(context, server, KEPT_PEDESTAL);
        context.waitTicks(10);
        context.takeScreenshot("rune-pedestal-jade");
        hideGui(context, true);

        for (var pos : List.of(KEPT_PEDESTAL, KEPT_TABLE))
        {
            var stack = server.computeOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                level.destroyBlock(pos, true, player(minecraft));
                var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2));
                expect(dropped.size() == 1, "Breaking at " + pos + " should drop one item, dropped " + dropped.stream().map(ItemEntity::getItem).toList());
                var item = dropped.getFirst().getItem().copy();
                dropped.getFirst().discard();
                var tanks = item.get(VoidHeartDataComponents.MULTI_ESSENCE_STORAGE);
                expect(tanks != null && tanks.amountOf(EssenceRegistry.FIERY) == KEPT_FIERY && tanks.amountOf(EssenceRegistry.STILLNESS) == KEPT_STILL,
                        "The dropped " + item + " should carry its essence, carries " + tanks);
                var inventory = player(minecraft).getInventory();
                inventory.setItem(0, item);
                inventory.setSelectedSlot(0);
                return item;
            });
            // Set down again by hand on the ground where it stood
            aimFrom(context, server, pos.getX() + 0.5, Y, pos.getZ() - 1.5, pos.getX() + 0.5, Y, pos.getZ() + 0.5, 5);
            rightClick(context);
            context.waitTicks(2);
            server.runOnServer(minecraft ->
            {
                var tile = minecraft.overworld().getBlockEntity(pos);
                int fiery, still;
                if (tile instanceof RunePedestalTile pedestal)
                {
                    fiery = pedestal.stored(EssenceRegistry.FIERY);
                    still = pedestal.stored(EssenceRegistry.STILLNESS);
                }
                else if (tile instanceof GravingTableTile table)
                {
                    fiery = table.held(EssenceRegistry.FIERY);
                    still = table.held(EssenceRegistry.STILLNESS);
                }
                else
                    throw new AssertionError("Setting " + stack + " down should place it again at " + pos + ", found " + tile);
                expect(fiery == KEPT_FIERY && still == KEPT_STILL,
                        "Set down again, " + stack + " should hold its essence again, holds " + fiery + " Fiery and " + still + " Stillness");
                expect(player(minecraft).getMainHandItem().isEmpty(), "Setting it down should take it from the hand");
            });
        }

        // Broken empty, they drop plain items that stack
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.removeBlock(KEPT_PEDESTAL, false);
            level.setBlockAndUpdate(KEPT_PEDESTAL, RuneContent.RUNE_PEDESTAL.defaultBlockState());
            level.destroyBlock(KEPT_PEDESTAL, true, player(minecraft));
            var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(KEPT_PEDESTAL).inflate(2));
            expect(dropped.size() == 1 && !dropped.getFirst().getItem().has(VoidHeartDataComponents.MULTI_ESSENCE_STORAGE),
                    "An empty pedestal should drop a plain item, dropped " + dropped.stream().map(ItemEntity::getItem).toList());
        });
        clearScene(server);
    }

    // Scene

    private static void giveSpent(MinecraftServer minecraft, ItemStack stack, Rune rune)
    {
        var inventory = player(minecraft).getInventory();
        inventory.clearContent();
        inventory.setItem(0, charged(stack, rune, 0));
        inventory.setSelectedSlot(0);
    }

    private static ItemStack charged(ItemStack stack, Rune rune, int charge)
    {
        stack.set(VoidHeartDataComponents.RUNE, rune);
        RuneHolders.setCharge(stack, RuneHolders.element(stack), charge);
        return stack;
    }

    /**
     * Stands the player two blocks south of a block, looking at its middle, close enough to use it.
     */
    private static void aimAt(ClientGameTestContext context, TestServerContext server, BlockPos pos)
    {
        aimFrom(context, server, pos.getX() + 0.5, Y, pos.getZ() - 1.5, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 5);
    }

    private static RunePedestalTile pedestal(MinecraftServer minecraft, BlockPos pos)
    {
        if (!(minecraft.overworld().getBlockEntity(pos) instanceof RunePedestalTile tile))
            throw new AssertionError("Expected a Rune Pedestal at " + pos);
        return tile;
    }

    private static int heldCharge(MinecraftServer minecraft, BlockPos pos)
    {
        return RuneHolders.charge(pedestal(minecraft, pos).getHeld());
    }
}
