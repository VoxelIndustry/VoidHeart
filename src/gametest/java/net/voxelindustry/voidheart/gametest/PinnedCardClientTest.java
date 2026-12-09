package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.voxelindustry.voidheart.client.screen.PinnedPage;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.RecipeSheet;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A pinned card beside a chest holding what its craft takes offers to take it, the take fills the inventory, and beside a crafting table the card lays the
 * craft out on the grid. Hovering one of the card's items shows its tooltip.
 */
public class PinnedCardClientTest implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            waitForClient(context, 60, "The item pages' recipes should come with joining", client -> !ResearchScreen.recipeSheets.isEmpty());

            server.runOnServer(minecraft ->
            {
                var data = knowledge(minecraft);
                Knowledge.tree(minecraft.registryAccess()).keySet().forEach(data::grant);
                Knowledge.sendSnapshot(player(minecraft));
            });
            context.waitTicks(10);

            // A shaped crafting table recipe of the mod's own, open to the player
            RecipeSheet sheet = context.computeOnClient(client -> ResearchScreen.recipeSheets.stream()
                    .filter(candidate -> candidate.kind() == RecipeSheet.Kind.CRAFTING && candidate.patternWidth() > 0 && candidate.output().isPresent()
                                         && candidate.output().get().item().getNamespace().equals("voidheart"))
                    .filter(candidate -> RecipeSheet.making(ResearchScreen.recipeSheets, candidate.output().get().item(), ResearchScreen.snapshot.completed()).contains(candidate))
                    .findFirst().orElseThrow(() -> new AssertionError("No crafting table recipe of the mod is open to the player")));
            Identifier made = sheet.output().get().item();
            List<RecipeSheet.Part> inputs = sheet.inputs();

            context.runOnClient(client ->
            {
                if (!PinnedPage.isPinned(made))
                    PinnedPage.toggle(made);
            });

            // Wide enough to leave the card room left of the chest
            resize(context, 1280, 720, 2);

            // A chest beside the player holding all the craft takes, and an empty inventory
            BlockPos[] chest = new BlockPos[1];
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.getInventory().clearContent();
                chest[0] = player.blockPosition().east(2);
                var level = player.level();
                level.setBlockAndUpdate(chest[0], Blocks.CHEST.defaultBlockState());
                var entity = (ChestBlockEntity) level.getBlockEntity(chest[0]);
                for (int slot = 0; slot < inputs.size(); slot++)
                    entity.setItem(slot, new ItemStack(BuiltInRegistries.ITEM.getValue(inputs.get(slot).item()), inputs.get(slot).count()));
                useOn(player, chest[0]);
            });
            waitForClient(context, 40, "The chest should open", client -> client.gui.screen() instanceof ContainerScreen);
            context.waitTicks(5);
            context.takeScreenshot("pinned-card-chest");
            expectClient(context, "The card of " + made + " should be shown beside the chest", client -> PinnedPage.showing());
            waitForClient(context, 20, "The card should offer to take what the chest holds", client -> PinnedPage.actionPositions().size() == 1);

            hover(context, context.computeOnClient(client -> PinnedPage.cardSlotPosition()));
            context.waitTicks(3);
            context.takeScreenshot("pinned-card-tooltip");

            click(context, context.computeOnClient(client -> PinnedPage.actionPositions().getFirst()));
            waitFor(context, server, 40, "The take should bring every input into the inventory", minecraft ->
            {
                var inventory = player(minecraft).getInventory();
                return inputs.stream().allMatch(part -> inventory.countItem(BuiltInRegistries.ITEM.getValue(part.item())) >= part.count());
            });
            waitForClient(context, 20, "With everything carried, the card should offer nothing beside the chest", client -> PinnedPage.actionPositions().isEmpty());
            hover(context, new int[] { 2, 2 });
            context.takeScreenshot("pinned-card-carried");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            waitForClient(context, 20, "The chest should close", client -> client.gui.screen() == null);

            // A crafting table: the card lays the craft out on its grid
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                var table = chest[0].north();
                player.level().setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
                useOn(player, table);
            });
            waitForClient(context, 40, "The crafting table should open", client -> client.gui.screen() instanceof CraftingScreen);
            context.waitTicks(5);
            waitForClient(context, 20, "The card should offer to lay the craft out", client -> PinnedPage.actionPositions().size() == 1);
            context.takeScreenshot("pinned-card-table");
            click(context, context.computeOnClient(client -> PinnedPage.actionPositions().getFirst()));
            waitForClient(context, 40, "The table should make the pinned item", client -> client.gui.screen() instanceof CraftingScreen screen
                    && BuiltInRegistries.ITEM.getKey(screen.getMenu().getSlot(0).getItem().getItem()).equals(made));
            hover(context, new int[] { 2, 2 });
            context.takeScreenshot("pinned-card-table-laid");

            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.runOnClient(client -> PinnedPage.toggle(made));
            resize(context, 854, 480, 2);
        }
    }
}
