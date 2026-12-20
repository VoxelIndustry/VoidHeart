package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.shores.ShoresArmy;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A muster's army as the generator stands it: Taken at their posts in a barrack hall and in ranks on the drill yard, each wearing the origin the plan drew
 * it. A survival player walking into a hall is fought, and the Taken walks back to its post once nobody it can fight is left. Takes pictures of the ranks, a hall and
 * every origin side by side.
 */
public class ShoresArmyClientTest implements FabricClientGameTest
{
    private static final int DOMINION            = 2;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int FIGHT_TICKS         = 300;
    private static final int RETURN_TICKS        = 600;
    private static final double AT_POST          = 1.2;
    private static final int LINEUP_ROW          = 5;
    private static final int LINEUP_SPACING      = 2;
    private static final int LINEUP_INLAND       = 60;
    private static final double LINEUP_DISTANCE  = 6;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores muster drill calm 60");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                server.runCommand("execute as @a run voidheart shores muster " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                var muster = plan.muster(DOMINION);
                var army = plan.army(DOMINION);
                int axis = muster.axis();

                // A hall past the first terrace with Taken in it, from its street end
                var hallPost = army.posts().stream()
                        .filter(post -> post.kind() == ShoresArmy.Kind.BARRACK && -post.z() > ShoresMuster.CAMP_START + 40)
                        .findFirst().orElseThrow();
                int side = Integer.signum(hallPost.x() - axis);
                double hallX = axis + side * (ShoresMuster.KERB + 7) + 0.5;
                shoot(context, world, server, "shores-army-barrack", hallX, hallPost.y(), hallPost.z() + (hallPost.yaw() == ShoresArmy.FACING_INLAND ? -3.5 : 4.5),
                        hallPost.x() + side * 6 + 0.5, hallPost.y() + 1.5, hallPost.z() + 0.5);
                server.runOnServer(minecraft -> checkStanding(minecraft, army.posts(), hallPost));

                // The ranks on the drill yard, from in front of the east company, facing them
                var yard = muster.terraces().getLast();
                var company = army.posts().stream().filter(post -> post.kind() == ShoresArmy.Kind.YARD && post.x() > axis).toList();
                int companyMiddleZ = (company.stream().mapToInt(ShoresArmy.Post::z).min().orElseThrow() + company.stream().mapToInt(ShoresArmy.Post::z).max().orElseThrow()) / 2;
                int companyMiddleX = (company.stream().mapToInt(ShoresArmy.Post::x).min().orElseThrow() + company.stream().mapToInt(ShoresArmy.Post::x).max().orElseThrow()) / 2;
                shoot(context, world, server, "shores-army-yard", companyMiddleX - 3.5, yard.level() + 2.5, companyMiddleZ - 12.5,
                        companyMiddleX + 0.5, yard.level() + 1.2, companyMiddleZ + 0.5);
                server.runOnServer(minecraft -> checkStanding(minecraft, army.posts(), company.getFirst()));
                server.runCommand("execute as @a run voidheart shores army " + DOMINION);
                server.runOnServer(minecraft -> expect(player(minecraft).blockPosition().equals(new BlockPos(axis, yard.level(), -(yard.north() - 6))),
                        "The army command should stand the player on the drill yard's road before the companies, not at " + player(minecraft).blockPosition()));

                fightAndReturn(context, world, server, hallPost, hallX);

                lineUp(context, world, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Every post in the loaded chunks around one holds a Taken of the origin the plan drew, standing at it. */
    private static void checkStanding(MinecraftServer minecraft, List<ShoresArmy.Post> posts, ShoresArmy.Post near)
    {
        var level = VoidShores.level(minecraft);
        int checked = 0;
        for (var post : posts)
        {
            // A carrier may be anywhere on its round
            if (Math.abs(post.x() - near.x()) > 24 || Math.abs(post.z() - near.z()) > 24 || post.kind() == ShoresArmy.Kind.WALL
                || post.kind() == ShoresArmy.Kind.CARRIER)
                continue;
            if (post.kind() == ShoresArmy.Kind.NOVICE || post.kind() == ShoresArmy.Kind.STOKER)
            {
                var novices = level.getEntities(VoidHeartEntities.NOVICE, new AABB(new BlockPos(post.x(), post.y(), post.z())).inflate(AT_POST),
                        novice -> novice.isAlive());
                expect(!novices.isEmpty(), "A novice should stand at its post " + post);
                checked++;
                continue;
            }
            if (post.kind() == ShoresArmy.Kind.ENGINE)
            {
                var engines = level.getEntities(VoidHeartEntities.WRECK_ENGINE, new AABB(new BlockPos(post.x(), post.y(), post.z())).inflate(AT_POST),
                        engine -> engine.isAlive());
                expect(!engines.isEmpty(), "A Wreck-engine should stand at its post " + post);
                checked++;
                continue;
            }
            if (post.kind() == ShoresArmy.Kind.STANDARD)
            {
                // A standard bearer, its banner in hand
                var bearers = level.getEntities(VoidHeartEntities.STANDARD, new AABB(new BlockPos(post.x(), post.y(), post.z())).inflate(AT_POST),
                        bearer -> bearer.isAlive() && bearer.carriesBanner());
                expect(!bearers.isEmpty(), "A standard bearer should stand at its post " + post + " with its banner");
                checked++;
                continue;
            }
            var found = level.getEntities(VoidHeartEntities.TAKEN, new AABB(new BlockPos(post.x(), post.y(), post.z())).inflate(AT_POST), Taken::isAlive);
            expect(!found.isEmpty(), "A Taken should stand at its post " + post);
            var spot = net.minecraft.world.phys.Vec3.atBottomCenterOf(new BlockPos(post.x(), post.y(), post.z()));
            var taken = found.stream().min(java.util.Comparator.comparingDouble(one -> one.distanceToSqr(spot))).orElseThrow();
            expect(taken.origin() == post.origin(), "The Taken at " + post + " should wear its post's origin, not " + taken.origin());
            expect(taken.weapon() == post.origin().weapon(post.secondWeapon()), "The Taken at " + post + " should carry its post's weapon, not " + taken.weapon());
            expect(new BlockPos(post.x(), post.y(), post.z()).equals(taken.post()), "The Taken at " + post + " should keep it as its post, not " + taken.post());
            checked++;
        }
        expect(checked > 0, "Some posts should stand near " + near);
    }

    /** A survival player in the hall is struck; once they are gone, the one that struck walks back to its post. */
    private static void fightAndReturn(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, ShoresArmy.Post post, double hallX)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + hallX + " " + post.y() + " " + (post.z() + 0.5));
        context.waitTicks(SETTLE_TICKS);
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a resistance 60 3 true");
        server.runCommand("effect give @a regeneration 60 4 true");
        var striker = new Taken[1];
        waitFor(context, server, FIGHT_TICKS, "A Taken should strike a survival player in its hall", minecraft ->
        {
            if (player(minecraft).getLastHurtByMob() instanceof Taken taken)
            {
                striker[0] = taken;
                return true;
            }
            return false;
        });
        // Turned toward whoever struck, without moving
        var both = server.computeOnServer(minecraft -> new Vec3[] { player(minecraft).position(), striker[0].position() });
        var eye = both[0];
        var at = both[1];
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(eye.x, eye.y, eye.z, at.x, at.y + 1.4, at.z));
        context.waitTicks(2);
        context.takeScreenshot("shores-army-fight");
        // Creative, so it is no longer fought but still keeps the hall awake: with nobody but spectators near, the army rests where it stands
        server.runCommand("gamemode creative @a");
        // Out in the street, clear of every post in the hall
        double streetX = hallX - Math.signum(post.x() - hallX) * 5;
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + streetX + " " + post.y() + " " + (post.z() + 0.5));
        waitFor(context, server, RETURN_TICKS, () -> server.computeOnServer(minecraft -> "The Taken should walk back to its post " + striker[0].post()
                                                     + ", it stands at " + striker[0].position() + " with target " + striker[0].getTarget()
                                                     + ", resting " + striker[0].isResting()),
                minecraft -> striker[0].isAtPost());
        server.runCommand("gamemode spectator @a");
    }

    /**
     * Every origin side by side on the road below the camp, five to a picture, facing the camera; then five carrying their other weapons, two of them
     * raised to strike.
     */
    private static void lineUp(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var landing = VoidShores.landing(DOMINION);
        int z = landing.getZ() - LINEUP_INLAND;
        var origins = TakenOrigin.values();
        for (int shot = 0; shot * LINEUP_ROW < origins.length; shot++)
        {
            int from = shot * LINEUP_ROW;
            var row = java.util.Arrays.copyOfRange(origins, from, Math.min(origins.length, from + LINEUP_ROW));
            lineUpShot(context, world, server, landing.getX(), z, row, false, "shores-army-origins-" + shot);
        }
        var others = new TakenOrigin[] { TakenOrigin.OVERWORLD, TakenOrigin.CATHEDRAL, TakenOrigin.DEPTHS, TakenOrigin.PALACE, TakenOrigin.MONASTERY };
        lineUpShot(context, world, server, landing.getX(), z, others, true, "shores-army-origins-other");
    }

    private static void lineUpShot(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, int middleX, int z,
                                   TakenOrigin[] row, boolean other, String name)
    {
        int x0 = middleX - (row.length - 1) * LINEUP_SPACING / 2;
        server.runOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            level.getEntities(VoidHeartEntities.TAKEN, new AABB(x0 - 6, 0, z - 6, x0 + row.length * LINEUP_SPACING + 6, 320, z + 6), Taken::isAlive)
                    .forEach(Taken::discard);
            for (int index = 0; index < row.length; index++)
            {
                int x = x0 + index * LINEUP_SPACING;
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                var taken = VoidHeartEntities.TAKEN.create(level, EntitySpawnReason.COMMAND);
                taken.snapTo(x + 0.5, y, z + 0.5, 0, 0);
                taken.setYHeadRot(0);
                taken.setYBodyRot(0);
                taken.setOrigin(row[index], other);
                taken.setNoAi(true);
                // Two of the other weapons raised: a chop and a couched thrust
                if (other && (index == 1 || index == 2))
                    taken.setAggressive(true);
                level.addFreshEntity(taken);
            }
        });
        int y = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getHeight(Heightmap.Types.WORLD_SURFACE, middleX, z));
        frame(context, world, server, middleX + 0.5, y + 0.6, z + LINEUP_DISTANCE + 0.5, middleX + 0.5, y + 1.1, z + 0.5);
        expectLineup(context, x0, z, row, other);
        context.takeScreenshot(name);
    }

    /** Waits for the client to see a Taken at every place of a row, then checks each wears its origin and carries its weapon there. */
    private static void expectLineup(ClientGameTestContext context, int x0, int z, TakenOrigin[] row, boolean other)
    {
        waitForClient(context, CHUNK_TIMEOUT_TICKS, "The client should see a Taken at every place of the lineup", minecraft ->
        {
            for (int index = 0; index < row.length; index++)
            {
                if (lineupAt(minecraft, x0 + index * LINEUP_SPACING, z) == null)
                    return false;
            }
            return true;
        });
        String wrong = context.computeOnClient(minecraft ->
        {
            var found = new StringBuilder();
            for (int index = 0; index < row.length; index++)
            {
                var taken = lineupAt(minecraft, x0 + index * LINEUP_SPACING, z);
                var weapon = row[index].weapon(other);
                if (taken.origin() != row[index] || taken.weapon() != weapon)
                    found.append(" place ").append(index).append(" shows ").append(taken.origin()).append(" with ").append(taken.weapon())
                            .append(" for ").append(row[index]).append(" with ").append(weapon).append(';');
            }
            return found.toString();
        });
        expect(wrong.isEmpty(), "Every Taken of the lineup should wear its origin and carry its weapon on the client:" + wrong);
    }

    /** The Taken the client sees nearest a lineup place, or null. */
    private static @Nullable Taken lineupAt(Minecraft minecraft, int x, int z)
    {
        var spot = new Vec3(x + 0.5, 0, z + 0.5);
        return minecraft.level.getEntitiesOfClass(Taken.class, new AABB(x, 0, z, x + 1, 320, z + 1), Taken::isAlive).stream()
                .min(java.util.Comparator.comparingDouble(taken -> Math.hypot(taken.getX() - spot.x, taken.getZ() - spot.z))).orElse(null);
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, String name,
                              double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        frame(context, world, server, feetX, feetY, feetZ, x, y, z);
        context.takeScreenshot(name);
    }

    private static void frame(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server,
                              double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.waitTicks(SETTLE_TICKS);
    }
}
