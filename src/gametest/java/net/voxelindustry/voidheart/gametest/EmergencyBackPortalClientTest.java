package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.ImpureReincarnation;
import net.voxelindustry.voidheart.common.content.backportal.BackPortalContent;
import net.voxelindustry.voidheart.common.content.backportal.BackPortalMark;
import net.voxelindustry.voidheart.common.content.backportal.BackPortalRules;
import net.voxelindustry.voidheart.common.content.backportal.BackPortals;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent;
import net.voxelindustry.voidheart.common.content.secondheart.HeartRules;
import net.voxelindustry.voidheart.common.content.secondheart.SecondHeart;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Emergency Back Portal: entering the Underway teaches it; a second heart or a reincarnation never spends one; each real death spends one carried and
 * hands it back bound, the rest coming back too; a bound one opens over five seconds and takes its user back, and used again while opening it closes. A grave mod
 * taking the pack at death leaves them, and worn Firmament armour, to come back all the same.
 */
public class EmergencyBackPortalClientTest implements FabricClientGameTest
{
    private static final double DEATH_A_X = 30.5, DEATH_B_X = -30.5, Z = 0.5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule immediate_respawn true");
            server.runCommand("gamemode survival @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            blueprintComesWithTheUnderway(context, server);
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.getInventory().clearContent();
                player.getInventory().add(new ItemStack(BackPortalContent.EMERGENCY_BACK_PORTAL, 3));
                player.getInventory().add(new ItemStack(Items.DIRT, 5));
            });

            heartDoesNotSpendOne(context, server);
            reincarnationDoesNotSpendOne(context, server);

            var markA = dieAt(context, server, DEATH_A_X, 2, 1);
            var markB = dieAt(context, server, DEATH_B_X, 1, 2);
            expect(!markA.equals(markB), "Expected each death bound to its own spot");

            closingCancels(context, server, markB);
            returnsToTheDeath(context, server, markA, DEATH_A_X);
            returnsAcrossDimensions(context, server);
            graveLeavesThePortal(context, server);
        }
    }

    private static void blueprintComesWithTheUnderway(ClientGameTestContext context, TestServerContext server)
    {
        expect(server.computeOnServer(minecraft -> !knowledge(minecraft).knowsBlueprint(Blueprints.EMERGENCY_BACK_PORTAL)),
                "The back portal should stay hidden before the Underway");
        server.runCommand("execute as @a run voidheart underway enter");
        waitFor(context, server, 400, "Entering the Underway should teach the back portal",
                minecraft -> knowledge(minecraft).knowsBlueprint(Blueprints.EMERGENCY_BACK_PORTAL));
        server.runCommand("execute in minecraft:overworld run tp @a 0.5 " + FLAT_FEET + " " + Z + " -90 0");
        context.waitTicks(40);
    }

    private static int unbound(MinecraftServer minecraft)
    {
        int count = 0;
        var inventory = player(minecraft).getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            var stack = inventory.getItem(slot);
            if (stack.is(BackPortalContent.EMERGENCY_BACK_PORTAL) && BackPortals.mark(stack) == null)
                count += stack.getCount();
        }
        return count;
    }

    private static List<BackPortalMark> bound(MinecraftServer minecraft)
    {
        var marks = new ArrayList<BackPortalMark>();
        var inventory = player(minecraft).getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            var mark = BackPortals.mark(inventory.getItem(slot));
            if (mark != null)
                marks.add(mark);
        }
        return marks;
    }

    private static void heartDoesNotSpendOne(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            SecondHeart.grant(player, true);
            player.hurtServer(player.level(), player.damageSources().generic(), 1000);
            expect(SecondHeart.sequence(player) != null, "Expected the ready heart to fire");
        });
        context.waitTicks(HeartRules.SEQUENCE_TICKS + 10);
        server.runOnServer(minecraft ->
        {
            SecondHeart.revoke(player(minecraft));
            expect(unbound(minecraft) == 3 && bound(minecraft).isEmpty(),
                    "A second heart should spend no back portal, got " + unbound(minecraft) + " unbound and " + bound(minecraft).size() + " bound");
        });
    }

    private static void reincarnationDoesNotSpendOne(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> knowledge(minecraft).grant(ImpureReincarnation.RESEARCH));
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium flesh");
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.hurtServer(player.level(), player.damageSources().generic(), 1000);
            expect(player.isAlive(), "Expected the creature to take the death");
            expect(unbound(minecraft) == 3 && bound(minecraft).isEmpty(), "A reincarnation should spend no back portal");
            expect(player.level().getEntitiesOfClass(Abomination.class, player.getBoundingBox().inflate(32), Abomination::isAlive).isEmpty(),
                    "Expected the creature spent");
            heal(minecraft);
        });
        server.runCommand("effect clear @a");
    }

    /** Dies for real at a spot and checks what comes back. */
    private static BackPortalMark dieAt(ClientGameTestContext context, TestServerContext server, double x, int unboundAfter, int boundAfter)
    {
        server.runCommand("tp @a " + x + " " + FLAT_FEET + " " + Z + " -90 0");
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.hurtServer(player.level(), player.damageSources().generic(), 1000);
            expect(player.isDeadOrDying(), "Expected the player to die");
        });
        waitFor(context, server, 100, "Expected the player to respawn", minecraft -> player(minecraft).isAlive());
        context.waitTicks(10);
        return server.computeOnServer(minecraft ->
        {
            expect(unbound(minecraft) == unboundAfter, "Expected " + unboundAfter + " unbound after the death, got " + unbound(minecraft));
            var marks = bound(minecraft);
            expect(marks.size() == boundAfter, "Expected " + boundAfter + " bound after the death, got " + marks.size());
            expect(!player(minecraft).getInventory().contains(stack -> stack.is(Items.DIRT)), "Expected the rest to drop as usual");
            var mark = marks.getLast();
            expect(Math.abs(mark.death().x - x) < 0.6 && Math.abs(mark.death().z - Z) < 0.6, "Expected the newest bound to the death spot, got " + mark.death());
            expect(player(minecraft).position().distanceTo(mark.death()) > 10, "Expected the respawn away from the death spot");
            return mark;
        });
    }

    private static void hold(TestServerContext server, BackPortalMark mark)
    {
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++)
                if (mark.equals(BackPortals.mark(inventory.getItem(slot))))
                {
                    var stack = inventory.getItem(slot);
                    inventory.setItem(slot, inventory.getItem(inventory.getSelectedSlot()));
                    inventory.setItem(inventory.getSelectedSlot(), stack);
                    return;
                }
            throw new AssertionError("No portal bound to " + mark.death());
        });
    }

    private static void closingCancels(ClientGameTestContext context, TestServerContext server, BackPortalMark mark)
    {
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " " + Z + " -90 -40");
        hold(server, mark);
        context.waitTicks(5);
        rightClick(context);
        expect(server.computeOnServer(minecraft -> BackPortals.opening(player(minecraft))), "Expected the bound portal to start opening");
        context.waitTicks(15);
        rightClick(context);
        expect(server.computeOnServer(minecraft -> !BackPortals.opening(player(minecraft))), "Expected using it again to close it");
        context.waitTicks(BackPortalRules.OPENING_TICKS + 10);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).position().distanceTo(mark.death()) > 10, "Expected a closed portal to take nobody");
            expect(bound(minecraft).contains(mark), "Expected a closed portal kept");
        });
    }

    /** The portal used is gone from the pack the player sees too, not only from the server's. */
    private static void expectGoneOnClient(ClientGameTestContext context, BackPortalMark mark)
    {
        waitForClient(context, 20, "Expected the used portal gone from the client's inventory", minecraft ->
        {
            var inventory = minecraft.player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++)
                if (mark.equals(BackPortals.mark(inventory.getItem(slot))))
                    return false;
            return !mark.equals(BackPortals.mark(minecraft.player.containerMenu.getCarried()));
        });
    }

    /** A death in the Nether, fetched from the overworld: the last portal of its kind is used up on the far side. */
    private static void returnsAcrossDimensions(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().clearContent();
            player.getInventory().add(new ItemStack(BackPortalContent.EMERGENCY_BACK_PORTAL, 1));
        });
        // Set from the server, which loads the chunk, where a fill in an unloaded one does nothing
        server.runOnServer(minecraft ->
        {
            var nether = minecraft.getLevel(net.minecraft.world.level.Level.NETHER);
            for (var pos : net.minecraft.core.BlockPos.betweenClosed(-3, 99, -3, 3, 104, 3))
                nether.setBlockAndUpdate(pos, pos.getY() == 99 ? net.minecraft.world.level.block.Blocks.NETHERRACK.defaultBlockState()
                                                               : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        });
        server.runCommand("execute in minecraft:the_nether run tp @a 0.5 100 0.5 -90 0");
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(Math.abs(player.getY() - 100) < 0.1, "Expected the player on the Nether platform, at " + player.position());
            // A death walled into the netherrack under the platform lands on the platform, never on the Nether's roof
            var walled = new BackPortalMark(net.minecraft.world.level.Level.NETHER, new Vec3(0.5, 97, 0.5), java.util.Optional.empty());
            var landing = BackPortals.landing(player, player.level(), walled);
            expect(Math.abs(landing.y - 100) < 0.1 && Math.abs(landing.x - 0.5) < 4, "Expected a walled Nether death to land on the platform, got " + landing);
        });
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.hurtServer(player.level(), player.damageSources().generic(), 1000);
        });
        waitFor(context, server, 100, "Expected the player to respawn", minecraft -> player(minecraft).isAlive());
        context.waitTicks(10);
        var mark = server.computeOnServer(minecraft ->
        {
            expect(unbound(minecraft) == 0, "Expected the only unbound portal spent by the death");
            var marks = bound(minecraft);
            expect(marks.size() == 1, "Expected one portal bound to the Nether death, got " + marks.size());
            expect(player(minecraft).level().dimension() == net.minecraft.world.level.Level.OVERWORLD, "Expected the respawn in the overworld");
            return marks.getFirst();
        });
        expect(mark.dimension() == net.minecraft.world.level.Level.NETHER, "Expected the portal bound to the Nether");
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " " + Z + " -90 -40");
        hold(server, mark);
        context.waitTicks(5);
        rightClick(context);
        expect(server.computeOnServer(minecraft -> BackPortals.opening(player(minecraft))), "Expected the Nether-bound portal to start opening");
        waitFor(context, server, BackPortalRules.OPENING_TICKS + 40, () -> "overlay '" + overlay(context) + "', " + server.computeOnServer(minecraft ->
                        "Expected the portal to take the player back to the Nether, stood in " + player(minecraft).level().dimension().identifier()
                        + " at " + player(minecraft).position() + ", death at " + mark.death()),
                minecraft -> player(minecraft).level().dimension() == net.minecraft.world.level.Level.NETHER
                             && player(minecraft).position().distanceTo(mark.death()) < 2);
        context.waitTicks(20);
        server.runOnServer(minecraft -> expect(bound(minecraft).isEmpty() && unbound(minecraft) == 0,
                "Expected the used portal gone from the server's inventory"));
        expectGoneOnClient(context, mark);
        context.takeScreenshot("back-portal-arrived-nether");
    }

    /** A grave mod takes the pack just before it would drop: what comes back with the player must be out of its reach by then. */
    private static void graveLeavesThePortal(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            inventory.clearContent();
            inventory.add(new ItemStack(BackPortalContent.EMERGENCY_BACK_PORTAL, 2));
            inventory.add(new ItemStack(Items.DIRT, 5));
            player(minecraft).setItemSlot(EquipmentSlot.CHEST, new ItemStack(ChthonianContent.FIRMAMENT_ARMOR.get(ArmorType.CHESTPLATE)));
            GraveStandIn.open();
        });
        try
        {
            server.runCommand("execute in minecraft:overworld run tp @a " + DEATH_A_X + " " + FLAT_FEET + " " + Z + " -90 0");
            context.waitTicks(20);
            server.runOnServer(minecraft -> player(minecraft).hurtServer(player(minecraft).level(), player(minecraft).damageSources().generic(), 1000));
            waitFor(context, server, 100, "Expected the player to respawn", minecraft -> player(minecraft).isAlive());
            context.waitTicks(10);
            server.runOnServer(minecraft ->
            {
                var buried = GraveStandIn.buried();
                expect(buried.stream().anyMatch(stack -> stack.is(Items.DIRT)), "Expected the grave to take the rest of the pack, got " + buried);
                expect(unbound(minecraft) == 1 && bound(minecraft).size() == 1, "Expected the portals back past a grave, got " + unbound(minecraft)
                        + " unbound and " + bound(minecraft).size() + " bound, buried " + buried);
                expect(ChthonianContent.isFirmament(player(minecraft).getItemBySlot(EquipmentSlot.CHEST)),
                        "Expected the Firmament chestplate back past a grave, buried " + buried);
            });
        }
        finally
        {
            GraveStandIn.close();
        }
    }

    private static void returnsToTheDeath(ClientGameTestContext context, TestServerContext server, BackPortalMark mark, double x)
    {
        Vec3 start = server.computeOnServer(minecraft -> player(minecraft).position());
        hold(server, mark);
        context.waitTicks(5);
        rightClick(context);
        context.waitTicks(BackPortalRules.OPENING_TICKS / 2);
        context.takeScreenshot("back-portal-opening");
        server.runOnServer(minecraft ->
        {
            expect(BackPortals.opening(player(minecraft)), "Expected the portal still opening halfway");
            expect(player(minecraft).position().distanceTo(start) < 1, "Expected the player to stay put while it opens");
        });
        waitFor(context, server, BackPortalRules.OPENING_TICKS, "Expected the portal to take the player back",
                minecraft -> player(minecraft).position().distanceTo(mark.death()) < 2);
        context.waitTicks(10);
        context.takeScreenshot("back-portal-arrived");
        expectGoneOnClient(context, mark);
        server.runOnServer(minecraft ->
        {
            var marks = bound(minecraft);
            expect(!marks.contains(mark), "Expected the used portal spent");
            expect(marks.size() == 1, "Expected the other bound portal kept, got " + marks.size());
            expect(unbound(minecraft) == 1, "Expected the unbound one kept");
            var player = player(minecraft);
            for (var effect : List.of(net.minecraft.world.effect.MobEffects.REGENERATION, net.minecraft.world.effect.MobEffects.ABSORPTION,
                    net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE))
            {
                var instance = player.getEffect(effect);
                expect(instance != null && instance.getAmplifier() == 0, "Expected a lesser totem's " + effect.getRegisteredName() + " on arrival, got " + instance);
            }
            expect(player.getAbsorptionAmount() > 0, "Expected absorption hearts on arrival");
            expect(player(minecraft).level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    player(minecraft).getBoundingBox().inflate(8), item -> item.getItem().is(Items.DIRT)).size() == 1
                   || player(minecraft).getInventory().contains(stack -> stack.is(Items.DIRT)),
                    "Expected to stand back by what the first death dropped, lying there or picked up");
            expect(Math.abs(player(minecraft).getX() - x) < 2, "Expected to stand at the first death's spot");
        });
    }
}
