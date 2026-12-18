package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.wraithveil.WallPassagePlan;
import net.voxelindustry.voidheart.common.content.wraithveil.WallPassagePlan.Plan;
import net.voxelindustry.voidheart.common.content.wraithveil.WallPassages;
import net.voxelindustry.voidheart.common.content.wraithveil.WraithVeilItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Void Armor wearer, too tall for a Wraith Veil's tunnel, is refused by one racked on the frame, then opens a Wraith Pall's tunnel two wide and
 * three tall through a four block wall from a rack and walks the frame through it unhurt.
 */
public class WraithPallClientTest implements FabricClientGameTest
{
    private static final int    FEET = FLAT_FEET;
    private static final double LANE = 1.0;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            clearArea(server, 0);
            clearScene(server);
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            // A wall four blocks thick and five tall
            server.runCommand("fill 2 " + FEET + " -4 5 " + (FEET + 4) + " 4 stone");
            server.runCommand("tp @a -1.5 " + FEET + " " + LANE + " -90 0");
            context.waitTicks(5);

            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
                frame.set(VoidArmorContent.ARMOR_GRIDS, ArmorGrids.EMPTY);
                frame.set(VoidArmorContent.ARMOR_SLOTS, ItemContainerContents.fromItems(List.of(
                        new ItemStack(VoidHeartItems.WRAITH_VEIL), new ItemStack(VoidHeartItems.WRAITH_PALL), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY)));
                ArmorWear.stepIn(player, frame, player.position());
            });
            waitFor(context, server, ArmorBalance.STEP_IN_TICKS + 40, "the player to wear the frame", minecraft -> ArmorWear.wearing(player(minecraft)));
            context.waitTicks(10);
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                expect(player.getBbHeight() > 2.5, "Expected the frame's tall body, was " + player.getBbHeight());
                expect(player.getInventory().getItem(0).is(VoidHeartItems.WRAITH_VEIL) && player.getInventory().getItem(1).is(VoidHeartItems.WRAITH_PALL),
                        "Expected the veil and the pall on the racks");
            });

            // The Veil's tunnel is too low for the frame
            select(context, 0);
            aimCamera(server, -1.5, FEET, LANE, 2, FEET + 1.5, 0.8);
            context.waitTicks(5);
            expectClient(context, "no Veil preview for a frame", minecraft -> previewPlan(minecraft) == null);
            rightClick(context);
            context.waitTicks(5);
            server.runOnServer(minecraft -> expect(!WallPassages.isPassing(player(minecraft)), "Expected the Veil to refuse a frame"));

            // The Pall's is two wide and three tall, spreading south toward where it was aimed
            select(context, 1);
            aimCamera(server, -1.5, FEET, LANE, 2, FEET + 1.5, 0.8);
            context.waitTicks(5);
            expectClient(context, "a Pall preview for the frame", minecraft -> previewPlan(minecraft) != null);
            context.takeScreenshot("wraith-pall-preview");
            rightClick(context);
            waitFor(context, server, 20, "the Pall's tunnel to be marked", minecraft -> WallPassages.isPassing(player(minecraft)));
            server.runOnServer(minecraft ->
            {
                var plan = WallPassages.passageOf(player(minecraft));
                expect(plan.tubeMin().equals(new BlockPos(2, FEET, 0)) && plan.tubeMax().equals(new BlockPos(5, FEET + 2, 1)),
                        "Expected a tunnel two wide and three tall, was " + plan.tubeMin() + " to " + plan.tubeMax());
            });
            waitForClient(context, 60, "the Pall's tunnel to open",
                    minecraft -> WallPassages.ticksOf(minecraft.player) > WallPassagePlan.MARK_TICKS + WallPassagePlan.BORE_TICKS + 2);
            var top = new BlockPos(3, FEET + 2, 1);
            expectClient(context, "the tunnel's third row to be erased", minecraft -> minecraft.level.getBlockState(top).isAir());
            server.runOnServer(minecraft -> expect(minecraft.overworld().getBlockState(top).is(Blocks.STONE), "Expected the server to keep the stone"));
            context.takeScreenshot("wraith-pall-mouth");

            aimCamera(server, -1.5, FEET, LANE, 10, FEET + 2.4, LANE);
            context.waitTicks(2);
            context.getInput().holdKey(options -> options.keyUp);
            waitForClient(context, 80, "the frame to walk into the wall", minecraft -> minecraft.player.getX() > 3.5);
            context.getInput().releaseKey(options -> options.keyUp);
            context.waitTicks(5);
            context.takeScreenshot("wraith-pall-inside");
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                expect(player.getX() > 3 && player.getX() < 6, "Expected the server to let the frame into the tunnel, at " + player.position());
                expect(player.getHealth() >= player.getMaxHealth(), "Expected no suffocation in the tunnel, health " + player.getHealth());
            });
            context.getInput().holdKey(options -> options.keyUp);
            waitForClient(context, 80, "the frame to come out the far side", minecraft -> minecraft.player.getX() > 6.6);
            context.getInput().releaseKey(options -> options.keyUp);
            waitFor(context, server, Plan.totalTicks() + 40, "the Pall's tunnel to close", minecraft -> !WallPassages.isPassing(player(minecraft)));
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                expect(player.getX() > 6, "Expected the frame through the wall, at " + player.position());
                expect(player.getHealth() >= player.getMaxHealth(), "Expected the frame unhurt, health " + player.getHealth());
            });
            context.takeScreenshot("wraith-pall-through");
        }
    }

    private static void select(ClientGameTestContext context, int slot)
    {
        context.getInput().pressKey(options -> options.keyHotbarSlots[slot]);
        context.waitTicks(3);
    }

    private static @Nullable Plan previewPlan(Minecraft minecraft)
    {
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return null;
        var player = minecraft.player;
        var stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof WraithVeilItem veil) || player.getCooldowns().isOnCooldown(stack))
            return null;
        return veil.plan(player, hit.getBlockPos(), hit.getDirection(), hit.getLocation());
    }
}
