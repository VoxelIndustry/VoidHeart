package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.shadowflesh.ShadowFlesh;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Shadow Flesh: its blueprint is no longer learned on entering the palatine halls, ConquestHaulClientTest checking what teaches it, the graft is eaten once and refused after, and a sprint then turns its bearer into
 * smoke that runs about twice as fast and jumps far higher without being hurt, until the sprint stops. It burns hunger in the overworld and none in the
 * void. Captures show the cloud from behind, beside, before and within, by day and by night, and the body once it stops.
 */
public class ShadowFleshClientTest implements FabricClientGameTest
{
    // A long strip far out in the void dimension, with only the void around it
    private static final int VOID_X = 2000;
    private static final int VOID_Y = 100;
    private static final int VOID_Z = 2000;
    private static final int STRIP  = 90;

    private static final int RUN_TICKS = 40;
    /** How far the cloud runs on between placing a side view and taking it. */
    private static final double LEAD = 1.2;

    private record Run(double blocks, double hunger)
    {
    }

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
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule natural_health_regeneration false");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("gamemode survival @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runCommand("execute in voidheart:void run forceload add " + VOID_X + " " + VOID_Z + " " + VOID_X + " " + (VOID_Z + STRIP));
                server.runCommand("execute in voidheart:void run fill " + (VOID_X - 3) + " " + (VOID_Y - 1) + " " + (VOID_Z - 3) + " " + (VOID_X + 3) + " "
                                  + (VOID_Y - 1) + " " + (VOID_Z + STRIP) + " voidheart:voidstone_bricks");
                context.waitTicks(20);

                var plain = run(context, server, false);
                double plainJump = jump(context, server);
                expectClient(context, "Nobody ungrafted should be a cloud", minecraft -> !ShadowFlesh.isCloud(minecraft.player));

                eaten(context, server);

                var cloud = run(context, server, false);
                double cloudJump = jump(context, server);
                var inVoid = run(context, server, true);
                System.out.printf("[ShadowFlesh] run %.2f -> %.2f (void %.2f) blocks, hunger %.3f -> %.3f (void %.3f), jump %.2f -> %.2f%n", plain.blocks, cloud.blocks,
                        inVoid.blocks, plain.hunger, cloud.hunger, inVoid.hunger, plainJump, cloudJump);
                expect(cloud.blocks > plain.blocks * 1.8, "The cloud should run about twice as fast, " + cloud.blocks + " against " + plain.blocks);
                expect(cloudJump > plainJump + 1.8, "The cloud should jump far higher, " + cloudJump + " against " + plainJump);
                expect(cloud.hunger > plain.hunger * 2, "Away from the void the cloud should burn hunger, " + cloud.hunger + " against " + plain.hunger);
                expect(inVoid.hunger == 0, "In the void the cloud should cost no hunger, cost " + inVoid.hunger);
                expect(inVoid.blocks > plain.blocks * 1.8, "The cloud should run as fast in the void, " + inVoid.blocks);

                autoJump(context, server);
                keptOutOfWater(context, server);
                looks(context, server);
                blueprint(context, server);
            }
            finally
            {
                context.getInput().releaseKey(options -> options.keyUp);
                context.getInput().releaseKey(options -> options.keySprint);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void eaten(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var stack = new ItemStack(VoidHeartItems.SHADOW_FLESH);
            expect(stack.getItem().finishUsingItem(stack, player.level(), player).isEmpty(), "Shadow Flesh should be eaten");
            expect(ShadowFlesh.isGrafted(player), "Eating it should graft it");
            var second = new ItemStack(VoidHeartItems.SHADOW_FLESH);
            expect(!second.getItem().finishUsingItem(second, player.level(), player).isEmpty(), "A second one should be refused and kept");
            player.removeAllEffects();
        });
        waitForClient(context, 20, "The client should know of the graft", minecraft -> ShadowFlesh.isGrafted(minecraft.player));
        expectClient(context, "A bearer standing still should keep their body", minecraft -> !ShadowFlesh.isCloud(minecraft.player));
    }

    private static void start(ClientGameTestContext context, TestServerContext server, boolean inVoid)
    {
        if (inVoid)
            server.runCommand("execute in voidheart:void run tp @a " + aimedPose(VOID_X + 0.5, VOID_Y, VOID_Z + 0.5, VOID_X + 0.5, VOID_Y + 1.6, VOID_Z + 50));
        else
            server.runCommand("execute in minecraft:overworld run tp @a " + aimedPose(0.5, FLAT_FEET, 0.5, 0.5, FLAT_FEET + 1.6, 50));
        double floor = inVoid ? VOID_Y : FLAT_FEET;
        waitForClient(context, 100, "The player should stand on the floor", minecraft -> minecraft.player.onGround() && Math.abs(minecraft.player.getY() - floor) < 0.01);
        server.runOnServer(minecraft -> player(minecraft).getFoodData().setFoodLevel(20));
        context.waitTicks(3);
    }

    private static void sprint(ClientGameTestContext context)
    {
        context.getInput().holdKey(options -> options.keySprint);
        context.getInput().holdKey(options -> options.keyUp);
    }

    private static void stop(ClientGameTestContext context, TestServerContext server)
    {
        context.getInput().releaseKey(options -> options.keyUp);
        context.getInput().releaseKey(options -> options.keySprint);
        waitForClient(context, 10, "Stopping should bring the body back", minecraft -> !ShadowFlesh.isCloud(minecraft.player));
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(!player.hasAttached(ShadowFlesh.CLOUD), "The server should have ended the cloud too");
            expect(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.1) < 1E-6, "A body should walk at its own speed");
            expect(Math.abs(player.getAttributeValue(Attributes.JUMP_STRENGTH) - 0.42) < 1E-3, "A body should jump as high as it did");
        });
    }

    /** How far a sprint goes in a set time, and what it takes from the player, in exhaustion. */
    private static Run run(ClientGameTestContext context, TestServerContext server, boolean inVoid)
    {
        start(context, server, inVoid);
        sprint(context);
        context.waitTicks(10);
        double from = context.computeOnClient(minecraft -> minecraft.player.getZ());
        double before = spent(server);
        context.waitTicks(RUN_TICKS);
        double to = context.computeOnClient(minecraft -> minecraft.player.getZ());
        double after = spent(server);
        stop(context, server);
        return new Run(to - from, after - before);
    }

    /** All the hunger spent since the bar was full. */
    private static double spent(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var food = player(minecraft).getFoodData();
            var saved = net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(net.minecraft.util.ProblemReporter.DISCARDING);
            food.addAdditionalSaveData(saved);
            return saved.buildResult().getFloatOr("foodExhaustionLevel", 0) - 4.0 * (food.getFoodLevel() + food.getSaturationLevel());
        });
    }

    /** How high a jump at a sprint rises. The landing should never hurt. */
    private static double jump(ClientGameTestContext context, TestServerContext server)
    {
        start(context, server, false);
        server.runOnServer(minecraft -> player(minecraft).setHealth(20));
        sprint(context);
        context.waitTicks(8);
        context.getInput().holdKeyFor(options -> options.keyJump, 1);
        double highest = 0;
        for (int tick = 0; tick < 30; tick++)
        {
            highest = Math.max(highest, context.computeOnClient(minecraft -> minecraft.player.getY()) - FLAT_FEET);
            // Let go in the air, so that the body lands a cloud's leap
            if (tick == 8)
            {
                context.getInput().releaseKey(options -> options.keyUp);
                context.getInput().releaseKey(options -> options.keySprint);
            }
            context.waitTicks(1);
        }
        stop(context, server);
        float health = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        expect(health == 20, "Landing the jump should not hurt, health is " + health);
        return highest;
    }

    /** Auto-jump steps a cloud up as it would a body, without its leap. */
    private static void autoJump(ClientGameTestContext context, TestServerContext server)
    {
        start(context, server, false);
        server.runCommand("execute in minecraft:overworld run fill -2 " + FLAT_FEET + " 12 2 " + FLAT_FEET + " 14 stone");
        boolean saved = context.computeOnClient(minecraft -> minecraft.options.autoJump().get());
        context.runOnClient(minecraft -> minecraft.options.autoJump().set(true));
        try
        {
            sprint(context);
            double highest = 0;
            for (int tick = 0; tick < 40; tick++)
            {
                context.waitTicks(1);
                highest = Math.max(highest, context.computeOnClient(minecraft -> minecraft.player.getY()) - FLAT_FEET);
            }
            expect(highest > 0.9, "Auto-jump should step the cloud up a block, it rose " + highest);
            expect(highest < 1.6, "Auto-jump should not fling the cloud, it rose " + highest);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.autoJump().set(saved));
        }
        stop(context, server);
        server.runCommand("execute in minecraft:overworld run fill -2 " + FLAT_FEET + " 12 2 " + FLAT_FEET + " 14 air");
    }

    private static void keptOutOfWater(ClientGameTestContext context, TestServerContext server)
    {
        // Back in the overworld first, so that the ground there is loaded
        start(context, server, false);
        server.runCommand("execute in minecraft:overworld run fill -2 " + FLAT_GROUND + " 12 2 " + FLAT_GROUND + " 40 water");
        sprint(context);
        waitForClient(context, 20, "A sprint should make a cloud", minecraft -> ShadowFlesh.isCloud(minecraft.player));
        waitForClient(context, 60, "Water should give the body back", minecraft -> minecraft.player.isInWater() && !ShadowFlesh.isCloud(minecraft.player));
        stop(context, server);
        server.runCommand("execute in minecraft:overworld run fill -2 " + FLAT_GROUND + " 12 2 " + FLAT_GROUND + " 40 grass_block");
    }

    /**
     * Runs on as others see it: its owner's own eyes keep the cloud low, and what they left low takes a while to fade.
     * From the front, since smoke fades next to the camera and would leave a gap in the trail.
     */
    private static void seen(ClientGameTestContext context, int ticks)
    {
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(ticks);
    }

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        });
        for (var time : new String[] { "noon", "midnight" })
        {
            freezeTime(server, time);
            start(context, server, false);
            hideGui(context, false);
            sprint(context);
            hideGui(context, true);
            seen(context, 3);
            SideView.capture(context, new Vec3(5, 1.8, LEAD), new Vec3(0, 0.9, LEAD), "shadow-flesh-" + time + "-starts");
            seen(context, 12);
            SideView.capture(context, new Vec3(6, 1.8, LEAD - 2), new Vec3(0, 0.9, LEAD - 2), "shadow-flesh-" + time + "-side");
            seen(context, 12);
            SideView.capture(context, new Vec3(2, 1.6, LEAD + 5), new Vec3(0, 0.9, LEAD), "shadow-flesh-" + time + "-front");
            hideGui(context, false);
            for (int frame = 0; frame < 3; frame++)
            {
                context.waitTicks(2);
                context.takeScreenshot("shadow-flesh-" + time + "-eyes-" + frame);
            }
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            context.waitTicks(3);
            context.takeScreenshot("shadow-flesh-" + time + "-back");
            context.getInput().holdKeyFor(options -> options.keyJump, 1);
            context.waitTicks(6);
            context.takeScreenshot("shadow-flesh-" + time + "-leap");
            context.waitTicks(25);
            stop(context, server);
            context.takeScreenshot("shadow-flesh-" + time + "-stops");
            context.waitTicks(25);
            context.takeScreenshot("shadow-flesh-" + time + "-body");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        }
        freezeTime(server, "noon");
    }

    private static void blueprint(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart palatine enter");
        waitFor(context, server, 200, "The player should be in the halls", minecraft -> player(minecraft).level().dimension() == VoidPalatine.WORLD_KEY);
        context.waitTicks(60);
        expect(!server.<Boolean, RuntimeException>computeOnServer(minecraft -> knowledge(minecraft).knowsBlueprint(Blueprints.SHADOW_FLESH)),
                "The halls alone should no longer teach its blueprint");
        server.runCommand("execute as @a at @s run voidheart palatine leave");
        context.waitTicks(20);
    }
}
