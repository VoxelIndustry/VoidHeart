package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.body.farhand.FarHands;
import net.voxelindustry.voidheart.client.screen.BodyRingScreen;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyAct;
import net.voxelindustry.voidheart.common.content.body.BodyContent;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.common.content.body.farhand.FarHand;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Far Hand, in survival and by the player's own hands: eaten once and refused after, then a block 12 away is mined at the speed an arm's length one is,
 * another set down there and a barrel opened and kept open, all with a hand out beside it, while nothing is done to a creature there. The body key tapped
 * keeps the hands at home and held opens the ring. Captures show the wrists at rest, and the hand at work from the ground, a wall, a ceiling and the air.
 */
public class FarHandClientTest implements FabricClientGameTest
{
    private static final int    FAR  = 12;
    private static final BlockPos DIRT = new BlockPos(0, FLAT_FEET, FAR), BARREL = new BlockPos(3, FLAT_FEET, FAR);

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
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("gamemode survival @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                set(server, DIRT, "dirt");
                set(server, BARREL, "barrel[facing=north]");

                look(context, server, DIRT);
                expectClient(context, "No arm should reach 12 blocks", minecraft -> minecraft.hitResult.getType() == HitResult.Type.MISS);
                eaten(context, server);
                atRest(context, server);
                mined(context, server);
                placed(context, server);
                opened(context, server);
                harmless(context, server);
                switched(context, server);
                places(context, server);
            }
            finally
            {
                context.getInput().releaseKey(options -> options.keyAttack);
                context.getInput().releaseKey(InputConstants.KEY_Z);
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    /** A picture from one place of the land toward another. */
    private static void side(ClientGameTestContext context, Vec3 from, Vec3 to, String name)
    {
        var feet = new Vec3(0.5, FLAT_FEET, 0.5);
        SideView.capture(context, from.subtract(feet), to.subtract(feet), name);
    }

    /** Holds the attack key down for real: mining goes on only with the mouse held, which a window left in the background never does. */
    private static void mine(ClientGameTestContext context)
    {
        context.runOnClient(minecraft ->
        {
            try
            {
                var grabbed = MouseHandler.class.getDeclaredField("mouseGrabbed");
                grabbed.setAccessible(true);
                grabbed.setBoolean(minecraft.mouseHandler, true);
            }
            catch (ReflectiveOperationException e)
            {
                throw new AssertionError(e);
            }
        });
        context.getInput().holdKey(options -> options.keyAttack);
    }

    private static void set(TestServerContext server, BlockPos at, String block)
    {
        server.runCommand("setblock %d %d %d %s".formatted(at.getX(), at.getY(), at.getZ(), block));
    }

    /** Stands the player where every scene is seen from, looking at a point: on the ground, since a hand mines slowly in the air. */
    private static void stand(ClientGameTestContext context, TestServerContext server, double x, double y, double z)
    {
        // Aimed as from a player's own eyes, which a Void Armor lifts
        double lifted = server.computeOnServer(minecraft -> player(minecraft).getEyeHeight() - 1.62);
        aimCamera(server, 0.5, FLAT_FEET, 0.5, x, y - lifted, z);
        context.waitTicks(4);
        waitForClient(context, 40, "The player should stand on the ground", minecraft -> minecraft.player.onGround());
    }

    private static void look(ClientGameTestContext context, TestServerContext server, BlockPos at)
    {
        stand(context, server, at.getX() + 0.5, at.getY() + 0.5, at.getZ());
    }

    private static void eaten(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var stack = new ItemStack(BodyContent.FAR_HAND);
            expect(stack.getItem().finishUsingItem(stack, player.level(), player).isEmpty(), "A Far Hand should be eaten");
            expect(Body.bears(player, BodyExtension.FAR_HAND) && FarHand.reaches(player), "Eating it should let the hands go");
            var second = new ItemStack(BodyContent.FAR_HAND);
            expect(!second.getItem().finishUsingItem(second, player.level(), player).isEmpty(), "A second one should be refused and kept");
            player.removeAllEffects();
        });
        context.waitTicks(20);
        expectClient(context, "The dirt should be in reach", minecraft -> minecraft.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(DIRT));
    }

    private static void atRest(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0.5, FLAT_FEET + 1.6, 30);
        context.takeScreenshot("far-hand-rest-eyes");
        hideGui(context, true);
        side(context, new Vec3(0.5, FLAT_FEET + 1.3, 3), new Vec3(0.5, FLAT_FEET + 1, 0.5), "far-hand-rest-front");
        side(context, new Vec3(-1, FLAT_FEET + 1.1, 1.3), new Vec3(0, FLAT_FEET + 0.85, 0.5), "far-hand-rest-near");
        server.runCommand("item replace entity @a weapon.mainhand with diamond_pickaxe");
        context.waitTicks(10);
        side(context, new Vec3(-1, FLAT_FEET + 1.2, 1.6), new Vec3(0, FLAT_FEET + 0.9, 0.6), "far-hand-rest-armed");
        server.runCommand("item replace entity @a weapon.mainhand with air");
        hideGui(context, false);
    }

    private static void mined(ClientGameTestContext context, TestServerContext server)
    {
        look(context, server, DIRT);
        mine(context);
        context.waitTicks(8);
        expectClient(context, "A hand should be out at the dirt", minecraft -> FarHands.away(minecraft.player, minecraft.player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT, 1) != null);
        int ticks = 8 + context.waitFor(minecraft -> minecraft.level.getBlockState(DIRT).isAir(), 60);
        context.getInput().releaseKey(options -> options.keyAttack);
        System.out.printf("[FarHand] dirt mined in %d ticks%n", ticks);
        expect(ticks >= 12 && ticks <= 22, "Dirt should take a bare hand about 15 ticks from afar too, took " + ticks);
        waitFor(context, server, 20, "The server should have the dirt gone", minecraft -> minecraft.overworld().getBlockState(DIRT).isAir());
        waitForClient(context, 60, "The hand should go back", minecraft -> FarHands.away(minecraft.player, true, 1) == null && FarHands.away(minecraft.player, false, 1) == null);
    }

    private static void placed(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("item replace entity @a weapon.mainhand with stone 4");
        stand(context, server, DIRT.getX() + 0.5, FLAT_FEET, DIRT.getZ() + 0.5);
        rightClick(context);
        waitFor(context, server, 20, "Stone should be set down 12 blocks off", minecraft -> minecraft.overworld().getBlockState(DIRT).is(Blocks.STONE));
        server.runCommand("item replace entity @a weapon.mainhand with air");
    }

    private static void opened(ClientGameTestContext context, TestServerContext server)
    {
        look(context, server, BARREL);
        rightClick(context);
        waitForClient(context, 20, "The barrel should open", minecraft -> minecraft.gui.screen() instanceof ContainerScreen);
        context.waitTicks(20);
        expectClient(context, "It should stay open", minecraft -> minecraft.gui.screen() instanceof ContainerScreen);
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(2);
    }

    private static void harmless(ClientGameTestContext context, TestServerContext server)
    {
        int pig = server.<Integer, RuntimeException>computeOnServer(minecraft ->
        {
            var spawned = spawn(minecraft, EntityTypes.PIG, -2.5, FLAT_FEET, 7.5);
            spawned.setNoAi(true);
            return spawned.getId();
        });
        stand(context, server, -2.5, FLAT_FEET + 0.5, 7.5);
        expectClient(context, "A creature past an arm's length should be out of reach", minecraft -> minecraft.hitResult.getType() != HitResult.Type.ENTITY);
        context.getInput().pressKey(options -> options.keyAttack);
        context.waitTicks(4);
        server.runOnServer(minecraft ->
        {
            var hit = (net.minecraft.world.entity.LivingEntity) minecraft.overworld().getEntity(pig);
            expect(hit != null && hit.getHealth() == hit.getMaxHealth(), "No hand should hurt a creature from afar");
            hit.discard();
        });
    }

    private static void switched(ClientGameTestContext context, TestServerContext server)
    {
        look(context, server, DIRT);
        context.getInput().pressKey(InputConstants.KEY_Z);
        waitForClient(context, 20, "A tap should keep the hands at home", minecraft -> !FarHand.reaches(minecraft.player) && minecraft.hitResult.getType() == HitResult.Type.MISS);
        context.waitTicks(4);
        context.takeScreenshot("far-hand-kept-eyes");

        context.getInput().holdKey(InputConstants.KEY_Z);
        waitForClient(context, 20, "Holding the key should open the ring", minecraft -> minecraft.gui.screen() instanceof BodyRingScreen);
        context.takeScreenshot("far-hand-ring");
        hover(context, context.computeOnClient(minecraft -> ((BodyRingScreen) minecraft.gui.screen()).plateCenter(BodyAct.FAR_HAND)));
        context.waitTicks(3);
        context.takeScreenshot("far-hand-ring-hovered");
        context.getInput().releaseKey(InputConstants.KEY_Z);
        waitForClient(context, 20, "Letting go over it should let the hands go", minecraft -> minecraft.gui.screen() == null && FarHand.reaches(minecraft.player));
    }

    /** Works a hand at a place without an end, in creative's reach but survival's slowness, and looks at it from there. */
    private static void work(ClientGameTestContext context, TestServerContext server, BlockPos at, Vec3 face, Vec3 eye, String name)
    {
        stand(context, server, face.x, face.y, face.z);
        mine(context);
        context.waitTicks(10);
        side(context, eye, Vec3.atCenterOf(at).lerp(face, 1.2), name);
        for (int knock = 1; knock < 3; knock++)
        {
            context.waitTicks(1);
            side(context, eye, Vec3.atCenterOf(at).lerp(face, 1.2), name + "-knock-" + knock);
        }
        context.getInput().releaseKey(options -> options.keyAttack);
    }

    private static void places(ClientGameTestContext context, TestServerContext server)
    {
        set(server, DIRT, "obsidian");
        hideGui(context, true);
        var front = new Vec3(0.5, FLAT_FEET + 0.5, FAR);
        work(context, server, DIRT, front, new Vec3(2.3, FLAT_FEET + 1.1, FAR - 1.6), "far-hand-ground");
        stand(context, server, front.x, front.y, front.z);
        mine(context);
        context.waitTicks(10);
        side(context, new Vec3(-1.4, FLAT_FEET + 1.5, 2), new Vec3(0.3, FLAT_FEET + 1.1, 0.7), "far-hand-stump");
        side(context, new Vec3(-4.5, FLAT_FEET + 2.4, -2), new Vec3(0.6, FLAT_FEET + 0.7, 6), "far-hand-both");
        context.takeScreenshot("far-hand-work-eyes-hidden");
        hideGui(context, false);
        context.takeScreenshot("far-hand-work-eyes");
        hideGui(context, true);
        context.getInput().releaseKey(options -> options.keyAttack);
        for (int tick = 0; tick < 3; tick++)
        {
            context.waitTicks(tick == 0 ? 20 : 2);
            side(context, new Vec3(2.3, FLAT_FEET + 1.1, FAR - 1.6), front, "far-hand-goes-" + tick);
        }

        server.runCommand("item replace entity @a weapon.mainhand with wooden_pickaxe");
        context.waitTicks(10);
        work(context, server, DIRT, front, new Vec3(2.3, FLAT_FEET + 1.1, FAR - 1.6), "far-hand-tool");
        server.runCommand("item replace entity @a weapon.mainhand with air");

        var hung = new BlockPos(-2, FLAT_FEET + 4, FAR);
        set(server, hung, "obsidian");
        work(context, server, hung, new Vec3(-1.5, hung.getY() + 0.5, FAR), new Vec3(0.3, hung.getY() + 1, FAR - 1.8), "far-hand-air");

        var ceiling = new BlockPos(4, FLAT_FEET + 5, 9);
        server.runCommand("fill %d %d %d %d %d %d stone".formatted(2, FLAT_FEET + 5, 7, 6, FLAT_FEET + 5, 11));
        work(context, server, ceiling, new Vec3(4.5, ceiling.getY(), 9.5), new Vec3(2.6, ceiling.getY() - 1.3, 8), "far-hand-ceiling");

        server.runCommand("fill %d %d %d %d %d %d stone".formatted(-6, FLAT_FEET, 8, -4, FLAT_FEET + 4, 8));
        work(context, server, new BlockPos(-5, FLAT_FEET + 2, 8), new Vec3(-4.5, FLAT_FEET + 2.5, 8), new Vec3(-2.6, FLAT_FEET + 3, 6), "far-hand-wall");

        server.runCommand("item replace entity @a weapon.mainhand with stone 16");
        server.runCommand("item replace entity @a armor.chest with netherite_chestplate");
        context.waitTicks(10);
        work(context, server, DIRT, front, new Vec3(2.3, FLAT_FEET + 1.1, FAR - 1.6), "far-hand-block");
        side(context, new Vec3(-1, FLAT_FEET + 1.4, 1.9), new Vec3(0.3, FLAT_FEET + 1.1, 0.7), "far-hand-armoured");
        context.waitTicks(40);
        side(context, new Vec3(-1, FLAT_FEET + 1.1, 1.3), new Vec3(0, FLAT_FEET + 0.85, 0.5), "far-hand-rest-armoured");
        server.runCommand("item replace entity @a armor.chest with air");
        server.runCommand("item replace entity @a weapon.mainhand with air");

        freezeTime(server, "midnight");
        context.waitTicks(20);
        work(context, server, DIRT, front, new Vec3(2.3, FLAT_FEET + 1.1, FAR - 1.6), "far-hand-night");
        side(context, new Vec3(-1.4, FLAT_FEET + 1.5, 2), new Vec3(0.3, FLAT_FEET + 1.1, 0.7), "far-hand-stump-night");
        context.waitTicks(40);
        side(context, new Vec3(-1, FLAT_FEET + 1.1, 1.3), new Vec3(0, FLAT_FEET + 0.85, 0.5), "far-hand-rest-night");

        freezeTime(server, "noon");
        framed(context, server, front);
    }

    /** In a closed Void Armor no wrist shows, but the hands go off all the same. */
    private static void framed(ClientGameTestContext context, TestServerContext server, Vec3 front)
    {
        server.runOnServer(minecraft ->
        {
            var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
            frame.set(VoidArmorContent.ARMOR_GRIDS, ArmorGrids.EMPTY);
            frame.set(RubrumContent.VOID_CHARGE, ArmorGrids.EMPTY.stats().capacity());
            ArmorWear.stepIn(player(minecraft), frame, player(minecraft).position());
        });
        context.waitTicks(ArmorBalance.STEP_IN_TICKS + 5);
        server.runOnServer(minecraft -> expect(ArmorWear.wearing(player(minecraft)) && FarHand.reaches(player(minecraft)), "The hands should still go from in the frame"));
        side(context, new Vec3(-1.6, FLAT_FEET + 1.4, 2.4), new Vec3(0, FLAT_FEET + 1, 0.5), "far-hand-rest-framed");
        work(context, server, DIRT, front, new Vec3(2.3, FLAT_FEET + 1.1, FAR - 1.6), "far-hand-framed");
        stand(context, server, front.x, front.y, front.z);
        mine(context);
        context.waitTicks(10);
        expectClient(context, "A hand should be away at the block from in the frame", minecraft -> FarHands.away(minecraft.player, true, 1) != null);
        side(context, new Vec3(-2, FLAT_FEET + 1.7, 2.8), new Vec3(0.2, FLAT_FEET + 1.2, 0.6), "far-hand-stump-framed");
        hideGui(context, false);
        context.takeScreenshot("far-hand-framed-eyes");
        context.getInput().releaseKey(options -> options.keyAttack);
    }
}
