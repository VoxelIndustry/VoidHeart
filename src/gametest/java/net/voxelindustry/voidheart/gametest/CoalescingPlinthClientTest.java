package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.coalescence.BoundlessVesselBlock;
import net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent;
import net.voxelindustry.voidheart.common.content.coalescence.CoalescingPlinthTile;
import net.voxelindustry.voidheart.common.content.coalescence.VesselFill;
import net.voxelindustry.voidheart.common.content.crystal.CrystalCradleTile;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.energy.pearl.HangingPearlTile;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearArea;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearScene;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.useOn;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;

/**
 * Automating coalescence. Offering coalesces as the other essences do. A Coalescing Plinth under a ringed pearl raises an empty vessel fed by a hopper,
 * takes it down once bound, lets a hopper under it pull the coalesced essence out and raises the next; with the slot for that essence full, the bound
 * vessel stays up. Empty vessels go in by hand, an empty hand takes the coalesced essence, and it breaks with what it holds. A cradle pouring into the
 * pearl takes azurium from a hopper over it, while a stranger's cradle and rubrum are refused. A vessel rises out of the plinth before it stands on top;
 * captures show the rise at three moments, a sweep frozen halfway up, and the plinth with a vessel on it and empty.
 */
public class CoalescingPlinthClientTest implements FabricClientGameTest
{
    private static final int      P       = FLAT_FEET + 3;
    private static final BlockPos PEARL   = new BlockPos(0, P, 0);
    // The plinth replaces the ground under the vessel, three blocks under the pearl
    private static final BlockPos PLINTH  = new BlockPos(0, FLAT_FEET - 1, 0);
    private static final BlockPos VESSEL  = PLINTH.above();
    private static final BlockPos FEEDER  = PLINTH.west();
    private static final BlockPos DRAIN   = PLINTH.below();
    private static final BlockPos CRADLE  = new BlockPos(2, FLAT_FEET, 1);
    private static final BlockPos STRANGE = new BlockPos(-2, FLAT_FEET, 1);
    private static final int      RING    = SuperfluidBalance.RING_UNITS;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            server.runCommand("execute as @a run voidheart research grant voidheart:superfluid_azurium");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            clearArea(server, 0);
            clearScene(server);
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " -5.5");
            context.waitTicks(5);

            hangPearl(context, server);
            plinthRaisesAndLowers(context, server);
            fullSlotKeepsTheVesselUp(context, server);
            handsAndBreaking(context, server);
            cradlesTakeFromHoppers(context, server);
            clearScene(server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    private static void hangPearl(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock 0 " + (P + 2) + " 0 voidheart:voidstone_bricks");
        server.runCommand("setblock 0 " + (P + 1) + " 0 iron_chain[axis=y]");
        server.runCommand("setblock 0 " + P + " 0 voidheart:hanging_rubrum_pearl");
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var pearl = pearl(minecraft);
            pearl.setShare(1);
            pearl.setSuperfluid(3 * RING);
        });
    }

    private static void plinthRaisesAndLowers(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + at(PLINTH) + " voidheart:coalescing_plinth");
        server.runCommand("setblock " + at(FEEDER) + " hopper[facing=east]");
        server.runCommand("setblock " + at(DRAIN) + " hopper[facing=down]");
        server.runCommand("setblock " + at(DRAIN.below()) + " barrel");
        hideGui(context, true);
        aimFrom(context, server, 1.9, FLAT_FEET + 0.5, -1.6, 0.5, FLAT_FEET + 0.2, 0.5, 3);
        server.runCommand("item replace block " + at(FEEDER) + " container.0 with voidheart:boundless_vessel 3");

        // The vessel rises out of the plinth first, and only stands on top once risen
        waitFor(context, server, 60, "The plinth should start raising a vessel the hopper brought it", minecraft -> plinth(minecraft).isRising());
        expect(server.computeOnServer(minecraft -> fillAt(minecraft, VESSEL)) == null, "A rising vessel should not stand on top yet");
        waitForClient(context, 40, "The client should see the vessel rising",
                minecraft -> minecraft.level.getBlockEntity(PLINTH) instanceof CoalescingPlinthTile plinth && plinth.riseShare(0) >= 0);
        for (int moment = 0; moment < 3; moment++)
        {
            context.takeScreenshot("coalescing-plinth-rise-" + moment);
            context.waitTicks(3);
        }
        hideGui(context, false);
        waitFor(context, server, 60, "The risen vessel should stand on the plinth", minecraft -> fillAt(minecraft, VESSEL) == VesselFill.EMPTY);
        expect(!server.computeOnServer(minecraft -> plinth(minecraft).isRising()), "Once it stands on top, the plinth should be done raising");
        waitFor(context, server, 40, "The pearl should find the vessel on the plinth", minecraft -> pearl(minecraft).vesselBelow() == 3);

        hideGui(context, true);
        aimFrom(context, server, 2.6, FLAT_FEET + 0.6, -2.4, 0.5, FLAT_FEET + 0.5, 0.5, 3);
        context.takeScreenshot("coalescing-plinth-raised");
        hideGui(context, false);

        // Offering coalesces as the others do
        server.runOnServer(minecraft ->
        {
            var pearl = pearl(minecraft);
            var taken = pearl.receive(EssenceRegistry.OFFERING, 1000);
            expect(taken == 1000, "The pearl should press Offering, took " + taken);
            pearl.fillPress(EssenceRegistry.OFFERING.identifier());
        });
        waitFor(context, server, 80, "The coalesced Offering should reach the barrel under the plinth's hopper",
                minecraft -> count(minecraft, DRAIN.below(), CoalescenceContent.coalesced(VesselFill.OFFERING)) == 1);
        waitFor(context, server, 40, "The plinth should raise the next vessel", minecraft -> fillAt(minecraft, VESSEL) == VesselFill.EMPTY);
        server.runOnServer(minecraft ->
        {
            expect(pearl(minecraft).superfluid() == 2 * RING, "Binding should have unwound one ring, holds " + pearl(minecraft).superfluid());
            var held = plinth(minecraft).getItem(0).getCount() + count(minecraft, FEEDER, CoalescenceContent.BOUNDLESS_VESSEL.asItem());
            expect(held == 1, "Of three vessels, one went up full and one stands up now, so one should be left, " + held + " are");
        });
    }

    private static void fullSlotKeepsTheVesselUp(ClientGameTestContext context, TestServerContext server)
    {
        // With nowhere for it to go, the plinth leaves a bound vessel standing and the pearl waits
        server.runCommand("setblock " + at(DRAIN) + " voidheart:voidstone_bricks");
        server.runOnServer(minecraft ->
        {
            var plinth = plinth(minecraft);
            for (int slot = 1; slot < plinth.getContainerSize(); slot++)
                plinth.setItem(slot, ItemStack.EMPTY);
            plinth.setItem(CoalescingPlinthTile.slotOf(VesselFill.STILLNESS), new ItemStack(CoalescenceContent.coalesced(VesselFill.STILLNESS), CoalescingPlinthTile.HELD));
            pearl(minecraft).fillPress(EssenceRegistry.STILLNESS.identifier());
        });
        waitFor(context, server, 40, "The press should bind Stillness onto the raised vessel", minecraft -> fillAt(minecraft, VESSEL) == VesselFill.STILLNESS);
        context.waitTicks(20);
        expect(server.computeOnServer(minecraft -> fillAt(minecraft, VESSEL)) == VesselFill.STILLNESS,
                "With its Stillness slot full, the plinth should leave the bound vessel up");
        server.runOnServer(minecraft -> plinth(minecraft).setItem(CoalescingPlinthTile.slotOf(VesselFill.STILLNESS), ItemStack.EMPTY));
        waitFor(context, server, 20, "With room again, the plinth should take the vessel down",
                minecraft -> slotCount(minecraft, VesselFill.STILLNESS) == 1);
    }

    private static void handsAndBreaking(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(CoalescenceContent.BOUNDLESS_VESSEL, 2));
            player.getInventory().setSelectedSlot(0);
            int before = plinth(minecraft).getItem(0).getCount();
            useOn(player, PLINTH);
            var heldNow = plinth(minecraft).getItem(0).getCount();
            expect(heldNow == before + 2, "Two vessels used on the plinth should go in, it holds " + heldNow + " after " + before);

            player.getInventory().clearContent();
            useOn(player, PLINTH);
            var stillness = player.getInventory().countItem(CoalescenceContent.coalesced(VesselFill.STILLNESS));
            expect(stillness == 1, "An empty hand should take the plinth's Coalesced Stillness, took " + stillness);
            expect(slotCount(minecraft, VesselFill.STILLNESS) == 0, "The plinth should hold no Stillness once taken");
        });

        server.runCommand("kill @e[type=item]");
        hideGui(context, true);
        server.runCommand("setblock " + at(VESSEL) + " air");
        context.waitTicks(2);
        server.runOnServer(minecraft -> plinth(minecraft).setItem(0, ItemStack.EMPTY));
        aimFrom(context, server, 2.6, FLAT_FEET + 0.6, -2.4, 0.5, FLAT_FEET, 0.5, 3);
        context.takeScreenshot("coalescing-plinth-empty");

        // Frozen halfway up, swept close, to show the vessel coming out of the iris holds steady
        server.runOnServer(minecraft -> plinth(minecraft).setItem(0, new ItemStack(CoalescenceContent.BOUNDLESS_VESSEL)));
        waitForClient(context, 40, "The client should see the next vessel rising",
                minecraft -> minecraft.level.getBlockEntity(PLINTH) instanceof CoalescingPlinthTile plinth && plinth.riseShare(0) >= 0);
        context.waitTicks(4);
        server.runCommand("tick freeze");
        context.waitTicks(2);
        for (int step = 0; step < 8; step++)
        {
            aimFrom(context, server, 1.3 + step * 0.05, FLAT_FEET + 0.25, -1.0 + step * 0.07, 0.5, FLAT_FEET + 0.1, 0.5, 2);
            context.takeScreenshot("coalescing-plinth-rise-sweep-" + step);
        }
        server.runCommand("tick unfreeze");
        waitFor(context, server, 60, "The vessel should finish rising", minecraft -> fillAt(minecraft, VESSEL) == VesselFill.EMPTY);
        server.runCommand("setblock " + at(VESSEL) + " air");
        hideGui(context, false);

        server.runOnServer(minecraft ->
        {
            plinth(minecraft).setItem(CoalescingPlinthTile.slotOf(VesselFill.OFFERING), new ItemStack(CoalescenceContent.coalesced(VesselFill.OFFERING), 3));
        });
        // Out of reach of what it drops, which a creative player would pick up
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " -8.5");
        context.waitTicks(2);
        server.runCommand("setblock " + at(PLINTH) + " air destroy");
        context.waitTicks(5);
        var dropped = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(PLINTH).inflate(2)).stream()
                .map(ItemEntity::getItem).toList());
        long offerings = dropped.stream().filter(stack -> stack.is(CoalescenceContent.coalesced(VesselFill.OFFERING))).mapToInt(ItemStack::getCount).sum();
        long plinths = dropped.stream().filter(stack -> stack.is(CoalescenceContent.COALESCING_PLINTH.asItem())).mapToInt(ItemStack::getCount).sum();
        expect(offerings == 3, "A broken plinth should drop what it held, dropped " + offerings + " Coalesced Offering");
        expect(plinths == 1, "A broken plinth should drop itself, dropped " + plinths);
        server.runCommand("kill @e[type=item]");
    }

    private static void cradlesTakeFromHoppers(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> pearl(minecraft).setSuperfluid(0));
        for (var cradle : new BlockPos[] { CRADLE, STRANGE })
        {
            server.runCommand("setblock " + at(cradle) + " voidheart:crystal_cradle");
            server.runCommand("setblock " + at(cradle.above()) + " hopper[facing=down]");
        }
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            cradle(minecraft, CRADLE).claim(player(minecraft).getUUID());
            cradle(minecraft, STRANGE).claim(UUID.randomUUID());
        });
        server.runCommand("item replace block " + at(CRADLE.above()) + " container.0 with voidheart:rubrum_shard 1");
        context.waitTicks(30);
        expect(server.computeOnServer(minecraft -> count(minecraft, CRADLE.above(), VoidHeartItems.RUBRUM_SHARD)) == 1,
                "A cradle pouring into a pearl should refuse rubrum from a hopper");

        server.runCommand("item replace block " + at(CRADLE.above()) + " container.0 with voidheart:azurium_shard 3");
        server.runCommand("item replace block " + at(STRANGE.above()) + " container.0 with voidheart:azurium_shard 3");
        waitFor(context, server, 80, "The owner's cradle should take the hopper's three shards",
                minecraft -> count(minecraft, CRADLE.above(), VoidHeartItems.AZURIUM_SHARD) == 0);
        waitFor(context, server, 60, "The owner's cradle should pour the shards it took into the pearl",
                minecraft -> PEARL.equals(cradle(minecraft, CRADLE).pourTarget()) && pearl(minecraft).superfluid() > 0);
        server.runOnServer(minecraft ->
        {
            expect(count(minecraft, STRANGE.above(), VoidHeartItems.AZURIUM_SHARD) == 3, "A stranger's cradle should take nothing from a hopper");
            expect(cradle(minecraft, STRANGE).growth().worth() == 0, "A stranger's cradle should hold nothing");
        });
    }

    private static int slotCount(MinecraftServer minecraft, VesselFill fill)
    {
        var plinth = plinth(minecraft);
        return count(plinth, CoalescenceContent.coalesced(fill));
    }

    private static int count(MinecraftServer minecraft, BlockPos pos, Item item)
    {
        if (!(minecraft.overworld().getBlockEntity(pos) instanceof Container container))
            throw new AssertionError("Expected a container at " + pos.toShortString());
        return count(container, item);
    }

    private static int count(Container container, Item item)
    {
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++)
            if (container.getItem(slot).is(item))
                count += container.getItem(slot).getCount();
        return count;
    }

    private static VesselFill fillAt(MinecraftServer minecraft, BlockPos pos)
    {
        var state = minecraft.overworld().getBlockState(pos);
        return state.getBlock() instanceof BoundlessVesselBlock ? state.getValue(BoundlessVesselBlock.FILL) : null;
    }

    private static CoalescingPlinthTile plinth(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(PLINTH) instanceof CoalescingPlinthTile plinth)
            return plinth;
        throw new AssertionError("Expected a plinth at " + PLINTH.toShortString() + ", found " + minecraft.overworld().getBlockState(PLINTH));
    }

    private static CrystalCradleTile cradle(MinecraftServer minecraft, BlockPos pos)
    {
        if (minecraft.overworld().getBlockEntity(pos) instanceof CrystalCradleTile cradle)
            return cradle;
        throw new AssertionError("Expected a cradle at " + pos.toShortString());
    }

    private static HangingPearlTile pearl(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(PEARL) instanceof HangingPearlTile pearl)
            return pearl;
        throw new AssertionError("Expected a hanging pearl at " + PEARL.toShortString());
    }

    private static String at(BlockPos pos)
    {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }
}
