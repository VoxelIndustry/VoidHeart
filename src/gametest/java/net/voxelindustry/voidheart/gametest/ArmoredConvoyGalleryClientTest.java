package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.voxelindustry.voidheart.common.content.underway.convoy.ArmoredConvoy;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonBalance;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonContent;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonRise;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.ConvoyHaunt;
import net.voxelindustry.voidheart.common.world.underway.ConvoyHaunts;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNetwork;
import net.voxelindustry.voidheart.common.world.underway.UnderwayRuin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.gametest.ArmoredConvoyClientTest.convoy;
import static net.voxelindustry.voidheart.gametest.ArmoredConvoyClientTest.pylon;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A survival player runs a hub's gallery from its platform to the atelier's door with Contravoid Pylons, the way a player would: each set down within
 * reach ahead of the field they stand in, waited on until it is up, then walked to the far edge of. The convoy forms ahead of them and hunts, is walled
 * out and broken apart as the fields push down the gallery, and never reaches them, nor does its darkness, all the way to the door.
 */
public class ArmoredConvoyGalleryClientTest implements FabricClientGameTest
{
    private static final int SEARCH = 4;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SECOND = 20;
    private static final int HEALTH = 200;
    /** How far inside a field's edge the player stops, and how far past it they can set the next pylon. */
    private static final double INSIDE = 1, REACH = 3;
    private static final double FIRST = 5;
    /** How far down the gallery the player looks as they walk. */
    private static final double LOOK = 6;

    /** What the run saw of the convoy and its player between steps. */
    private static final class Watch
    {
        boolean hunted, banished, darkened;
        float lowest = Float.MAX_VALUE;

        boolean record(MinecraftServer minecraft)
        {
            var convoy = convoy(minecraft);
            hunted |= convoy != null && convoy.stage() == ArmoredConvoy.Stage.HUNTING;
            banished |= convoy != null && convoy.stage() == ArmoredConvoy.Stage.COMING_APART;
            var player = player(minecraft);
            darkened |= player.hasEffect(MobEffects.DARKNESS);
            lowest = Math.min(lowest, player.getHealth());
            return true;
        }
    }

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
                hideGui(context, false);

                var haunt = server.computeOnServer(minecraft -> findGallery(VoidDaedalus.level(minecraft).getSeed()));
                System.out.println("[ConvoyGallery] " + haunt.id() + ", " + String.format(Locale.ROOT, "%.1f", haunt.length()) + " blocks from platform to door");
                load(server, haunt);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                waitWritten(context, server, haunt);

                run(context, server, haunt);

                server.runCommand("effect clear @a");
                server.runOnServer(minecraft -> player(minecraft).getAttribute(Attributes.MAX_HEALTH).setBaseValue(20));
                server.runCommand("gamemode creative @a");
                server.runCommand("execute in voidheart:daedalus run forceload remove all");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        var watch = new Watch();
        var pylons = new ArrayList<BlockPos>();
        double end = haunt.length() - 1;
        server.runCommand("gamemode survival @a");
        walkTo(context, server, haunt, 1, watch);
        server.runOnServer(minecraft ->
        {
            player(minecraft).getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
            heal(minecraft);
        });
        waitFor(context, server, 40, "The player on the platform never counted as inside the gallery's haunt",
                minecraft -> ArmoredConvoyClientTest.haunting(minecraft, haunt) != null);

        double at = FIRST;
        setPylon(context, server, haunt, at, pylons, watch);
        server.runCommand("execute as @a run voidheart underway convoy clock 59");
        waitFor(context, server, ConvoyBalance.DARKENING + ConvoyBalance.ASSEMBLING + 3 * SECOND, "The convoy never formed down the gallery",
                minecraft -> watch.record(minecraft) && convoy(minecraft) != null && convoy(minecraft).stage() == ArmoredConvoy.Stage.HUNTING);
        server.runOnServer(minecraft -> watch.lowest = player(minecraft).getHealth());

        boolean shot = false;
        while (true)
        {
            double stand = Math.min(at + PylonBalance.RADIUS - INSIDE, end);
            walkTo(context, server, haunt, stand, watch);
            if (!shot && watch.hunted)
            {
                context.waitTicks(2 * SECOND);
                context.takeScreenshot("convoy-gallery-walled");
                double nearest = server.computeOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    var convoy = convoy(minecraft);
                    double least = Double.MAX_VALUE;
                    for (double[] segment : convoy == null ? new double[0][] : convoy.segments())
                        least = Math.min(least, Math.hypot(segment[0] - player.getX(), segment[1] - player.getZ()));
                    return least;
                });
                System.out.println("[ConvoyGallery] walled, its nearest segment " + String.format(Locale.ROOT, "%.1f", nearest) + " blocks from the player");
                shot = true;
            }
            if (stand >= end)
                break;
            at = Math.min(stand + REACH, end - 1);
            setPylon(context, server, haunt, at, pylons, watch);
        }
        context.waitTicks(SECOND);
        context.takeScreenshot("convoy-gallery-door");

        double reached = server.computeOnServer(minecraft -> haunt.along(player(minecraft).getX(), player(minecraft).getZ()));
        System.out.println("[ConvoyGallery] " + pylons.size() + " pylons to the door, lowest health " + watch.lowest + " of " + HEALTH
                + (watch.banished ? ", the convoy broken apart on the way" : ", the convoy never broken apart"));
        expect(reached >= end - 1, "The run stopped " + reached + " blocks down a " + haunt.length() + " block gallery");
        expect(watch.hunted, "The convoy never hunted the player in the gallery");
        expect(watch.lowest >= HEALTH, "The convoy reached the player, who fell to " + watch.lowest);
        expect(!watch.darkened, "Its darkness lay on the player inside the fields");
        expect(watch.banished, "No field rising down the gallery broke the convoy apart");
    }

    /** Sets a pylon on the gallery's floor with a well in the wall beside it, and waits until its field is up. */
    private static void setPylon(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt, double along, List<BlockPos> pylons, Watch watch)
    {
        var pos = ArmoredConvoyClientTest.floorAt(haunt, along);
        int[] step = haunt.heading(along);
        var side = step[0] != 0 ? Direction.SOUTH : Direction.EAST;
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            level.setBlockAndUpdate(pos.relative(side, 4), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            level.setBlockAndUpdate(pos, PylonContent.CONTRAVOID_PYLON.defaultBlockState());
        });
        pylons.add(pos);
        waitFor(context, server, PylonBalance.DEPLOY + 2 * SECOND, "The pylon " + pylons.size() + " down the gallery never deployed",
                minecraft -> watch.record(minecraft) && pylon(minecraft, pos).rise().stage() == PylonRise.Stage.UP);
    }

    /** Walks the player down the gallery's middle a block a tick, as a sprint nearly is, looking on toward the door. */
    private static void walkTo(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt, double to, Watch watch)
    {
        double from = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            return player.level() == VoidDaedalus.level(minecraft) && haunt.holds(player.getX(), player.getY(), player.getZ())
                    ? haunt.along(player.getX(), player.getZ()) : to;
        });
        for (double along = from; ; along = Math.min(to, along + 1))
        {
            double[] at = haunt.point(along);
            double[] ahead = haunt.point(Math.min(along + LOOK, haunt.length()));
            server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(at[0], haunt.feetY(), at[1], ahead[0], haunt.feetY() + 1.6, ahead[1]));
            context.waitTicks(1);
            server.runOnServer(watch::record);
            if (along >= to)
                return;
        }
    }

    /** A built atelier whose hub and district are both dry, near the middle of the world. */
    private static ConvoyHaunt findGallery(long seed)
    {
        for (int radius = 0; radius < SEARCH; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    var site = AtelierSite.ofRegion(seed, x, z);
                    if (!Ateliers.isBuilt(site) || UnderwayNetwork.regionRuin(seed, site.hub()) != UnderwayRuin.DRY
                            || UnderwayNetwork.regionRuin(seed, site.district()) != UnderwayRuin.DRY)
                        continue;
                    var haunt = ConvoyHaunts.gallery(seed, site.hub());
                    if (haunt != null)
                        return haunt;
                }
            }
        }
        throw new AssertionError("No dry hub with a built atelier within " + SEARCH + " regions");
    }

    private static void load(TestServerContext server, ConvoyHaunt haunt)
    {
        for (double along = -8; along <= haunt.length() + 8; along += 16)
        {
            double[] at = haunt.point(along);
            server.runCommand(String.format(Locale.ROOT, "execute in voidheart:daedalus run forceload add %d %d %d %d",
                    (int) at[0] - 16, (int) at[1] - 16, (int) at[0] + 16, (int) at[1] + 16));
        }
        double[] start = haunt.point(1);
        server.runCommand("execute in voidheart:daedalus run tp @a " + String.format(Locale.ROOT, "%.3f %d %.3f", start[0], haunt.feetY(), start[1]));
    }

    private static void waitWritten(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The gallery was never written", minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (double along : new double[] { 1, haunt.length() / 2, haunt.length() - 1 })
            {
                double[] at = haunt.point(along);
                var pos = BlockPos.containing(at[0], haunt.feetY() + 1, at[1]);
                if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir() || level.getBlockState(pos.below(2)).isAir())
                    return false;
            }
            return true;
        });
    }
}
