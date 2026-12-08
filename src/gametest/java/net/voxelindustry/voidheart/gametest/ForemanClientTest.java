package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.common.content.foundry.Foreman;
import net.voxelindustry.voidheart.common.content.foundry.ForemanHeat;
import net.voxelindustry.voidheart.common.content.foundry.FoundryContent;
import net.voxelindustry.voidheart.common.content.foundry.FoundrySounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBlueprint;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonLayout;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * The Foundry's Foreman: its glow at each heat, cold, hot and white, by day and by night; its vent, plates open and steam jetting from its flanks, which
 * scalds and shoves what stands beside it and leaves its front open to doubled blows; a drop press tearing a plate off it and forcing it open; its tongs
 * throwing a player onto a press's die; Foremen standing in a generated Foundry; and what one drops when a player kills it.
 */
public class ForemanClientTest implements FabricClientGameTest
{
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int SOUND_DRAWS = 200;
    private static final int MAX_SEARCH = 96;
    /** Ticks the client is given to ease its glow onto a new heat */
    private static final int GLOW_TICKS = 15;
    /** How many Foremen a player kills to see what they drop */
    private static final int KILLS = 12;
    /** Ticks a Foreman is given to reach for a player with its tongs */
    private static final int TONGS_LIMIT = 1600;
    /** How near a thrown player must land to the die it was thrown at */
    private static final double LANDING = 1.5;
    private static final int HOUSING_HEIGHT = 5;
    /** Ticks between two blows, past the invulnerability the first leaves */
    private static final int BLOW_APART = 21;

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
            context.waitTicks(10);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
            context.runOnClient(ForemanClientTest::checkSoundsResolve);

            heatStages(context, server, waitForChunks);
            vent(context, server, waitForChunks);
            pressTears(context, server, waitForChunks);
            tongsThrow(context, server, waitForChunks);
            drops(context, server, waitForChunks);
            expectHeard(List.of(FoundrySounds.FOREMAN_VENT, FoundrySounds.FOREMAN_SHUT, FoundrySounds.FOREMAN_TEAR, FoundrySounds.FOREMAN_TONGS,
                    FoundrySounds.FOREMAN_GRAB), "the Foreman's scenes");
            // Its hammer only swings if it chose the hammer before its tongs
            System.out.println("[Foreman] heard the hammer's wind-up " + HEARD.contains(FoundrySounds.FOREMAN_WINDUP.location()) + " and blow " + HEARD.contains(FoundrySounds.FOREMAN_SLAM.location()));

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            inFoundry(context, server, seed, waitForChunks);

            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(FoundrySounds.FOREMAN.ambient(), FoundrySounds.FOREMAN.hurt(), FoundrySounds.FOREMAN.death(), FoundrySounds.FOREMAN.step(),
                FoundrySounds.FOREMAN_WINDUP, FoundrySounds.FOREMAN_SLAM, FoundrySounds.FOREMAN_TONGS, FoundrySounds.FOREMAN_GRAB, FoundrySounds.FOREMAN_WHITE,
                FoundrySounds.FOREMAN_VENT, FoundrySounds.FOREMAN_SHUT, FoundrySounds.FOREMAN_TEAR);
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

    private static void expectHeard(List<SoundEvent> events, String where)
    {
        var missing = events.stream().map(SoundEvent::location).filter(location -> !HEARD.contains(location)).toList();
        if (!missing.isEmpty())
            throw new AssertionError("Never heard " + missing + " during " + where);
    }

    // Benches ------------------------------------------------------------------------------------------------------------------------

    private static void floor(ServerLevel level, BlockPos o, int radius, int height)
    {
        for (int x = -radius; x <= radius; x++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
                for (int y = 0; y <= height; y++)
                    level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
    }

    /** A Foreman standing at the middle of o's block, facing south. */
    private static Foreman foreman(ServerLevel level, BlockPos o, boolean ai)
    {
        var foreman = VoidHeartEntities.FOREMAN.create(level, EntitySpawnReason.COMMAND);
        if (foreman == null)
            throw new AssertionError("No Foreman could be made");
        foreman.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
        foreman.setYBodyRot(0);
        foreman.setYHeadRot(0);
        foreman.setNoAi(!ai);
        foreman.setPersistenceRequired();
        level.addFreshEntity(foreman);
        return foreman;
    }

    private static Foreman find(MinecraftServer minecraft, String dimension, int id)
    {
        var level = dimension.equals("overworld") ? minecraft.overworld() : VoidDungeons.level(minecraft);
        if (!(level.getEntity(id) instanceof Foreman foreman))
            throw new AssertionError("The Foreman " + id + " is gone");
        return foreman;
    }

    private static Foreman findOnClient(Minecraft minecraft, int id)
    {
        if (!(minecraft.level.getEntity(id) instanceof Foreman foreman))
            throw new AssertionError("The client never saw the Foreman " + id);
        return foreman;
    }

    // Heat -----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos HEAT = new BlockPos(300, 150, 0);

    /** A still Foreman at each heat, from the front by day, then cold and white by night. */
    private static void heatStages(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = HEAT;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            floor(minecraft.overworld(), o, 6, 5);
            return foreman(minecraft.overworld(), o, false).getId();
        });
        look(server, o.getX() + 2, o.getY() + 2.2, o.getZ() + 4.5, o.getX() + 0.5, o.getY() + 1.4, o.getZ() + 0.5);
        settle(context, waitForChunks);

        float[] heats = { 0, 60, 95 };
        String[] names = { "cold", "hot", "white" };
        ForemanHeat.Stage[] stages = { ForemanHeat.Stage.COLD, ForemanHeat.Stage.HOT, ForemanHeat.Stage.WHITE };
        for (int i = 0; i < heats.length; i++)
        {
            float heat = heats[i];
            server.runOnServer(minecraft -> find(minecraft, "overworld", id).setHeat(heat));
            context.waitTicks(GLOW_TICKS);
            var stage = context.computeOnClient(minecraft -> findOnClient(minecraft, id).stage());
            if (stage != stages[i])
                throw new AssertionError("A Foreman set to heat " + heat + " should show " + stages[i] + " on the client, shows " + stage);
            context.takeScreenshot("foreman-heat-" + names[i]);
        }
        // The back and the hammer side at white
        look(server, o.getX() - 3.5, o.getY() + 2.0, o.getZ() - 2.5, o.getX() + 0.5, o.getY() + 1.4, o.getZ() + 0.5);
        context.waitTicks(10);
        server.runOnServer(minecraft -> find(minecraft, "overworld", id).setHeat(95));
        context.waitTicks(GLOW_TICKS);
        context.takeScreenshot("foreman-heat-white-back");

        server.runCommand("time set midnight");
        look(server, o.getX() + 2, o.getY() + 2.2, o.getZ() + 4.5, o.getX() + 0.5, o.getY() + 1.4, o.getZ() + 0.5);
        server.runOnServer(minecraft -> find(minecraft, "overworld", id).setHeat(0));
        context.waitTicks(GLOW_TICKS + 10);
        context.takeScreenshot("foreman-night-cold");
        server.runOnServer(minecraft -> find(minecraft, "overworld", id).setHeat(95));
        context.waitTicks(GLOW_TICKS);
        context.takeScreenshot("foreman-night-white");
        server.runCommand("time set noon");
        server.runOnServer(minecraft -> find(minecraft, "overworld", id).discard());
    }

    // Vent -----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos VENT = new BlockPos(340, 150, 0);

    /**
     * A Foreman forced open: pigs that cannot walk stand at its flank, before it and behind it. The flank pig is scalded and shoved outward, the one before
     * it is not, a blow from before it does far more than one from behind, and once shut it has cooled.
     */
    private static void vent(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = VENT;
        arrive(context, server, waitForChunks, o);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            floor(level, o, 8, 5);
            var foreman = foreman(level, o, false);
            foreman.setHeat(ForemanHeat.MAX - 1);
            return new int[] { foreman.getId(), pig(level, o.getX() + 2.2, o.getY(), o.getZ() + 0.5), pig(level, o.getX() + 0.5, o.getY(), o.getZ() + 2.4),
                    pig(level, o.getX() + 0.5, o.getY(), o.getZ() - 1.6) };
        });
        int id = ids[0];
        look(server, o.getX() + 3, o.getY() + 2.6, o.getZ() + 5, o.getX() + 0.5, o.getY() + 1.3, o.getZ() + 0.5);
        settle(context, waitForChunks);
        double flankX = server.computeOnServer(minecraft -> minecraft.overworld().getEntity(ids[1]).getX());

        server.runOnServer(minecraft -> find(minecraft, "overworld", id).startVent());
        waitForClientVent(context, id, 2);
        context.takeScreenshot("foreman-vent-opening");
        waitForClientVent(context, id, ForemanHeat.VENT_OPEN_TICKS + 8);
        context.takeScreenshot("foreman-vent-open");

        // From before it and from above, to show the jets go sideways and nothing forward
        look(server, o.getX() + 0.5, o.getY() + 2.0, o.getZ() + 5.5, o.getX() + 0.5, o.getY() + 1.3, o.getZ() + 0.5);
        context.waitTicks(3);
        context.takeScreenshot("foreman-vent-front");
        look(server, o.getX() + 0.5, o.getY() + 7.5, o.getZ() + 3.5, o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5);
        context.waitTicks(3);
        context.takeScreenshot("foreman-vent-above");

        // The jets are translucent and cross themselves: hold still and sweep the camera
        server.runCommand("tick freeze");
        context.waitTicks(3);
        for (int step = 0; step < 6; step++)
        {
            look(server, o.getX() + 3.5 - step * 0.12, o.getY() + 2.2 + step * 0.05, o.getZ() + 3.5 + step * 0.08, o.getX() + 0.5, o.getY() + 1.4, o.getZ() + 0.5);
            context.waitTicks(2);
            context.takeScreenshot("foreman-steam-sweep-" + step);
        }
        server.runCommand("tick unfreeze");

        // Blows from behind and before it while it stands open, apart enough that the second isn't softened by the first
        float fromBack = blow(server, id, ids[3]);
        context.waitTicks(BLOW_APART);
        float fromFront = blow(server, id, ids[2]);
        float[] losses = { fromBack, fromFront };
        System.out.println("[Foreman] open, a blow of 6 took " + losses[0] + " from behind and " + losses[1] + " from before it");
        if (losses[1] < losses[0] * 1.5F)
            throw new AssertionError("A blow at its open firebox should do far more than one at its back: " + losses[1] + " against " + losses[0]);

        waitFor(context, server, "the vent to shut", minecraft -> !find(minecraft, "overworld", id).isVenting());
        float[] after = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var flank = (Pig) level.getEntity(ids[1]);
            var front = (Pig) level.getEntity(ids[2]);
            return new float[] { flank.getHealth(), flank.getMaxHealth(), (float) flank.getX(), front.getHealth(), front.getMaxHealth(), find(minecraft, "overworld", id).heat() };
        });
        context.takeScreenshot("foreman-vent-shut");
        System.out.println("[Foreman] vented: the flank pig went " + after[1] + " -> " + after[0] + " and from x " + flankX + " to " + after[2]
                + ", the front pig " + after[4] + " -> " + after[3] + ", heat " + after[5]);
        if (after[0] >= after[1])
            throw new AssertionError("The steam should scald a pig at its flank");
        if (after[2] < flankX + 0.5)
            throw new AssertionError("The steam should shove a pig at its flank outward, moved it " + (after[2] - flankX));
        if (after[3] < after[4])
            throw new AssertionError("Nothing should jet forward: the pig before it was hurt");
        if (after[5] > 1)
            throw new AssertionError("A Foreman should come out of its vent cold, has heat " + after[5]);
        server.runCommand("kill @e[type=pig]");
        server.runOnServer(minecraft -> find(minecraft, "overworld", id).discard());
    }

    /** A pig's blow of 6 at the venting Foreman, returning the health it took; it must still stand open. */
    private static float blow(TestServerContext server, int id, int pigId)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var foreman = find(minecraft, "overworld", id);
            if (ForemanHeat.plateOpening(foreman.ventTicks()) < 1)
                throw new AssertionError("The Foreman should still stand open for the blow, is " + foreman.ventTicks() + " ticks into its vent");
            float before = foreman.getHealth();
            foreman.hurtServer(level, level.damageSources().mobAttack((Pig) level.getEntity(pigId)), 6);
            float lost = before - foreman.getHealth();
            foreman.setHealth(foreman.getMaxHealth());
            return lost;
        });
    }

    private static int pig(ServerLevel level, double x, double y, double z)
    {
        var pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        pig.snapTo(x, y, z, 0, 0);
        pig.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        pig.setPersistenceRequired();
        level.addFreshEntity(pig);
        return pig.getId();
    }

    private static void waitForClientVent(ClientGameTestContext context, int id, int ticks)
    {
        context.waitFor(minecraft -> findOnClient(minecraft, id).ventTicks() >= ticks, WAIT_LIMIT);
    }

    // The press ------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos PRESS = new BlockPos(380, 150, 0);

    /** A Foreman standing on a press's die: the hammer tears its top plate off, its armour drops, and it is forced open. */
    private static void pressTears(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = PRESS;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            floor(level, o, 6, HOUSING_HEIGHT + 1);
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    level.setBlockAndUpdate(o.offset(x, HOUSING_HEIGHT, z), Blocks.SMOOTH_BASALT.defaultBlockState());
            level.setBlockAndUpdate(o.above(HOUSING_HEIGHT - 1), FoundryContent.DROP_PRESS.defaultBlockState());
            level.setBlockAndUpdate(o.below(), FoundryContent.PRESS_DIE.defaultBlockState());
            return foreman(level, o, false).getId();
        });
        look(server, o.getX() + 5.5, o.getY() + 2.5, o.getZ() + 3.5, o.getX() + 0.5, o.getY() + 1.8, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("foreman-under-press");
        waitFor(context, server, "the press to tear a plate off the Foreman", minecraft -> find(minecraft, "overworld", id).plates() < ForemanHeat.PLATES);
        var state = server.computeOnServer(minecraft ->
        {
            var foreman = find(minecraft, "overworld", id);
            return new double[] { foreman.plates(), foreman.isVenting() ? 1 : 0, foreman.getAttributeValue(Attributes.ARMOR), foreman.getHealth() };
        });
        System.out.println("[Foreman] struck by the press: " + (int) state[0] + " plates, venting " + (state[1] > 0) + ", armour " + state[2] + ", health " + state[3]);
        if (state[1] == 0)
            throw new AssertionError("A press's blow should force the Foreman open");
        if (state[2] != ForemanHeat.armor((int) state[0]))
            throw new AssertionError("A Foreman with " + (int) state[0] + " plates should have armour " + ForemanHeat.armor((int) state[0]) + ", has " + state[2]);
        waitForClientVent(context, id, ForemanHeat.VENT_OPEN_TICKS + 6);
        context.takeScreenshot("foreman-press-torn");
        server.runOnServer(minecraft -> find(minecraft, "overworld", id).discard());
    }

    // The tongs ------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos TONGS = new BlockPos(420, 150, 0);

    /**
     * A player stands before a Foreman, a press's die five blocks to the side. Sooner or later it reaches with its tongs instead of its hammer, and throws
     * the player onto the die.
     */
    private static void tongsThrow(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = TONGS;
        arrive(context, server, waitForChunks, o);
        var die = o.offset(5, -1, 2);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            floor(level, o, 9, 5);
            level.setBlockAndUpdate(die, FoundryContent.PRESS_DIE.defaultBlockState());
            return foreman(level, o, true).getId();
        });
        var stand = new Vec3(o.getX() + 0.5, o.getY(), o.getZ() + 2.6);
        Runnable standBack = () -> server.runCommand("execute in minecraft:overworld run tp @a " + stand.x + " " + stand.y + " " + stand.z + " facing " + (o.getX() + 0.5) + " " + (o.getY() + 1.6) + " " + (o.getZ() + 0.5));
        standBack.run();
        settle(context, waitForChunks);
        server.runCommand("effect give @a minecraft:absorption infinite 100 true");
        server.runCommand("effect give @a minecraft:fire_resistance infinite 0 true");
        server.runCommand("effect give @a minecraft:regeneration infinite 3 true");
        server.runCommand("gamemode adventure @a");
        // From over the player's shoulder, so both the reach and the throw stay in frame
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));

        boolean sawHammer = false;
        for (int tick = 0; tick < TONGS_LIMIT; tick++)
        {
            int[] moves = server.computeOnServer(minecraft ->
            {
                var foreman = find(minecraft, "overworld", id);
                return new int[] { foreman.hammerTicks(), foreman.tongsTicks() };
            });
            if (moves[0] == 4 && !sawHammer)
            {
                sawHammer = true;
                context.takeScreenshot("foreman-hammer-raised");
            }
            if (moves[1] > 0)
                break;
            // Keep the player where the tongs can take them, whatever the hammer did
            if (tick % 40 == 0)
                standBack.run();
            context.waitTick();
            if (tick == TONGS_LIMIT - 1)
                throw new AssertionError("The Foreman never reached for the player with its tongs");
        }
        context.waitFor(minecraft -> findOnClient(minecraft, id).tongsTicks() >= Foreman.TONGS_WINDUP - 4, WAIT_LIMIT);
        context.takeScreenshot("foreman-tongs-reach");
        var before = server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().position());
        waitFor(context, server, "the tongs to close", minecraft -> find(minecraft, "overworld", id).tongsTicks() > Foreman.TONGS_WINDUP);
        context.waitTicks(3);
        context.takeScreenshot("foreman-tongs-thrown");
        // Landed once the player has stood still a few ticks; the Foreman may come after them, so the die must not be left waiting long
        var landed = server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().position());
        for (int still = 0, tick = 0; still < 4; tick++)
        {
            if (tick > WAIT_LIMIT)
                throw new AssertionError("The thrown player never came to rest");
            context.waitTick();
            var now = server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().position());
            still = now.distanceTo(landed) < 0.01 ? still + 1 : 0;
            landed = now;
        }
        context.takeScreenshot("foreman-tongs-landed");
        double fromDie = Math.hypot(landed.x - (die.getX() + 0.5), landed.z - (die.getZ() + 0.5));
        System.out.println("[Foreman] the tongs threw the player from " + before + " to " + landed + ", " + fromDie + " from the die");
        if (landed.distanceTo(before) < 2)
            throw new AssertionError("The tongs should throw the player, moved them " + landed.distanceTo(before));
        if (fromDie > LANDING)
            throw new AssertionError("The tongs should throw the player onto the press's die, landed " + fromDie + " from it");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runCommand("gamemode spectator @a");
        server.runCommand("effect clear @a");
        server.runOnServer(minecraft -> find(minecraft, "overworld", id).discard());
    }

    // Drops ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos DROPS = new BlockPos(460, 150, 0);

    /** A player kills Foremen: each drops coal, and some the seething steel they were worked from. */
    private static void drops(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = DROPS;
        arrive(context, server, waitForChunks, o);
        int[] counts = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            floor(level, o, 4, 4);
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            int coal = 0, steel = 0, ember = 0, bare = 0;
            for (int kill = 0; kill < KILLS; kill++)
            {
                var foreman = foreman(level, o, false);
                foreman.hurtServer(level, level.damageSources().playerAttack(player), 10000);
                int coalHere = 0;
                for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(4)))
                {
                    var stack = item.getItem();
                    if (stack.is(Items.COAL))
                        coalHere += stack.getCount();
                    else if (stack.is(VoidHeartItems.SEETHING_STEEL_INGOT))
                        steel += stack.getCount();
                    else if (stack.is(VoidHeartItems.BANKED_EMBER))
                        ember += stack.getCount();
                    item.discard();
                }
                coal += coalHere;
                if (coalHere == 0)
                    bare++;
            }
            return new int[] { coal, steel, ember, bare };
        });
        System.out.println("[Foreman] " + KILLS + " kills dropped " + counts[0] + " coal, " + counts[1] + " seething steel, " + counts[2] + " banked embers");
        if (counts[3] > 0)
            throw new AssertionError(counts[3] + " of " + KILLS + " Foremen dropped no coal");
        if (counts[1] == 0)
            throw new AssertionError("None of " + KILLS + " Foremen killed by a player dropped seething steel");
        context.waitTicks(2);
    }

    // The Foundry ----------------------------------------------------------------------------------------------------------------------

    private static DungeonAddress address(long seed, DungeonLayout layout)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.FOUNDRY, 3, index);
            if (DungeonBlueprint.of(seed, address).layout() == layout)
                return address;
        }
        throw new AssertionError("No " + layout + " Foundry found");
    }

    /** The plan's Foremen stand in a generated Foundry, near where it put them, and one is seen from a few blocks off. */
    private static void inFoundry(ClientGameTestContext context, TestServerContext server, long seed, Runnable waitForChunks)
    {
        var address = address(seed, DungeonLayout.FLOATING);
        var spot = server.computeOnServer(minecraft ->
        {
            var plan = VoidDungeons.plan(seed, address);
            var placement = plan.mobs().stream().filter(mob -> mob.mob() == DungeonMob.FOREMAN).findFirst()
                    .orElseThrow(() -> new AssertionError("The plan of " + address + " stands no Foreman"));
            long foremen = plan.mobs().stream().filter(mob -> mob.mob() == DungeonMob.FOREMAN).count();
            System.out.println("[Foreman] " + address + " plans " + foremen + " Foremen");
            return address.origin().offset(placement.x(), placement.y(), placement.z());
        });
        look(server, "voidheart:dungeons", spot.getX() + 0.5, spot.getY() + 6, spot.getZ() + 0.5, spot.getX() + 0.5, spot.getY(), spot.getZ() + 3.5);
        settle(context, waitForChunks);
        waitFor(context, server, "a Foreman to stand near its planned spot", minecraft ->
                !VoidDungeons.level(minecraft).getEntitiesOfClass(Foreman.class, new AABB(spot).inflate(8)).isEmpty());
        double[] eye = server.computeOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var foreman = level.getEntitiesOfClass(Foreman.class, new AABB(spot).inflate(8)).getFirst();
            var target = foreman.position().add(0, 1.4, 0);
            var feet = foreman.blockPosition();
            for (int back : new int[] { 4, 5, 3, 6 })
            {
                for (var direction : Direction.Plane.HORIZONTAL)
                {
                    var stand = feet.relative(direction, back);
                    if (!level.getBlockState(stand).isAir() || !level.getBlockState(stand.above()).isAir())
                        continue;
                    var from = new Vec3(stand.getX() + 0.5, stand.getY() + EYE_HEIGHT, stand.getZ() + 0.5);
                    var hit = level.clip(new ClipContext(from, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()));
                    if (hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceTo(target) < 1)
                        return new double[] { from.x, from.y, from.z, target.x, target.y, target.z };
                }
            }
            return new double[] { target.x + 4, target.y + 1, target.z, target.x, target.y, target.z };
        });
        look(server, "voidheart:dungeons", eye[0], eye[1], eye[2], eye[3], eye[4], eye[5]);
        settle(context, waitForChunks);
        context.takeScreenshot("foreman-in-foundry");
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

    /** Brings the camera over a bench before anything is set there, so its chunks are loaded and what stands on it stays. */
    private static void arrive(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks, BlockPos o)
    {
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

    // Puts the eye at x y z: tp places the feet, and the eye stands above them
    private static void look(TestServerContext server, String dimension, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        server.runCommand("execute in " + dimension + " run tp @a " + x + " " + (y - EYE_HEIGHT) + " " + z + " facing " + targetX + " " + targetY + " " + targetZ);
    }
}
