package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.voxelindustry.voidheart.client.screen.ReadKey;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.research.Knowledge;

import java.util.concurrent.atomic.AtomicReference;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The read key held for real. Over a chest's slot it opens the item's page once the ring fills, a tap opens nothing, and an item the research is silent
 * on, or keeps out of sight, starts no ring at all. Typing in chat never reads. In the world it reads the block in the crosshair, then the held item.
 */
public class ReadKeyClientTest implements FabricClientGameTest
{
    private static final int        GROUND         = -60;
    private static final BlockPos   CHEST          = new BlockPos(2, GROUND, 0);
    private static final BlockPos   ALTAR          = new BlockPos(0, GROUND, 3);
    private static final Identifier ALTAR_RITE     = id("altar_rite");
    private static final Identifier VOID_ALTAR     = id("void_altar");
    private static final Identifier OBSIDIAN_SHARD = id("obsidian_shard");
    private static final Identifier KERNACIAN_CORE = id("kernacian_core");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean readHint = context.computeOnClient(minecraft -> VoidHeartConfig.HANDLER.instance().researchReadHint);
        try
        {
            context.runOnClient(minecraft -> VoidHeartConfig.HANDLER.instance().researchReadHint = true);
            run(context);
        }
        finally
        {
            context.getInput().releaseKey(options -> ReadKey.READ);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            context.runOnClient(minecraft -> VoidHeartConfig.HANDLER.instance().researchReadHint = readHint);
        }
    }

    private void run(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a 0.5 " + GROUND + " 0.5 -90 10");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(10);
            waitForClient(context, 60, "The item pages' recipes should come with joining", client -> !ResearchScreen.recipeSheets.isEmpty());

            server.runOnServer(minecraft ->
            {
                knowledge(minecraft).grant(ALTAR_RITE);
                Knowledge.sendSnapshot(player(minecraft));
                var level = player(minecraft).level();
                level.setBlockAndUpdate(CHEST, Blocks.CHEST.defaultBlockState());
                var chest = (ChestBlockEntity) level.getBlockEntity(CHEST);
                chest.setItem(0, new ItemStack(BuiltInRegistries.ITEM.getValue(VOID_ALTAR)));
                chest.setItem(1, new ItemStack(BuiltInRegistries.ITEM.getValue(KERNACIAN_CORE)));
                chest.setItem(2, new ItemStack(Items.BREAD, 3));
                useOn(player(minecraft), CHEST);
            });
            waitForClient(context, 40, "The chest should open", client -> client.gui.screen() instanceof ContainerScreen);
            waitForClient(context, 40, "The snapshot should know the Altar Rite", client -> ResearchScreen.snapshot.completed().contains(ALTAR_RITE));
            waitForClient(context, 40, "The chest's items should arrive",
                    client -> client.gui.screen() instanceof ContainerScreen screen && !screen.getMenu().getSlot(2).getItem().isEmpty());
            var chestScreen = new AtomicReference<Screen>();
            context.runOnClient(client -> chestScreen.set(client.gui.screen()));

            // The tooltip names the key on what it would read, and only there
            expectClient(context, "The Void Altar's tooltip should name the read key", client -> hinted(client, VOID_ALTAR));
            expectClient(context, "Out of sight, the Kernacian Core's tooltip should not", client -> !hinted(client, KERNACIAN_CORE));
            expectClient(context, "Bread's tooltip should not", client -> !hinted(client, Identifier.withDefaultNamespace("bread")));
            context.runOnClient(client -> VoidHeartConfig.HANDLER.instance().researchReadHint = false);
            expectClient(context, "Turned off, the Void Altar's tooltip should not name the key", client -> !hinted(client, VOID_ALTAR));
            context.runOnClient(client -> VoidHeartConfig.HANDLER.instance().researchReadHint = true);

            // How to use it waits behind Shift, apart from the read hint
            expectClient(context, "Without Shift, the Void Altar should fold its usage into one line", client -> !usageShown(client, VOID_ALTAR) && hasLine(client, VOID_ALTAR, "voidheart.hint.usage_and_read"));
            hover(context, slotCentre(context, 0));
            context.getInput().holdKey(InputConstants.KEY_LSHIFT);
            context.waitTicks(2);
            expectClient(context, "With Shift, the Void Altar should show how to use it", client -> usageShown(client, VOID_ALTAR) && hasLine(client, VOID_ALTAR, "voidheart.research.read_hint"));
            expectClient(context, "Bread should have no usage", client -> !usageShown(client, Identifier.withDefaultNamespace("bread")));
            context.takeScreenshot("usage-hint-shift");
            context.getInput().releaseKey(InputConstants.KEY_LSHIFT);
            context.waitTicks(2);

            // A tap fills part of the ring and opens nothing
            hover(context, slotCentre(context, 0));
            context.getInput().holdKey(options -> ReadKey.READ);
            context.waitTicks(4);
            expectClient(context, "Held over the Void Altar, the ring should be filling", client -> ReadKey.progress(0) > 0 && ReadKey.progress(0) < 1);
            context.takeScreenshot("read-key-ring-slot");
            context.getInput().releaseKey(options -> ReadKey.READ);
            context.waitTicks(15);
            expectClient(context, "A tap should open nothing", client -> client.gui.screen() == chestScreen.get());
            expectClient(context, "Let go, the ring should empty", client -> ReadKey.progress(0) == 0);

            // Held through, it opens the item's page, once
            context.getInput().holdKey(options -> ReadKey.READ);
            waitForClient(context, 20, "Held over the Void Altar, the key should open its page",
                    client -> client.gui.screen() instanceof ResearchScreen screen && screen.reading() && VOID_ALTAR.equals(screen.pageItem()));
            context.waitTicks(20);
            expectClient(context, "Still held, the page should stay as it opened", client -> client.gui.screen() instanceof ResearchScreen screen && VOID_ALTAR.equals(screen.pageItem()));
            context.getInput().releaseKey(options -> ReadKey.READ);
            leave(context);
            expectClient(context, "Closing should bring back the chest", client -> client.gui.screen() == chestScreen.get());

            // Items the research says nothing of, or keeps out of sight, start no ring
            for (int slot : new int[] { 1, 2 })
            {
                hover(context, slotCentre(context, slot));
                context.getInput().holdKey(options -> ReadKey.READ);
                context.waitTicks(3);
                expectClient(context, "No ring should start over slot " + slot, client -> ReadKey.progress(0) == 0);
                context.waitTicks(15);
                expectClient(context, "Nothing should open over slot " + slot, client -> client.gui.screen() == chestScreen.get());
                context.getInput().releaseKey(options -> ReadKey.READ);
                context.waitTicks(2);
            }

            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            waitForClient(context, 20, "The chest should close", client -> client.gui.screen() == null);

            // In the world, the block in the crosshair
            server.runOnServer(minecraft -> player(minecraft).level().setBlockAndUpdate(ALTAR, BuiltInRegistries.BLOCK.getValue(VOID_ALTAR).defaultBlockState()));
            aimFrom(context, server, 0.5, GROUND, 0.5, ALTAR.getX() + 0.5, ALTAR.getY() + 0.5, ALTAR.getZ() + 0.5);
            waitForClient(context, 20, "The altar should be in the crosshair",
                    client -> client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getBlockPos().equals(ALTAR));
            context.getInput().holdKey(options -> ReadKey.READ);
            context.waitTicks(5);
            context.takeScreenshot("read-key-ring-world");
            waitForClient(context, 20, "Held on the altar, the key should open its page",
                    client -> client.gui.screen() instanceof ResearchScreen screen && VOID_ALTAR.equals(screen.pageItem()));
            context.getInput().releaseKey(options -> ReadKey.READ);
            leave(context);
            expectClient(context, "Closing should go back to the world", client -> client.gui.screen() == null);

            // Looking at nothing readable, the held item
            server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.getValue(OBSIDIAN_SHARD))));
            aimFrom(context, server, 0.5, GROUND, 0.5, 0.5, GROUND - 1, -3);
            context.waitTicks(5);
            context.getInput().holdKey(options -> ReadKey.READ);
            waitForClient(context, 20, "Held on the ground, the key should read the shard in hand",
                    client -> client.gui.screen() instanceof ResearchScreen screen && OBSIDIAN_SHARD.equals(screen.pageItem()));
            context.getInput().releaseKey(options -> ReadKey.READ);
            leave(context);

            // Read over the inventory, the screen beneath is never told it closed, so its crafting result stays
            server.runOnServer(minecraft -> player(minecraft).inventoryMenu.getSlot(1).set(new ItemStack(Items.OAK_LOG)));
            context.getInput().pressKey(options -> options.keyInventory);
            waitForClient(context, 20, "The inventory should open", client -> client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen);
            waitForClient(context, 40, "The log should craft into planks", client -> !client.player.inventoryMenu.getSlot(0).getItem().isEmpty());
            var inventoryScreen = new AtomicReference<Screen>();
            context.runOnClient(client -> inventoryScreen.set(client.gui.screen()));
            int handSlot = context.computeOnClient(client -> 36 + client.player.getInventory().getSelectedSlot());
            hover(context, slotCentre(context, handSlot));
            context.getInput().holdKey(options -> ReadKey.READ);
            waitForClient(context, 20, "Held over the shard in the inventory, the key should open its page",
                    client -> client.gui.screen() instanceof ResearchScreen screen && OBSIDIAN_SHARD.equals(screen.pageItem()));
            context.getInput().releaseKey(options -> ReadKey.READ);
            leave(context);
            expectClient(context, "Closing should bring back the inventory", client -> client.gui.screen() == inventoryScreen.get());
            expectClient(context, "The crafting result should still be there", client -> !client.player.inventoryMenu.getSlot(0).getItem().isEmpty());
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            waitForClient(context, 20, "The inventory should close", client -> client.gui.screen() == null);

            // Typing in chat never reads
            context.getInput().pressKey(options -> options.keyChat);
            waitForClient(context, 20, "Chat should open", client -> client.gui.screen() instanceof ChatScreen);
            context.getInput().holdKey(options -> ReadKey.READ);
            context.waitTicks(15);
            expectClient(context, "Typing in chat should not read", client -> client.gui.screen() instanceof ChatScreen);
            context.getInput().releaseKey(options -> ReadKey.READ);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            waitForClient(context, 20, "Chat should close", client -> client.gui.screen() == null);
        }
    }

    private static boolean hinted(Minecraft client, Identifier item)
    {
        var stack = new ItemStack(BuiltInRegistries.ITEM.getValue(item));
        return stack.getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL).stream()
                .anyMatch(line -> line.getContents() instanceof TranslatableContents contents && (contents.getKey().equals("voidheart.research.read_hint") || contents.getKey().equals("voidheart.hint.usage_and_read")));
    }

    private static java.util.List<net.minecraft.network.chat.Component> tooltip(Minecraft client, Identifier item)
    {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(item)).getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL);
    }

    private static boolean hasLine(Minecraft client, Identifier item, String key)
    {
        return tooltip(client, item).stream().anyMatch(line -> line.getContents() instanceof TranslatableContents contents && contents.getKey().equals(key));
    }

    /** Whether the first line of the item's usage text is in its tooltip. */
    private static boolean usageShown(Minecraft client, Identifier item)
    {
        var key = net.voxelindustry.voidheart.client.screen.TooltipHints.usageKey(BuiltInRegistries.ITEM.getValue(item));
        if (!net.minecraft.locale.Language.getInstance().has(key))
            return false;
        var first = net.minecraft.locale.Language.getInstance().getOrDefault(key).split("\n")[0];
        return tooltip(client, item).stream().anyMatch(line -> line.getString().equals(first));
    }

    /** The centre of a menu slot, in GUI units. */
    private static int[] slotCentre(ClientGameTestContext context, int index)
    {
        return context.computeOnClient(client ->
        {
            var screen = (AbstractContainerScreen<?>) client.gui.screen();
            var slot = screen.getMenu().getSlot(index);
            return new int[] { field(screen, "leftPos") + slot.x + 8, field(screen, "topPos") + slot.y + 8 };
        });
    }

    private static int field(AbstractContainerScreen<?> screen, String name)
    {
        try
        {
            var field = AbstractContainerScreen.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.getInt(screen);
        }
        catch (ReflectiveOperationException e)
        {
            throw new AssertionError("No " + name + " on the container screen", e);
        }
    }

    private static void leave(ClientGameTestContext context)
    {
        for (int press = 0; press < 4 && context.computeOnClient(client -> client.gui.screen() instanceof ResearchScreen); press++)
        {
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
        }
    }
}
