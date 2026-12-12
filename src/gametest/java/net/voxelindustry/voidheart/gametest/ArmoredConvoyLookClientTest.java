package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.voxelindustry.voidheart.client.underway.ConvoyClient;
import net.voxelindustry.voidheart.common.content.underway.convoy.ArmoredConvoy;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyHauntings;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonBalance;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonContent;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonRise;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.ConvoyHaunt;

import java.util.Locale;

import static net.voxelindustry.voidheart.gametest.ArmoredConvoyClientTest.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Captures the Armored Convoy's and the Contravoid Pylon's looks at the moments their briefs name, the game frozen and stepped to each: the convoy's
 * pieces tearing out of the walls and flying home, its legs unfolding, its body whole from the flank and the front, its darkness closing round the
 * player with only its headlamp showing and the lamps put out, and it coming apart; the pylon folded, planting its legs, raising its crystal and up,
 * and its field's clearing in the dark seen from inside it. Night vision and no fog for the body, neither for the dark.
 */
public class ArmoredConvoyLookClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SECOND = 20;
    private static final int[] ASSEMBLY_MOMENTS = { 20, 55, 95, 135, 150 };
    private static final int[] DEPLOY_MOMENTS = { 0, 30, 60, 120 };

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                server.runCommand("difficulty normal");
                server.runCommand("gamerule advance_time false");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                var haunt = server.computeOnServer(minecraft -> findHaunt(VoidDaedalus.level(minecraft).getSeed()));
                load(context, server, haunt);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                waitWritten(context, server, haunt);

                server.runCommand("gamemode survival @a");
                server.runOnServer(minecraft ->
                {
                    player(minecraft).getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
                    heal(minecraft);
                });
                server.runCommand("effect give @a minecraft:resistance infinite 255 true");
                standAt(server, haunt, 4, haunt.length() - 1);
                context.waitTicks(5);
                waitFor(context, server, 40, "The player never counted as inside the haunt", minecraft -> haunting(minecraft, haunt) != null);
                hideGui(context, true);
                context.takeScreenshot("convoy-look-tunnel-lit");

                assembles(context, server, haunt);
                whole(context, server, haunt);
                darkness(context, server, haunt);
                comesApart(context, server, haunt);
                pylon(context, server, haunt);

                hideGui(context, false);
                server.runCommand("tick unfreeze");
                server.runCommand("effect clear @a");
                server.runOnServer(minecraft -> player(minecraft).getAttribute(Attributes.MAX_HEALTH).setBaseValue(20));
                server.runCommand("gamemode creative @a");
                server.runCommand("execute in voidheart:daedalus run forceload remove all");
            }
            finally
            {
                restoreClient(context, server, saved);
                ConvoyClient.showFog(true);
            }
        }
    }

    /** Its pieces tear out of the walls and fly home, the head first; its legs unfold last. */
    private static void assembles(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        server.runCommand("execute as @a run voidheart underway convoy summon");
        waitFor(context, server, 5 * SECOND, "The convoy never began to assemble", minecraft -> convoy(minecraft) != null);
        server.runCommand("tick freeze");
        lookWithoutDark(context, server);
        flank(context, server, haunt);
        int at = server.computeOnServer(minecraft -> (int) convoy(minecraft).stageAge());
        for (int moment : ASSEMBLY_MOMENTS)
        {
            if (moment > at)
                at = stepTo(context, server, at, moment);
            // Stepping runs the haunt, which lays its darkness on again
            server.runCommand("effect clear @a minecraft:darkness");
            context.waitTicks(3);
            context.takeScreenshot("convoy-look-assembling-" + moment);
        }
        stepTo(context, server, at, ConvoyBalance.ASSEMBLING + 2);
        waitFor(context, server, SECOND, "The convoy never stood whole", minecraft -> convoy(minecraft).stage() == ArmoredConvoy.Stage.HUNTING);
    }

    /** Whole, from its flank, before its head and close on a car. */
    private static void whole(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        flank(context, server, haunt);
        context.takeScreenshot("convoy-look-flank");
        double[][] segments = server.computeOnServer(minecraft -> convoy(minecraft).segments());
        double headAlong = haunt.along(segments[0][0], segments[0][1]);
        double ahead = Math.signum(headAlong - haunt.along(segments[1][0], segments[1][1]));
        look(context, server, haunt, headAlong + ahead * 7, 1.2, 2.6, segments[0], 2.2);
        context.takeScreenshot("convoy-look-head");
        look(context, server, haunt, haunt.along(segments[2][0], segments[2][1]) + ahead * 2, 3.5, 1.2, segments[2], 1.2);
        context.takeScreenshot("convoy-look-legs");

        // Let it walk a moment toward the player, then from the flank again for its stride
        standAt(server, haunt, headAlong + ahead * 30, headAlong);
        server.runCommand("tick unfreeze");
        context.waitTicks(SECOND);
        server.runCommand("tick freeze");
        flank(context, server, haunt);
        context.takeScreenshot("convoy-look-walking");
    }

    /** With its darkness and no night vision, from where the player stands as it comes: the fog closed, the lamps out, its headlamp ahead. */
    private static void darkness(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        ConvoyClient.showFog(true);
        server.runCommand("effect clear @a minecraft:night_vision");
        double[][] segments = server.computeOnServer(minecraft -> convoy(minecraft).segments());
        double headAlong = haunt.along(segments[0][0], segments[0][1]);
        double ahead = Math.signum(headAlong - haunt.along(segments[1][0], segments[1][1]));
        standAt(server, haunt, headAlong + ahead * 34, headAlong);
        server.runCommand("tick unfreeze");
        waitFor(context, server, 8 * SECOND, "The convoy never came within 20 blocks", minecraft ->
        {
            var convoy = convoy(minecraft);
            return convoy.distanceTo(player(minecraft)) < 20;
        });
        server.runCommand("tick freeze");
        context.waitTicks(5);
        context.takeScreenshot("convoy-look-dark");
        int out = context.computeOnClient(minecraft -> ConvoyClient.lampsOut());
        long dark = context.computeOnClient(minecraft -> ConvoyClient.lampsOutAt().stream().filter(pos -> !lit(minecraft, pos)).count());
        System.out.println("[ConvoyLook] " + out + " lamps put out round the convoy, " + dark + " of them dark");
        expect(dark > 0, "No lamp near the convoy shows dark on the client");
    }

    /** It comes apart, its pieces sinking back into the walls; once it is gone the lamps come back one at a time. */
    private static void comesApart(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        server.runCommand("tick unfreeze");
        server.runCommand("execute as @a run voidheart underway convoy leave");
        waitFor(context, server, 2 * SECOND, "The convoy never came apart", minecraft -> convoy(minecraft) == null || convoy(minecraft).stage() == ArmoredConvoy.Stage.COMING_APART);
        server.runCommand("tick freeze");
        lookWithoutDark(context, server);
        flank(context, server, haunt);
        var out = context.computeOnClient(minecraft -> ConvoyClient.lampsOutAt());
        int at = server.computeOnServer(minecraft -> (int) convoy(minecraft).stageAge());
        stepTo(context, server, at, ConvoyBalance.COMING_APART * 3 / 4);
        server.runCommand("effect clear @a minecraft:darkness");
        context.waitTicks(3);
        context.takeScreenshot("convoy-look-coming-apart");
        server.runCommand("tick unfreeze");
        waitFor(context, server, ConvoyBalance.COMING_APART + SECOND, "The convoy never left", minecraft -> convoy(minecraft) == null);
        server.runCommand("effect clear @a minecraft:night_vision");
        ConvoyClient.showFog(true);
        standAt(server, haunt, 4, haunt.length() - 1);
        context.waitTicks(5 * SECOND);
        context.takeScreenshot("convoy-look-lamps-returning");
        var left = context.computeOnClient(minecraft -> ConvoyClient.lampsOutAt());
        var back = out.stream().filter(pos -> !left.contains(pos)).toList();
        long relit = context.computeOnClient(minecraft -> back.stream().filter(pos -> lit(minecraft, pos)).count());
        System.out.println("[ConvoyLook] " + left.size() + " of " + out.size() + " lamps still out 5 s after it left, " + relit + " of " + back.size() + " let go lit again");
        expect(!back.isEmpty(), "No lamp came back once the convoy left");
        expect(relit == back.size(), "Only " + relit + " of the " + back.size() + " lamps let go of show lit on the client");
    }

    private static boolean lit(Minecraft minecraft, BlockPos pos)
    {
        return minecraft.level.getBlockState(pos).getLightEmission() > 0;
    }

    /** Folded, its legs planting, its crystal rising and up; then its field in the convoy's darkness, from inside. */
    private static void pylon(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        var pos = floorAt(haunt, 10);
        server.runCommand("tick freeze");
        placePylon(server, pos, haunt);
        var side = sideOf(haunt);
        double[] along = haunt.point(10 + 2.2);
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(along[0] + side.getStepX() * 1.6, pos.getY() + 0.4, along[1] + side.getStepZ() * 1.6,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
        hover(server);
        context.waitTicks(10);
        int at = 0;
        for (int moment : DEPLOY_MOMENTS)
        {
            if (moment > at)
                at = stepTo(context, server, at, moment);
            context.waitTicks(5);
            context.takeScreenshot("convoy-look-pylon-" + moment);
        }
        server.runCommand("tick unfreeze");
        waitFor(context, server, PylonBalance.DEPLOY + SECOND, "The pylon never deployed", minecraft -> ArmoredConvoyClientTest.pylon(minecraft, pos).rise().stage() == PylonRise.Stage.UP);
        context.waitTicks(10);
        context.takeScreenshot("convoy-look-pylon-up");

        // The convoy forms away from the field and is walled out; from beside the pylon, the clearing and its edge in the dark
        standAt(server, haunt, 8, haunt.length() - 1);
        context.waitTicks(5);
        server.runCommand("execute as @a run voidheart underway convoy summon");
        waitFor(context, server, ConvoyBalance.DARKENING + ConvoyBalance.ASSEMBLING + 3 * SECOND, "The convoy never formed beside the field",
                minecraft -> convoy(minecraft) != null && convoy(minecraft).stage() == ArmoredConvoy.Stage.HUNTING);
        context.waitTicks(6 * SECOND);
        server.runCommand("tick freeze");
        context.waitTicks(10);
        context.takeScreenshot("convoy-look-field-edge");
        double[] back = haunt.point(10 + 5);
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(back[0], haunt.feetY(), back[1], pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5));
        context.waitTicks(10);
        context.takeScreenshot("convoy-look-field-motes");

        server.runCommand("tick unfreeze");
        server.runCommand("execute as @a run voidheart underway convoy leave");
        waitFor(context, server, ConvoyBalance.COMING_APART + 2 * SECOND, "The convoy never left", minecraft -> convoy(minecraft) == null);
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> ArmoredConvoyClientTest.foldByHand(minecraft, pos));
        waitFor(context, server, PylonBalance.FOLD + SECOND, "The pylon never folded", minecraft -> VoidDaedalus.level(minecraft).getBlockState(pos).isAir());

        server.runCommand("clear @a");
        server.runCommand("give @a " + PylonContent.CONTRAVOID_PYLON.builtInRegistryHolder().key().identifier());
        hideGui(context, false);
        context.waitTicks(10);
        context.takeScreenshot("convoy-look-pylon-item");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(5);
        context.takeScreenshot("convoy-look-pylon-item-held");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
    }

    /** Night vision and no fog, to see its body. */
    private static void lookWithoutDark(ClientGameTestContext context, TestServerContext server)
    {
        ConvoyClient.showFog(false);
        server.runCommand("effect clear @a minecraft:darkness");
        server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
    }

    /** From across the tunnel and above, ahead of its middle car, looking along its side. */
    private static void flank(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        double[][] segments = server.computeOnServer(minecraft -> convoy(minecraft).segments());
        double headAlong = haunt.along(segments[0][0], segments[0][1]);
        double ahead = Math.signum(headAlong - haunt.along(segments[1][0], segments[1][1]));
        look(context, server, haunt, headAlong + ahead * 9, 3.5, 5.5, segments[1], 1.5);
    }

    /** Stands the camera {@code along} the haunt, {@code across} it toward one wall and {@code up} over its floor, looking at a point. */
    private static void look(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt, double along, double across, double up, double[] at, double atUp)
    {
        var side = sideOf(haunt);
        double[] point = haunt.point(along);
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(point[0] + side.getStepX() * across, haunt.feetY() + up, point[1] + side.getStepZ() * across,
                at[0], haunt.feetY() + atUp, at[1]));
        hover(server);
        context.waitTicks(5);
    }

    /**
     * A camera that holds still in the air: a creative player flying, who counts as in the haunt for having worked it by command, so the convoy stays
     * while the game is stepped.
     */
    private static void hover(TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
    }

    private static void standAt(TestServerContext server, ConvoyHaunt haunt, double along, double facing)
    {
        server.runCommand("gamemode survival @a");
        double[] at = haunt.point(along);
        double[] to = haunt.point(facing);
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(at[0], haunt.feetY(), at[1], to[0], haunt.feetY() + 1.6, to[1]));
    }

    /** Steps the frozen game from one tick of a stage to another, and waits for this client's clock to catch up. */
    private static int stepTo(ClientGameTestContext context, TestServerContext server, int from, int to)
    {
        long target = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getGameTime()) + (to - from);
        server.runCommand("tick step " + (to - from));
        waitFor(context, server, 20 * SECOND, "The server never stepped to " + target, minecraft -> VoidDaedalus.level(minecraft).getGameTime() >= target);
        waitForClient(context, 20 * SECOND, "The client never caught up with " + target, minecraft -> minecraft.level.getGameTime() >= target);
        return to;
    }

    private static ConvoyHauntings.Haunting haunting(MinecraftServer minecraft, ConvoyHaunt haunt)
    {
        return ConvoyHauntings.running(VoidDaedalus.level(minecraft)).get(haunt.id());
    }
}
