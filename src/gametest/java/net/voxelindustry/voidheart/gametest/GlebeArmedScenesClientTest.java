package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.ResearchScenes;
import net.voxelindustry.voidheart.client.scene.Scene;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStrikes;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What Thorns and Thistles teaches: Jade on an Armed strain's heads, the cells beside them, a great head and a thicket, then both its scenes and Walking
 * Garden's, each held to the game's reach and looked at step by step and as its strikes land.
 */
public class GlebeArmedScenesClientTest implements FabricClientGameTest
{
    private static final BlockPos PATCH   = new BlockPos(20, FLAT_FEET, 0);
    private static final BlockPos CLUMP   = new BlockPos(40, FLAT_FEET, 0);
    private static final BlockPos ROOTS   = new BlockPos(60, FLAT_FEET, 0);
    private static final BlockPos LECTERN = new BlockPos(0, FLAT_FEET, 3);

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
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                jade(context, server);
                lectern(context, server);
                scenes(context, server, "thorns_and_thistles", 2, "glebe-armed-scene");
                scenes(context, server, "walking_garden", 1, "glebe-pot-scene");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void jade(ClientGameTestContext context, TestServerContext server)
    {
        armed(context, server, PATCH, "carpet thorned");
        var head = head(server, PATCH);
        look(context, server, head, "ready");
        expect(!JadeSeen.cellData.getBooleanOr("leaves_head", true), "Jade was told a ripe head leaves striking to another");

        // A cell at rest beside it, then the head itself once spent, on its way again
        look(context, server, server.computeOnServer(minecraft ->
        {
            var glebe = GlebeState.get(minecraft.overworld()).glebe();
            return BlockPos.betweenClosedStream(head.offset(-1, 0, -1), head.offset(1, 0, 1)).map(BlockPos::immutable)
                    .filter(pos -> glebe.cell(pos.asLong()) != null && glebe.cell(pos.asLong()).stage() == Glebe.Stage.GROWN).findFirst().orElseThrow();
        }), "beside");
        expect(JadeSeen.cellData.getBooleanOr("leaves_head", false), "Jade wasn't told the cell leaves striking to the head beside it");

        // Its only head spent, a lone cell is raising one again
        server.runCommand("fill " + (PATCH.getX() - 12) + " " + FLAT_FEET + " -12 " + (PATCH.getX() + 12) + " " + FLAT_FEET + " 12 air");
        context.waitTicks(3);
        server.runCommand("fill " + (PATCH.getX() - 12) + " " + FLAT_GROUND + " -12 " + (PATCH.getX() + 12) + " " + FLAT_GROUND + " 12 stone_bricks");
        server.runCommand("setblock " + PATCH.getX() + " " + FLAT_GROUND + " " + PATCH.getZ() + " grass_block");
        armed(context, server, PATCH, "carpet thorned");
        server.runCommand("summon husk " + (PATCH.getX() + 1.5) + " " + FLAT_FEET + " 0.5 {NoAI:1b}");
        waitFor(context, server, 100, "The lone head should strike the husk beside it", minecraft ->
                GlebeState.get(minecraft.overworld()).glebe().cell(PATCH.asLong()).stage() == Glebe.Stage.GROWN);
        server.runCommand("kill @e[type=husk]");
        look(context, server, PATCH, "rising");
        expect(!JadeSeen.cellData.getBooleanOr("leaves_head", true), "Jade was told a lone spent head leaves striking to another");

        armed(context, server, CLUMP, "carpet thorned great");
        var great = head(server, CLUMP);
        expect(great.closerThan(CLUMP, 4) && server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(great).getValue(GlebeCellBlock.YIELD)) == GlebeCellBlock.GREAT,
                "no great head stands at " + CLUMP + ", the nearest is at " + great);
        look(context, server, great, "great");

        armed(context, server, ROOTS, "root thorned");
        var root = head(server, ROOTS);
        tpFlying(server, root.getX() - 5, FLAT_FEET + 4, root.getZ() - 5);
        server.runCommand("summon husk " + (root.getX() + 2.5) + " " + FLAT_FEET + " " + (root.getZ() + 0.5) + " {NoAI:1b}");
        waitFor(context, server, 100, "A thicket should rise over the root's head", minecraft ->
                minecraft.overworld().getBlockState(root.above()).is(GlebeContent.GLEBE_THICKET));
        // Jade names a creature behind any block its viewer can walk through, as the planter does a thicket
        server.runCommand("tp @e[type=husk] ~ ~ ~40");
        aimFrom(context, server, root.getX() - 2.5, FLAT_FEET, root.getZ() + 0.5, root.getX() + 0.5, FLAT_FEET + 0.6, root.getZ() + 0.5, 3);
        context.waitFor(minecraft -> root.above().equals(JadeSeen.shown), 60);
        context.waitTicks(2);
        context.takeScreenshot("glebe-armed-jade-thicket");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(root.above()).is(GlebeContent.GLEBE_THICKET)),
                "the thicket fell apart before Jade was looked at");
        server.runCommand("kill @e[type=husk]");
    }

    private static void armed(ClientGameTestContext context, TestServerContext server, BlockPos at, String strain)
    {
        tpFlying(server, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        context.waitTicks(10);
        server.runCommand("execute as @a at @s run voidheart glebe armed " + strain);
        context.waitTicks(5);
    }

    /** The head nearest a place. */
    private static BlockPos head(TestServerContext server, BlockPos near)
    {
        return server.computeOnServer(minecraft ->
        {
            var glebe = GlebeState.get(minecraft.overworld()).glebe();
            return glebe.plantings().stream().flatMap(planting -> Arrays.stream(glebe.heads(planting.id())).mapToObj(BlockPos::of))
                    .min(java.util.Comparator.comparingDouble(near::distSqr)).orElseThrow();
        });
    }

    private static void look(ClientGameTestContext context, TestServerContext server, BlockPos cell, String name)
    {
        JadeSeen.shown = null;
        JadeSeen.cellData = null;
        aimFrom(context, server, cell.getX() + 0.5, cell.getY() + 1, cell.getZ() + 1.3, cell.getX() + 0.5, cell.getY() + 0.1, cell.getZ() + 0.5, 10);
        context.waitFor(minecraft -> cell.equals(JadeSeen.shown) && JadeSeen.cellData != null && JadeSeen.cellData.contains("leaves_head"), 400);
        context.waitTicks(3);
        context.takeScreenshot("glebe-armed-jade-" + name);
    }

    /** Opens the research screen, at the size its scenes are looked at. */
    private static void lectern(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, 0.5, FLAT_FEET, 0.5);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.level().setBlockAndUpdate(LECTERN, Blocks.LECTERN.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
            useOn(player, LECTERN);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            useOn(player, LECTERN);
        });
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
        context.waitTicks(30);
        resize(context, 854, 480, 2);
    }

    private static void scenes(ClientGameTestContext context, TestServerContext server, String name, int count, String picture)
    {
        var research = id(name);
        var all = ResearchScenes.all(research);
        expect(all.size() == count, name + " has " + all.size() + " scenes");
        var language = Language.getInstance();
        for (var scene : all)
        {
            expect(language.has(scene.titleKey()), "A scene has no title, " + scene.titleKey());
            for (int step = 0; step < scene.steps().size(); step++)
                expect(language.has(scene.textKey(step)), "A step has no text, " + scene.textKey(step));
            var timeline = scene.timeline(key -> 0);
            for (int tick = 0; tick <= timeline.total() + 1; tick++)
                SceneFrame.of(scene, timeline, tick);
            for (var cue : scene.cues())
            {
                // A thicket strikes whoever touches it, so its root need not reach them
                if (!(cue instanceof Scene.Strike strike) || strike.strike().habit() == Allele.ROOT)
                    continue;
                var foe = AABB.ofSize(strike.feet().add(0, strike.height() / 2, 0), strike.width(), strike.height(), strike.width());
                expect(GlebeStrikes.reaches(strike.strike(), strike.head(), Vec3.atCenterOf(strike.head()), foe),
                        scene.id() + " shows a strike the game wouldn't make, from " + strike.head() + " at " + strike.feet());
            }
        }

        server.runOnServer(minecraft -> knowledge(minecraft).grant(research));
        context.waitTicks(10);
        for (int shown = 0; shown < all.size(); shown++)
        {
            var scene = all.get(shown);
            context.runOnClient(client -> screen(client).showScene(research));
            context.waitTicks(3);
            // The research's second scene opens from its tab
            if (shown > 0)
            {
                context.getInput().pressKey(InputConstants.KEY_TAB);
                context.waitTicks(3);
            }
            hover(context, new int[] { 2, 2 });
            for (int step = 0; step < scene.steps().size(); step++)
            {
                int held = step;
                context.runOnClient(client -> screen(client).holdScene(held));
                context.waitTicks(2);
                context.takeScreenshot(picture + shown + "-step" + step);
            }
            // Each strike as it lands and a little after, and a thicket grown and withering
            for (var cue : scene.cues())
            {
                if (cue instanceof Scene.Strike strike)
                    for (int after : new int[] { 1, strike.lands() + 2, strike.lands() + 6 })
                        moment(context, picture + shown, strike.at(), after, null);
                else if (cue instanceof Scene.Thicket thicket)
                    for (int after : new int[] { 3, 30, 112 })
                        moment(context, picture + shown, thicket.from(), after, "thicket");
            }
        }
    }

    private static void moment(ClientGameTestContext context, String scene, Scene.Moment from, int after, @Nullable String name)
    {
        context.runOnClient(client -> screen(client).holdScene(from.step(), from.offset() + after));
        context.waitTicks(2);
        context.takeScreenshot(scene + "-step" + from.step() + "-" + (name == null ? "strike" + from.offset() : name) + "-" + after);
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }
}
