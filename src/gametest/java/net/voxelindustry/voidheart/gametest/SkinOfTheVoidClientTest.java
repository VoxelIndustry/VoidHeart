package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.SkinOfTheVoid;
import net.voxelindustry.voidheart.common.content.research.Strain;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_GROUND;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimedPose;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearArea;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearScene;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;

/**
 * Skin of the Void, the fifth body rite. The graft refuses a body without its second heart and takes one with it, raising its attunement to the fifth step,
 * where it bears more strain. In the void its wearer runs faster and jumps about a block higher, measured by a real jump on a platform in the void; in the
 * overworld they jump as before. Under the overworld's water they swim slower, measured by swimming the same channel before and after, and lose their
 * breath twice as fast, unless Water Breathing spares them. Captures show the graft in hand and in the inventory.
 */
public class SkinOfTheVoidClientTest implements FabricClientGameTest
{
    // A platform far out in the void dimension, with only the void around it
    private static final int VOID_X = 2000;
    private static final int VOID_Y = 100;
    private static final int VOID_Z = 2000;

    // A channel of water three blocks deep in the overworld, down to the bedrock, running along z
    private static final int WATER_X     = 0;
    private static final int WATER_FLOOR = FLAT_GROUND - 2;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            clearArea(server, 0);
            clearScene(server);
            server.runCommand("fill " + (WATER_X - 1) + " " + WATER_FLOOR + " -2 " + (WATER_X + 1) + " " + FLAT_GROUND + " 24 water");
            server.runCommand("execute in voidheart:void run forceload add " + VOID_X + " " + VOID_Z);
            server.runCommand("execute in voidheart:void run fill " + (VOID_X - 3) + " " + (VOID_Y - 1) + " " + (VOID_Z - 3) + " " + (VOID_X + 3) + " "
                    + (VOID_Y - 1) + " " + (VOID_Z + 3) + " voidheart:voidstone_bricks");
            context.waitTicks(5);

            refusedBeforeTheSecondHeart(context, server);
            server.runOnServer(minecraft -> Knowledge.attune(minecraft, player(minecraft).getUUID(), VoidGrafts.SECOND_HEART));
            context.waitTicks(3);

            double plainVoidJump = jumpInVoid(context, server);
            double plainOverworldJump = jumpInOverworld(context, server);
            double plainSwim = swim(context, server);
            int plainAir = airLost(context, server, false);

            eaten(context, server);

            double voidJump = jumpInVoid(context, server);
            showGlints(context, server);
            var speed = server.computeOnServer(minecraft -> player(minecraft).getAttributeValue(Attributes.MOVEMENT_SPEED));
            expect(Math.abs(speed - 0.1 * (1 + VoidGrafts.SKIN_SPEED)) < 1E-6, "In the void the Skin should quicken its wearer, speed is " + speed);
            expect(voidJump > plainVoidJump + 0.7, "In the void the Skin should jump about a block higher, " + voidJump + " against " + plainVoidJump);

            double overworldJump = jumpInOverworld(context, server);
            expect(Math.abs(overworldJump - plainOverworldJump) < 0.1, "Away from the void the Skin should not raise the jump, " + overworldJump + " against "
                    + plainOverworldJump);
            var overworldSpeed = server.computeOnServer(minecraft -> player(minecraft).getAttributeValue(Attributes.MOVEMENT_SPEED));
            expect(Math.abs(overworldSpeed - 0.1) < 1E-6, "Away from the void the Skin should not quicken its wearer, speed is " + overworldSpeed);

            waitForClient(context, 20, "The client should know the Skin drags in the overworld", minecraft -> SkinOfTheVoid.isDragged(minecraft.player));
            double swim = swim(context, server);
            expect(swim < plainSwim * 0.8, "Under the overworld's water the Skin should slow its wearer, swam " + swim + " against " + plainSwim);
            int air = airLost(context, server, false);
            expect(air >= plainAir * 2 - 2 && air <= plainAir * 2 + 2, "Under water the Skin should lose twice the breath, lost " + air + " against " + plainAir);
            int breathing = airLost(context, server, true);
            expect(breathing <= 0, "Water Breathing should spare the Skin's wearer, lost " + breathing);

            System.out.printf("[SkinOfTheVoid] void jump %.2f -> %.2f, overworld jump %.2f -> %.2f, swim %.2f -> %.2f, air %d -> %d, breathing %d%n",
                    plainVoidJump, voidJump, plainOverworldJump, overworldJump, plainSwim, swim, plainAir, air, breathing);
            showGraft(context, server);
            server.runCommand("execute in voidheart:void run forceload remove " + VOID_X + " " + VOID_Z);
            clearScene(server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudHidden);
        }
    }

    private static void refusedBeforeTheSecondHeart(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            Knowledge.attune(minecraft, player.getUUID(), VoidGrafts.MARROW);
            var stack = new ItemStack(VoidHeartItems.SKIN_OF_THE_VOID);
            var left = stack.getItem().finishUsingItem(stack, player.level(), player);
            expect(VoidGrafts.attunementOf(player) == VoidGrafts.MARROW, "The Skin should refuse a body without its second heart");
            expect(!left.isEmpty(), "A refused Skin should be kept");
        });
    }

    private static void eaten(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var stack = new ItemStack(VoidHeartItems.SKIN_OF_THE_VOID);
            var left = stack.getItem().finishUsingItem(stack, player.level(), player);
            expect(VoidGrafts.attunementOf(player) == VoidGrafts.SKIN, "Eating the Skin should raise the attunement to its fifth step");
            expect(left.isEmpty(), "The Skin should be eaten");
            expect(Strain.tolerance(VoidGrafts.attunementOf(player)) == 85, "At the fifth step a player should bear 85 strain");
            player.removeAllEffects();
            player.setHealth(player.getMaxHealth());
        });
        context.waitTicks(3);
    }

    /** How high a standing jump rises on the void platform, in blocks. */
    private static double jumpInVoid(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute in voidheart:void run tp @a " + aimedPose(VOID_X + 0.5, VOID_Y, VOID_Z + 0.5, VOID_X + 0.5, VOID_Y + 1.6, VOID_Z + 5));
        return jump(context, VOID_Y);
    }

    private static double jumpInOverworld(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute in minecraft:overworld run tp @a " + aimedPose(6.5, FLAT_FEET, 6.5, 6.5, FLAT_FEET + 1.6, 12));
        return jump(context, FLAT_FEET);
    }

    private static double jump(ClientGameTestContext context, double floor)
    {
        waitForClient(context, 60, "The player should stand on the floor", minecraft -> minecraft.player.onGround() && Math.abs(minecraft.player.getY() - floor) < 0.01);
        context.waitTicks(5);
        context.getInput().holdKeyFor(options -> options.keyJump, 1);
        double highest = 0;
        for (int tick = 0; tick < 20; tick++)
        {
            highest = Math.max(highest, context.computeOnClient(minecraft -> minecraft.player.getY()) - floor);
            context.waitTicks(1);
        }
        return highest;
    }

    /** How far the player swims forward under water in a set time. */
    private static double swim(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute in minecraft:overworld run tp @a " + aimedPose(WATER_X + 0.5, WATER_FLOOR + 0.2, 0.5, WATER_X + 0.5, WATER_FLOOR + 1.8, 20));
        context.waitTicks(10);
        double from = context.computeOnClient(minecraft -> minecraft.player.getZ());
        context.getInput().holdKeyFor(options -> options.keyUp, 30);
        double to = context.computeOnClient(minecraft -> minecraft.player.getZ());
        return to - from;
    }

    /** Breath lost over 40 ticks with the head under water. */
    private static int airLost(ClientGameTestContext context, TestServerContext server, boolean waterBreathing)
    {
        server.runCommand("execute in minecraft:overworld run tp @a " + aimedPose(WATER_X + 0.5, WATER_FLOOR, 0.5, WATER_X + 0.5, WATER_FLOOR + 1.6, 20));
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            if (waterBreathing)
                player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 200));
            player.setAirSupply(player.getMaxAirSupply());
        });
        context.waitTicks(40);
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            int lost = player.getMaxAirSupply() - player.getAirSupply();
            player.setAirSupply(player.getMaxAirSupply());
            player.removeAllEffects();
            return lost;
        });
    }

    /** A wearer walking across the void platform, seen from the front, shedding a glint now and then. */
    private static void showGlints(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute in voidheart:void run tp @a " + aimedPose(VOID_X + 0.5, VOID_Y, VOID_Z - 2.5, VOID_X + 0.5, VOID_Y + 1.6, VOID_Z + 5));
        waitForClient(context, 60, "The player should stand on the void platform", minecraft -> minecraft.player.onGround());
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        hideGui(context, true);
        context.getInput().holdKey(options -> options.keyUp);
        for (int frame = 0; frame < 3; frame++)
        {
            context.waitTicks(6);
            context.takeScreenshot("skin-of-the-void-glints-" + frame);
        }
        context.getInput().releaseKey(options -> options.keyUp);
        hideGui(context, false);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private static void showGraft(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("execute in minecraft:overworld run tp @a " + aimedPose(6.5, FLAT_FEET, 6.5, 6.5, FLAT_FEET + 1.4, 12));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(VoidHeartItems.SKIN_OF_THE_VOID));
            player.getInventory().setItem(1, new ItemStack(VoidHeartItems.VOID_MARROW));
            player.getInventory().setItem(2, new ItemStack(VoidHeartItems.VOID_VEIN));
            player.getInventory().setSelectedSlot(0);
        });
        context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(0));
        context.waitTicks(10);
        context.takeScreenshot("skin-of-the-void-in-hand");
        server.runCommand("gamemode survival @a");
        context.waitTicks(3);
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(3);
        context.takeScreenshot("skin-of-the-void-inventory");
        context.setScreen(() -> null);
        server.runCommand("gamemode creative @a");
    }
}
