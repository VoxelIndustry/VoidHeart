package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.abomination.organ.OrganVoices;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganBlock;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.organ.FontBlood;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganFontBlock;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganLayout;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganPipeBlock;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * How the organ looks at work: the ghosts a sneaking use shows of the pipes and font a bare console lacks, the flesh the fleshier ranks spill over those before them at one, two and three ranks; a Medium body rising raw out of a
 * font of Quickened Blood and taking its skin over the last bars; the breath and glint at the sounding pipes' mouths and the font's shiver on a pedal
 * note; and the body drawn into the console's jar as a streak at the close.
 */
public class AbominationOrganLooksClientTest implements FabricClientGameTest
{
    // The player faces north, so the console stands three blocks north facing south, its pipes behind it and its font two blocks out
    private static final BlockPos CONSOLE = new BlockPos(0, FLAT_FEET, -3);
    private static final BlockPos FONT    = CONSOLE.south(OrganLayout.FONT_OUT);
    private static final int      BAR     = OrganHymn.BEAT * OrganHymn.BAR;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                run(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(ClientGameTestContext context, TestServerContext server)
    {
        freezeTime(server, "noon");
        server.runCommand("gamerule spawn_mobs false");
        server.runCommand("gamemode creative @a");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, true);
        server.runOnServer(minecraft ->
        {
            var knowledge = knowledge(minecraft);
            for (var research : List.of("maker_of_life", "sinew_and_joint", "second_rank", "third_rank", "quickened_blood"))
                knowledge.grant(id(research));
        });

        preview(context, server);
        creep(context, server);
        knitting(context, server);
    }

    /**
     * Sneaking with an empty hand on a bare console shows ghosts of the pipes and font a small frame needs, then a medium's and a large's, red where a
     * stone or a pipe of too low a grade stands in the way, and a fourth use goes round to a small frame's.
     */
    private static void preview(ClientGameTestContext context, TestServerContext server)
    {
        var stone = OrganLayout.rank(CONSOLE, Direction.SOUTH, 1).getFirst();
        var plain = OrganLayout.rank(CONSOLE, Direction.SOUTH, 2).getFirst();
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(CONSOLE, AbominationContent.AMALGAMATION_ORGAN.defaultBlockState().setValue(AmalgamationOrganBlock.FACING, Direction.SOUTH));
            level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(plain, AbominationContent.ORGAN_PIPE.defaultBlockState().setValue(OrganPipeBlock.AXIS, Direction.Axis.X));
        });
        aimFrom(context, server, -4.2, FLAT_FEET + 1.2, 2.8, 0.5, FLAT_FEET + 1.5, CONSOLE.getZ() - 1.5, 10);
        for (int use = 1; use <= OrganLayout.MAX_RANKS + 1; use++)
        {
            server.runOnServer(AbominationOrganLooksClientTest::sneakUse);
            int shown = (use - 1) % OrganLayout.MAX_RANKS + 1;
            waitForClient(context, 40, "Expected the console to show the ranks a frame of " + shown + " needs",
                    minecraft -> clientOrgan(minecraft).previewRanks() == shown);
            if (use <= OrganLayout.MAX_RANKS)
            {
                context.waitTicks(2);
                context.takeScreenshot("organ-preview-" + shown);
            }
        }
        server.runOnServer(minecraft ->
        {
            for (var place : List.of(CONSOLE, stone, plain))
                minecraft.overworld().setBlockAndUpdate(place, Blocks.AIR.defaultBlockState());
        });
    }

    private static void sneakUse(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player, minecraft.overworld(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(CONSOLE), Direction.SOUTH, CONSOLE, false));
        player.setShiftKeyDown(false);
    }

    /** The flesh spills farther over the ranks before it and the console the more ranks stand, and never over the rank it comes from. */
    private static void creep(ClientGameTestContext context, TestServerContext server)
    {
        for (int ranks = 1; ranks <= OrganLayout.MAX_RANKS; ranks++)
        {
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 0");
            context.waitTicks(2);
            server.runCommand("execute as @a at @a run voidheart abomination organ " + ranks);
            int standing = ranks;
            waitFor(context, server, 40, "Expected the creep laid for " + ranks + " ranks", minecraft ->
            {
                if (creepAt(minecraft, CONSOLE) != OrganLayout.creep(0, standing))
                    return false;
                for (int rank = 1; rank <= standing; rank++)
                    for (var place : OrganLayout.rank(CONSOLE, net.minecraft.core.Direction.SOUTH, rank))
                        if (creepAt(minecraft, place) != OrganLayout.creep(rank, standing))
                            return false;
                return true;
            });
            aimFrom(context, server, -3.2, FLAT_FEET + 0.6, 1.8, 0.5, FLAT_FEET + 1.4, CONSOLE.getZ() - 1.5, 10);
            context.takeScreenshot("organ-creep-" + ranks);
        }
        aimFrom(context, server, 4.6, FLAT_FEET + 0.2, -4.5, 0.5, FLAT_FEET + 1.6, CONSOLE.getZ() - 2, 5);
        context.takeScreenshot("organ-creep-3-side");
    }

    /** A Medium flesh body knit from a font of Quickened Blood, looked at as it rises, as the pipes breathe, and as it is drawn into the jar. */
    private static void knitting(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(FONT, OrganFontBlock.holding(level.getBlockState(FONT), FontBlood.QUICKENED, AbominationBalance.FONT_DRAUGHTS));
            var organ = organ(minecraft);
            organ.survey();
            organ.setItem(AmalgamationOrganTile.FRAME, new ItemStack(AbominationContent.frameItem(FrameSize.MEDIUM, FrameForm.FLESH)));
            organ.setItem(AmalgamationOrganTile.REAGENT, new ItemStack(AbominationContent.HOLLOW_FEMUR));
            organ.setItem(AmalgamationOrganTile.JAR, new ItemStack(AbominationContent.GLASS_JAR));
            var player = player(minecraft);
            expect(organ.refusalsFor(player) == 0, "Expected the Medium making playable, refusals " + organ.refusalsFor(player));
            organ.press(player, AmalgamationOrganTile.BUTTON_PLAY);
            expect(organ.isPlaying(), "Expected the Medium making to play");
            organ.receive(EssenceRegistry.SUFFERING, 100_000);
        });
        waitForClient(context, 40, "Expected the client to see the hymn start", minecraft -> clientOrgan(minecraft).making() != null);

        // From beside the font, then from where its maker would stand
        for (int percent : new int[] { 15, 50, 90, 95, 98 })
        {
            skip(context, server, percent);
            aimFrom(context, server, 2.2, FLAT_FEET - 0.3, 0.6, 0.5, FLAT_FEET + 1.0, FONT.getZ() + 0.5, 4);
            context.takeScreenshot("organ-knit-" + percent);
        }
        skip(context, server, 60);
        aimFrom(context, server, 0.5, FLAT_FEET - 0.2, CONSOLE.getZ() + 1.4, 0.5, FLAT_FEET + 0.9, FONT.getZ() + 0.5, 4);
        context.takeScreenshot("organ-knit-60-maker");

        // The pipes breathing on a pedal beat and on a melody beat, and the font shivering under the pedal
        aimFrom(context, server, 3.4, FLAT_FEET + 0.1, 1.6, 0.5, FLAT_FEET + 1.4, CONSOLE.getZ() - 2, 2);
        afterNote(context, server, OrganHymn.Voice.PEDAL, 3);
        context.takeScreenshot("organ-breath-pedal");
        afterNote(context, server, OrganHymn.Voice.FLUTE, 3);
        context.takeScreenshot("organ-breath-melody");
        waitForClient(context, 20, "Expected this client to sound the organ's pipes", minecraft -> OrganVoices.sounding(CONSOLE));
        aimFrom(context, server, 0.5, FLAT_FEET + 0.1, 0.4, 0.5, FLAT_FEET + 0.85, FONT.getZ() + 0.5, 2);
        afterNote(context, server, OrganHymn.Voice.PEDAL, 4);
        context.takeScreenshot("organ-font-shiver");

        // The close, from the side so both the font and the console show
        skip(context, server, 99);
        aimFrom(context, server, 3.6, FLAT_FEET + 0.2, -2.0, 0.5, FLAT_FEET + 0.9, -2.0, 1);
        waitForClient(context, 200, "Expected the client to see the hymn close", minecraft -> clientOrgan(minecraft).closing() != null);
        for (int frame = 0; frame < 8; frame++)
        {
            long since = context.computeOnClient(minecraft -> minecraft.level.getGameTime() - clientOrgan(minecraft).closedAt());
            System.out.println("[organ looks] close frame " + frame + " at " + since + " ticks");
            context.takeScreenshot("organ-close-" + frame);
            context.waitTicks(2);
        }
        server.runOnServer(minecraft -> expect(GlassJarItem.jarred(organ(minecraft).getItem(AmalgamationOrganTile.JAR)) != null,
                "Expected the Medium body in the jar after the close"));
        server.runCommand("execute as @a run voidheart abomination release medium");
        lesson(context, server);
    }

    /** The Shoulder Eye's lesson knits no body, so the maker's own blood stands bare in the font and shivers under each pedal note. */
    private static void lesson(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, 0.5, FLAT_FEET + 0.85, FONT.getZ() + 0.5, 4);
        server.runOnServer(minecraft ->
        {
            knowledge(minecraft).grant(id("shoulder_eye"));
            var level = minecraft.overworld();
            level.setBlockAndUpdate(FONT, OrganFontBlock.holding(level.getBlockState(FONT), FontBlood.EMPTY, 0));
            var organ = organ(minecraft);
            organ.survey();
            organ.setItem(AmalgamationOrganTile.REAGENT, new ItemStack(net.minecraft.world.item.Items.SPIDER_EYE));
            organ.setItem(AmalgamationOrganTile.REAGENT + 1, new ItemStack(net.minecraft.world.item.Items.ENDER_EYE));
            organ.setItem(AmalgamationOrganTile.REAGENT + 2, new ItemStack(net.voxelindustry.voidheart.common.setup.VoidHeartItems.VOID_PEARL));
            var player = player(minecraft);
            expect(organ.refusalsFor(player) == 0, "Expected the lesson playable, refusals " + organ.refusalsFor(player));
            organ.press(player, AmalgamationOrganTile.BUTTON_PLAY);
            expect(organ.isPlaying(), "Expected the lesson to play");
            organ.receive(EssenceRegistry.SUFFERING, 100_000);
        });
        onBeat(context, server, 2);
        context.takeScreenshot("organ-lesson-shiver-early");
        onBeat(context, server, 7);
        context.takeScreenshot("organ-lesson-shiver-mid");
        onBeat(context, server, 10);
        context.takeScreenshot("organ-lesson-shiver-late");
        server.runCommand("execute as @a at @a run voidheart abomination finish");
    }

    private static void skip(ClientGameTestContext context, TestServerContext server, int percent)
    {
        server.runOnServer(minecraft -> expect(organ(minecraft).skipTo(percent / 100F), "Expected the hymn to skip to " + percent + "%"));
        int tick = server.computeOnServer(minecraft -> organ(minecraft).tick());
        waitForClient(context, 40, "Expected the client to see the hymn at " + percent + "%", minecraft -> clientOrgan(minecraft).tick() >= tick);
    }

    /** Waits until the hymn stands this many ticks into a bar. */
    private static void onBeat(ClientGameTestContext context, TestServerContext server, int intoBar)
    {
        waitFor(context, server, BAR * 2, "Expected the hymn " + intoBar + " ticks into a bar", minecraft ->
        {
            var organ = organ(minecraft);
            return !organ.isHolding() && organ.tick() % BAR == intoBar;
        });
    }

    /** Waits until the hymn struck a note of this voice this many ticks ago, a melody note with no pedal note under it. */
    private static void afterNote(ClientGameTestContext context, TestServerContext server, OrganHymn.Voice voice, int ago)
    {
        waitFor(context, server, BAR * 4, "Expected the hymn to strike a " + voice + " note", minecraft ->
        {
            var organ = organ(minecraft);
            if (organ.isHolding())
                return false;
            var struck = organ.notesAt(organ.tick() - ago);
            return struck.stream().anyMatch(note -> note.voice() == voice)
                    && (voice == OrganHymn.Voice.PEDAL || struck.stream().noneMatch(note -> note.voice() == OrganHymn.Voice.PEDAL));
        });
    }

    private static int creepAt(MinecraftServer minecraft, BlockPos pos)
    {
        var state = minecraft.overworld().getBlockState(pos);
        return state.hasProperty(OrganPipeBlock.CREEP) ? state.getValue(OrganPipeBlock.CREEP) : -1;
    }

    private static AmalgamationOrganTile organ(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(CONSOLE) instanceof AmalgamationOrganTile organ)
            return organ;
        throw new AssertionError("Expected an organ at " + CONSOLE);
    }

    private static AmalgamationOrganTile clientOrgan(Minecraft minecraft)
    {
        if (minecraft.level != null && minecraft.level.getBlockEntity(CONSOLE) instanceof AmalgamationOrganTile organ)
            return organ;
        throw new AssertionError("Expected the client to see an organ at " + CONSOLE);
    }
}
