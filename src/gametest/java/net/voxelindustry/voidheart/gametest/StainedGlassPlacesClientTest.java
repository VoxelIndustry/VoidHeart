package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.mausoleum.Mausoleums;
import net.voxelindustry.voidheart.common.content.stainedglass.HungGlass;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassContent;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassTile;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.mausoleum.MausoleumAddress;
import net.voxelindustry.voidheart.common.world.mausoleum.MausoleumPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Visits the windows found in the world, in a mausoleum's hall, by two of the Shores' thrones and in an atelier's vault, checking each stands whole. */
public class StainedGlassPlacesClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS = 40;
    private static final int THRONES = 2;
    private static final Direction[] COMPASS = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, true);
            try
            {
                mausoleum(context, world);
                thrones(context, world);
                atelier(context, world);
            } finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void mausoleum(ClientGameTestContext context, TestSingleplayerContext world)
    {
        var server = world.getServer();
        server.runCommand("execute as @a run voidheart mausoleum enter");
        settle(context, world);
        var origin = server.computeOnServer(minecraft -> MausoleumAddress.origin(Mausoleums.indexAt(player(minecraft).blockPosition())));
        var in = "execute as @a at @a run tp @s ";
        server.runCommand(in + aimedPose(origin.getX() + 30, origin.getY() + 8, origin.getZ() + 84, origin.getX() + 6, origin.getY() + 12, origin.getZ() + 94));
        settle(context, world);
        shot(context, "mausoleum-hall");
        server.runCommand(in + aimedPose(origin.getX() + 12, origin.getY() + 10, origin.getZ() + 92, origin.getX() + 6.5, origin.getY() + 13.5, origin.getZ() + 94));
        context.waitTicks(5);
        shot(context, "mausoleum");
        server.runOnServer(minecraft ->
        {
            for (var window : MausoleumPlan.WINDOWS)
                expectWhole(player(minecraft).level(), new HungGlass(window.glass(), origin.getX() + window.x(), origin.getY() + window.y(), origin.getZ() + window.z(), window.facing()));
        });
    }

    private static void thrones(ClientGameTestContext context, TestSingleplayerContext world)
    {
        var server = world.getServer();
        var plan = ShoresPlan.of(server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed()));
        int visited = 0;
        for (int dominion = 0; dominion < VoidShores.DOMINIONS && visited < THRONES; dominion++)
        {
            if (plan.pilgrim(dominion) == ShoresPilgrim.SEALED)
                continue;
            visited++;
            var citadel = plan.citadel(dominion);
            var throne = citadel.stations().getFirst();
            int[] hall = citadel.hall();
            server.runCommand("execute as @a run voidheart shores pilgrim " + dominion);
            settle(context, world);
            server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a "
                              + aimedPose(throne[0] + 0.5, hall[1] + 5, throne[2] + 12, throne[0] + 0.5, hall[1] + 9, throne[2] - 6));
            settle(context, world);
            shot(context, "throne-" + visited);
            server.runOnServer(minecraft -> citadel.windows().forEach(window -> expectWhole(VoidShores.level(minecraft), window)));
        }
    }

    private static void atelier(ClientGameTestContext context, TestSingleplayerContext world)
    {
        var server = world.getServer();
        server.runCommand("execute as @a run voidheart atelier enter");
        settle(context, world);
        var site = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            return Ateliers.at(VoidDaedalus.level(minecraft).getSeed(), DistrictPos.at(player.getBlockX(), player.getBlockZ()));
        });
        server.runCommand("execute as @a at @a run voidheart atelier lights on");
        int x = AtelierPlan.REWARD_X, y = UnderwayLevels.MIN_Y + AtelierPlan.REWARD_Y;
        for (int back : new int[] { 23, 9 })
        {
            server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(site.worldX(x, back) + 0.5, y + (back > 12 ? 1 : 3), site.worldZ(x, back) + 0.5,
                    site.worldX(x, 3) + 0.5, y + 5, site.worldZ(x, 3) + 0.5));
            settle(context, world);
            shot(context, "atelier-" + back);
        }
        server.runOnServer(minecraft ->
        {
            var window = AtelierPlan.WINDOW_GLASS;
            expectWhole(VoidDaedalus.level(minecraft), new HungGlass(window.glass(), site.worldX(window.x(), window.z()), UnderwayLevels.MIN_Y + window.y(),
                    site.worldZ(window.x(), window.z()), site.toWorld(window.facing())));
        });
    }

    private static void expectWhole(ServerLevel level, HungGlass window)
    {
        window.forEach((x, y, z, tile) ->
        {
            var pos = new BlockPos(x, y, z);
            expect(level.getBlockState(pos) == StainedGlassContent.window(window.glass()).state(COMPASS[window.facing()], tile),
                    window + " has " + level.getBlockState(pos) + " for its tile " + tile);
            expect((level.getBlockEntity(pos) instanceof StainedGlassTile) == (tile == 0), "Only the first tile of " + window + " should have a block entity");
        });
    }

    private static void settle(ClientGameTestContext context, TestSingleplayerContext world)
    {
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("stained-glass-place-" + name).withSize(1280, 720));
    }
}
