package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.monastery.GustCycle;
import net.voxelindustry.voidheart.common.content.monastery.Lammergeier;
import net.voxelindustry.voidheart.common.content.monastery.LammergeierFlight;
import net.voxelindustry.voidheart.common.content.monastery.LammergeierFlight.Phase;
import net.voxelindustry.voidheart.common.content.monastery.MonasteryContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMobSpawner;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * The Windward Monastery's Lammergeier: soaring, seen from beside and below with its shadow on the ground; spotting a player in the open, lining up, diving,
 * seizing them, carrying them up and letting them fall, then landing by them to feed and pecking them; letting go at once when struck while it carries; carrying
 * its catch out over the void when it chooses to; never diving on a player under a roof, nor in a wall's lee during a gust; lining up upwind of a gust and
 * diving faster with it; and in a real monastery, one circling where its plan puts it.
 */
public class LammergeierClientTest implements FabricClientGameTest
{
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int SOUND_DRAWS = 200;
    private static final int MAX_SEARCH = 96;
    /** How high over its terrace the birds of these scenes circle. */
    private static final int HOVER = 12;
    /** How long a sheltered player is watched for a dive that must not come. */
    private static final int SHELTER_WATCH = 200;

    private static final Set<Identifier> HEARD = ConcurrentHashMap.newKeySet();

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            Runnable waitForChunks = () ->
            {
                context.waitTicks(CHUNK_ARRIVAL_TICKS);
                world.getConnection().waitForChunksRender(true, CHUNK_TIMEOUT_TICKS);
            };
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            server.runCommand("difficulty normal");
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule advance_weather false");
            server.runCommand("gamerule spawn_mobs false");
            // So what the grab, the fall and the pecks take shows in the player's health
            server.runCommand("gamerule natural_health_regeneration false");
            context.waitTicks(10);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
            context.runOnClient(LammergeierClientTest::checkSoundsResolve);

            looks(context, server, waitForChunks);
            double calmDive = hunt(context, server, waitForChunks);
            struck(context, server, waitForChunks);
            overVoid(context, server, waitForChunks);
            underRoof(context, server, waitForChunks);
            gust(context, server, waitForChunks, calmDive);
            waitHeard(context, List.of(VoidHeartSounds.LAMMERGEIER_DIVE, VoidHeartSounds.LAMMERGEIER_SEIZE, VoidHeartSounds.LAMMERGEIER_PECK,
                    VoidHeartSounds.LAMMERGEIER_CRY), "the Lammergeier's scenes");

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            inMonastery(context, server, seed, waitForChunks);

            server.runCommand("gamemode spectator @a");
            server.runCommand("effect clear @a");
            server.runCommand("clear @a");
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(VoidHeartSounds.LAMMERGEIER.ambient(), VoidHeartSounds.LAMMERGEIER.hurt(), VoidHeartSounds.LAMMERGEIER.death(),
                VoidHeartSounds.LAMMERGEIER.step(), VoidHeartSounds.LAMMERGEIER_CRY, VoidHeartSounds.LAMMERGEIER_DIVE, VoidHeartSounds.LAMMERGEIER_SEIZE,
                VoidHeartSounds.LAMMERGEIER_PECK);
    }

    private static void checkSoundsResolve(Minecraft minecraft)
    {
        var random = RandomSource.create(11);
        for (var event : sounds())
        {
            var events = minecraft.getSoundManager().getSoundEvent(event.location());
            if (events == null)
                throw new AssertionError("The client does not know the sound " + event.location());
            var files = new java.util.HashSet<Identifier>();
            for (int draw = 0; draw < SOUND_DRAWS; draw++)
                files.add(events.getSound(random).getPath());
            for (var file : files)
            {
                if (minecraft.getResourceManager().getResource(file).isEmpty())
                    throw new AssertionError(event.location() + " picks the missing file " + file);
            }
        }
    }

    private static void waitHeard(ClientGameTestContext context, List<SoundEvent> events, String where)
    {
        for (int tick = 0; tick < 40; tick++)
        {
            if (events.stream().allMatch(event -> HEARD.contains(event.location())))
                return;
            context.waitTick();
        }
        var missing = events.stream().map(SoundEvent::location).filter(location -> !HEARD.contains(location)).toList();
        throw new AssertionError("Never heard " + missing + " during " + where);
    }

    // Benches ------------------------------------------------------------------------------------------------------------------------

    /** A square terrace of flagstones high in the sky, with nothing under it for well over the bird's void depth. */
    private static void pad(ServerLevel level, BlockPos o, int radius)
    {
        for (int x = -radius; x <= radius; x++)
        {
            for (int z = -radius; z <= radius; z++)
                level.setBlockAndUpdate(o.offset(x, -1, z), MonasteryContent.PILLAR_FLAGSTONES.defaultBlockState());
        }
    }

    /** A bird circling {@link #HOVER} over the terrace at {@code o}, starting on its circle. */
    private static Lammergeier bird(ServerLevel level, BlockPos o, double startX, double startZ)
    {
        var bird = VoidHeartEntities.LAMMERGEIER.create(level, EntitySpawnReason.COMMAND);
        if (bird == null)
            throw new AssertionError("No lammergeier could be made");
        bird.snapTo(o.getX() + 0.5 + startX, o.getY() + HOVER, o.getZ() + 0.5 + startZ, 0, 0);
        bird.setHome(new Vec3(o.getX() + 0.5, o.getY() + HOVER, o.getZ() + 0.5));
        bird.setPersistenceRequired();
        level.addFreshEntity(bird);
        return bird;
    }

    private static Lammergeier bird(MinecraftServer minecraft, int id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof Lammergeier bird) || !bird.isAlive())
            throw new AssertionError("The lammergeier " + id + " is gone");
        return bird;
    }

    private static ServerPlayer player(MinecraftServer minecraft)
    {
        return minecraft.getPlayerList().getPlayers().getFirst();
    }

    /** Stands the player on the terrace in survival, at full health. */
    private static void standPlayer(ClientGameTestContext context, TestServerContext server, BlockPos at, Vec3 facing)
    {
        look(server, at.getX() + 0.5, at.getY() + EYE_HEIGHT, at.getZ() + 0.5, facing.x, facing.y, facing.z);
        server.runCommand("gamemode survival @a");
        server.runCommand("effect clear @a");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setHealth(player.getMaxHealth());
            player.getFoodData().setFoodLevel(20);
        });
        context.waitTicks(5);
    }

    private static boolean landed(MinecraftServer minecraft, BlockPos terrace)
    {
        var player = player(minecraft);
        return !player.isPassenger() && player.getY() - terrace.getY() < 0.05 && player.onGround();
    }

    private static void heal(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setHealth(player.getMaxHealth());
        });
    }

    private static void cleanUp(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            if (player.isPassenger())
                player.stopRiding();
        });
        server.runCommand("gamemode spectator @a");
        server.runCommand("effect clear @a");
        server.runCommand("kill @e[type=!player]");
        context.runOnClient(minecraft -> minecraft.setCameraEntity(minecraft.player));
        context.waitTicks(2);
    }

    private static Phase phase(TestServerContext server, int id)
    {
        return server.computeOnServer(minecraft -> bird(minecraft, id).phase());
    }

    /** Waits for its phase, failing on the way if it reaches a phase it should not. */
    private static void waitPhase(ClientGameTestContext context, TestServerContext server, int id, Phase wanted, int limit)
    {
        for (int tick = 0; tick < limit; tick++)
        {
            if (phase(server, id) == wanted)
                return;
            context.waitTick();
        }
        throw new AssertionError("The lammergeier never reached " + wanted + ", still " + phase(server, id));
    }

    // Looks --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos LOOKS = new BlockPos(900, 200, 0);

    /** Held soaring over a terrace: from beside, from below against the sky, and from above with its shadow on the flagstones. */
    private static void looks(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = LOOKS;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, 8);
            var bird = bird(level, o, 0, 0);
            bird.setNoAi(true);
            bird.snapTo(o.getX() + 0.5, o.getY() + 4, o.getZ() + 0.5, 90, 0);
            bird.setYBodyRot(90);
            bird.setYHeadRot(90);
            return bird.getId();
        });
        context.waitTicks(10);
        var at = server.computeOnServer(minecraft -> bird(minecraft, id).position().add(0, 0.5, 0));
        view(context, server, "lammergeier-side", at.add(1.5, 1.2, 6), at);
        view(context, server, "lammergeier-front", at.add(-6, 1.5, 1), at);
        view(context, server, "lammergeier-below", at.add(2, -3.5, 2.5), at);
        // Raised high, its shadow lies on the terrace under it
        server.runOnServer(minecraft -> bird(minecraft, id).snapTo(o.getX() + 0.5, o.getY() + HOVER, o.getZ() + 0.5, 90, 0));
        context.waitTicks(5);
        view(context, server, "lammergeier-shadow", new Vec3(o.getX() + 0.5, o.getY() + 5, o.getZ() + 7.5), new Vec3(o.getX() + 0.5, o.getY(), o.getZ() + 0.5));
        cleanUp(context, server);
    }

    // The hunt -----------------------------------------------------------------------------------------------------------------------

    private static final BlockPos HUNT = new BlockPos(960, 200, 0);

    /**
     * A player standing in the open is spotted, dived on and seized, carried eight to ten blocks up and dropped onto the terrace, hurt by the fall; the bird
     * lands by them, pecks them while they lie there, then rises back to its circle. Returns the fastest it flew in its calm dive.
     */
    private static double hunt(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = HUNT;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            // Wide enough that no void lies in reach of where it seizes them
            pad(level, o, LammergeierFlight.VOID_REACH + 6);
            var bird = bird(level, o, LammergeierFlight.CIRCLE_RADIUS, 0);
            bird.chooseVoid(false);
            bird.setNoAi(true);
            return bird.getId();
        });
        standPlayer(context, server, o, new Vec3(o.getX() + 9.5, o.getY() + HOVER, o.getZ() + 0.5));
        server.runOnServer(minecraft -> bird(minecraft, id).setNoAi(false));

        // It spots them by itself
        waitPhase(context, server, id, Phase.LINE_UP, 120);
        var start = server.computeOnServer(minecraft -> bird(minecraft, id).diveStart());
        look(server, o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() + 0.5, start.x, start.y, start.z);
        waitPhase(context, server, id, Phase.DIVE, LammergeierFlight.LINE_UP_TICKS + 10);
        double fastest = 0;
        boolean shot = false;
        for (int tick = 0; tick < LammergeierFlight.DIVE_TICKS + 5 && phase(server, id) == Phase.DIVE; tick++)
        {
            fastest = Math.max(fastest, server.computeOnServer(minecraft -> bird(minecraft, id).getDeltaMovement().length()));
            if (!shot && server.computeOnServer(minecraft -> bird(minecraft, id).distanceTo(player(minecraft))) < 6)
            {
                context.takeScreenshot("lammergeier-dive");
                shot = true;
            }
            context.waitTick();
        }
        var seizedPhase = phase(server, id);
        var riding = server.computeOnServer(minecraft -> player(minecraft).getVehicle() instanceof Lammergeier);
        System.out.println("[Lammergeier] dived from " + start + " at up to " + fastest + " a tick, then " + seizedPhase + ", the player riding it " + riding);
        if (seizedPhase != Phase.CARRY || !riding)
            throw new AssertionError("Its dive should end with the player seized and carried, not " + seizedPhase + " with the player riding " + riding);

        // Carried up, watched from the terrace's edge
        double seizedY = server.computeOnServer(minecraft -> player(minecraft).getY());
        float afterGrab = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        double highest = seizedY;
        boolean carryShot = false;
        for (int tick = 0; tick < LammergeierFlight.CARRY_TICKS + 10 && server.computeOnServer(minecraft -> player(minecraft).isPassenger()); tick++)
        {
            highest = Math.max(highest, server.computeOnServer(minecraft -> player(minecraft).getY()));
            if (!carryShot && highest - seizedY > 4)
            {
                // The player only draws as its own camera, so seen from in front of them, looking back up at them hanging under it
                context.runOnClient(minecraft ->
                {
                    minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                    minecraft.player.setXRot(25);
                    minecraft.player.xRotO = 25;
                });
                context.waitTicks(2);
                context.takeScreenshot(TestScreenshotOptions.of("lammergeier-carry").withSize(1280, 720));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                carryShot = true;
            }
            context.waitTick();
        }
        double climbed = highest - seizedY;
        System.out.println("[Lammergeier] carried the player " + climbed + " up, then let go in " + phase(server, id));
        if (climbed < LammergeierFlight.FEWEST_CLIMB - 1 || climbed > LammergeierFlight.MOST_CLIMB + 1)
            throw new AssertionError("It should carry its catch " + LammergeierFlight.FEWEST_CLIMB + " to " + LammergeierFlight.MOST_CLIMB + " up, not " + climbed);
        // Just let go, the server still holds the player on the ground they were seized from, so wait for their feet to reach the terrace
        waitFor(context, server, "the dropped player to land", minecraft -> landed(minecraft, o));
        context.waitTicks(3);
        float landedHealth = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        System.out.println("[Lammergeier] the grab left " + afterGrab + " health, the fall " + landedHealth);
        if (afterGrab >= 20 || landedHealth >= afterGrab)
            throw new AssertionError("Seizing should hurt, and so should the fall: " + afterGrab + " then " + landedHealth);

        // It comes down beside them and feeds, pecking while they lie in reach
        heal(server);
        waitFor(context, server, "it to land by its catch", minecraft ->
        {
            var bird = bird(minecraft, id);
            return bird.phase() == Phase.FEED && bird.distanceTo(player(minecraft)) < 3 && bird.getDeltaMovement().y > -0.05
                   && minecraft.overworld().getBlockState(bird.blockPosition().below()).isSolid() && bird.getY() - bird.blockPosition().getY() < 0.2;
        });
        var feeding = server.computeOnServer(minecraft -> bird(minecraft, id).position());
        view(context, server, "lammergeier-feeding", feeding.add(3.5, 1.6, 2.5), feeding.add(0, 0.4, 0));
        waitFor(context, server, "a peck", minecraft -> player(minecraft).getHealth() < player(minecraft).getMaxHealth());
        System.out.println("[Lammergeier] fed and pecked its catch down to " + server.computeOnServer(minecraft -> player(minecraft).getHealth()));
        // Out of its reach as a creative player, it feeds on and then rises back to its circle
        server.runCommand("gamemode creative @a");
        waitPhase(context, server, id, Phase.RISE, LammergeierFlight.FEED_TICKS + 20);
        waitPhase(context, server, id, Phase.CIRCLE, LammergeierFlight.LINE_UP_TICKS * 2 + 20);
        double height = server.computeOnServer(minecraft -> bird(minecraft, id).getY() - o.getY());
        System.out.println("[Lammergeier] back circling " + height + " over its terrace");
        cleanUp(context, server);
        return fastest;
    }

    // Struck -------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos STRUCK = new BlockPos(1020, 200, 0);

    /** Carried, the player looks up and strikes it: it lets go at once, short of where it meant to drop them. */
    private static void struck(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = STRUCK;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, LammergeierFlight.VOID_REACH + 6);
            var bird = bird(level, o, LammergeierFlight.CIRCLE_RADIUS, 0);
            bird.chooseVoid(false);
            return bird.getId();
        });
        standPlayer(context, server, o, new Vec3(o.getX() + 9.5, o.getY() + HOVER, o.getZ() + 0.5));
        server.runOnServer(minecraft -> bird(minecraft, id).hunt(player(minecraft)));
        waitPhase(context, server, id, Phase.CARRY, LammergeierFlight.LINE_UP_TICKS + LammergeierFlight.DIVE_TICKS + 10);
        context.waitTicks(12);
        // Hanging under it, looking straight up into its belly
        context.runOnClient(minecraft ->
        {
            minecraft.player.setXRot(-90);
            minecraft.player.xRotO = -90;
        });
        context.waitTicks(2);
        context.takeScreenshot("lammergeier-carried-look-up");
        var before = server.computeOnServer(minecraft ->
        {
            var bird = bird(minecraft, id);
            return new double[] { bird.getHealth(), bird.dropAt().y, player(minecraft).getY() };
        });
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        var after = server.computeOnServer(minecraft ->
        {
            var bird = bird(minecraft, id);
            return new Object[] { bird.getHealth(), player(minecraft).isPassenger(), bird.phase() };
        });
        System.out.println("[Lammergeier] struck while carrying, its health went " + before[0] + " to " + after[0] + ", the player riding " + after[1] + ", "
                           + after[2] + ", let go " + (before[1] - before[2]) + " short of its drop");
        if ((float) after[0] >= before[0])
            throw new AssertionError("The player's blow from under it never landed");
        if ((boolean) after[1] || after[2] == Phase.CARRY)
            throw new AssertionError("Struck while carrying, it should let go at once");
        waitFor(context, server, "the player to land", minecraft -> landed(minecraft, o));
        cleanUp(context, server);
    }

    // Over the void ------------------------------------------------------------------------------------------------------------------

    private static final BlockPos VOID = new BlockPos(1080, 200, 0);

    /** Seized on a narrow ledge, it carries its catch out over the open air and lets go there, and does not come down to feed. */
    private static void overVoid(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = VOID;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, 2);
            var bird = bird(level, o, LammergeierFlight.CIRCLE_RADIUS, 0);
            bird.chooseVoid(true);
            return bird.getId();
        });
        standPlayer(context, server, o, new Vec3(o.getX() + 9.5, o.getY() + HOVER, o.getZ() + 0.5));
        server.runOnServer(minecraft -> bird(minecraft, id).hunt(player(minecraft)));
        waitPhase(context, server, id, Phase.CARRY, LammergeierFlight.LINE_UP_TICKS + LammergeierFlight.DIVE_TICKS + 10);
        var plan = server.computeOnServer(minecraft ->
        {
            var bird = bird(minecraft, id);
            return new Object[] { bird.carriesOverVoid(), bird.dropAt() };
        });
        var dropAt = (Vec3) plan[1];
        double out = Math.hypot(dropAt.x - (o.getX() + 0.5), dropAt.z - (o.getZ() + 0.5));
        System.out.println("[Lammergeier] chose the void " + plan[0] + ", dropping " + out + " out from the ledge");
        if (!(boolean) plan[0] || out < 3)
            throw new AssertionError("Told to, it should carry its catch out over the void");
        boolean shot = false;
        for (int tick = 0; tick < LammergeierFlight.CARRY_TICKS + 10 && server.computeOnServer(minecraft -> player(minecraft).isPassenger()); tick++)
        {
            if (!shot && tick == 40)
            {
                var bird = server.computeOnServer(minecraft -> bird(minecraft, id).position());
                view(context, server, "lammergeier-over-void", new Vec3(o.getX() + 0.5, o.getY() + 3, o.getZ() + 0.5).add(bird.subtract(o.getX() + 0.5, 0,
                        o.getZ() + 0.5).multiply(-0.6, 0, -0.6)), bird.add(0, -1, 0));
                shot = true;
            }
            context.waitTick();
        }
        context.waitTicks(3);
        var released = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            return new Object[] { Math.hypot(player.getX() - (o.getX() + 0.5), player.getZ() - (o.getZ() + 0.5)), player.getDeltaMovement().y,
                    bird(minecraft, id).phase() };
        });
        System.out.println("[Lammergeier] let go " + released[0] + " out from the ledge, falling at " + released[1] + ", then " + released[2]);
        // Caught before the fall ends it
        server.runCommand("gamemode spectator @a");
        if ((double) released[0] < 3 || (double) released[1] >= 0)
            throw new AssertionError("Its catch should fall clear of the ledge");
        if (released[2] == Phase.FEED)
            throw new AssertionError("It should not come down to feed on a catch dropped into the void");
        cleanUp(context, server);
    }

    // Shelter ------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos ROOF = new BlockPos(1140, 200, 0);

    /** A player under a roof is never dived on; the roof taken away, it comes for them. */
    private static void underRoof(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = ROOF;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, 8);
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    level.setBlockAndUpdate(o.offset(x, 3, z), MonasteryContent.WHITEWASH.defaultBlockState());
            return bird(level, o, LammergeierFlight.CIRCLE_RADIUS, 0).getId();
        });
        standPlayer(context, server, o, new Vec3(o.getX() + 9.5, o.getY() + 1, o.getZ() + 0.5));
        for (int tick = 0; tick < SHELTER_WATCH; tick++)
        {
            var phase = phase(server, id);
            if (phase != Phase.CIRCLE)
                throw new AssertionError("Under a roof, it still came for the player: " + phase);
            context.waitTick();
        }
        server.runOnServer(minecraft ->
        {
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    minecraft.overworld().setBlockAndUpdate(o.offset(x, 3, z), Blocks.AIR.defaultBlockState());
        });
        waitPhase(context, server, id, Phase.LINE_UP, SHELTER_WATCH);
        System.out.println("[Lammergeier] left a player under a roof alone for " + SHELTER_WATCH + " ticks, and came once it was gone");
        cleanUp(context, server);
    }

    // Gusts --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos GUST = new BlockPos(1200, 200, 0);
    private static final BlockPos YOKE = GUST.offset(0, 2, 0);

    /**
     * With a gust blowing east, it lines up west of its prey and dives with the wind, faster than in the calm; in the next gust a wall on the player's west
     * keeps it off them.
     */
    private static void gust(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks, double calmDive)
    {
        var o = GUST;
        arrive(context, server, waitForChunks, o);
        var prey = o.offset(3, 0, 0);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int x = -10; x <= 30; x++)
                for (int z = -10; z <= 10; z++)
                    level.setBlockAndUpdate(o.offset(x, -1, z), MonasteryContent.PILLAR_FLAGSTONES.defaultBlockState());
            for (int side = -1; side <= 1; side += 2)
            {
                for (int y = 0; y <= 1; y++)
                    level.setBlockAndUpdate(o.offset(0, y, side), MonasteryContent.GALLERY_FENCE.defaultBlockState());
                level.setBlockAndUpdate(o.offset(0, 2, side), MonasteryContent.GALLERY_BEAM.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            }
            level.setBlockAndUpdate(YOKE, MonasteryContent.BELL_YOKE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
            // Downwind of its prey, so it must go round to come with the gust
            var bird = bird(level, prey, LammergeierFlight.CIRCLE_RADIUS, 0);
            bird.chooseVoid(false);
            bird.setNoAi(true);
            return bird.getId();
        });
        long seed = GustCycle.seed(YOKE);
        standPlayer(context, server, prey, new Vec3(prey.getX() - 8.5, prey.getY() + 8, prey.getZ() + 0.5));
        waitFor(context, server, "a calm before the gust", minecraft -> GustCycle.phase(seed, minecraft.overworld().getGameTime()) == GustCycle.Phase.CALM);
        waitFor(context, server, "the yoke's warning", minecraft -> GustCycle.phase(seed, minecraft.overworld().getGameTime()) == GustCycle.Phase.WARNING);
        server.runOnServer(minecraft ->
        {
            var bird = bird(minecraft, id);
            bird.setNoAi(false);
            bird.hunt(player(minecraft));
        });
        context.waitTicks(1);
        var lined = server.computeOnServer(minecraft ->
        {
            var bird = bird(minecraft, id);
            return new Object[] { bird.withGust(), bird.diveStart() };
        });
        var start = (Vec3) lined[1];
        System.out.println("[Lammergeier] in the gust's warning it lines up from " + start + " with the gust " + lined[0]);
        if (!(boolean) lined[0] || start.x > prey.getX() + 0.5 - LammergeierFlight.LINE_UP_BACK + 1)
            throw new AssertionError("With a gust blowing east it should line up west of its prey, not at " + start);
        waitPhase(context, server, id, Phase.DIVE, LammergeierFlight.LINE_UP_TICKS + 10);
        double fastest = 0;
        boolean gusting = false;
        for (int tick = 0; tick < LammergeierFlight.DIVE_TICKS + 5 && phase(server, id) == Phase.DIVE; tick++)
        {
            fastest = Math.max(fastest, server.computeOnServer(minecraft -> bird(minecraft, id).getDeltaMovement().length()));
            gusting |= server.computeOnServer(minecraft -> bird(minecraft, id).withGust());
            context.waitTick();
        }
        System.out.println("[Lammergeier] dived with the gust " + gusting + " at up to " + fastest + " a tick, against " + calmDive + " in the calm");
        if (!gusting || fastest < calmDive * 1.2)
            throw new AssertionError("Diving with a gust it should fly faster than its calm dive's " + calmDive + ", not " + fastest);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            if (player.isPassenger())
                player.stopRiding();
            var bird = bird(minecraft, id);
            bird.letGo(minecraft.overworld());
            bird.setNoAi(true);
            bird.snapTo(prey.getX() + 0.5 + LammergeierFlight.CIRCLE_RADIUS, prey.getY() + HOVER, prey.getZ() + 0.5, 0, 0);
        });
        server.runCommand("gamemode spectator @a");
        waitFor(context, server, "the gust to die", minecraft -> GustCycle.phase(seed, minecraft.overworld().getGameTime()) == GustCycle.Phase.CALM);

        // A wall on the player's west, the side a dive with the gust comes from
        server.runOnServer(minecraft ->
        {
            for (int z = -1; z <= 1; z++)
                for (int y = 0; y <= 1; y++)
                    minecraft.overworld().setBlockAndUpdate(prey.offset(-2, y, z), MonasteryContent.WHITEWASH.defaultBlockState());
        });
        standPlayer(context, server, prey, new Vec3(prey.getX() + 8.5, prey.getY() + 8, prey.getZ() + 0.5));
        waitFor(context, server, "the next gust's warning", minecraft -> GustCycle.phase(seed, minecraft.overworld().getGameTime()) == GustCycle.Phase.WARNING);
        server.runOnServer(minecraft ->
        {
            var bird = bird(minecraft, id);
            bird.rested();
            bird.setNoAi(false);
        });
        int watched = 0;
        while (GustCycle.phase(seed, server.computeOnServer(minecraft -> minecraft.overworld().getGameTime())) != GustCycle.Phase.CALM)
        {
            var phase = phase(server, id);
            if (phase == Phase.DIVE || phase == Phase.CARRY)
                throw new AssertionError("In a wall's lee during a gust, it still dived on the player: " + phase);
            // The gust pushes the player east, out of the lee, so they are set back each time
            if (watched % 5 == 0)
                look(server, prey.getX() + 0.5, prey.getY() + EYE_HEIGHT, prey.getZ() + 0.5, prey.getX() + 8.5, prey.getY() + 8, prey.getZ() + 0.5);
            watched++;
            context.waitTick();
        }
        System.out.println("[Lammergeier] left a player in a wall's lee alone through " + watched + " ticks of a gust");
        // In the calm after, it may come from any side, so it does: the player was in its sight all along
        waitPhase(context, server, id, Phase.LINE_UP, SHELTER_WATCH);
        cleanUp(context, server);
    }

    // A real monastery ---------------------------------------------------------------------------------------------------------------

    private record Haunt(DungeonAddress address, BlockPos bird) {}

    private static Haunt haunt(long seed)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.MONASTERY, 3, index);
            var plan = VoidDungeons.plan(seed, address);
            for (var mob : plan.mobs())
            {
                if (mob.mob() == DungeonMob.LAMMERGEIER)
                    return new Haunt(address, address.origin().offset(mob.x(), mob.y(), mob.z()));
            }
        }
        throw new AssertionError("No monastery with a lammergeier found");
    }

    private static void inMonastery(ClientGameTestContext context, TestServerContext server, long seed, Runnable waitForChunks)
    {
        var haunt = haunt(seed);
        var spot = haunt.bird();
        System.out.println("[Lammergeier] haunting " + haunt.address() + " at " + spot.toShortString());
        look(server, "voidheart:dungeons", spot.getX() + 0.5, spot.getY() + 2, spot.getZ() + 12.5, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        settle(context, waitForChunks);
        waitFor(context, server, "a lammergeier near its planned spot", minecraft ->
                !VoidDungeons.level(minecraft).getEntitiesOfClass(Lammergeier.class, new AABB(spot).inflate(32)).isEmpty());
        context.waitTicks(40);
        var found = server.computeOnServer(minecraft ->
        {
            var birds = VoidDungeons.level(minecraft).getEntitiesOfClass(Lammergeier.class, new AABB(spot).inflate(40));
            var bird = birds.stream().min(Comparator.comparingDouble(each -> each.home().distanceToSqr(Vec3.atBottomCenterOf(spot)))).orElseThrow();
            return new Object[] { bird.position(), bird.home(), bird.phase(), bird.entityTags().contains(DungeonMobSpawner.TRACKED_TAG), birds.size() };
        });
        var position = (Vec3) found[0];
        var home = (Vec3) found[1];
        double fromHome = Math.hypot(position.x - home.x, position.z - home.z);
        System.out.println("[Lammergeier] found " + found[4] + " near, " + found[2] + " " + fromHome + " across from its home " + home + ", which is "
                           + home.distanceTo(Vec3.atBottomCenterOf(spot)) + " from its planned spot, counted toward clearing " + found[3]);
        if (home.distanceTo(Vec3.atBottomCenterOf(spot)) > 1.5)
            throw new AssertionError("Its home should be where its plan stood it, not " + home);
        if (!(boolean) found[3])
            throw new AssertionError("A dungeon's lammergeier should count toward clearing it");
        if (fromHome > LammergeierFlight.CIRCLE_RADIUS + 6)
            throw new AssertionError("It should circle its home, not wander " + fromHome + " from it");
        view(context, server, "lammergeier-monastery", position.add(6, -3, 8), position, "voidheart:dungeons");
    }

    // Helpers ------------------------------------------------------------------------------------------------------------------------

    private static void view(ClientGameTestContext context, TestServerContext server, String name, Vec3 from, Vec3 at)
    {
        view(context, server, name, from, at, "minecraft:overworld");
    }

    /** A screenshot from an invisible stand at {@code from} looking at {@code at}, the player left where they are. */
    private static void view(ClientGameTestContext context, TestServerContext server, String name, Vec3 from, Vec3 at, String dimension)
    {
        double dx = at.x - from.x, dy = at.y - from.y, dz = at.z - from.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        server.runOnServer(minecraft ->
        {
            var level = dimension.equals("minecraft:overworld") ? minecraft.overworld() : VoidDungeons.level(minecraft);
            var stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
            stand.snapTo(from.x, from.y - stand.getEyeHeight(), from.z, yaw, pitch);
            stand.setYHeadRot(yaw);
            stand.setNoGravity(true);
            stand.setInvisible(true);
            stand.addTag("lammergeier_camera");
            level.addFreshEntity(stand);
        });
        context.waitFor(minecraft -> stand(minecraft) != null, 40);
        context.runOnClient(minecraft -> minecraft.setCameraEntity(stand(minecraft)));
        context.waitTicks(3);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
        context.runOnClient(minecraft -> minecraft.setCameraEntity(minecraft.player));
        server.runCommand("kill @e[tag=lammergeier_camera]");
        context.waitTicks(2);
    }

    private static @Nullable ArmorStand stand(Minecraft minecraft)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity instanceof ArmorStand stand)
                return stand;
        return null;
    }

    private static void waitFor(ClientGameTestContext context, TestServerContext server, String what, Predicate<MinecraftServer> condition)
    {
        for (int tick = 0; tick < WAIT_LIMIT; tick++)
        {
            if (server.computeOnServer(condition::test))
                return;
            context.waitTick();
        }
        throw new AssertionError("Timed out waiting for " + what);
    }

    private static void arrive(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks, BlockPos o)
    {
        server.runCommand("gamemode spectator @a");
        look(server, o.getX() + 0.5, o.getY() + 8, o.getZ() + 6.5, o.getX() + 0.5, o.getY(), o.getZ() + 0.5);
        settle(context, waitForChunks);
    }

    private static void settle(ClientGameTestContext context, Runnable waitForChunks)
    {
        context.waitTicks(10);
        waitForChunks.run();
        context.waitTicks(SETTLE_TICKS);
    }

    private static void look(TestServerContext server, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        look(server, "minecraft:overworld", x, y, z, targetX, targetY, targetZ);
    }

    private static void look(TestServerContext server, String dimension, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        server.runCommand("execute in " + dimension + " run tp @a " + x + " " + (y - EYE_HEIGHT) + " " + z + " facing " + targetX + " " + targetY + " " + targetZ);
    }
}
