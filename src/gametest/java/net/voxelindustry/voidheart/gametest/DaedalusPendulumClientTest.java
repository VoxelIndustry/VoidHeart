package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.daedalus.PendulumEyeBlock;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import net.voxelindustry.voidheart.common.content.mob.Pendulum;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMobSpawner;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusPendulum.Well;
import net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing;
import net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing.Phase;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Stairwell's warden. A stairwell district's Pendulum hangs over the well of one of its atriums, bound to it, in no garrison and never an elite. A
 * player in survival on a walkway sees it draw back to the far side of the well and hang there, its eye turned on them and its shadow on their walkway,
 * with nothing yet done to them; then it swings across, lashes their walkway and hurts them. Climbing to another walkway, the player hears its winch
 * take it up or down to theirs; going round to a walkway across the other way, it turns its swing to face them; through all of it, it never leaves its
 * atrium.
 * <p>
 * Over a pit dug in open ground, it lashes one end and then the other: the player at one end is hurt and shoved toward the pit, and a husk at the other
 * end is struck and shoved too, mobs being swept as players are. Still for a beat at the player's end after its lash, it hangs in their reach and their
 * blow lands. Slain by the player, it drops seething steel and its eye, and is remembered; the eye set down opens and lights while powered, and drops
 * itself when broken.
 */
public class DaedalusPendulumClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int ARRIVAL_TICKS       = 40;
    private static final String DAEDALUS         = "voidheart:daedalus";
    private static final String GARRISON_TAG     = "voidheart_garrison/";

    /** Long enough for it to draw back, swing, lash, beat and tell again: one whole round of its swing and some. */
    private static final int ROUND_TICKS = 200;
    /** How long a winch over a few floors may take. */
    private static final int WINCH_WAIT_TICKS = 600;
    /** The least its lash must take from a player without armour. */
    private static final float LASH_HURT = 10;
    /** How far its shove must carry a husk on open ground. */
    private static final double SHOVE_DISTANCE = 0.5;

    /** The pit on the flat arena: a well eight blocks square, two deep, walkways round it on the grass. */
    private static final int PIT_MIN = -4;
    private static final int PIT_MAX = 3;
    private static final int PIT_DEPTH = 2;
    private static final int RING = 4;
    private static final int CEILING = FLAT_GROUND + 13;
    private static final Well PIT = new Well(PIT_MIN, PIT_MIN, PIT_MAX, PIT_MAX, CEILING - 1, FLAT_GROUND - PIT_DEPTH, List.of(FLAT_GROUND), RING);
    /** The player on the walkway east of the pit and a husk on the one west of it, both on the pit's middle row. */
    private static final double EAST_X = PIT_MAX + 3.5;
    private static final double WEST_X = PIT_MIN - 2.5;
    private static final double ROW_Z  = 0.5;

    private static final BlockPos EYE = new BlockPos(-8, FLAT_FEET, 10);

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
                GameTestKit.hideGui(context, true);

                // In a stairwell district's atrium
                server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
                server.runCommand("execute as @a run voidheart daedalus warden stairwell");
                context.waitTicks(ARRIVAL_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The stairwell's atrium should have its Pendulum",
                        minecraft -> !DaedalusWardensClientTest.wardensNear(minecraft, VoidHeartEntities.PENDULUM).isEmpty());
                checkPost(context, server);
                checkTell(context, server);
                checkWinch(context, server);
                checkTurn(context, server);
                server.runCommand("gamemode creative @a");
                server.runCommand("execute as @a run voidheart daedalus leave");
                context.waitTicks(10);
                server.runCommand("effect clear @a");

                // Over a pit on open ground
                clearArea(server, 0);
                clearScene(server);
                digPit(server);
                checkSweep(context, server);
                checkBeat(context, server);
                server.runCommand("gamemode creative @a");
                clearScene(server);
                fillPit(server);
                clearArea(server, 0);
                DaedalusWardensClientTest.checkSlain(context, server, VoidHeartEntities.PENDULUM, "pendulum", 260, 16, "voidheart:seething_steel_ingot",
                        "voidheart:pendulum_eye");
                checkEye(context, server);

                server.runCommand("gamemode creative @a");
                server.runCommand("effect clear @a");
            }
            finally
            {
                GameTestKit.restoreClient(context, server, saved);
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Its atrium in a stairwell district
    // ---------------------------------------------------------------------------------------------

    private static Pendulum pendulum(MinecraftServer minecraft)
    {
        var found = DaedalusWardensClientTest.wardensNear(minecraft, VoidHeartEntities.PENDULUM);
        expect(!found.isEmpty(), "The Pendulum should hang near the player");
        return (Pendulum) found.getFirst();
    }

    private static void expectInAtrium(Pendulum pendulum, String when)
    {
        var well = pendulum.well();
        expect(well != null && well.holds(pendulum.getX(), pendulum.getY(), pendulum.getZ()), "The Pendulum should stay in its atrium " + when + ", is at "
                                                                                               + pendulum.position());
        expect(pendulum.getX() >= well.minX() - 0.01 && pendulum.getX() <= well.maxX() + 1.01 && pendulum.getZ() >= well.minZ() - 0.01
               && pendulum.getZ() <= well.maxZ() + 1.01, "The Pendulum should hang over its well " + when + ", is at " + pendulum.position());
    }

    /** It hangs over its well in no garrison, counted with the district's mobs and never an elite; above it its winch, down to it its chain. */
    private static void checkPost(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var found = DaedalusWardensClientTest.wardensNear(minecraft, VoidHeartEntities.PENDULUM);
            expect(found.size() == 1, "A stairwell district should have one Pendulum near the atrium it keeps, found " + found.size());
            var pendulum = (Pendulum) found.getFirst();
            expect(pendulum.entityTags().contains(DaedalusMobSpawner.TRACKED_TAG), "The Pendulum should be counted with the district's mobs");
            expect(pendulum.entityTags().stream().noneMatch(tag -> tag.startsWith(GARRISON_TAG)), "The Pendulum should join no garrison, its tags are "
                                                                                                    + pendulum.entityTags());
            expect(!EliteMobs.isElite(pendulum), "The Pendulum should never be an elite");
            expect(pendulum.well() != null, "The Pendulum should be bound to its atrium's well");
            expect(pendulum.phase() == Phase.REST, "With only a player in creative about, the Pendulum should hang at rest, is " + pendulum.phase());
            expectInAtrium(pendulum, "at rest");
        });
        context.waitTicks(10);
        context.takeScreenshot("daedalus-warden-pendulum-post");

        // Up its chain to the winch under the ceiling
        var at = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var anchor = pendulum(minecraft).anchor();
            return new double[] { player.getX(), player.getY(), player.getZ(), anchor.x(), anchor.y(), anchor.z() };
        });
        server.runCommand("execute in " + DAEDALUS + " run tp @a " + aimedPose(at[0], at[1], at[2], at[3], at[4] - 1, at[5]));
        context.waitTicks(5);
        context.takeScreenshot("pendulum-chain");
        // Close under the winch, flying in the well
        server.runCommand("execute in " + DAEDALUS + " run tp @a " + aimedPose(at[3] + 3.5, at[4] - 5, at[5] + 3.5, at[3], at[4] - 0.4, at[5]));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        context.waitTicks(5);
        context.takeScreenshot("pendulum-winch");
    }

    /** Only the Pendulum is left to strike the player in its atrium: the district's garrisons and waves are put down. */
    private static void clearOthers(TestServerContext server)
    {
        server.runCommand("execute in " + DAEDALUS + " as @a at @s run kill @e[type=!player,type=!voidheart:pendulum,distance=..160]");
    }

    /** A walkway to stand on beside the well, on one of its floors and sides, or null if it is blocked there. */
    private static @Nullable Vec3 walkway(ServerLevel level, Well well, int floor, int axis, int side)
    {
        for (double out : new double[] { 1.5, 2.5 })
        {
            double along = well.centre(axis) + side * (well.half(axis) + out);
            double x = axis == PendulumSwing.ALONG_X ? along : well.centreX();
            double z = axis == PendulumSwing.ALONG_Z ? along : well.centreZ();
            double y = well.floors().get(floor) + 1;
            var feet = BlockPos.containing(x, y, z);
            if (level.getBlockState(feet.below()).isAir())
                continue;
            if (level.noCollision(EntityTypes.PLAYER.getDimensions().makeBoundingBox(x, y, z)))
                return new Vec3(x, y, z);
        }
        return null;
    }

    /** Stands the player on a walkway facing the Pendulum. */
    private static void standOn(ClientGameTestContext context, TestServerContext server, Vec3 spot)
    {
        var look = server.computeOnServer(minecraft -> pendulum(minecraft).position());
        server.runCommand("execute in " + DAEDALUS + " run tp @a " + aimedPose(spot.x, spot.y, spot.z, look.x, look.y + 1, look.z));
        context.waitTicks(2);
    }

    /**
     * In survival on its walkway, the player sees it draw back across the well and hang there, eye and shadow on them, with nothing yet done; then its
     * swing and lash hurt them.
     */
    private static void checkTell(ClientGameTestContext context, TestServerContext server)
    {
        var spot = server.computeOnServer(minecraft ->
        {
            var pendulum = pendulum(minecraft);
            var well = pendulum.well();
            var level = VoidDaedalus.level(minecraft);
            int floor = pendulum.swing().floor();
            for (int axis : new int[] { PendulumSwing.ALONG_X, PendulumSwing.ALONG_Z })
            {
                for (int side : new int[] { 1, -1 })
                {
                    var found = walkway(level, well, floor, axis, side);
                    if (found != null)
                        return found;
                }
            }
            return null;
        });
        expect(spot != null, "The Pendulum's walkway should have room to stand beside the well");
        standOn(context, server, spot);
        clearOthers(server);
        server.runCommand("gamemode survival @a");
        server.runOnServer(GameTestKit::heal);

        waitFor(context, server, ROUND_TICKS, "The Pendulum should draw back and hang, telling its swing", minecraft -> pendulum(minecraft).phase() == Phase.TELL);
        server.runOnServer(minecraft ->
        {
            var pendulum = pendulum(minecraft);
            var player = player(minecraft);
            expect(player.getHealth() == player.getMaxHealth(), "Nothing should be done to the player while it tells, health " + player.getHealth());
            var well = pendulum.well();
            int axis = pendulum.axis();
            double hung = (axis == PendulumSwing.ALONG_X ? pendulum.getX() : pendulum.getZ()) - well.centre(axis);
            double stands = (axis == PendulumSwing.ALONG_X ? player.getX() : player.getZ()) - well.centre(axis);
            expect(hung * stands < 0 && Math.abs(hung) > well.half(axis) * 0.5, "The Pendulum should hang drawn back across the well from the player, "
                                                                                    + hung + " against " + stands);
            expectInAtrium(pendulum, "while it tells");
        });
        int pendulumId = server.computeOnServer(minecraft -> pendulum(minecraft).getId());
        waitForClient(context, 10, "The client should see it tell", minecraft -> ((Pendulum) minecraft.level.getEntity(pendulumId)).phase() == Phase.TELL);
        context.waitTicks(PendulumSwing.TELL_TICKS / 2);
        context.takeScreenshot("pendulum-tell");
        // Down at the walkway behind them, where its shadow lies
        var feet = server.computeOnServer(minecraft -> player(minecraft).position());
        var toward = server.computeOnServer(minecraft -> pendulum(minecraft).position());
        var back = new Vec3(feet.x - toward.x, 0, feet.z - toward.z).normalize().scale(2);
        server.runCommand("execute in " + DAEDALUS + " run tp @a " + aimedPose(feet.x, feet.y, feet.z, feet.x + back.x, feet.y, feet.z + back.z));
        context.waitTicks(1);
        context.takeScreenshot("pendulum-tell-shadow");
        String behind = aimedPose(feet.x, feet.y, feet.z, feet.x + back.x, feet.y, feet.z + back.z);
        standOn(context, server, spot);

        waitFor(context, server, PendulumSwing.TELL_TICKS + 60, "The Pendulum should swing across", minecraft -> pendulum(minecraft).phase() == Phase.SWING);
        context.waitTicks(8);
        context.takeScreenshot("pendulum-swing");
        waitFor(context, server, 60, "The Pendulum's lash should hurt the player on its walkway",
                minecraft -> player(minecraft).getHealth() <= player(minecraft).getMaxHealth() - LASH_HURT);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).getLastHurtByMob() == pendulum(minecraft), "The blow should be the Pendulum's");
            expectInAtrium(pendulum(minecraft), "after its lash");
        });
        context.takeScreenshot("pendulum-lash");
        server.runOnServer(GameTestKit::heal);
        // The same look down the walkway with no shadow on it, to weigh the tell's against
        waitFor(context, server, 40, "The Pendulum should come to its beat", minecraft -> pendulum(minecraft).phase() == Phase.BEAT);
        server.runCommand("execute in " + DAEDALUS + " run tp @a " + behind);
        context.waitTicks(1);
        context.takeScreenshot("pendulum-walkway-unshadowed");
    }

    /** On another walkway up or down the well, the player hears the winch take it to their floor. */
    private static void checkWinch(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        int[] floors = new int[2];
        var spot = server.computeOnServer(minecraft ->
        {
            var pendulum = pendulum(minecraft);
            var well = pendulum.well();
            var level = VoidDaedalus.level(minecraft);
            int from = pendulum.swing().floor();
            floors[0] = from;
            for (int to : new int[] { from + 1, from - 1, from + 2, from - 2 })
            {
                if (to < 0 || to >= well.floors().size())
                    continue;
                for (int axis : new int[] { pendulum.axis(), 1 - pendulum.axis() })
                {
                    for (int side : new int[] { 1, -1 })
                    {
                        var found = walkway(level, well, to, axis, side);
                        if (found != null)
                        {
                            floors[1] = to;
                            return found;
                        }
                    }
                }
            }
            return null;
        });
        expect(spot != null, "The Pendulum's atrium should have another walkway with room to stand");
        standOn(context, server, spot);
        clearOthers(server);
        waitFor(context, server, ROUND_TICKS, "The Pendulum should take its winch toward the player's walkway", minecraft -> pendulum(minecraft).phase() == Phase.WINCH);
        context.waitTicks(PendulumSwing.WINCH_PER_FLOOR / 2);
        context.takeScreenshot("pendulum-winching");
        int target = server.computeOnServer(minecraft -> pendulum(minecraft).well().floors().get(floors[1]));
        waitFor(context, server, WINCH_WAIT_TICKS, "The Pendulum should reach the player's walkway, floor " + target,
                minecraft -> pendulum(minecraft).swing().floor() == floors[1] && pendulum(minecraft).phase() != Phase.WINCH);
        server.runOnServer(minecraft ->
        {
            expect(pendulum(minecraft).floorY() == target, "The Pendulum should hang at the player's walkway, at " + pendulum(minecraft).floorY());
            expectInAtrium(pendulum(minecraft), "after its winch");
        });
    }

    /** Round on a walkway across the other way, the player sees it turn its swing to face them. */
    private static void checkTurn(ClientGameTestContext context, TestServerContext server)
    {
        int[] axes = new int[1];
        var spot = server.computeOnServer(minecraft ->
        {
            var pendulum = pendulum(minecraft);
            axes[0] = pendulum.axis();
            int other = 1 - pendulum.axis();
            var level = VoidDaedalus.level(minecraft);
            for (int side : new int[] { 1, -1 })
            {
                var found = walkway(level, pendulum.well(), pendulum.swing().floor(), other, side);
                if (found != null)
                    return found;
            }
            return null;
        });
        expect(spot != null, "The Pendulum's walkway should have room to stand across its swing");
        standOn(context, server, spot);
        waitFor(context, server, ROUND_TICKS + PendulumSwing.TURN_TICKS, "The Pendulum should turn its swing toward the player",
                minecraft -> pendulum(minecraft).phase() == Phase.TURN || pendulum(minecraft).axis() != axes[0]);
        context.waitTicks(PendulumSwing.TURN_TICKS / 2);
        context.takeScreenshot("pendulum-turn");
        waitFor(context, server, ROUND_TICKS, "The Pendulum should swing across the other way",
                minecraft -> pendulum(minecraft).axis() != axes[0] && pendulum(minecraft).phase() == Phase.TELL);
        server.runOnServer(minecraft -> expectInAtrium(pendulum(minecraft), "after its turn"));
        context.takeScreenshot("pendulum-turned-tell");
    }

    // ---------------------------------------------------------------------------------------------
    // Over a pit on open ground
    // ---------------------------------------------------------------------------------------------

    private static void digPit(TestServerContext server)
    {
        server.runCommand("fill " + PIT_MIN + " " + (FLAT_GROUND - PIT_DEPTH + 1) + " " + PIT_MIN + " " + PIT_MAX + " " + FLAT_GROUND + " " + PIT_MAX + " air");
        // A ceiling for its winch to hang from
        server.runCommand("fill -2 " + CEILING + " -2 2 " + CEILING + " 2 voidheart:voidstone_polished");
    }

    private static void fillPit(TestServerContext server)
    {
        server.runCommand("fill " + PIT_MIN + " " + (FLAT_GROUND - PIT_DEPTH + 1) + " " + PIT_MIN + " " + PIT_MAX + " " + (FLAT_GROUND - 1) + " " + PIT_MAX + " dirt");
        server.runCommand("fill -2 " + CEILING + " -2 2 " + CEILING + " 2 air");
    }

    private static Pendulum pitPendulum(MinecraftServer minecraft)
    {
        return first(minecraft, VoidHeartEntities.PENDULUM);
    }

    private static Husk husk(MinecraftServer minecraft)
    {
        return first(minecraft, EntityTypes.HUSK);
    }

    /**
     * It lashes the player's end and then the husk's: each is struck and shoved toward the pit.
     */
    private static void checkSweep(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, EAST_X, FLAT_FEET, ROW_Z);
        server.runOnServer(minecraft ->
        {
            var pendulum = spawn(minecraft, VoidHeartEntities.PENDULUM, 0, FLAT_FEET, 0);
            pendulum.setPersistenceRequired();
            pendulum.bind(PIT, 0);
            var husk = spawn(minecraft, EntityTypes.HUSK, WEST_X, FLAT_FEET, ROW_Z);
            husk.setPersistenceRequired();
            // It keeps its AI, so a shove still carries it, but can't walk off
            husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        });
        server.runCommand("gamemode survival @a");
        server.runOnServer(GameTestKit::heal);
        server.runCommand("tp @a " + aimedPose(EAST_X, FLAT_FEET, ROW_Z, 0, FLAT_FEET + 1, ROW_Z));

        // Its tell on open ground, where its shadow on the player's walkway shows against the grass
        waitFor(context, server, ROUND_TICKS, "The Pendulum should tell its swing at the player", minecraft -> pitPendulum(minecraft).phase() == Phase.TELL);
        context.waitTicks(PendulumSwing.TELL_TICKS / 2);
        server.runCommand("tp @a " + aimedPose(EAST_X, FLAT_FEET, ROW_Z, PIT_MAX + 1, FLAT_FEET, ROW_Z));
        context.waitTicks(1);
        context.takeScreenshot("pendulum-pit-tell-shadow");
        server.runCommand("tp @a " + aimedPose(EAST_X, FLAT_FEET, ROW_Z, 0, FLAT_FEET + 1, ROW_Z));

        double[] before = new double[1];
        waitFor(context, server, ROUND_TICKS, "The Pendulum should lash the player at the pit's east end",
                minecraft -> player(minecraft).getHealth() <= player(minecraft).getMaxHealth() - LASH_HURT);
        context.waitTicks(8);
        double shoved = context.computeOnClient(minecraft -> minecraft.player.getX());
        expect(shoved < EAST_X - SHOVE_DISTANCE, "The lash should shove the player toward the pit, stands at x " + shoved);
        server.runOnServer(minecraft ->
        {
            heal(minecraft);
            before[0] = husk(minecraft).getX();
            expect(husk(minecraft).getHealth() == husk(minecraft).getMaxHealth(), "The husk at the far end should not be struck by the near end's lash");
        });
        // Back on the walkway, out of the pit, for its swing to the other end
        server.runCommand("tp @a " + aimedPose(EAST_X + 1, FLAT_FEET, ROW_Z, WEST_X, FLAT_FEET + 1, ROW_Z));

        waitFor(context, server, ROUND_TICKS, "The Pendulum should lash the husk at the pit's west end too", minecraft -> husk(minecraft).getHealth() < husk(minecraft).getMaxHealth());
        context.takeScreenshot("pendulum-sweeps-husk");
        context.waitTicks(8);
        server.runOnServer(minecraft ->
        {
            var husk = husk(minecraft);
            expect(husk.getLastHurtByMob() == pitPendulum(minecraft), "The husk's blow should be the Pendulum's");
            expect(husk.getX() > before[0] + SHOVE_DISTANCE, "The lash should shove the husk toward the pit, from x " + before[0] + " to " + husk.getX());
        });
    }

    /** Still for a beat at the player's end after its lash, it hangs where their blow reaches it. */
    private static void checkBeat(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=minecraft:husk]");
        server.runOnServer(GameTestKit::heal);
        server.runCommand("tp @a " + aimedPose(EAST_X, FLAT_FEET, ROW_Z, 0, FLAT_FEET + 1, ROW_Z));
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        waitFor(context, server, ROUND_TICKS * 2, "The Pendulum should come to its beat at the player's end", minecraft ->
        {
            var pendulum = pitPendulum(minecraft);
            return pendulum.phase() == Phase.BEAT && pendulum.getX() > 0;
        });
        context.takeScreenshot("pendulum-beat");
        float health = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var pendulum = pitPendulum(minecraft);
            // Its lash may have shoved them into the pit, and set them sliding
            player.connection.teleport(new PositionMoveRotation(new Vec3(EAST_X, FLAT_FEET, ROW_Z), Vec3.ZERO, 0, 0), Relative.ROTATION);
            expect(player.isWithinEntityInteractionRange(pendulum, 0), "The Pendulum should hang in the player's reach at its beat, " + player.position()
                                                                       + " against " + pendulum.position());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
            return pendulum.getHealth();
        });
        // Struck as a player would, through its crosshair and the attack key, while it is still at its beat
        var end = new Vec3(EAST_X, FLAT_FEET, ROW_Z);
        for (int tick = 0; ; tick++)
        {
            String moving = context.computeOnClient(minecraft -> minecraft.player.position().distanceTo(end) < 0.05
                                                                 && minecraft.player.getDeltaMovement().horizontalDistance() < 0.01 ? null
                    : minecraft.player.position() + " moving " + minecraft.player.getDeltaMovement());
            if (moving == null)
                break;
            if (tick >= 10)
                throw new AssertionError("The player should stand still at their end before striking, is at " + moving);
            context.waitTicks(1);
        }
        int pendulumId = server.computeOnServer(minecraft -> pitPendulum(minecraft).getId());
        context.runOnClient(minecraft ->
        {
            var pendulum = minecraft.level.getEntity(pendulumId);
            minecraft.player.lookAt(EntityAnchorArgument.Anchor.EYES, pendulum.getBoundingBox().getCenter());
        });
        waitForClient(context, 5, "The player should have the Pendulum under their crosshair at its beat",
                minecraft -> minecraft.crosshairPickEntity != null && minecraft.crosshairPickEntity.getId() == pendulumId);
        server.runOnServer(minecraft -> expect(pitPendulum(minecraft).phase() == Phase.BEAT, "The Pendulum should still be at its beat when struck"));
        context.getInput().pressKey(options -> options.keyAttack);
        String swung = context.computeOnClient(minecraft -> "swinging " + minecraft.player.isSwinging() + ", hit " + minecraft.hitResult.getType() + ", holds "
                                                            + minecraft.player.getMainHandItem() + ", mode " + minecraft.gameMode.getPlayerMode());
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var pendulum = pitPendulum(minecraft);
            expect(pendulum.getHealth() < health, "The player's blow should land at its beat, health " + pendulum.getHealth() + " of " + health + ", phase "
                                                  + pendulum.phase() + ", player at " + player.position() + ", pendulum at " + pendulum.position() + ", client "
                                                  + swung);
        });
        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            // Struck by the player, a /kill would count as their slaying it
            pitPendulum(minecraft).discard();
        });
        server.runCommand("effect clear @a minecraft:resistance");
    }

    // ---------------------------------------------------------------------------------------------
    // The eye
    // ---------------------------------------------------------------------------------------------

    private static void checkEye(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + EYE.getX() + " " + EYE.getY() + " " + EYE.getZ() + " voidheart:pendulum_eye[facing=east]");
        context.waitTicks(3);
        aimFrom(context, server, EYE.getX() + 2.2, FLAT_FEET + 0.2, EYE.getZ() + 1.3, EYE.getX() + 0.5, FLAT_FEET + 0.5, EYE.getZ() + 0.5, 5);
        context.takeScreenshot("pendulum-eye");

        // Powered, its eye opens and lights
        server.runCommand("setblock " + EYE.getX() + " " + EYE.getY() + " " + (EYE.getZ() - 1) + " redstone_block");
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var state = minecraft.overworld().getBlockState(EYE);
            expect(state.getValue(PendulumEyeBlock.POWERED), "The eye should open while powered");
            expect(state.getLightEmission() == 7, "The open eye should light, gives " + state.getLightEmission());
        });
        context.takeScreenshot("pendulum-eye-open");
        server.runCommand("setblock " + EYE.getX() + " " + EYE.getY() + " " + (EYE.getZ() - 1) + " air");
        context.waitTicks(3);
        server.runOnServer(minecraft -> expect(!minecraft.overworld().getBlockState(EYE).getValue(PendulumEyeBlock.POWERED), "The eye should shut unpowered"));

        // Broken with a pickaxe, it drops itself
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            expect(player.gameMode.destroyBlock(EYE), "The player should break the eye");
        });
        waitFor(context, server, 20, "The broken eye should drop itself",
                minecraft -> DaedalusWardensClientTest.items(minecraft, new AABB(EYE).inflate(3)).getOrDefault("voidheart:pendulum_eye", 0) == 1);
        server.runCommand("kill @e[type=minecraft:item]");
        server.runCommand("gamemode creative @a");

        // In the hand and the inventory
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartBlocks.PENDULUM_EYE)));
        context.waitFor(minecraft -> minecraft.player.getMainHandItem().is(VoidHeartBlocks.PENDULUM_EYE.asItem()), 40);
        hideGui(context, false);
        aimFrom(context, server, 0.5, FLAT_FEET + 2, 14.5, 0.5, FLAT_FEET + 4, 30, 6);
        context.takeScreenshot("pendulum-eye-in-hand");
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(5);
        context.takeScreenshot("pendulum-eye-inventory");
        context.setScreen(() -> null);
        hideGui(context, true);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
    }
}
