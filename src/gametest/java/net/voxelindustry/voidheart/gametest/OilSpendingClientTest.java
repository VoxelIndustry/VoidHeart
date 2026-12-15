package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.avengingreach.AvengingReach;
import net.voxelindustry.voidheart.common.content.oil.OilCoating;
import net.voxelindustry.voidheart.common.content.oil.OilType;
import net.voxelindustry.voidheart.common.content.oil.WeaponOil;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.CenserRing;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * How fast a coat of oil goes in a real fight: a sweep that catches three husks, which the sun leaves be, marks all three and spends one charge, and a Censer ring or an
 * Avenging Reach arm striking in the player's name neither marks nor spends the coat in their hand.
 */
public class OilSpendingClientTest implements FabricClientGameTest
{
    private static final int FEET = FLAT_FEET;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode survival @a");
                clearArea(server, 0);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                checkSweep(context, server);
                checkLastChargeSweep(context, server);
                checkCenserRing(context, server);
                checkAvengingReach(context, server);

                clearScene(server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /**
     * A real swing, by the attack key, into three zombies standing shoulder to shoulder.
     */
    private static void checkSweep(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            coatedSword(minecraft);
            for (double x : new double[] { -0.7, 0.5, 1.7 })
                zombie(minecraft, x, 2.5);
        });
        // Facing south at the middle one's chest, close enough that the sweep reaches both others
        aimCamera(server, 0.5, FEET, 0.5, 0.5, FEET + 1.2, 2.5);
        context.waitTicks(30);
        context.getInput().pressKey(options -> options.keyAttack);
        context.waitTicks(3);
        context.takeScreenshot("oil-sweep");
        server.runOnServer(minecraft ->
        {
            var zombies = zombies(minecraft);
            expect(zombies.size() == 3, "Expected three zombies, got " + zombies.size());
            long hurt = zombies.stream().filter(zombie -> zombie.getHealth() < zombie.getMaxHealth()).count();
            expect(hurt == 3, "Expected the sweep to strike all three zombies, struck " + hurt);
            long burning = zombies.stream().filter(Zombie::isOnFire).count();
            expect(burning == 3, "Expected the oil to set all three swept zombies alight, " + burning + " burning");
            int charges = charges(minecraft);
            expect(charges == OilType.SEARING.charges() - 1, "Expected one charge for one swing, " + charges + " left of " + OilType.SEARING.charges());
        });

        // The next swing spends the next charge
        context.waitTicks(30);
        context.getInput().pressKey(options -> options.keyAttack);
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            int charges = charges(minecraft);
            expect(charges == OilType.SEARING.charges() - 2, "Expected a second swing to use a second charge, " + charges + " left");
        });
        clearScene(server);
        context.waitTicks(2);
    }

    /**
     * A swing that pays a coat's last charge still carries the oil to every foe it sweeps, and leaves the blade bare.
     */
    private static void checkLastChargeSweep(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            coatedSword(minecraft);
            player(minecraft).getMainHandItem().set(VoidHeartDataComponents.WEAPON_OIL, new WeaponOil(OilType.SEARING, 1));
            for (double x : new double[] { -0.7, 0.5, 1.7 })
                zombie(minecraft, x, 2.5);
        });
        aimCamera(server, 0.5, FEET, 0.5, 0.5, FEET + 1.2, 2.5);
        context.waitTicks(30);
        context.getInput().pressKey(options -> options.keyAttack);
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var zombies = zombies(minecraft);
            long hurt = zombies.stream().filter(zombie -> zombie.getHealth() < zombie.getMaxHealth()).count();
            expect(hurt == 3, "Expected the last-charge sweep to strike all three zombies, struck " + hurt);
            long burning = zombies.stream().filter(Zombie::isOnFire).count();
            expect(burning == 3, "Expected the last charge to set all three swept zombies alight, " + burning + " burning");
            expect(charges(minecraft) == 0, "The last charge should be spent, " + charges(minecraft) + " left");
        });
        // The next swing has no coat left to carry
        clearScene(server);
        context.waitTicks(2);
        server.runOnServer(minecraft -> zombie(minecraft, 0.5, 2.5));
        context.waitTicks(30);
        context.getInput().pressKey(options -> options.keyAttack);
        context.waitTicks(3);
        server.runOnServer(minecraft -> expect(zombies(minecraft).stream().noneMatch(Zombie::isOnFire), "A bare blade's next swing must not carry the spent oil"));
        clearScene(server);
        context.waitTicks(2);
    }

    /**
     * A Censer ring strikes in its carrier's name, not with the weapon in their hand.
     */
    private static void checkCenserRing(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            coatedSword(minecraft);
            zombie(minecraft, 2.5, 0.5);
            zombie(minecraft, -1.5, 0.5);
            zombie(minecraft, 0.5, -1.5);
            expect(zombies(minecraft).stream().noneMatch(Zombie::isOnFire), "The husks should not be burning before the ring");
            CenserRing.send(minecraft.overworld(), player(minecraft), player(minecraft).position(), 4);
        });
        waitFor(context, server, 60, "The Censer ring should strike the zombies round the player",
                minecraft -> zombies(minecraft).stream().allMatch(zombie -> zombie.getHealth() < zombie.getMaxHealth()));
        server.runOnServer(minecraft ->
        {
            int charges = charges(minecraft);
            expect(charges == OilType.SEARING.charges(), "A Censer ring must not spend the coat in hand, " + charges + " left");
            long burning = zombies(minecraft).stream().filter(Zombie::isOnFire).count();
            expect(burning == 0, "A Censer ring must not carry the coat's oil, " + burning + " burning");
        });
        clearScene(server);
        context.waitTicks(2);
    }

    private static void checkAvengingReach(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            coatedSword(minecraft);
            var zombie = zombie(minecraft, 0.5, 2.5);
            var player = player(minecraft);
            zombie.hurtServer(minecraft.overworld(), player.damageSources().source(AvengingReach.DAMAGE, player), 4);
            expect(zombie.getHealth() < zombie.getMaxHealth(), "The arm should strike the zombie");
            expect(!zombie.isOnFire(), "An Avenging Reach arm must not carry the coat's oil");
            expect(charges(minecraft) == OilType.SEARING.charges(), "An Avenging Reach arm must not spend the coat in hand, " + charges(minecraft) + " left");
        });
        clearScene(server);
    }

    private static void coatedSword(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        player.teleportTo(0.5, FEET, 0.5);
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        OilCoating.coat(sword, OilType.SEARING);
        player.setItemSlot(EquipmentSlot.MAINHAND, sword);
    }

    private static int charges(MinecraftServer minecraft)
    {
        var coating = OilCoating.coatingOf(player(minecraft).getMainHandItem());
        return coating == null ? 0 : coating.charges();
    }

    private static Zombie zombie(MinecraftServer minecraft, double x, double z)
    {
        var level = minecraft.overworld();
        var zombie = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        zombie.setNoAi(true);
        zombie.snapTo(x, FEET, z, 180, 0);
        level.addFreshEntity(zombie);
        return zombie;
    }

    private static List<Zombie> zombies(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(Zombie.class, new AABB(new Vec3(0.5, FEET, 0.5), new Vec3(0.5, FEET, 0.5)).inflate(10), Zombie::isAlive);
    }
}
