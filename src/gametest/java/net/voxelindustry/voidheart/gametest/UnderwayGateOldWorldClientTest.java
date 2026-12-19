package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.underway.UnderwayGateOpening;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.voxelindustry.voidheart.common.content.underway.security.MountedUnit;
import net.voxelindustry.voidheart.common.content.underway.security.SecurityMob;
import net.voxelindustry.voidheart.common.content.underway.security.UnitLink;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayGates;
import net.voxelindustry.voidheart.common.world.underway.UnderwayGates.Gate;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwaySection;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Opens a station's gates in a world whose Underway was written by an older build, copied from {@code UNDERWAY_OLD_WORLD} (a save folder); without it,
 * it does nothing. The units of the rail level are killed as a player would, so a section whose posted units differ from today's plan shows.
 */
public class UnderwayGateOldWorldClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int UNIT_REACH = 160;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var source = System.getenv("UNDERWAY_OLD_WORLD");
        if (source == null || source.isBlank())
            return;
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        var save = context.worldBuilder().create();
        var saveDirectory = save.getWorldSave().getSaveDirectory();
        var worldSave = save.getWorldSave();
        save.close();
        replace(saveDirectory, Path.of(source));
        try (var world = worldSave.open())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            // UNDERWAY_OLD_AT="x z" starts the search for a station from there, where the save's Underway was written
            var start = System.getenv("UNDERWAY_OLD_AT");
            if (start != null && !start.isBlank())
            {
                var xz = start.trim().split(" ");
                server.runCommand("execute in voidheart:daedalus run tp @a " + xz[0] + " 100 " + xz[1]);
                context.waitTicks(20);
            }
            // UNDERWAY_OLD_BOX="minX minZ maxX maxZ" picks a station or crossing whose whole district lies in the save's old regions
            var box = System.getenv("UNDERWAY_OLD_BOX");
            if (box != null && !box.isBlank())
            {
                var b = java.util.Arrays.stream(box.trim().split(" ")).mapToInt(Integer::parseInt).toArray();
                var picked = server.computeOnServer(minecraft ->
                {
                    long seed = VoidDaedalus.level(minecraft).getSeed();
                    for (int dz = Math.floorDiv(b[1], DistrictPos.PITCH); dz <= Math.floorDiv(b[3], DistrictPos.PITCH); dz++)
                    {
                        for (int dx = Math.floorDiv(b[0], DistrictPos.PITCH); dx <= Math.floorDiv(b[2], DistrictPos.PITCH); dx++)
                        {
                            var pos = new DistrictPos(dx, dz);
                            var node = net.voxelindustry.voidheart.common.world.underway.UnderwayNetwork.nodeAt(seed, pos);
                            boolean inside = pos.originX() >= b[0] && pos.originZ() >= b[1] && pos.originX() + DistrictPos.SIZE - 1 <= b[2] && pos.originZ() + DistrictPos.SIZE - 1 <= b[3];
                            log("district " + pos + " " + node + (inside ? " inside" : ""));
                            boolean wanted = "hub".equals(System.getenv("UNDERWAY_OLD_KIND")) ? node == net.voxelindustry.voidheart.common.world.underway.UnderwayNode.HUB
                                    : node != net.voxelindustry.voidheart.common.world.underway.UnderwayNode.POST;
                            if (inside && wanted
                                && net.voxelindustry.voidheart.common.world.atelier.Ateliers.at(seed, pos) == null)
                                return pos;
                        }
                    }
                    return null;
                });
                expect(picked != null, "No station or crossing lies wholly inside " + box);
                server.runCommand("execute in voidheart:daedalus run tp @a " + (picked.originX() + 64) + " " + (UnderwayLevels.PLATFORM_FLOOR + 1) + " " + (picked.originZ() + 64));
                context.waitTicks(20);
            }
            else
            server.runCommand("execute as @a run voidheart underway enter station");
            context.waitTicks(20);
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            server.runCommand("execute as @a run voidheart underway gate cabin");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            context.waitTicks(40);

            var cabin = server.computeOnServer(minecraft -> player(minecraft).position());
            var district = server.computeOnServer(minecraft -> DistrictPos.at(player(minecraft).getBlockX(), player(minecraft).getBlockZ()));
            var gates = server.computeOnServer(minecraft -> UnderwayGates.ofLevers(VoidDaedalus.level(minecraft).getSeed(), district));
            log("station " + district + " gates " + gates);
            context.takeScreenshot(TestScreenshotOptions.of("old-gate-cabin-first").withSize(1280, 720));
            log("looking at " + context.computeOnClient(minecraft -> minecraft.hitResult instanceof BlockHitResult hit ? hit.getBlockPos() + " "
                    + minecraft.level.getBlockState(hit.getBlockPos()) : String.valueOf(minecraft.hitResult)) + " from " + cabin);
            log(server.computeOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                var fort = UnderwayPlans.fort(level.getSeed(), district);
                var found = new StringBuilder("lever frames in the district's rail level:");
                for (var at : BlockPos.betweenClosed(new BlockPos(district.originX(), UnderwayLevels.BALLAST - 2, district.originZ()),
                        new BlockPos(district.originX() + DistrictPos.SIZE - 1, UnderwayLevels.LIVING_FLOOR - 6, district.originZ() + DistrictPos.SIZE - 1)))
                {
                    if (level.isLoaded(at) && level.getBlockState(at).is(VoidHeartBlocks.underwayProp(UnderwayProp.LEVER_FRAME)))
                        found.append(' ').append(at.toShortString()).append(UnderwayGates.isLeverRoom(fort, at.getX(), at.getY(), at.getZ()) ? " (cabin)" : "");
                }
                return found.toString();
            }));
            expectClient(context, "In the old world the cabin command did not leave the crosshair on a lever frame", minecraft -> minecraft.hitResult instanceof BlockHitResult hit
                    && minecraft.level.getBlockState(hit.getBlockPos()).is(VoidHeartBlocks.underwayProp(UnderwayProp.LEVER_FRAME)));
            context.takeScreenshot(TestScreenshotOptions.of("old-gate-cabin").withSize(1280, 720));

            // The fort must be the one the old build wrote, not one generated fresh past the save's edge
            int cabinChunkX = (int) Math.floor(cabin.x) >> 4, cabinChunkZ = (int) Math.floor(cabin.z) >> 4;
            expect(savedIn(Path.of(source), cabinChunkX, cabinChunkZ), "The cabin's chunk " + cabinChunkX + ", " + cabinChunkZ + " was not in the old save: pick a fort inside it");

            // The gate to be visited, as the goto picks it from the cabin, must lie wholly in the old save, or the visit would generate it afresh
            var visited = gates.stream().min(Comparator.comparingDouble(each -> Math.hypot(each.centreX() - cabin.x, each.centreZ() - cabin.z))).orElseThrow();
            for (int chunkX = visited.minX() >> 4; chunkX <= visited.maxX() >> 4; chunkX++)
            {
                for (int chunkZ = visited.minZ() >> 4; chunkZ <= visited.maxZ() >> 4; chunkZ++)
                    expect(savedIn(Path.of(source), chunkX, chunkZ), "The gate " + visited + "'s chunk " + chunkX + ", " + chunkZ + " was not in the old save");
            }

            // The gate as the old build wrote it stands shut where today's plan looks for it
            server.runCommand("execute as @a run voidheart underway gate goto");
            context.waitTicks(10);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                var gate = gates.stream().min(Comparator.comparingDouble(each -> Math.hypot(each.centreX() - player.getX(), each.centreZ() - player.getZ()))).orElseThrow();
                expect(gate.equals(visited), "The goto went to " + gate + ", not the gate checked against the old save, " + visited);
                int[] found = gateBlocks(VoidDaedalus.level(minecraft), gate);
                log("gate " + gate + ": " + found[0] + " blocks where planned, " + found[1] + " outside the plan's box");
                expect(found[0] == 2 * 12 * UnderwayGates.ROWS, "The old world's gate holds " + found[0] + " blocks where today's plan looks for it");
                expect(found[1] == 0, "The old world's gate stands " + found[1] + " blocks outside where today's plan looks for it");
            });
            server.runCommand("execute in voidheart:daedalus run tp @a " + cabin.x + " " + cabin.y + " " + cabin.z);
            context.waitTicks(10);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            server.runCommand("execute as @a run voidheart underway gate cabin");
            context.waitTicks(10);

            var key = new UnderwaySecurity.Key(district.x(), district.z(), UnderwaySection.RAIL);
            report(world, key, "before");
            boolean secured = server.computeOnServer(minecraft -> UnderwaySecurity.of(VoidDaedalus.level(minecraft)).isSecured(VoidDaedalus.level(minecraft), key));
            if (!secured)
                UnderwayGateClientTest.pull(context, "voidheart.underway.levers.locked");

            // Every unit of the rail level that stands in the world falls, as a player clearing it would leave it
            int killed = server.computeOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                var units = level.getEntitiesOfClass(Entity.class, new AABB(player(minecraft).blockPosition()).inflate(UNIT_REACH, 64, UNIT_REACH),
                        entity -> key.equals(keyOf(entity)));
                units.forEach(unit -> unit.kill(level));
                return units.size();
            });
            context.waitTicks(10);
            log("killed " + killed + " standing units of the rail level");
            report(world, key, "after");

            boolean fallback = !server.computeOnServer(minecraft -> UnderwaySecurity.of(VoidDaedalus.level(minecraft)).isSecured(VoidDaedalus.level(minecraft), key));
            log(fallback ? "the rail level never reaches today's count, so the levers answer to what stands in the world" : "the rail level counts as secured");
            server.runCommand("tick freeze");
            UnderwayGateClientTest.pull(context, "voidheart.underway.levers.thrown");
            expect(server.computeOnServer(minecraft -> gates.stream().allMatch(UnderwayGateOpening.of(VoidDaedalus.level(minecraft))::isOpen)),
                    "In the old world pulling the levers did not open the line's gates");
            UnderwayGateClientTest.watchItRise(context, world, gates);
            server.runCommand("execute in voidheart:daedalus run tp @a " + cabin.x + " " + cabin.y + " " + cabin.z);
        } finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    /** @return how many blast gate blocks stand inside the gate's box and how many round it */
    private static int[] gateBlocks(net.minecraft.server.level.ServerLevel level, Gate gate)
    {
        int inBox = 0, around = 0;
        for (var at : BlockPos.betweenClosed(new BlockPos(gate.minX() - 8, UnderwayLevels.BALLAST - 2, gate.minZ() - 8),
                new BlockPos(gate.maxX() + 8, UnderwayLevels.TRUNK_TOP + 2, gate.maxZ() + 8)))
        {
            if (!level.getBlockState(at).is(VoidHeartBlocks.UNDERWAY_BLAST_GATE))
                continue;
            boolean inside = at.getX() >= gate.minX() && at.getX() <= gate.maxX() && at.getZ() >= gate.minZ() && at.getZ() <= gate.maxZ() && at.getY() >= Gate.minY()
                             && at.getY() <= Gate.maxY();
            if (inside)
                inBox++;
            else
                around++;
        }
        return new int[] { inBox, around };
    }

    /** @return whether the old save's region file holds a chunk of the Daedalus, so it was written by the build that made the save */
    private static boolean savedIn(Path save, int chunkX, int chunkZ)
    {
        var region = save.resolve("dimensions/voidheart/daedalus/region/r." + (chunkX >> 5) + "." + (chunkZ >> 5) + ".mca");
        if (!Files.isRegularFile(region))
            return false;
        try (var file = new java.io.RandomAccessFile(region.toFile(), "r"))
        {
            file.seek(((chunkX & 31) + (chunkZ & 31) * 32) * 4L);
            return file.readInt() != 0;
        } catch (java.io.IOException e)
        {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static UnderwaySecurity.Key keyOf(Entity entity)
    {
        UnitLink link = entity instanceof SecurityMob mob ? mob.link() : entity instanceof MountedUnit mounted ? mounted.link() : null;
        return link != null && link.isPosted() ? link.key() : null;
    }

    private static void report(TestSingleplayerContext world, UnderwaySecurity.Key key, String when)
    {
        log(world.getServer().computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var security = UnderwaySecurity.of(level);
            var fort = UnderwayPlans.fort(level.getSeed(), key.district());
            int standing = level.getEntitiesOfClass(Entity.class, new AABB(player(minecraft).blockPosition()).inflate(UNIT_REACH, 64, UNIT_REACH),
                    entity -> key.equals(keyOf(entity)) && entity.isAlive()).size();
            return when + ": plan posts " + fort.unitCount(UnderwaySection.RAIL) + " units in the rail level, " + security.destroyedCount(key) + " fell, " + standing
                   + " stand loaded, waves owed " + security.party(key).owed() + ", secured " + security.isSecured(level, key) + ", ruin " + fort.ruin();
        }));
    }

    private static void log(String line)
    {
        System.out.println("[UnderwayGateOld] " + line);
    }

    /** Puts the old save in place of the fresh one, leaving out its lock. */
    private static void replace(Path target, Path source)
    {
        try
        {
            try (Stream<Path> old = Files.walk(target))
            {
                old.sorted(Comparator.reverseOrder()).filter(path -> !path.equals(target)).forEach(path -> path.toFile().delete());
            }
            try (Stream<Path> files = Files.walk(source))
            {
                for (var path : (Iterable<Path>) files::iterator)
                {
                    if (path.getFileName().toString().equals("session.lock"))
                        continue;
                    var to = target.resolve(source.relativize(path).toString());
                    if (Files.isDirectory(path))
                        Files.createDirectories(to);
                    else
                        Files.copy(path, to);
                }
            }
        } catch (IOException e)
        {
            throw new UncheckedIOException(e);
        }
    }
}
