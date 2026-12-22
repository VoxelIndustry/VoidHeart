package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.scene.Scene;
import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarLitany;
import net.voxelindustry.voidheart.common.content.rune.GravingTableBlock;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Rune Staff graved with the Klein Star's arrangement on the Graving Table: while its holder doesn't know the litany, the Foresight plays the plain
 * Contravoid Burst a staff casts and the card says the litany won't answer; once known, it plays the star and the card names the litany.
 */
public class GravingLitanyClientTest implements FabricClientGameTest
{
    private static final int      GROUND_Y   = -60;
    private static final BlockPos TABLE      = new BlockPos(0, GROUND_Y, 2);
    /** Long enough for the server's recheck of what its players know to reach the client. */
    private static final int      TOLD_TICKS = 60;
    /** Ticks into the film the rune's burst shows: its wake, then Still's gathering. */
    private static final int      FILM_BURST = 40;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            server.runCommand("tp @a 0.5 " + (GROUND_Y + 1) + " 0.5 0 30");
            server.runCommand("execute as @p run voidheart rune litany forget voidheart:klein_star");
            server.runOnServer(minecraft ->
            {
                minecraft.overworld().setBlockAndUpdate(TABLE, RuneContent.GRAVING_TABLE.defaultBlockState());
                table(minecraft).setOwner(player(minecraft).getUUID());
                var staff = new ItemStack(RuneContent.RUNE_STAFF);
                staff.set(VoidHeartDataComponents.RUNE, KleinStarLitany.ARRANGEMENT);
                table(minecraft).work().setItem(0, staff);
            });
            waitForClient(context, TOLD_TICKS, "The client should not know the litany", minecraft -> !Litanies.knows(minecraft.player, KleinStarLitany.ID));

            server.runOnServer(minecraft -> GravingTableBlock.open(player(minecraft), TABLE));
            waitForClient(context, 40, "The Graving Table's screen should open", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
            // Into the film as far as the burst: it wakes, gathers Still, then acts
            context.waitTicks(FILM_BURST);
            // Not known, the staff casts the plain Contravoid Burst, which the film plays, and the card says why the litany doesn't answer
            expect(context.computeOnClient(minecraft -> bolts(screen(minecraft).foreseen()) == 0), "An unknown litany should be foreseen as its plain burst");
            expect(foretold(context).stream().anyMatch(line -> line.contains("don't know")), "The card should say the litany isn't known, got " + foretold(context));
            context.takeScreenshot("graving-litany-unknown");
            expect("Rune Staff".equals(staffName(context)), "A staff of an unknown litany should keep its name, got " + staffName(context));

            server.runCommand("execute as @p run voidheart rune litany learn voidheart:klein_star");
            waitForClient(context, TOLD_TICKS, "The client should be told it knows the litany", minecraft -> Litanies.knows(minecraft.player, KleinStarLitany.ID));
            // The film starts over as the litany is known; into it as far as the star's burst
            context.waitTicks(FILM_BURST + 4);
            expect(context.computeOnClient(minecraft -> bolts(screen(minecraft).foreseen()) == 1), "A known Klein Star should be foreseen as its star");
            expect(foretold(context).stream().anyMatch(line -> line.contains("Klein Star")), "The card should name the litany, got " + foretold(context));
            context.takeScreenshot("graving-litany-known");
            expect("Klein Star".equals(staffName(context)), "A staff of a known litany should take its name, got " + staffName(context));
            var tooltip = context.computeOnClient(minecraft ->
            {
                var staff = new ItemStack(RuneContent.RUNE_STAFF);
                staff.set(VoidHeartDataComponents.RUNE, KleinStarLitany.ARRANGEMENT);
                return Screen.getTooltipFromItem(minecraft, staff).stream().map(Component::getString).toList();
            });
            expect(tooltip.stream().noneMatch(line -> line.startsWith("Litany:")), "The name says the litany, the tooltip shouldn't again, got " + tooltip);
            context.setScreen(() -> null);
        }
    }

    private static String staffName(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft ->
        {
            var staff = new ItemStack(RuneContent.RUNE_STAFF);
            staff.set(VoidHeartDataComponents.RUNE, KleinStarLitany.ARRANGEMENT);
            return staff.getHoverName().getString();
        });
    }

    private static GravingScreen screen(Minecraft minecraft)
    {
        return (GravingScreen) minecraft.gui.screen();
    }

    private static List<String> foretold(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> screen(minecraft).foretold().stream().map(Component::getString).toList());
    }

    private static long bolts(Scene scene)
    {
        return scene == null ? -1 : scene.cues().stream().filter(cue -> cue instanceof Scene.Spell spell && spell.shape() == Scene.Shape.BOLT).count();
    }

    private static GravingTableTile table(MinecraftServer minecraft)
    {
        return (GravingTableTile) minecraft.overworld().getBlockEntity(TABLE);
    }
}
