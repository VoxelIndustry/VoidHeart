package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumContent;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.atelier.AtelierLockTile;
import net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent;
import net.voxelindustry.voidheart.common.content.coalescence.VesselFill;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The synthetic Kernacian Core: the altar makes it around Coalesced Void, a Void Armor frame is built around it as around a Dragoon's, and an atelier's
 * lock takes it. Captures show it on the altar, in hand and in the inventory beside a real Core.
 */
public class SyntheticKernacianCoreClientTest implements FabricClientGameTest
{
    private static final int      FEET  = -60;
    private static final BlockPos ALTAR = new BlockPos(0, FEET, 30);
    private static final BlockPos LOCK  = ALTAR.offset(6, 0, 6);
    private static final List<BlockPos> PILLARS = List.of(
            new BlockPos(-1, 0, 3), new BlockPos(1, 0, 3), new BlockPos(1, 0, -3), new BlockPos(-1, 0, -3),
            new BlockPos(3, 0, -1), new BlockPos(3, 0, 1), new BlockPos(-3, 0, -1), new BlockPos(-3, 0, 1));

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            // Beside the altar, so its chunk ticks
            server.runCommand("tp @a " + ALTAR.getX() + ".5 " + FEET + " " + (ALTAR.getZ() - 6) + ".5");
            context.waitTicks(5);

            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                level.setBlockAndUpdate(ALTAR, VoidHeartBlocks.VOID_ALTAR.defaultBlockState());
                for (var offset : PILLARS)
                    level.setBlockAndUpdate(ALTAR.offset(offset), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
                for (var recipe : List.of("altar/synthetic_kernacian_core", "altar/void_armor_from_synthetic_core"))
                {
                    var lock = Knowledge.lockOf(minecraft.registryAccess(), id(recipe));
                    expect(lock.isPresent(), "No research locks " + recipe);
                    lock.ifPresent(knowledge(minecraft)::grant);
                }
                var core = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/synthetic_kernacian_core")).orElseThrow();
                expect(core.getAspects().getOrDefault(EssenceRegistry.FIERY, 0) == 4_000, "The core drinks " + core.getAspects());
                essenceForAltar(level, ALTAR, EssenceRegistry.FIERY);
            });
            // Relays look for what to link every two seconds
            context.waitTicks(50);

            makesTheCore(context, server);
            buildsTheFrame(context, server);
            opensTheLock(server);
            showItems(context, server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    private static void makesTheCore(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            lay(minecraft.overworld(), VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE,
                    AlliciumContent.ALLICIUM_SHARD, AlliciumContent.ALLICIUM_SHARD, VoidHeartItems.RUBRUM_SHARD, VoidHeartItems.RUBRUM_SHARD,
                    VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD);
            altar(minecraft).setStack(player(minecraft), new ItemStack(CoalescenceContent.coalesced(VesselFill.VOID)));
            expect(altar(minecraft).isCrafting(), "The altar did not start the core around Coalesced Void");
        });
        waitFor(context, server, 2000, "The core never finished", minecraft -> !altar(minecraft).isCrafting());
        server.runOnServer(minecraft -> expect(altar(minecraft).getStack().is(VoidHeartItems.SYNTHETIC_KERNACIAN_CORE),
                "The altar made " + altar(minecraft).getStack()));

        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, ALTAR.getX() + 0.5, FEET + 0.5, ALTAR.getZ() - 3.5, ALTAR.getX() + 0.5, FEET + 1.2, ALTAR.getZ() + 0.5, 3);
        context.takeScreenshot("synthetic-core-on-altar");
        context.getInput().pressKey(InputConstants.KEY_F1);
    }

    private static void buildsTheFrame(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var core = altar(minecraft).takeResult();
            expect(core.is(VoidHeartItems.SYNTHETIC_KERNACIAN_CORE), "Took " + core + " from the altar");
            lay(minecraft.overworld(), Items.NETHERITE_INGOT, Items.NETHERITE_INGOT, VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE,
                    VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE, VoidHeartItems.VOID_HARDENED_PLATE);
            altar(minecraft).setStack(player(minecraft), core);
            expect(altar(minecraft).isCrafting(), "The frame did not start around the synthetic core");
        });
        waitFor(context, server, 3000, "The frame never finished", minecraft -> !altar(minecraft).isCrafting());
        server.runOnServer(minecraft -> expect(altar(minecraft).getStack().is(VoidArmorContent.VOID_ARMOR),
                "The altar made " + altar(minecraft).getStack() + " around the synthetic core"));
        server.runCommand("kill @e[type=item]");
    }

    /**
     * With no door to open, the lock still answers a Core, keeping it, and lets anything else fall through to the hand.
     */
    private static void opensTheLock(TestServerContext server)
    {
        server.runCommand("setblock " + LOCK.getX() + " " + LOCK.getY() + " " + LOCK.getZ() + " voidheart:atelier_lock");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getBlockState(LOCK).is(AtelierContent.ATELIER_LOCK) && level.getBlockEntity(LOCK) instanceof AtelierLockTile lock && !lock.hasCore(),
                    "Expected an empty atelier lock");
            expect(use(level, minecraft, Items.STICK) == UseOutcome.FALLS_THROUGH, "The lock should let a stick fall through to the hand");
            expect(use(level, minecraft, VoidHeartItems.KERNACIAN_CORE) == UseOutcome.ANSWERED, "The lock should answer a Kernacian Core");
            expect(use(level, minecraft, VoidHeartItems.SYNTHETIC_KERNACIAN_CORE) == UseOutcome.ANSWERED, "The lock should answer a synthetic core");
        });
    }

    private enum UseOutcome { ANSWERED, FALLS_THROUGH }

    private static UseOutcome use(ServerLevel level, MinecraftServer minecraft, Item item)
    {
        var player = player(minecraft);
        var stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(Vec3.atCenterOf(LOCK), Direction.NORTH, LOCK, false);
        var result = level.getBlockState(LOCK).useItemOn(stack, level, player, InteractionHand.MAIN_HAND, hit);
        expect(stack.getCount() == 1, "The lock with no door took the " + item);
        return result instanceof InteractionResult.TryEmptyHandInteraction ? UseOutcome.FALLS_THROUGH : UseOutcome.ANSWERED;
    }

    private static void showItems(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            inventory.clearContent();
            inventory.setItem(0, new ItemStack(VoidHeartItems.SYNTHETIC_KERNACIAN_CORE));
            inventory.setItem(1, new ItemStack(VoidHeartItems.KERNACIAN_CORE));
            inventory.setItem(2, new ItemStack(CoalescenceContent.coalesced(VesselFill.VOID)));
            inventory.setSelectedSlot(0);
        });
        context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(0));
        aimFrom(context, server, ALTAR.getX() + 0.5, FEET, ALTAR.getZ() - 8, ALTAR.getX() + 0.5, FEET + 1, ALTAR.getZ() - 12, 3);
        context.waitTicks(10);
        context.takeScreenshot("synthetic-core-in-hand");
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(3);
        context.takeScreenshot("synthetic-core-inventory");
        context.setScreen(() -> null);
    }

    private static void lay(ServerLevel level, Item... items)
    {
        for (int index = 0; index < PILLARS.size(); index++)
            ((VoidPillarTile) level.getBlockEntity(ALTAR.offset(PILLARS.get(index)))).setStack(new ItemStack(items[index]));
    }

    private static VoidAltarTile altar(MinecraftServer minecraft)
    {
        return (VoidAltarTile) minecraft.overworld().getBlockEntity(ALTAR);
    }
}
