package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.daedalus.BulkheadLintelBlock;
import net.voxelindustry.voidheart.common.content.daedalus.BulkheadLintelTile;
import net.voxelindustry.voidheart.common.content.daedalus.BulkheadPlateBlock;
import net.voxelindustry.voidheart.common.content.mob.MalignantBoulder;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPlans;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;

import java.util.HashSet;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Daedalus bulkhead in a generated district: its lintels hang over every column of the doorway, it warns, drops a row at a time and shoves a mob
 * standing in the way aside, holds shut with a solid plate, and a boulder bursts it open.
 */
public class DaedalusBulkheadClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int ARRIVAL_TICKS = 40;
    private static final int STAND_BACK = 6;
    private static final String BOULDER_TAG = "bulkhead_boulder";

    private record Site(int x, int floorY, int z, int direction)
    {
        double feetY()
        {
            return floorY + 1;
        }
    }

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("difficulty normal");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            var saved = context.computeOnClient(minecraft -> new GameTestKit.ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                server.runCommand("execute as @a run voidheart daedalus visit archive");
                context.waitTicks(ARRIVAL_TICKS);
                server.runCommand("execute as @a run voidheart daedalus bulkhead");
                context.waitTicks(ARRIVAL_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                var site = server.computeOnServer(minecraft ->
                {
                    var found = VoidDaedalus.nearestBulkhead(player(minecraft));
                    return new Site(found.x(), found.floorY(), found.z(), found.bulkhead().direction());
                });
                waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The bulkhead's lintel should be loaded", minecraft -> lintel(minecraft, site) != null);
                // The garrisons stand where they were placed; none may wander into the shots
                server.runCommand("execute as @a at @s run kill @e[type=!minecraft:player,distance=..64]");

                checkLintels(server, site);
                checkClosing(context, world, server, site);
                checkBurst(context, server, site);

                server.runCommand("execute as @a run voidheart daedalus leave");
                context.waitTicks(10);
            }
            finally
            {
                GameTestKit.restoreClient(context, server, saved);
            }
        }
    }

    private static BulkheadLintelTile lintel(MinecraftServer minecraft, Site site)
    {
        return BulkheadLintelTile.over(VoidDaedalus.level(minecraft), site.x(), site.floorY(), site.z());
    }

    private static List<BulkheadLintelTile> doorway(MinecraftServer minecraft, Site site)
    {
        return lintel(minecraft, site).doorway(VoidDaedalus.level(minecraft));
    }

    /** How many rows of plate hang under a lintel. */
    private static int plates(MinecraftServer minecraft, BulkheadLintelTile lintel)
    {
        var level = VoidDaedalus.level(minecraft);
        var cursor = lintel.getBlockPos().below().mutable();
        int count = 0;
        while (level.getBlockState(cursor).getBlock() instanceof BulkheadPlateBlock)
        {
            cursor.move(Direction.DOWN);
            count++;
        }
        return count;
    }

    private static boolean allDown(MinecraftServer minecraft, Site site)
    {
        return doorway(minecraft, site).stream().allMatch(lintel -> plates(minecraft, lintel) == lintel.rows());
    }

    private static boolean allUp(MinecraftServer minecraft, Site site)
    {
        return doorway(minecraft, site).stream().allMatch(lintel -> plates(minecraft, lintel) == 0);
    }

    private static BulkheadLintelBlock.Phase phase(MinecraftServer minecraft, Site site)
    {
        return lintel(minecraft, site).getBlockState().getValue(BulkheadLintelBlock.PHASE);
    }

    private static void setPhase(TestServerContext server, String phase)
    {
        server.runCommand("execute as @a run voidheart daedalus bulkhead " + phase);
    }

    /** Stands the camera out in the corridor, or back in the room, looking at the doorway up to its lintels. */
    private static void look(ClientGameTestContext context, TestServerContext server, Site site, int out)
    {
        double feetX = site.x() + 0.5 + Compass.dx(site.direction()) * out;
        double feetZ = site.z() + 0.5 + Compass.dz(site.direction()) * out;
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(feetX, site.feetY(), feetZ, site.x() + 0.5, site.feetY() + 2.4, site.z() + 0.5));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        context.waitTicks(3);
    }

    // ---------------------------------------------------------------------------------------------
    // Its lintels
    // ---------------------------------------------------------------------------------------------

    /** A lintel over every column of the doorway, each keeping the doorway's clock, with one of them giving its sounds. */
    private static void checkLintels(TestServerContext server, Site site)
    {
        server.runOnServer(minecraft ->
        {
            var lintels = doorway(minecraft, site);
            // Every column the plan gives the doorway, the outer ones as well as the middle
            var level = VoidDaedalus.level(minecraft);
            var found = VoidDaedalus.nearestBulkhead(player(minecraft));
            var planned = new HashSet<Long>();
            DistrictPlans.get(level.getSeed(), DistrictPos.at(found.x(), found.z())).bulkheads()
                    .forEachColumn(found.bulkhead(), (x, z, floorY, middle) -> planned.add(BlockPos.asLong(x, 0, z)));
            var hung = new HashSet<Long>();
            for (var lintel : lintels)
                hung.add(BlockPos.asLong(lintel.getBlockPos().getX(), 0, lintel.getBlockPos().getZ()));
            expect(planned.size() >= 2 && hung.equals(planned), "A bulkhead should hang a lintel over each of its " + planned.size() + " planned columns, found "
                                                                + lintels.size());
            expect(lintels.stream().filter(BulkheadLintelTile::isVoice).count() == 1, "Exactly one column of a doorway should give its sounds");
            for (var lintel : lintels)
            {
                expect(lintel.rows() >= 2 && lintel.rows() <= 5, "A column should take two to five rows, " + lintel.getBlockPos() + " takes " + lintel.rows());
                var facing = lintel.getBlockState().getValue(BulkheadLintelBlock.FACING);
                expect(facing == Direction.from2DDataValue((site.direction() + 2) % 4), "The lintel should face the way through, " + facing + " for " + site.direction());
            }
        });
    }

    // ---------------------------------------------------------------------------------------------
    // Shutting, with a mob in the way
    // ---------------------------------------------------------------------------------------------

    private static void checkClosing(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, Site site)
    {
        setPhase(server, "open");
        waitFor(context, server, 200, () -> "The bulkhead should stand open", minecraft -> allUp(minecraft, site) && phase(minecraft, site) == BulkheadLintelBlock.Phase.OPEN);
        server.runOnServer(minecraft -> expect(lintel(minecraft, site).getBlockState().getLightEmission() > 0, "An open bulkhead's lamp should burn"));
        look(context, server, site, STAND_BACK);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.takeScreenshot("daedalus-bulkhead-open");
        // From its room, where the next cell's arch doesn't hide the lintel's face
        look(context, server, site, -STAND_BACK);
        context.waitTicks(5);
        context.takeScreenshot("daedalus-bulkhead-open-inside");
        look(context, server, site, STAND_BACK);

        // A mob standing in the doorway, unable to step aside on its own
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            zombie.snapTo(site.x() + 0.5, site.feetY(), site.z() + 0.5, 0, 0);
            zombie.setNoAi(true);
            zombie.setPersistenceRequired();
            zombie.addTag("bulkhead_witness");
            level.addFreshEntity(zombie);
        });

        setPhase(server, "warning");
        waitFor(context, server, 40, () -> "The bulkhead should start its warning", minecraft -> phase(minecraft, site) == BulkheadLintelBlock.Phase.WARNING);
        server.runOnServer(minecraft ->
        {
            var lamp = lintel(minecraft, site).getBlockState().getLightEmission();
            expect(lamp > 0 && lamp < BulkheadLintelBlock.Phase.OPEN.light, "A warning bulkhead's lamp should dim, giving " + lamp);
        });
        context.waitTicks(10);
        context.takeScreenshot("daedalus-bulkhead-warning");

        waitFor(context, server, 80, () -> "The plate should start dropping", minecraft -> doorway(minecraft, site).stream().anyMatch(lintel -> plates(minecraft, lintel) > 0));
        context.waitTicks(4);
        context.takeScreenshot("daedalus-bulkhead-closing");
        waitFor(context, server, 120, () -> "The plate should reach the floor in every column", minecraft -> allDown(minecraft, site));
        waitFor(context, server, 20, () -> "The bulkhead should hold shut", minecraft -> phase(minecraft, site) == BulkheadLintelBlock.Phase.SHUT);

        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var lintel : doorway(minecraft, site))
            {
                for (int row = 1; row <= lintel.rows(); row++)
                {
                    var pos = lintel.getBlockPos().below(row);
                    expect(!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(), "A shut plate should stop whoever walks into it at " + pos);
                }
            }
            var witnesses = level.getEntitiesOfClass(Mob.class, new AABB(new BlockPos(site.x(), site.floorY(), site.z())).inflate(8), mob -> mob.entityTags().contains("bulkhead_witness"));
            expect(witnesses.size() == 1 && witnesses.getFirst().isAlive(), "The mob in the doorway should live through the plate dropping");
            var witness = witnesses.getFirst();
            for (var lintel : doorway(minecraft, site))
                for (int row = 1; row <= lintel.rows(); row++)
                    expect(!witness.getBoundingBox().intersects(new AABB(lintel.getBlockPos().below(row))), "The mob should be shoved out of the plate's way, at " + witness.position());
            expect(lintel(minecraft, site).getBlockState().getLightEmission() == 0, "A shut bulkhead's lamp should be dark");
        });
        context.waitTicks(5);
        context.takeScreenshot("daedalus-bulkhead-shut");
        // Seen from inside its room, at an angle
        look(context, server, site, -STAND_BACK);
        context.waitTicks(5);
        context.takeScreenshot("daedalus-bulkhead-shut-inside");
        server.runCommand("kill @e[tag=bulkhead_witness]");

        // It rises again a row at a time
        setPhase(server, "opening");
        waitFor(context, server, 120, () -> "The plate should wind back up", minecraft -> allUp(minecraft, site));
        waitFor(context, server, 20, () -> "The bulkhead should stand open again", minecraft -> phase(minecraft, site) == BulkheadLintelBlock.Phase.OPEN);
    }

    // ---------------------------------------------------------------------------------------------
    // A boulder bursts it
    // ---------------------------------------------------------------------------------------------

    private static void checkBurst(ClientGameTestContext context, TestServerContext server, Site site)
    {
        setPhase(server, "closing");
        waitFor(context, server, 120, () -> "The plate should drop for the boulder", minecraft -> allDown(minecraft, site));

        // The player out in the corridor, a boulder behind the plate in the room after them
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a resistance infinite 4 true");
        server.runCommand("effect give @a regeneration infinite 4 true");
        server.runCommand("effect give @a absorption infinite 9 true");
        look(context, server, site, STAND_BACK + 2);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            // Walled in with bedrock behind the plate, so its only way to the player is through it
            int dx = Compass.dx(site.direction());
            int dz = Compass.dz(site.direction());
            int lateralX = dz == 0 ? 0 : 1;
            int lateralZ = dz == 0 ? 1 : 0;
            for (int depth = 1; depth <= 6; depth++)
            {
                for (int lateral = -3; lateral <= 3; lateral++)
                {
                    for (int y = site.floorY() + 1; y <= site.floorY() + 5; y++)
                    {
                        var pos = new BlockPos(site.x() - dx * depth + lateralX * lateral, y, site.z() - dz * depth + lateralZ * lateral);
                        boolean shell = Math.abs(lateral) == 3 || depth == 6 || y == site.floorY() + 5;
                        level.setBlockAndUpdate(pos, shell ? Blocks.BEDROCK.defaultBlockState() : Blocks.AIR.defaultBlockState());
                    }
                }
            }
            var boulder = VoidHeartEntities.MALIGNANT_BOULDER.create(level, EntitySpawnReason.COMMAND);
            double x = site.x() + 0.5 - Compass.dx(site.direction()) * 4;
            double z = site.z() + 0.5 - Compass.dz(site.direction()) * 4;
            boulder.snapTo(x, site.feetY(), z, Compass.yaw(site.direction()), 0);
            boulder.setPersistenceRequired();
            boulder.addTag(BOULDER_TAG);
            level.addFreshEntity(boulder);
            boulder.setTarget(player(minecraft));
        });
        waitFor(context, server, 400, () -> "The boulder should start breaking the plate", minecraft -> boulder(minecraft).isBreaking());
        context.waitTicks(10);
        context.takeScreenshot("daedalus-bulkhead-boulder");
        waitFor(context, server, 400, () -> "The boulder should burst the bulkhead open", minecraft ->
                lintel(minecraft, site).isBurst(VoidDaedalus.level(minecraft).getGameTime()));
        waitFor(context, server, 60, () -> "A burst bulkhead should take its plate up in every column", minecraft -> allUp(minecraft, site));
        context.waitTicks(20);
        context.takeScreenshot("daedalus-bulkhead-burst");
        server.runOnServer(minecraft ->
        {
            for (var lintel : doorway(minecraft, site))
                expect(lintel.isBurst(VoidDaedalus.level(minecraft).getGameTime()), "Every column of the doorway should be burst, not " + lintel.getBlockPos());
            expect(phase(minecraft, site) == BulkheadLintelBlock.Phase.OPEN, "A burst bulkhead should stand open, not " + phase(minecraft, site));
        });
        server.runCommand("execute as @a at @s run kill @e[type=!minecraft:player,distance=..64]");
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
    }

    private static MalignantBoulder boulder(MinecraftServer minecraft)
    {
        var found = VoidDaedalus.level(minecraft).getEntities(VoidHeartEntities.MALIGNANT_BOULDER, boulder -> boulder.isAlive() && boulder.entityTags().contains(BOULDER_TAG));
        if (found.isEmpty())
            throw new AssertionError("Expected a living boulder");
        return found.getFirst();
    }
}
