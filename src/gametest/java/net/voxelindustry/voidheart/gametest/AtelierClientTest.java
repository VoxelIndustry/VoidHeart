package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.AtelierWriter;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusBiomeSource;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.AtelierGallery;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Generates a Kernacian Atelier and its gallery from the hub, checks the world holds the plan block for block, and looks round it.
 */
public class AtelierClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int MAX_MISMATCHES_SHOWN = 8;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            boolean hudWasHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
            if (!hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);

            server.runCommand("execute as @a run voidheart atelier enter");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            var site = server.computeOnServer(minecraft ->
            {
                var player = player(minecraft);
                expect(player.level().dimension() == VoidDaedalus.WORLD_KEY, "The command did not lead into the Daedalus' dimension");
                var found = Ateliers.at(VoidDaedalus.level(minecraft).getSeed(), DistrictPos.at(player.getBlockX(), player.getBlockZ()));
                expect(found != null, "The player did not arrive in an atelier's district");
                expect(player.getBlockY() == UnderwayLevels.MIN_Y + ENTRY_Y, "The player stands at " + player.getBlockY() + ", not in the forecourt");
                return found;
            });
            server.runOnServer(minecraft -> checkWorldMatchesPlan(minecraft, site));
            server.runOnServer(minecraft -> checkGallery(minecraft, site));
            server.runOnServer(minecraft -> checkNoHatch(minecraft, site));
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                expect(level.getBiome(world(site, CENTRE_X, GALLERY_FLOOR, CENTRE_Z)).is(DaedalusBiomeSource.ATELIER), "The hall is not in the atelier's biome");
                expect(level.getBiome(world(site, CENTRE_X, GALLERY_FLOOR, LENGTH + 4)).is(DaedalusBiomeSource.UNDERWAY), "The gallery outside took the atelier's biome");
            });

            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            shot(context, world, site, "forecourt-door", ENTRY_X, ENTRY_Y, ENTRY_Z + 1, CENTRE_X, DOOR_Y0 + 4, DOOR_Z);
            shot(context, world, site, "lock", LOCK_X - 2, ENTRY_Y, LOCK_Z + 3, LOCK_X, LOCK_Y, LOCK_Z);

            server.runCommand("execute as @a run voidheart atelier door");
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                for (int x = DOOR_X0; x <= DOOR_X1; x++)
                    for (int y = DOOR_Y0; y <= DOOR_Y1; y++)
                        expect(level.getBlockState(world(site, x, y, DOOR_Z)).isAir(), "The door still stands at " + x + " " + y + " of the plan");
            });
            shot(context, world, site, "hall-of-instruments", CENTRE_X, GALLERY_FLOOR + 1, 107, CENTRE_X, GALLERY_FLOOR + 4, 80);
            shot(context, world, site, "balcony-over-the-hall", CENTRE_X, GALLERY_FLOOR + 1, 85, MESS_X, MESS_Y, MESS_Z);
            shot(context, world, site, "balcony-round", CENTRE_X + 18, GALLERY_FLOOR + 1, CENTRE_Z + 19, CENTRE_X - 20, GALLERY_FLOOR + 3, CENTRE_Z - 10);
            shot(context, world, site, "star-floor", CENTRE_X, FOUNDRY_FLOOR + 1, CENTRE_Z + 20, CENTRE_X, FOUNDRY_FLOOR + 12, CENTRE_Z - 22);
            shot(context, world, site, "dome", CENTRE_X - 12, FOUNDRY_FLOOR + 1, CENTRE_Z + 12, CENTRE_X, CROWN_Y, CENTRE_Z);
            shot(context, world, site, "grand-stair", CENTRE_X, FOUNDRY_FLOOR + 1, 83, 44, GALLERY_FLOOR, 83);
            shot(context, world, site, "foundry", 13, FOUNDRY_FLOOR + 1, 84, 13, FOUNDRY_FLOOR + 10, 32);
            shot(context, world, site, "assembly-bay", 36, FOUNDRY_FLOOR + 1, 26, 6, FOUNDRY_FLOOR + 6, 6);
            shot(context, world, site, "vault", 48, FOUNDRY_FLOOR + 1, 22, 64, FOUNDRY_FLOOR + 6, 8);
            shot(context, world, site, "study", 48, OBSERVATORY_FLOOR + 1, 20, 64, OBSERVATORY_FLOOR + 3, 8);
            shot(context, world, site, "calculating-engine", 18, OBSERVATORY_FLOOR + 1, 102, 46, OBSERVATORY_FLOOR + 2, 96);
            shot(context, world, site, "drafting-hall", 108, GALLERY_FLOOR + 1, 25, 74, GALLERY_FLOOR + 4, 4);

            server.runCommand("execute as @a run voidheart atelier gallery");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            context.takeScreenshot(TestScreenshotOptions.of("atelier-gallery-from-hub").withSize(1280, 720));
            var legs = AtelierGallery.legs(site);
            var middle = legs.get(legs.size() - 2);
            server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(middle.x0() + 0.5, UnderwayLevels.PLATFORM_FLOOR + 1, middle.z0() + 0.5,
                    middle.x1() + 0.5, UnderwayLevels.PLATFORM_FLOOR + 3, middle.z1() + 0.5));
            context.waitTicks(10);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            context.takeScreenshot(TestScreenshotOptions.of("atelier-gallery-chasm").withSize(1280, 720));

            server.runCommand("effect clear @a");
            if (!hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    /** Every block of the plan's volume is the one the plan asks for, rails and stairs counted by their block alone. */
    private static void checkWorldMatchesPlan(MinecraftServer minecraft, AtelierSite site)
    {
        var level = VoidDaedalus.level(minecraft);
        var wrong = new ArrayList<String>();
        int mismatches = 0;
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int z = 0; z < LENGTH; z++)
            {
                for (int x = 0; x < WIDTH; x++)
                {
                    var expected = AtelierWriter.stateAt(site, x, y, z).getBlock();
                    var actual = level.getBlockState(world(site, x, y, z)).getBlock();
                    if (expected == actual)
                        continue;
                    mismatches++;
                    if (wrong.size() < MAX_MISMATCHES_SHOWN)
                        wrong.add(x + " " + y + " " + z + " " + AtelierPlan.get().material(x, y, z) + " is " + actual);
                }
            }
        }
        expect(mismatches == 0, mismatches + " blocks differ from the plan, among them " + wrong);
    }

    /** The gallery from the hub is open air over a floor all along its middle, from the hub's platform to the door's mouth. */
    private static void checkGallery(MinecraftServer minecraft, AtelierSite site)
    {
        var level = VoidDaedalus.level(minecraft);
        for (var leg : AtelierGallery.legs(site))
        {
            int length = Math.abs(leg.x1() - leg.x0()) + Math.abs(leg.z1() - leg.z0());
            for (int at = 0; at <= length; at++)
            {
                int x = leg.x0() + Integer.signum(leg.x1() - leg.x0()) * at;
                int z = leg.z0() + Integer.signum(leg.z1() - leg.z0()) * at;
                var floor = new BlockPos(x, UnderwayLevels.PLATFORM_FLOOR, z);
                expect(!level.getBlockState(floor).isAir(), "The gallery has no floor at " + floor);
                for (int y = 1; y <= 2; y++)
                    expect(level.getBlockState(floor.above(y)).isAir(), "The gallery is blocked at " + floor.above(y) + " by " + level.getBlockState(floor.above(y)));
            }
        }
    }

    /** The district over the atelier has no hatch, so nobody comes straight down into it. */
    private static void checkNoHatch(MinecraftServer minecraft, AtelierSite site)
    {
        var level = VoidDaedalus.level(minecraft);
        int y = DistrictPos.floorY(0);
        for (int z = 0; z < DistrictPos.SIZE; z += 2)
            for (int x = 0; x < DistrictPos.SIZE; x += 2)
            {
                var pos = new BlockPos(site.district().originX() + x, y, site.district().originZ() + z);
                expect(!level.getBlockState(pos).is(VoidHeartBlocks.UNDERWAY_HATCH), "A hatch lies over the atelier at " + pos);
            }
    }

    private static BlockPos world(AtelierSite site, int x, int y, int z)
    {
        return new BlockPos(site.worldX(x, z), UnderwayLevels.MIN_Y + y, site.worldZ(x, z));
    }

    /** Stands at a place of the plan and looks at another, both given as plan places with feet heights. */
    private static void shot(ClientGameTestContext context, TestSingleplayerContext world, AtelierSite site, String name, int x, int y, int z, int toX, int toY, int toZ)
    {
        world.getServer().runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(site.worldX(x, z) + 0.5, UnderwayLevels.MIN_Y + y, site.worldZ(x, z) + 0.5,
                site.worldX(toX, toZ) + 0.5, UnderwayLevels.MIN_Y + toY + 0.5, site.worldZ(toX, toZ) + 0.5));
        context.waitTicks(10);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.takeScreenshot(TestScreenshotOptions.of("atelier-" + name).withSize(1280, 720));
    }
}
