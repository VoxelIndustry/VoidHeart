package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.EnumSet;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The rune groundwork in a real world: the review command teaches and takes back glyphs and litanies, and a rune on an item reaches the client intact.
 */
public class RuneClientTest implements FabricClientGameTest
{
    private static final Rune FIERY_TOUCH = new Rune(SlateSize.LESSER, List.of(
            new Placement(Glyph.FIERY, 0, 0, 0), new Placement(Glyph.TOUCH, 2, 0, 0), new Placement(Glyph.SEARING, 0, 1, 0)));

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.waitTicks(5);

            server.runCommand("execute as @p run voidheart rune learn fiery");
            server.runCommand("execute as @p run voidheart rune learn searing");
            server.runCommand("execute as @p run voidheart rune litany learn voidheart:klein_star");
            context.waitTicks(2);
            server.runOnServer(minecraft ->
            {
                var data = knowledge(minecraft);
                expect(data.getGlyphs().equals(EnumSet.of(Glyph.FIERY, Glyph.SEARING)), "The command should teach exactly the glyphs named, got " + data.getGlyphs());
                expect(data.knowsLitany(id("klein_star")), "The command should teach the litany");
            });

            server.runCommand("execute as @p run voidheart rune forget fiery");
            server.runCommand("execute as @p run voidheart rune learn all");
            server.runCommand("execute as @p run voidheart rune forget searing");
            context.waitTicks(2);
            server.runOnServer(minecraft ->
            {
                var glyphs = knowledge(minecraft).getGlyphs();
                expect(glyphs.size() == Glyph.values().length - 1 && !glyphs.contains(Glyph.SEARING), "learn all then forget one should leave every other glyph, got " + glyphs);
            });

            server.runOnServer(minecraft ->
            {
                var stack = new ItemStack(Items.STICK);
                stack.set(VoidHeartDataComponents.RUNE, FIERY_TOUCH);
                player(minecraft).getInventory().setItem(0, stack);
            });
            waitForClient(context, 40, "The rune on the held stick should reach the client unchanged",
                    minecraft -> FIERY_TOUCH.equals(minecraft.player.getInventory().getItem(0).get(VoidHeartDataComponents.RUNE)));
        }
    }
}
