package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls;
import net.voxelindustry.voidheart.common.content.daedalus.WallBurrowers;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusGarrisonState;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.daedalus.WallKnit;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Daedalus's stone answering whoever tunnels through it. A wall a survival player breaks is filed to knit, and knits back as the plan has it,
 * while a block the player set and broke again is not. A crater of many walls at once knits back whole. A wall a zombie stands in waits, squeezing
 * it, and knits once it is gone. A short tunnel's worth of digging rouses the nearest garrison, and a roused ghoul sealed away from its digger
 * parts the stone between to reach them.
 */
public class DaedalusKnittingWallsClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int ARRIVAL_TICKS = 40;
    /** Enough walls that the ledger's table grows for them and shrinks again as they knit. */
    private static final int CRATER = 200;
    private static final int PUT_BACK = 60;
    private static final String WITNESS = "knitting_witness";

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
                enter(context, world, server);
                checkKnitting(context, server);
                checkCrater(context, server);
                checkSqueeze(context, server);
                checkRousing(context, server);
                checkBurrowing(context, world, server);
                server.runCommand("execute as @a run voidheart daedalus leave");
                context.waitTicks(10);
            }
            finally
            {
                GameTestKit.restoreClient(context, server, saved);
            }
        }
    }

    private static void enter(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart daedalus visit archive");
        context.waitTicks(ARRIVAL_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        server.runCommand("effect give @a minecraft:resistance 600 255 true");
        server.runCommand("effect give @a minecraft:regeneration 600 255 true");
    }

    /** Walls of the plan within reach of the player's eyes with open air beside them, nearest first. */
    private static List<BlockPos> wallsNear(MinecraftServer minecraft, int wanted)
    {
        var player = player(minecraft);
        var level = (ServerLevel) player.level();
        var eye = BlockPos.containing(player.getEyePosition());
        var found = new ArrayList<BlockPos>();
        var near = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(eye.offset(-4, -3, -4), eye.offset(4, 3, 4)))
            near.add(pos.immutable());
        near.sort(java.util.Comparator.comparingDouble(pos -> pos.distSqr(eye)));
        for (var pos : near)
        {
            var state = level.getBlockState(pos);
            if (state.isAir() || state != KnittingWalls.planned(level, pos) || Math.abs(pos.getX() - player.getBlockX()) <= 1 && Math.abs(pos.getZ() - player.getBlockZ()) <= 1)
                continue;
            boolean open = false;
            for (var direction : Direction.values())
                open |= level.getBlockState(pos.relative(direction)).isAir();
            if (open)
                found.add(pos.immutable());
            if (found.size() >= wanted)
                break;
        }
        return found;
    }

    private static void checkKnitting(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        context.waitTicks(5);
        var wall = server.computeOnServer(minecraft ->
        {
            var walls = wallsNear(minecraft, 1);
            if (walls.isEmpty())
            {
                var player = player(minecraft);
                var level = (ServerLevel) player.level();
                var report = new StringBuilder("There should be a wall of the plan beside the player at " + player.blockPosition().toShortString() + ":");
                int shown = 0;
                for (var pos : BlockPos.betweenClosed(player.blockPosition().offset(-3, -2, -3), player.blockPosition().offset(3, 3, 3)))
                {
                    var planned = KnittingWalls.planned(level, pos);
                    var state = level.getBlockState(pos);
                    if (!state.isAir() && shown++ < 12)
                        report.append("\n  ").append(pos.toShortString()).append(" is ").append(state).append(", planned ").append(planned);
                }
                throw new AssertionError(report.toString());
            }
            return walls.getFirst();
        });
        var planned = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getBlockState(wall));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
            expect(player.gameMode.destroyBlock(wall), "The player should break the wall at " + wall.toShortString());
            var level = VoidDaedalus.level(minecraft);
            expect(level.getBlockState(wall).isAir(), "The broken wall should leave air");
            expect(dropsAt(level, wall) > 0, "A wall of the plan broken the first time should drop its block");
            long due = KnittingWalls.ledger(level).dueAt(wall);
            expect(due > level.getGameTime() + WallKnit.KNIT_TICKS - 5, "The broken wall should wait to knit, due " + due + " at " + level.getGameTime());
        });
        context.waitTicks(40);
        server.runOnServer(minecraft -> expect(VoidDaedalus.level(minecraft).getBlockState(wall).isAir(), "The wall should stay open a while"));
        context.takeScreenshot("daedalus-knit-open");
        server.runCommand("execute as @a run voidheart daedalus hazard knit now");
        waitFor(context, server, 40, "The wall should knit back as the plan has it", minecraft -> VoidDaedalus.level(minecraft).getBlockState(wall) == planned);
        server.runOnServer(minecraft -> expect(KnittingWalls.ledger(VoidDaedalus.level(minecraft)).dueAt(wall) < 0, "A knitted wall should leave the ledger"));
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            // What the first break dropped, out of the way
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(wall).inflate(8)).forEach(net.minecraft.world.entity.Entity::discard);
            expect(KnittingWalls.ledger(level).isKnitted(wall), "The wall should be known to have knitted");
            expect(player(minecraft).gameMode.destroyBlock(wall), "The player should break the knitted wall");
            expect(dropsAt(level, wall) == 0, "A knitted wall should drop nothing, found " + dropsAt(level, wall));
        });
        server.runCommand("execute as @a run voidheart daedalus hazard knit now");
        waitFor(context, server, 40, "The knitted wall should knit again", minecraft -> VoidDaedalus.level(minecraft).getBlockState(wall) == planned);

        // A block the player sets is theirs: broken again, nothing knits in its place
        var placed = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var player = player(minecraft);
            var at = player.blockPosition().above(2);
            while (!level.getBlockState(at).isAir())
                at = at.relative(player.getDirection().getOpposite());
            level.setBlockAndUpdate(at, Blocks.COBBLESTONE.defaultBlockState());
            return at;
        });
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).gameMode.destroyBlock(placed), "The player should break their own block");
            expect(KnittingWalls.ledger(VoidDaedalus.level(minecraft)).dueAt(placed) < 0, "A block the player set should never knit");
        });

        // A hole plugged when it came to knit waits for its plug, then knits once the plug is broken
        var hole = server.computeOnServer(minecraft -> wallsNear(minecraft, 1).getFirst());
        var holePlanned = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getBlockState(hole));
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).gameMode.destroyBlock(hole), "The player should break the wall at " + hole.toShortString());
            VoidDaedalus.level(minecraft).setBlockAndUpdate(hole, Blocks.COBBLESTONE.defaultBlockState());
        });
        server.runCommand("execute as @a run voidheart daedalus hazard knit now");
        waitFor(context, server, 40, "The plugged hole should be filed as plugged", minecraft -> KnittingWalls.ledger(VoidDaedalus.level(minecraft)).isPlugged(hole));
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            expect(level.getBlockState(hole).is(Blocks.COBBLESTONE), "The plug should stand");
            expect(player(minecraft).gameMode.destroyBlock(hole), "The player should break the plug");
            expect(KnittingWalls.ledger(level).dueAt(hole) >= 0, "A hole whose plug is broken should wait to knit again");
            expect(!KnittingWalls.ledger(level).isPlugged(hole), "A hole whose plug is broken should no longer be plugged");
        });
        server.runCommand("execute as @a run voidheart daedalus hazard knit now");
        waitFor(context, server, 40, "The unplugged hole should knit as the plan has it", minecraft -> VoidDaedalus.level(minecraft).getBlockState(hole) == holePlanned);
    }

    /**
     * A crater of walls knits back whole. Its holes hold light, which a wall is laid over as a change of the level's own, so each one laid is told to
     * the ledger while it is being gone through, and there are enough of them that the ledger shrinks on the way.
     */
    private static void checkCrater(ClientGameTestContext context, TestServerContext server)
    {
        var crater = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var player = player(minecraft);
            var walls = new ArrayList<BlockPos>();
            for (var pos : BlockPos.betweenClosed(player.blockPosition().offset(-10, -4, -10), player.blockPosition().offset(10, 6, 10)))
            {
                boolean under = Math.abs(pos.getX() - player.getBlockX()) <= 1 && Math.abs(pos.getZ() - player.getBlockZ()) <= 1;
                if (!under && walls.size() < CRATER && !level.getBlockState(pos).isAir() && level.getBlockState(pos) == KnittingWalls.planned(level, pos))
                    walls.add(pos.immutable());
            }
            expect(walls.size() == CRATER, "There should be " + CRATER + " walls of the plan round the player, found " + walls.size());
            KnittingWalls.unheard(() -> walls.forEach(pos -> level.setBlockAndUpdate(pos, Blocks.LIGHT.defaultBlockState())));
            expect(walls.stream().allMatch(pos -> KnittingWalls.ledger(level).dueAt(pos) >= 0), "Every wall of the crater should wait to knit");
            // Some put back by hand leave the table wide and near shrinking, which it then does early on the way through it
            for (var pos : walls.subList(0, PUT_BACK))
                level.setBlockAndUpdate(pos, KnittingWalls.planned(level, pos));
            KnittingWalls.knitNear(level, player.blockPosition(), 20);
            return walls;
        });
        waitFor(context, server, 400, "The whole crater should knit back and leave the ledger", minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            return crater.stream().allMatch(pos -> KnittingWalls.ledger(level).dueAt(pos) < 0
                                                   && KnittingWalls.asPlanned(level.getBlockState(pos), KnittingWalls.planned(level, pos)));
        });
    }

    private static int dropsAt(ServerLevel level, BlockPos pos)
    {
        return level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(1.5)).size();
    }

    private static void checkSqueeze(ClientGameTestContext context, TestServerContext server)
    {
        var walls = server.computeOnServer(minecraft -> wallsNear(minecraft, 1));
        var wall = walls.getFirst();
        var zombie = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            expect(player(minecraft).gameMode.destroyBlock(wall), "The player should break the wall at " + wall.toShortString());
            var spawned = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            spawned.snapTo(wall.getX() + 0.5, wall.getY(), wall.getZ() + 0.5, 0, 0);
            spawned.setNoAi(true);
            spawned.setPersistenceRequired();
            spawned.addTag(WITNESS);
            level.addFreshEntity(spawned);
            return spawned.getUUID();
        });
        server.runCommand("execute as @a run voidheart daedalus hazard knit now");
        context.waitTicks(30);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var standing = (Zombie) level.getEntity(zombie);
            expect(standing != null && standing.getHealth() < standing.getMaxHealth(), "The wall should squeeze the zombie standing in it");
            expect(level.getBlockState(wall).isAir(), "The wall should wait while the zombie stands in it");
            standing.discard();
        });
        waitFor(context, server, 60, "The wall should knit once the zombie is gone", minecraft -> !VoidDaedalus.level(minecraft).getBlockState(wall).isAir());
    }

    private static void checkRousing(ClientGameTestContext context, TestServerContext server)
    {
        var zombie = garrisonZombie(server, minecraft -> player(minecraft).position().add(2, 0, 0));
        var walls = server.computeOnServer(minecraft -> wallsNear(minecraft, WallKnit.DigAlarm.ROUSE_AT + 2));
        server.runOnServer(minecraft -> expect(walls.size() >= WallKnit.DigAlarm.ROUSE_AT, "There should be enough walls to dig, found " + walls.size()));
        for (var wall : walls)
        {
            server.runOnServer(minecraft -> player(minecraft).gameMode.destroyBlock(wall));
            context.waitTicks(4);
        }
        server.runOnServer(minecraft ->
        {
            var mob = (Zombie) VoidDaedalus.level(minecraft).getEntity(zombie);
            expect(mob != null && WallBurrowers.isRoused(mob), "Digging a short tunnel should rouse the nearest garrison");
            expect(player(minecraft).getUUID().equals(WallBurrowers.quarryOf(mob)), "The roused garrison should hunt the digger");
            mob.discard();
        });
        server.runCommand("execute as @a run voidheart daedalus hazard knit now");
        context.waitTicks(20);
    }

    /**
     * A box of stone over the chasm, with the player sealed in a pocket at one end and a garrison's zombie in one at the other.
     */
    private static void checkBurrowing(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var origin = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var player = player(minecraft);
            var district = DistrictPos.at(player.getBlockX(), player.getBlockZ());
            int x = district.originX() + DistrictPos.SIZE + 10;
            int z = district.originZ() + DistrictPos.SIZE / 2;
            for (int y = 30; y < DistrictPos.TOP_Y - 10; y++)
            {
                boolean clear = true;
                for (var pos : BlockPos.betweenClosed(x - 1, y - 1, z - 3, x + 11, y + 5, z + 3))
                    clear &= level.getBlockState(pos).isAir() && KnittingWalls.planned(level, pos) == null;
                if (clear)
                    return new BlockPos(x, y, z);
            }
            throw new AssertionError("No clear room over the chasm for the stone box");
        });
        int x = origin.getX();
        int y = origin.getY();
        int z = origin.getZ();
        server.runCommand("execute in voidheart:daedalus run tp @a " + (x + 1.5) + " " + (y + 1) + " " + (z + 0.5));
        context.waitTicks(ARRIVAL_TICKS);
        server.runCommand("execute in voidheart:daedalus run fill " + x + " " + y + " " + (z - 2) + " " + (x + 10) + " " + (y + 4) + " " + (z + 2) + " minecraft:stone");
        server.runCommand("execute in voidheart:daedalus run fill " + (x + 1) + " " + (y + 1) + " " + z + " " + (x + 1) + " " + (y + 2) + " " + z + " minecraft:air");
        server.runCommand("execute in voidheart:daedalus run fill " + (x + 8) + " " + (y + 1) + " " + z + " " + (x + 8) + " " + (y + 2) + " " + z + " minecraft:air");
        server.runCommand("execute in voidheart:daedalus run tp @a " + (x + 1.5) + " " + (y + 1) + " " + (z + 0.5));
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        // A garrison's own kind, whose fence and goals must let it come
        var zombie = garrisonMob(server, net.voxelindustry.voidheart.common.setup.VoidHeartEntities.VOID_GHOUL, minecraft -> new net.minecraft.world.phys.Vec3(x + 8.5, y + 1, z + 0.5));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var mob = (net.minecraft.world.entity.Mob) level.getEntity(zombie);
            expect(mob != null, "The garrison's ghoul should still stand in its pocket, by " + level.getEntitiesOfClass(Zombie.class, player(minecraft).getBoundingBox().inflate(16)));
            expect(mob.getNavigation().createPath(player(minecraft), 0) == null || !mob.getNavigation().createPath(player(minecraft), 0).canReach(),
                    "The ghoul should have no way to the player on foot");
            expect(KnittingWalls.rouse(level, player(minecraft)) > 0, "The ghoul's garrison should be roused");
        });
        waitFor(context, server, 400, () -> "The roused ghoul should part the stone to the player", minecraft ->
        {
            var mob = VoidDaedalus.level(minecraft).getEntity(zombie);
            return mob != null && mob.distanceTo(player(minecraft)) < 2.5;
        });
        context.takeScreenshot("daedalus-knit-burrowed");
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var mob = level.getEntity(zombie);
            if (mob != null)
                mob.discard();
        });
        server.runCommand("execute in voidheart:daedalus run fill " + x + " " + y + " " + (z - 2) + " " + (x + 10) + " " + (y + 4) + " " + (z + 2) + " minecraft:air");
        server.runCommand("kill @e[type=item]");
    }

    private static UUID garrisonZombie(TestServerContext server, java.util.function.Function<MinecraftServer, net.minecraft.world.phys.Vec3> where)
    {
        return garrisonMob(server, EntityTypes.ZOMBIE, where);
    }

    private static UUID garrisonMob(TestServerContext server, net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> type,
                                    java.util.function.Function<MinecraftServer, net.minecraft.world.phys.Vec3> where)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var at = where.apply(minecraft);
            var zombie = type.create(level, EntitySpawnReason.COMMAND);
            zombie.snapTo(at.x, at.y, at.z, 0, 0);
            zombie.setPersistenceRequired();
            zombie.addTag(WITNESS);
            zombie.addTag(DaedalusGarrisonState.tag(DistrictPos.at((int) Math.floor(at.x), (int) Math.floor(at.z)), 0));
            expect(level.addFreshEntity(zombie), "The garrison's zombie should be added at " + at);
            return zombie.getUUID();
        });
    }
}
