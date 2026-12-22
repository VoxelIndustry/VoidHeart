package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.rune.RunePedestalTile;
import net.voxelindustry.voidheart.common.content.sanctum.BlessedCradleTile;

import java.util.List;
import java.util.Map;

/**
 * Captures Jade over blocks holding an item, each set through a real click, but for the pedestal, which takes only runed tools, and the blessed cradle,
 * which the sanctum fills.
 */
public class HeldItemsJadeClientTest implements FabricClientGameTest
{
    private static final int GROUND_Y = -60;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            GameTestKit.freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            var blocks = List.of(Map.entry("void_pillar", "diamond"), Map.entry("void_altar", "emerald"),
                    Map.entry("rune_pedestal", "iron_pickaxe"), Map.entry("crucible", "sugar"), Map.entry("blessed_cradle", "air"));
            int x = 0;
            for (var block : blocks)
            {
                // The cradle is too low for an aim at the others' height to meet it
                double aimHeight = block.getKey().equals("blessed_cradle") ? 0.3 : 0.8;
                server.runCommand("setblock " + x + " " + GROUND_Y + " 0 voidheart:" + block.getKey());
                server.runCommand("item replace entity @a weapon.mainhand with " + block.getValue());
                GameTestKit.aimFrom(context, server, x + 0.5, GROUND_Y + 1, -1.5, x + 0.5, GROUND_Y + aimHeight, 0.5, 20);
                if (!block.getKey().equals("blessed_cradle"))
                    context.getInput().pressKey(options -> options.keyUse);
                context.waitTicks(5);
                if (block.getKey().equals("rune_pedestal"))
                {
                    var at = new BlockPos(x, GROUND_Y, 0);
                    server.runOnServer(minecraft -> ((RunePedestalTile) minecraft.overworld().getBlockEntity(at)).hold(new ItemStack(Items.IRON_PICKAXE)));
                }
                if (block.getKey().equals("blessed_cradle"))
                {
                    var at = new BlockPos(x, GROUND_Y, 0);
                    server.runOnServer(minecraft -> ((BlessedCradleTile) minecraft.overworld().getBlockEntity(at)).hold(new ItemStack(Items.NETHER_STAR)));
                }
                server.runCommand("item replace entity @a weapon.mainhand with air");
                var provider = Identifier.fromNamespaceAndPath("voidheart", "held_items/" + block.getKey());
                context.waitFor(minecraft -> provider.equals(JadeSeen.heldItems), 400);
                context.waitTicks(2);
                context.takeScreenshot("held-items-jade-" + block.getKey());
                x += 4;
            }
        }
    }
}
