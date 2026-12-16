package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.coalescence.BoundlessVesselBlock;
import net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent;
import net.voxelindustry.voidheart.common.content.coalescence.VesselFill;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.energy.pearl.CoalescingPress;
import net.voxelindustry.voidheart.common.energy.pearl.HangingPearlTile;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidBalance;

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
 * Coalescence. A ripe, ringed pearl takes no essence until an empty Boundless Vessel stands one to three blocks under it with only air between; one
 * right under it, or behind a block, doesn't count. It then takes one coalescing essence at a time, and none that doesn't coalesce. Full, it binds the
 * essence onto the vessel with one ring of superfluid, and waits while no ring is left; taken away midway, the vessel leaves the pearl what it pressed.
 * Void coalesces as the aspects do. The full vessel breaks into its coalesced essence, which places back as the full vessel. Captures show the lens by day at three moments, a camera sweep
 * close to it with the game frozen, midnight, a Fiery lens, every fill side by side, and the items in hand and in the inventory.
 */
public class CoalescenceClientTest implements FabricClientGameTest
{
    private static final int      P      = FLAT_FEET + 3;
    private static final BlockPos PEARL  = new BlockPos(0, P, 0);
    // Standing on the grass, two blocks of air under the pearl
    private static final BlockPos VESSEL = new BlockPos(0, FLAT_FEET, 0);
    private static final int      RING   = SuperfluidBalance.RING_UNITS;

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
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            clearArea(server, 0);
            clearScene(server);
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " -5.5");
            context.waitTicks(5);

            takesNothingWithoutAVessel(context, server);
            pressesOneEssenceAtATime(context, server);
            showLens(context, server);
            bindsWithARing(context, server);
            waitsForARing(context, server);
            keepsWhatItPressed(context, server);
            breaksAndPlacesBack(context, server);
            bindsVoid(context, server);
            showFillsAndItems(context, server);
            clearScene(server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    private static void takesNothingWithoutAVessel(ClientGameTestContext context, TestServerContext server)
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
            expect(pearl.receive(EssenceRegistry.STILLNESS, 1000) == 0, "A ripe pearl with no vessel under it should take no essence");
            expect(pearl.receive(EssenceRegistry.FIERY, 1000) == 0, "A ripe pearl should take no Fiery to grow on");
        });

        // Right under it, the vessel is too close to press onto
        setVessel(server, PEARL.below(), "empty");
        context.waitTicks(25);
        expect(server.computeOnServer(minecraft -> pearl(minecraft).vesselBelow()) == 0, "A vessel right under the pearl should not count");

        // Behind a block it can't be reached
        server.runCommand("setblock 0 " + (P - 1) + " 0 voidheart:voidstone_bricks");
        setVessel(server, VESSEL, "empty");
        context.waitTicks(25);
        expect(server.computeOnServer(minecraft -> pearl(minecraft).vesselBelow()) == 0, "A vessel behind a block should not count");

        server.runCommand("setblock 0 " + (P - 1) + " 0 air");
        waitFor(context, server, 30, "The pearl should find the vessel three blocks under it", minecraft -> pearl(minecraft).vesselBelow() == 3);
    }

    private static void pressesOneEssenceAtATime(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var pearl = pearl(minecraft);
            expect(pearl.receive(EssenceRegistry.EMPTY, 1000) == 0, "An essence that doesn't coalesce should not be taken");
            var taken = pearl.receive(EssenceRegistry.STILLNESS, 5000);
            expect(taken == 5000, "The pearl should press Stillness onto the vessel, took " + taken);
            expect(pearl.receive(EssenceRegistry.FIERY, 1000) == 0, "Once pressing Stillness, the pearl should take no Fiery");
            expect(EssenceRegistry.STILLNESS.identifier().equals(pearl.pressEssence()), "The press should hold Stillness, holds " + pearl.pressEssence());
        });
        waitForClient(context, 40, "The client should see the pearl pressing", minecraft -> clientPearl(minecraft) != null && clientPearl(minecraft).isPressing());
    }

    private static void showLens(ClientGameTestContext context, TestServerContext server)
    {
        hideGui(context, true);
        aimFrom(context, server, 0.5, FLAT_FEET, -3.2, 0.5, FLAT_FEET + 1.6, 0.5, 3);
        for (int moment = 0; moment < 3; moment++)
        {
            feed(server, EssenceRegistry.STILLNESS);
            context.takeScreenshot("coalescence-lens-day-" + moment);
            context.waitTicks(13);
        }
        aimFrom(context, server, 2.4, FLAT_FEET + 0.4, -1.8, 0.5, FLAT_FEET + 1.4, 0.5, 3);
        context.takeScreenshot("coalescence-lens-close");

        feed(server, EssenceRegistry.STILLNESS);
        server.runCommand("tick freeze");
        context.waitTicks(2);
        for (int step = 0; step < 8; step++)
        {
            aimFrom(context, server, 1.9 + step * 0.06, FLAT_FEET + 0.3, -2.1 + step * 0.09, 0.5, FLAT_FEET + 1.3, 0.5, 2);
            context.takeScreenshot("coalescence-lens-sweep-" + step);
        }
        server.runCommand("tick unfreeze");

        freezeTime(server, "midnight");
        feed(server, EssenceRegistry.STILLNESS);
        context.waitTicks(3);
        aimFrom(context, server, 0.5, FLAT_FEET, -3.2, 0.5, FLAT_FEET + 1.6, 0.5, 3);
        context.takeScreenshot("coalescence-lens-midnight");
        freezeTime(server, "noon");
        hideGui(context, false);
    }

    private static void bindsWithARing(ClientGameTestContext context, TestServerContext server)
    {
        var rings = server.computeOnServer(minecraft -> pearl(minecraft).superfluid());
        server.runOnServer(minecraft -> pearl(minecraft).fillPress(EssenceRegistry.STILLNESS.identifier()));
        waitFor(context, server, 20, "The full press should bind Stillness onto the vessel", minecraft -> fill(minecraft, VESSEL) == VesselFill.STILLNESS);
        server.runOnServer(minecraft ->
        {
            var pearl = pearl(minecraft);
            expect(pearl.superfluid() == rings - RING, "Binding should unwind one ring, from " + rings + " to " + pearl.superfluid());
            expect(pearl.pressEssence() == null && pearl.press().pressed() == 0, "The press should start again empty");
            expect(pearl.receive(EssenceRegistry.STILLNESS, 1000) == 0, "A full vessel should take no more");
        });
        waitFor(context, server, 30, "A full vessel should no longer be pressed onto", minecraft -> pearl(minecraft).vesselBelow() == 0);
    }

    private static void waitsForARing(ClientGameTestContext context, TestServerContext server)
    {
        // The full vessel moves aside, kept for breaking later
        setVessel(server, VESSEL.east(3), "stillness");
        server.runCommand("setblock 0 " + FLAT_FEET + " 0 air");
        setVessel(server, VESSEL, "empty");
        waitFor(context, server, 30, "The pearl should find the new vessel", minecraft -> pearl(minecraft).vesselBelow() == 3);
        server.runOnServer(minecraft ->
        {
            var pearl = pearl(minecraft);
            pearl.setSuperfluid(RING - 1);
            expect(pearl.receive(EssenceRegistry.FIERY, 1000) == 0, "With less than a ring left, the pearl should press nothing");
            pearl.fillPress(EssenceRegistry.FIERY.identifier());
        });
        context.waitTicks(10);
        expect(server.computeOnServer(minecraft -> fill(minecraft, VESSEL)) == VesselFill.EMPTY, "A full press with no ring to bind it should wait");
        server.runOnServer(minecraft -> pearl(minecraft).setSuperfluid(RING));
        waitFor(context, server, 20, "Given a ring, it should bind the Fiery", minecraft -> fill(minecraft, VESSEL) == VesselFill.FIERY);
        expect(server.computeOnServer(minecraft -> pearl(minecraft).superfluid()) == 0, "Binding should have used its last ring");
    }

    private static void keepsWhatItPressed(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock 0 " + FLAT_FEET + " 0 air");
        context.waitTicks(2);
        setVessel(server, VESSEL, "empty");
        server.runOnServer(minecraft -> pearl(minecraft).setSuperfluid(2 * RING));
        waitFor(context, server, 30, "The pearl should find a third vessel", minecraft -> pearl(minecraft).vesselBelow() == 3);

        // A Fiery lens, while it is pressed
        server.runOnServer(minecraft -> pearl(minecraft).receive(EssenceRegistry.FIERY, 7000));
        waitForClient(context, 40, "The client should see the pearl pressing Fiery", minecraft -> clientPearl(minecraft) != null && clientPearl(minecraft).isPressing());
        hideGui(context, true);
        aimFrom(context, server, 0.5, FLAT_FEET, -3.2, 0.5, FLAT_FEET + 1.6, 0.5, 3);
        feed(server, EssenceRegistry.FIERY);
        context.takeScreenshot("coalescence-lens-fiery");
        hideGui(context, false);

        server.runCommand("setblock 0 " + FLAT_FEET + " 0 air");
        waitFor(context, server, 30, "The pearl should notice the vessel gone", minecraft -> pearl(minecraft).vesselBelow() == 0);
        server.runOnServer(minecraft ->
        {
            var pearl = pearl(minecraft);
            expect(EssenceRegistry.FIERY.identifier().equals(pearl.pressEssence()), "Without its vessel the pearl should keep pressing Fiery");
            expect(pearl.press().pressed() >= 7000 && pearl.press().pressed() < CoalescingPress.AMOUNT,
                    "Without its vessel the pearl should keep what it pressed, keeps " + pearl.press().pressed());
            expect(pearl.receive(EssenceRegistry.FIERY, 1000) == 0, "Without its vessel the pearl should take nothing");
        });
        waitForClient(context, 100, "The lens should go out with the vessel gone", minecraft -> clientPearl(minecraft) != null && !clientPearl(minecraft).isPressing());

        // The review command presses into the pearl near the player, only the essence it already presses
        server.runCommand("execute as @a at @a run voidheart energy superfluid press suffering 50");
        server.runCommand("execute as @a at @a run voidheart energy superfluid press fiery 100");
        server.runOnServer(minecraft ->
        {
            var pearl = pearl(minecraft);
            expect(EssenceRegistry.FIERY.identifier().equals(pearl.pressEssence()) && pearl.press().isFull(),
                    "The press command should fill the press with Fiery and press no Suffering, holds " + pearl.pressEssence() + " at " + pearl.press().pressed());
        });
    }

    private static void breaksAndPlacesBack(ClientGameTestContext context, TestServerContext server)
    {
        var full = VESSEL.east(3);
        server.runCommand("kill @e[type=item]");
        expect(server.computeOnServer(minecraft -> fill(minecraft, full)) == VesselFill.STILLNESS, "The first vessel should still hold Stillness");
        server.runCommand("setblock " + full.getX() + " " + full.getY() + " " + full.getZ() + " air destroy");
        context.waitTicks(5);
        var dropped = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(full).inflate(2)).stream()
                .filter(item -> item.getItem().is(CoalescenceContent.coalesced(VesselFill.STILLNESS))).mapToInt(item -> item.getItem().getCount()).sum());
        expect(dropped == 1, "A full vessel should break into one Coalesced Stillness, dropped " + dropped);
        server.runCommand("kill @e[type=item]");

        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(CoalescenceContent.coalesced(VesselFill.STILLNESS)));
            player.getInventory().setSelectedSlot(0);
            useOn(player, full.below());
            expect(fill(minecraft, full) == VesselFill.STILLNESS, "Coalesced Stillness should place as a vessel full of it");
        });
        server.runCommand("setblock " + full.getX() + " " + full.getY() + " " + full.getZ() + " air");
        setVessel(server, full, "empty");
        server.runCommand("setblock " + full.getX() + " " + full.getY() + " " + full.getZ() + " air destroy");
        context.waitTicks(5);
        var empty = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(full).inflate(2)).stream()
                .filter(item -> item.getItem().is(CoalescenceContent.BOUNDLESS_VESSEL.asItem())).mapToInt(item -> item.getItem().getCount()).sum());
        expect(empty == 1, "An empty vessel should break into itself, dropped " + empty);
        expect(CoalescenceContent.BOUNDLESS_VESSEL.asItem() != CoalescenceContent.coalesced(VesselFill.CONTRAVOID),
                "The vessel block's item should be the empty vessel, not a coalesced essence");
        server.runCommand("kill @e[type=item]");
    }

    /**
     * Void coalesces too: once the Fiery left in the press is bound, a full press of Void binds onto the next vessel, which breaks into Coalesced Void.
     */
    private static void bindsVoid(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> pearl(minecraft).setSuperfluid(2 * RING));
        setVessel(server, VESSEL, "empty");
        waitFor(context, server, 40, "The Fiery left in the press should bind first", minecraft -> fill(minecraft, VESSEL) == VesselFill.FIERY);
        server.runCommand("setblock 0 " + FLAT_FEET + " 0 air");
        setVessel(server, VESSEL, "empty");
        waitFor(context, server, 30, "The pearl should find an empty vessel again", minecraft -> pearl(minecraft).vesselBelow() == 3);
        server.runOnServer(minecraft ->
        {
            var taken = pearl(minecraft).receive(EssenceRegistry.VOID, 1000);
            expect(taken == 1000, "The pearl should press Void, took " + taken);
            pearl(minecraft).fillPress(EssenceRegistry.VOID.identifier());
        });
        waitFor(context, server, 20, "A full press of Void should bind onto the vessel", minecraft -> fill(minecraft, VESSEL) == VesselFill.VOID);

        server.runCommand("kill @e[type=item]");
        server.runCommand("setblock 0 " + FLAT_FEET + " 0 air destroy");
        context.waitTicks(5);
        var dropped = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(VESSEL).inflate(2)).stream()
                .filter(item -> item.getItem().is(CoalescenceContent.coalesced(VesselFill.VOID))).mapToInt(item -> item.getItem().getCount()).sum());
        expect(dropped == 1, "A vessel full of Void should break into one Coalesced Void, dropped " + dropped);
        server.runCommand("kill @e[type=item]");
    }

    private static void showFillsAndItems(ClientGameTestContext context, TestServerContext server)
    {
        var fills = VesselFill.values();
        for (int i = 0; i < fills.length; i++)
            setVessel(server, new BlockPos(-5 + i * 2, FLAT_FEET, -2), fills[i].getSerializedName());
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(CoalescenceContent.BOUNDLESS_VESSEL));
            int slot = 1;
            for (var fill : fills)
                if (fill != VesselFill.EMPTY)
                    player.getInventory().setItem(slot++, new ItemStack(CoalescenceContent.coalesced(fill)));
            player.getInventory().setSelectedSlot(0);
        });
        context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(0));
        hideGui(context, true);
        aimFrom(context, server, 0.5, FLAT_FEET + 1.2, -7, 0.5, FLAT_FEET + 0.4, -2, 5);
        context.takeScreenshot("coalescence-fills-day");
        aimFrom(context, server, -2.2, FLAT_FEET + 0.2, -3.4, -2.5, FLAT_FEET + 0.4, -2, 3);
        context.takeScreenshot("coalescence-fills-close");
        freezeTime(server, "midnight");
        context.waitTicks(3);
        aimFrom(context, server, 0.5, FLAT_FEET + 1.2, -7, 0.5, FLAT_FEET + 0.4, -2, 3);
        context.takeScreenshot("coalescence-fills-midnight");
        freezeTime(server, "noon");
        hideGui(context, false);

        aimFrom(context, server, 0.5, FLAT_FEET, -8, 0.5, FLAT_FEET + 1, -12, 3);
        context.takeScreenshot("coalescence-vessel-in-hand");
        context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(2));
        context.waitTicks(10);
        context.takeScreenshot("coalescence-fiery-in-hand");
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(3);
        context.takeScreenshot("coalescence-inventory");
        context.setScreen(() -> null);
    }

    /** Keeps the lens showing: a little more of that essence, as a relay's pulse would bring. */
    private static void feed(TestServerContext server, EssenceType type)
    {
        server.runOnServer(minecraft -> pearl(minecraft).receive(type, 200));
    }

    private static void setVessel(TestServerContext server, BlockPos pos, String fill)
    {
        server.runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " voidheart:boundless_vessel[fill=" + fill + "]");
    }

    private static VesselFill fill(MinecraftServer minecraft, BlockPos pos)
    {
        var state = minecraft.overworld().getBlockState(pos);
        if (!(state.getBlock() instanceof BoundlessVesselBlock))
            throw new AssertionError("Expected a Boundless Vessel at " + pos.toShortString() + ", found " + state);
        return state.getValue(BoundlessVesselBlock.FILL);
    }

    private static HangingPearlTile pearl(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(PEARL) instanceof HangingPearlTile pearl)
            return pearl;
        throw new AssertionError("Expected a hanging pearl at " + PEARL.toShortString());
    }

    private static HangingPearlTile clientPearl(Minecraft minecraft)
    {
        return minecraft.level != null && minecraft.level.getBlockEntity(PEARL) instanceof HangingPearlTile pearl ? pearl : null;
    }
}
