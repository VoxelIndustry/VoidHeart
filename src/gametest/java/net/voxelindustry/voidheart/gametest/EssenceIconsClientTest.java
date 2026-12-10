package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceStorage;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Essence names carry their essence's icon, a glyph of the font: in chat, in Jade over a collector and a store, and in a carried collector's
 * tooltip. Captured for review, since the icons are only drawn.
 */
public class EssenceIconsClientTest implements FabricClientGameTest
{
    private static final int      GROUND    = -60;
    private static final BlockPos COLLECTOR = new BlockPos(0, GROUND, 0);
    private static final BlockPos STORE     = new BlockPos(6, GROUND, 0);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            var essences = List.of(EssenceRegistry.FIERY, EssenceRegistry.STILLNESS, EssenceRegistry.SUFFERING,
                    EssenceRegistry.CONTRAVOID, EssenceRegistry.VOID, EssenceRegistry.OFFERING);
            for (var essence : essences)
                expect(essence.glyph() != null, "Every essence should have an icon: " + essence.identifier());
            expect(EssenceRegistry.EMPTY.glyph() == null, "The empty essence should have none");

            server.runOnServer(minecraft ->
            {
                var level = player(minecraft).level();
                level.setBlockAndUpdate(COLLECTOR, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
                level.setBlockAndUpdate(STORE, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
                if (level.getBlockEntity(COLLECTOR) instanceof RavenousCollectorTile collector)
                {
                    collector.storage().attune(EssenceRegistry.FIERY);
                    collector.storage().fill(EssenceRegistry.FIERY, 120);
                    collector.setChanged();
                }
                if (level.getBlockEntity(STORE) instanceof RavenousStorageTile store)
                {
                    store.storage().attune(EssenceRegistry.VOID);
                    store.storage().fill(EssenceRegistry.VOID, 400);
                    store.setChanged();
                }
            });

            context.runOnClient(minecraft ->
            {
                var chat = minecraft.gui.hud.getChat();
                chat.clearMessages(false);
                for (var essence : essences)
                    chat.addClientSystemMessage(essence.named().append(Component.literal(" — " + essence.identifier().getPath())));
                chat.addClientSystemMessage(Component.translatable("voidheart.jade.relay.transmitting", EssenceRegistry.OFFERING.named()));
            });
            context.waitTicks(5);
            context.takeScreenshot("essence-icons-chat");
            context.runOnClient(minecraft -> minecraft.gui.hud.getChat().clearMessages(false));

            shot(context, server, COLLECTOR, "essence-icons-jade-collector");
            shot(context, server, STORE, "essence-icons-jade-store");

            // A carried collector and store, hovered in the survival inventory
            server.runCommand("gamemode survival @a");
            server.runOnServer(minecraft ->
            {
                var inventory = player(minecraft).getInventory();
                var collector = new ItemStack(VoidHeartBlocks.RAVENOUS_COLLECTOR);
                var held = new EssenceStorage(EssenceRegistry.OFFERING, RavenousCollectorTile.CAPACITY);
                held.fill(EssenceRegistry.OFFERING, 80);
                collector.set(VoidHeartDataComponents.ESSENCE_STORAGE, held);
                inventory.setItem(0, collector);
                var store = new ItemStack(VoidHeartBlocks.RAVENOUS_STORAGE);
                var stored = new EssenceStorage(EssenceRegistry.SUFFERING, 1_000);
                stored.fill(EssenceRegistry.SUFFERING, 300);
                store.set(VoidHeartDataComponents.ESSENCE_STORAGE, stored);
                inventory.setItem(1, store);
            });
            context.waitTicks(5);
            context.runOnClient(minecraft -> minecraft.gui.setScreen(new InventoryScreen(minecraft.player)));
            context.waitTicks(5);
            hover(context, 0, "essence-icons-tooltip-collector");
            hover(context, 1, "essence-icons-tooltip-store");
            context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    /** Points at a hotbar slot of the survival inventory, whose panel is 176 by 166 and centred, and captures its tooltip. */
    private static void hover(ClientGameTestContext context, int slot, String name)
    {
        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        var at = context.computeOnClient(minecraft -> new int[] {
                (minecraft.getWindow().getGuiScaledWidth() - 176) / 2 + 8 + slot * 18 + 8,
                (minecraft.getWindow().getGuiScaledHeight() - 166) / 2 + 142 + 8 });
        context.getInput().setCursorPos(at[0] * scale, at[1] * scale);
        context.waitTicks(3);
        context.takeScreenshot(name);
    }

    /** From two blocks south, looking at the block, once it is in the crosshair and Jade has had time to ask the server. */
    private static void shot(ClientGameTestContext context, TestServerContext server, BlockPos target, String name)
    {
        aimFrom(context, server, target.getX() + 0.5, GROUND, target.getZ() + 2.5, target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 2);
        waitForClient(context, 40, "The block should be in the crosshair",
                client -> client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target));
        context.waitTicks(20);
        context.takeScreenshot(name);
    }
}
