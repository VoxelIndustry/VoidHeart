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
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glassed.BrittleGlassBlock;
import net.voxelindustry.voidheart.common.content.glassed.Sandclad;
import net.voxelindustry.voidheart.common.content.glassed.SandcladShell;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Glassed Wastes' Sandclad: its poses clad, half stripped and bare, sweeping, lunging, gathering and stunned; every blow knocking a plate loose
 * until it is bare and takes double damage; its sweep catching what is before it and not behind; a bare lunge landing on a pig five blocks off; its
 * coat gathered back on a dune, faster in sinking sand and fastest under a sandfall, which does not hurt it; clad, brittle glass breaking under it at
 * once and the drop shaking plates loose and stunning it, while bare it crosses the glass untouched; what one drops when a player kills it; and in
 * real Glassed Wastes, one standing where its plan puts it.
 */
public class SandcladClientTest implements FabricClientGameTest
{
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int SOUND_DRAWS = 200;
    private static final int MAX_SEARCH = 96;
    private static final int KILLS = 12;
    private static final float TEST_BLOW = 10;
    private static final Identifier HELD = Identifier.fromNamespaceAndPath(MODID, "test_held_still");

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
            context.runOnClient(SandcladClientTest::checkSoundsResolve);

            poses(context, server, waitForChunks);
            blows(context, server, waitForChunks);
            sweep(context, server, waitForChunks);
            lunge(context, server, waitForChunks);
            gathering(context, server, waitForChunks);
            glass(context, server, waitForChunks);
            drops(context, server, waitForChunks);
            expectHeard(List.of(VoidHeartSounds.SANDCLAD_SWEEP, VoidHeartSounds.SANDCLAD_SHED, VoidHeartSounds.SANDCLAD_BARE, VoidHeartSounds.SANDCLAD_CLAD,
                    VoidHeartSounds.SANDCLAD_LUNGE, VoidHeartSounds.SANDCLAD_LAND), "the Sandclad's scenes");

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            inWastes(context, server, seed, waitForChunks);

            server.runCommand("gamemode spectator @a");
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(VoidHeartSounds.SANDCLAD.ambient(), VoidHeartSounds.SANDCLAD.hurt(), VoidHeartSounds.SANDCLAD.death(), VoidHeartSounds.SANDCLAD.step(),
                VoidHeartSounds.SANDCLAD_SWEEP, VoidHeartSounds.SANDCLAD_SHED, VoidHeartSounds.SANDCLAD_BARE, VoidHeartSounds.SANDCLAD_CLAD,
                VoidHeartSounds.SANDCLAD_LUNGE, VoidHeartSounds.SANDCLAD_LAND);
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

    /** A floor of the given block round o, open up to height. */
    private static void pad(ServerLevel level, BlockPos o, int x0, int x1, int z0, int z1, int height, Block floor)
    {
        for (int x = x0; x <= x1; x++)
        {
            for (int z = z0; z <= z1; z++)
            {
                level.setBlockAndUpdate(o.offset(x, -1, z), floor.defaultBlockState());
                for (int y = 0; y <= height; y++)
                    level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
    }

    /** A Sandclad standing at the middle of o's block facing south, held still whether clad or bare, that still strikes. */
    private static Sandclad sandclad(ServerLevel level, BlockPos o)
    {
        var sandclad = VoidHeartEntities.SANDCLAD.create(level, EntitySpawnReason.COMMAND);
        if (sandclad == null)
            throw new AssertionError("No Sandclad could be made");
        sandclad.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
        sandclad.setYBodyRot(0);
        sandclad.setYHeadRot(0);
        sandclad.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        sandclad.setPersistenceRequired();
        level.addFreshEntity(sandclad);
        return sandclad;
    }

    private static Sandclad find(MinecraftServer minecraft, int id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof Sandclad sandclad))
            throw new AssertionError("The Sandclad " + id + " is gone");
        return sandclad;
    }

    /** Turns it to a yaw at once, since its idle glances drift its body while it waits on a bench. */
    private static Sandclad face(Sandclad sandclad, float yaw)
    {
        sandclad.setYRot(yaw);
        sandclad.setYBodyRot(yaw);
        sandclad.setYHeadRot(yaw);
        return sandclad;
    }

    private static Sandclad findOnClient(Minecraft minecraft, int id)
    {
        if (!(minecraft.level.getEntity(id) instanceof Sandclad sandclad))
            throw new AssertionError("The client never saw the Sandclad " + id);
        return sandclad;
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

    private static float pigHealth(MinecraftServer minecraft, int id)
    {
        return minecraft.overworld().getEntity(id) instanceof Pig pig ? pig.getHealth() : 0;
    }

    // Poses ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos POSES = new BlockPos(500, 150, 0);

    private static void poses(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = POSES;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -6, 6, -6, 8, 5, Blocks.SMOOTH_SANDSTONE);
            return sandclad(level, o).getId();
        });
        Runnable front = () -> look(server, o.getX() + 3.0, o.getY() + 2.4, o.getZ() + 5.0, o.getX() + 0.5, o.getY() + 1.3, o.getZ() + 0.5);
        Runnable side = () -> look(server, o.getX() - 5.5, o.getY() + 2.2, o.getZ() + 0.5, o.getX() + 0.5, o.getY() + 1.4, o.getZ() + 0.5);
        front.run();
        settle(context, waitForChunks);
        context.takeScreenshot("sandclad-clad");
        side.run();
        context.waitTicks(5);
        context.takeScreenshot("sandclad-clad-side");

        front.run();
        server.runOnServer(minecraft -> face(find(minecraft, id), 0).startSweep());
        context.waitFor(minecraft -> findOnClient(minecraft, id).sweepTicks() >= SandcladShell.SWEEP_WINDUP - 1, WAIT_LIMIT);
        context.takeScreenshot("sandclad-sweep-wound");
        context.waitFor(minecraft -> findOnClient(minecraft, id).sweepTicks() >= SandcladShell.SWEEP_WINDUP + 3, WAIT_LIMIT);
        context.takeScreenshot("sandclad-sweep-struck");
        waitFor(context, server, "the sweep to end", minecraft -> find(minecraft, id).sweepTicks() == 0);

        server.runOnServer(minecraft -> find(minecraft, id).setShell(4, false));
        context.waitTicks(5);
        context.takeScreenshot("sandclad-half");
        server.runOnServer(minecraft -> find(minecraft, id).setShell(0, true));
        context.waitTicks(5);
        context.takeScreenshot("sandclad-bare");
        side.run();
        context.waitTicks(5);
        context.takeScreenshot("sandclad-bare-side");

        // A lunge at nothing, seen from the side
        server.runOnServer(minecraft ->
        {
            var sandclad = face(find(minecraft, id), 0);
            if (!sandclad.startLunge(null))
                throw new AssertionError("A bare Sandclad on the ground should lunge");
        });
        context.waitFor(minecraft -> findOnClient(minecraft, id).lungeTicks() >= SandcladShell.LUNGE_WINDUP - 1, WAIT_LIMIT);
        context.takeScreenshot("sandclad-lunge-crouch");
        context.waitFor(minecraft -> findOnClient(minecraft, id).lungeTicks() >= SandcladShell.LUNGE_WINDUP + 3, WAIT_LIMIT);
        context.takeScreenshot("sandclad-lunge-flight");
        waitFor(context, server, "the lunge to end", minecraft -> find(minecraft, id).lungeTicks() == 0);
        server.runCommand("kill @e[type=!player]");
    }

    // Blows ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos BLOWS = new BlockPos(560, 150, 0);

    /** Each blow knocks a plate loose until it is bare; a bare blow cuts deeper than the same blow clad. */
    private static void blows(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = BLOWS;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -3, 3, -3, 3, 4, Blocks.SMOOTH_SANDSTONE);
            return sandclad(level, o).getId();
        });
        look(server, o.getX() + 3.0, o.getY() + 2.4, o.getZ() + 5.0, o.getX() + 0.5, o.getY() + 1.3, o.getZ() + 0.5);
        settle(context, waitForChunks);
        var report = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            var sandclad = find(minecraft, id);
            double armor = sandclad.getAttributeValue(Attributes.ARMOR);
            if (armor < SandcladShell.CLAD_ARMOR)
                throw new AssertionError("A fresh Sandclad should wear its coat's armour, it has " + armor);
            var plates = new StringBuilder();
            float before = sandclad.getHealth();
            float cladLoss = 0;
            for (int blow = 0; blow < SandcladShell.PLATES; blow++)
            {
                sandclad.damageCooldownTime = 0;
                float was = sandclad.getHealth();
                sandclad.hurtServer(level, level.damageSources().playerAttack(player), blow == 0 ? TEST_BLOW : 1);
                if (blow == 0)
                    cladLoss = was - sandclad.getHealth();
                plates.append(sandclad.plates()).append(sandclad.isBare() ? "b " : " ");
            }
            sandclad.damageCooldownTime = 0;
            float was = sandclad.getHealth();
            sandclad.hurtServer(level, level.damageSources().playerAttack(player), TEST_BLOW);
            float bareLoss = was - sandclad.getHealth();
            return new Object[] { plates.toString().trim(), cladLoss, bareLoss, sandclad.isBare(), before };
        });
        System.out.println("[Sandclad] plates after each blow: " + report[0] + "; a blow of " + TEST_BLOW + " took " + report[1] + " clad and " + report[2] + " bare");
        if (!(boolean) report[3])
            throw new AssertionError("After " + SandcladShell.PLATES + " blows it should be bare: " + report[0]);
        if (!report[0].equals("7 6 5 4 3 2 1 0b"))
            throw new AssertionError("Each blow should knock one plate loose: " + report[0]);
        if ((float) report[2] < (float) report[1] * 2)
            throw new AssertionError("Bare, a blow should cut at least twice as deep as clad: " + report[1] + " clad, " + report[2] + " bare");
        context.waitTicks(5);
        context.takeScreenshot("sandclad-stripped");
        server.runCommand("kill @e[type=!player]");
    }

    // The sweep ------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos SWEEP = new BlockPos(600, 150, 0);

    private static void sweep(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = SWEEP;
        arrive(context, server, waitForChunks, o);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -4, 4, -4, 5, 4, Blocks.SMOOTH_SANDSTONE);
            return new int[] { sandclad(level, o).getId(), pig(level, o.getX() + 1.3, o.getY(), o.getZ() + 2.3), pig(level, o.getX() + 0.5, o.getY(), o.getZ() - 2.0) };
        });
        look(server, o.getX() - 5.5, o.getY() + 2.6, o.getZ() + 1.0, o.getX() + 0.5, o.getY() + 1.0, o.getZ() + 0.5);
        settle(context, waitForChunks);
        server.runOnServer(minecraft -> face(find(minecraft, ids[0]), 0).startSweep());
        context.waitFor(minecraft -> findOnClient(minecraft, ids[0]).sweepTicks() >= SandcladShell.SWEEP_WINDUP + 2, WAIT_LIMIT);
        context.takeScreenshot("sandclad-sweep-sand");
        waitFor(context, server, "the sweep to end", minecraft -> find(minecraft, ids[0]).sweepTicks() == 0);
        float[] health = server.computeOnServer(minecraft -> new float[] { pigHealth(minecraft, ids[1]), pigHealth(minecraft, ids[2]) });
        System.out.println("[Sandclad] its sweep left the pig before it at " + health[0] + " and the one behind at " + health[1]);
        if (health[0] >= 10)
            throw new AssertionError("Its sweep should strike what is before it");
        if (health[1] < 10)
            throw new AssertionError("Its sweep should leave what is behind it alone");
        server.runCommand("kill @e[type=!player]");
    }

    // The lunge ------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos LUNGE = new BlockPos(640, 150, 0);

    private static void lunge(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = LUNGE;
        arrive(context, server, waitForChunks, o);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -4, 4, -4, 10, 4, Blocks.SMOOTH_SANDSTONE);
            var sandclad = sandclad(level, o);
            sandclad.setShell(0, true);
            return new int[] { sandclad.getId(), pig(level, o.getX() + 0.5, o.getY(), o.getZ() + 5.5) };
        });
        look(server, o.getX() - 6.5, o.getY() + 2.4, o.getZ() + 3.0, o.getX() + 0.5, o.getY() + 1.0, o.getZ() + 3.0);
        settle(context, waitForChunks);
        server.runOnServer(minecraft ->
        {
            var pig = (Pig) minecraft.overworld().getEntity(ids[1]);
            if (!find(minecraft, ids[0]).startLunge(pig))
                throw new AssertionError("A bare Sandclad should lunge at the pig");
        });
        context.waitFor(minecraft -> findOnClient(minecraft, ids[0]).lungeTicks() >= SandcladShell.LUNGE_WINDUP + 4, WAIT_LIMIT);
        context.takeScreenshot("sandclad-lunge-at-pig");
        waitFor(context, server, "the lunge to end", minecraft -> find(minecraft, ids[0]).lungeTicks() == 0);
        var after = server.computeOnServer(minecraft -> new double[] { pigHealth(minecraft, ids[1]), find(minecraft, ids[0]).getZ() - o.getZ() - 0.5 });
        System.out.println("[Sandclad] its lunge left the pig at " + after[0] + " and carried it " + after[1] + " blocks");
        if (after[0] >= 10)
            throw new AssertionError("Its lunge should land on the pig");
        if (after[1] < 3)
            throw new AssertionError("Its lunge should carry it most of the way to the pig, it went " + after[1]);
        server.runCommand("kill @e[type=!player]");
    }

    // Gathering ------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos GATHER = new BlockPos(700, 150, 0);

    /** Three bare Sandclads, on a dune, in sinking sand and under a sandfall, each standing until its coat is whole. */
    private static void gathering(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = GATHER;
        arrive(context, server, waitForChunks, o.offset(6, 0, 0));
        var fall = o.offset(12, 7, 0);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -2, 2, -2, 2, 4, VoidHeartBlocks.VOID_SAND);
            pad(level, o.offset(6, 0, 0), -2, 2, -2, 2, 4, VoidHeartBlocks.SINKING_SAND);
            for (int x = -2; x <= 2; x++)
                for (int z = -2; z <= 2; z++)
                    level.setBlockAndUpdate(o.offset(6 + x, -2, z), VoidHeartBlocks.SINKING_SAND.defaultBlockState());
            pad(level, o.offset(12, 0, 0), -2, 2, -2, 2, 8, Blocks.SMOOTH_SANDSTONE);
            level.setBlockAndUpdate(fall.above(), Blocks.SANDSTONE.defaultBlockState());
            level.setBlockAndUpdate(fall, VoidHeartBlocks.SANDFALL_SOURCE.defaultBlockState());
            int[] made = new int[3];
            for (int i = 0; i < 3; i++)
            {
                var sandclad = sandclad(level, o.offset(6 * i, 0, 0));
                sandclad.setShell(0, true);
                made[i] = sandclad.getId();
            }
            return made;
        });
        look(server, o.getX() + 6.5, o.getY() + 4.5, o.getZ() + 9.0, o.getX() + 6.5, o.getY() + 1.0, o.getZ() + 0.5);
        settle(context, waitForChunks);
        // Stripped only now, so no plate settles while the bench loads
        long start = server.computeOnServer(minecraft ->
        {
            for (int sandclad : ids)
                find(minecraft, sandclad).setShell(0, true);
            return minecraft.overworld().getGameTime();
        });
        context.waitTicks(20);
        context.takeScreenshot("sandclad-gathering");
        long[] cladAt = { -1, -1, -1 };
        float[] startHealth = server.computeOnServer(minecraft -> new float[] { find(minecraft, ids[2]).getHealth() });
        boolean shot = false;
        for (int tick = 0; tick < 700 && (cladAt[0] < 0 || cladAt[1] < 0 || cladAt[2] < 0); tick++)
        {
            long now = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
            for (int i = 0; i < 3; i++)
            {
                int index = i;
                if (cladAt[i] < 0 && !server.computeOnServer(minecraft -> find(minecraft, ids[index]).isBare()))
                    cladAt[i] = now - start;
            }
            if (!shot && server.computeOnServer(minecraft -> find(minecraft, ids[2]).isGathering()))
            {
                look(server, o.getX() + 12.5, o.getY() + 2.8, o.getZ() + 5.5, o.getX() + 12.5, o.getY() + 1.4, o.getZ() + 0.5);
                context.waitTicks(2);
                context.takeScreenshot("sandclad-sandfall");
                shot = true;
            }
            context.waitTick();
        }
        float sandfallHealth = server.computeOnServer(minecraft -> find(minecraft, ids[2]).getHealth());
        System.out.println("[Sandclad] clad again after " + cladAt[0] + " ticks on a dune, " + cladAt[1] + " in sinking sand, " + cladAt[2]
                + " under a sandfall (counting the wait for it to pour); the sandfall took " + (startHealth[0] - sandfallHealth) + " health");
        if (cladAt[0] < 0 || cladAt[1] < 0 || cladAt[2] < 0)
            throw new AssertionError("Each should gather its coat back, clad after " + cladAt[0] + ", " + cladAt[1] + ", " + cladAt[2]);
        if (cladAt[1] >= cladAt[0])
            throw new AssertionError("Sinking sand should clad it faster than a dune");
        if (sandfallHealth < startHealth[0])
            throw new AssertionError("A sandfall should not hurt it");
        server.runCommand("kill @e[type=!player]");
    }

    // Brittle glass --------------------------------------------------------------------------------------------------------------------

    private static final BlockPos GLASS = new BlockPos(760, 150, 0);

    /** Clad, the glass under it breaks at once and the drop into the cellar lands it hard; bare, it stands on the glass untouched. */
    private static void glass(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = GLASS;
        arrive(context, server, waitForChunks, o.offset(3, 0, 0));
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int x = -2; x <= 8; x++)
            {
                for (int z = -2; z <= 2; z++)
                {
                    level.setBlockAndUpdate(o.offset(x, -3, z), Blocks.SANDSTONE.defaultBlockState());
                    level.setBlockAndUpdate(o.offset(x, -2, z), Blocks.SMOOTH_SANDSTONE.defaultBlockState());
                    // A sandstone rib keeps the clad one's hole from spreading under the bare one
                    level.setBlockAndUpdate(o.offset(x, -1, z), (x == 3 ? Blocks.SANDSTONE : VoidHeartBlocks.BRITTLE_GLASS).defaultBlockState());
                    for (int y = 0; y <= 4; y++)
                        level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        });
        look(server, o.getX() + 3.0, o.getY() + 3.0, o.getZ() + 7.0, o.getX() + 3.0, o.getY(), o.getZ() + 0.5);
        settle(context, waitForChunks);
        int clad = server.computeOnServer(minecraft -> sandclad(minecraft.overworld(), o).getId());
        int fewest = SandcladShell.PLATES;
        boolean stunned = false;
        for (int tick = 0; tick < 40; tick++)
        {
            var state = server.computeOnServer(minecraft -> new int[] { find(minecraft, clad).plates(), find(minecraft, clad).stunTicks() });
            fewest = Math.min(fewest, state[0]);
            stunned |= state[1] > 0;
            if (tick == 20)
                context.takeScreenshot("sandclad-glass-breaks");
            context.waitTick();
        }
        boolean broken = server.computeOnServer(minecraft -> !BrittleGlassBlock.stage(minecraft.overworld().getBlockState(o.below())).bearsWeight());
        double fell = server.computeOnServer(minecraft -> o.getY() - find(minecraft, clad).getY());
        System.out.println("[Sandclad] clad on brittle glass: broken " + broken + ", fell " + fell + ", fewest plates " + fewest + ", stunned " + stunned);
        if (!broken || fell < 0.9)
            throw new AssertionError("Clad, its weight should break the glass under it and drop it through");
        if (fewest > SandcladShell.PLATES - SandcladShell.LANDING_SHED || !stunned)
            throw new AssertionError("Its drop should land it hard, shedding plates and stunning it");

        // Bare, on whole glass beside the hole
        var spot = o.offset(6, 0, 0);
        int bare = server.computeOnServer(minecraft ->
        {
            var sandclad = sandclad(minecraft.overworld(), spot);
            sandclad.setShell(0, true);
            return sandclad.getId();
        });
        context.waitTicks(60);
        var after = server.computeOnServer(minecraft -> new Object[] { BrittleGlassBlock.stage(minecraft.overworld().getBlockState(spot.below())),
                find(minecraft, bare).getY() });
        System.out.println("[Sandclad] bare on brittle glass: the glass is " + after[0] + ", it stands at " + after[1]);
        context.takeScreenshot("sandclad-glass-bare");
        if (!after[0].toString().equals("WHOLE"))
            throw new AssertionError("Bare, it should be too light to crack brittle glass, the glass is " + after[0]);
        server.runCommand("kill @e[type=!player]");
    }

    // Drops ----------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos DROPS = new BlockPos(820, 150, 0);

    private static void drops(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = DROPS;
        arrive(context, server, waitForChunks, o);
        int[] counts = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -4, 4, -4, 4, 4, Blocks.SMOOTH_SANDSTONE);
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            int sand = 0, ingots = 0, bare = 0;
            for (int kill = 0; kill < KILLS; kill++)
            {
                var sandclad = sandclad(level, o);
                sandclad.hurtServer(level, level.damageSources().playerAttack(player), 10000);
                if (sandclad.isAlive())
                    throw new AssertionError("A Sandclad struck by a player should die");
                int here = 0;
                for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(4)))
                {
                    var stack = item.getItem();
                    if (stack.is(VoidHeartBlocks.VOID_SAND.asItem()))
                        here += stack.getCount();
                    else if (stack.is(VoidHeartItems.RAVENOUS_GOLD_INGOT))
                        ingots += stack.getCount();
                    item.discard();
                }
                sand += here;
                if (here == 0)
                    bare++;
            }
            return new int[] { sand, ingots, bare };
        });
        System.out.println("[Sandclad] " + KILLS + " kills dropped " + counts[0] + " void sand and " + counts[1] + " ravenous gold ingots");
        if (counts[2] > 0)
            throw new AssertionError(counts[2] + " of " + KILLS + " Sandclads dropped no sand");
        if (counts[1] == 0)
            throw new AssertionError("None of " + KILLS + " Sandclads killed by a player dropped an ingot");
        context.waitTicks(2);
    }

    // The Glassed Wastes ---------------------------------------------------------------------------------------------------------------

    private record Haunt(DungeonAddress address, BlockPos sandclad) {}

    private static Haunt haunt(long seed)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.GLASSED, 3, index);
            var plan = VoidDungeons.plan(seed, address);
            for (var mob : plan.mobs())
            {
                if (mob.mob() == DungeonMob.SANDCLAD)
                    return new Haunt(address, address.origin().offset(mob.x(), mob.y(), mob.z()));
            }
        }
        throw new AssertionError("No Glassed Wastes with a Sandclad found");
    }

    private static Sandclad nearest(MinecraftServer minecraft, BlockPos spot)
    {
        var found = VoidDungeons.level(minecraft).getEntitiesOfClass(Sandclad.class, new AABB(spot).inflate(24));
        if (found.isEmpty())
            throw new AssertionError("No Sandclad stands near " + spot.toShortString());
        return found.stream().min(java.util.Comparator.comparingDouble(sandclad -> sandclad.distanceToSqr(Vec3.atBottomCenterOf(spot)))).orElseThrow();
    }

    private static void inWastes(ClientGameTestContext context, TestServerContext server, long seed, Runnable waitForChunks)
    {
        var haunt = haunt(seed);
        var spot = haunt.sandclad();
        System.out.println("[Sandclad] haunting " + haunt.address() + " at " + spot.toShortString());
        look(server, "voidheart:dungeons", spot.getX() + 0.5, spot.getY() + 8, spot.getZ() + 0.5, spot.getX() + 0.5, spot.getY(), spot.getZ() + 3.5);
        settle(context, waitForChunks);
        waitFor(context, server, "a Sandclad to stand near its planned spot", minecraft ->
                !VoidDungeons.level(minecraft).getEntitiesOfClass(Sandclad.class, new AABB(spot).inflate(24)).isEmpty());
        var at = server.computeOnServer(minecraft ->
        {
            var sandclad = nearest(minecraft, spot);
            sandclad.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            return new Object[] { sandclad.position(), sandclad.plates(), sandclad.isBare() };
        });
        var position = (Vec3) at[0];
        System.out.println("[Sandclad] it stands " + Math.sqrt(position.distanceToSqr(Vec3.atBottomCenterOf(spot))) + " from its planned spot, "
                + at[1] + " plates, bare " + at[2]);
        if ((int) at[1] != SandcladShell.PLATES || (boolean) at[2])
            throw new AssertionError("A Sandclad should wait clad in its whole coat");
        var eye = server.computeOnServer(minecraft -> viewpoint(minecraft, nearest(minecraft, spot)));
        look(server, "voidheart:dungeons", eye.x, eye.y, eye.z, position.x, position.y + 1.2, position.z);
        context.waitTicks(20);
        context.takeScreenshot("sandclad-wastes");
    }

    /** An open spot four to seven blocks from it, a little over its head, with nothing between, to see it from. */
    private static Vec3 viewpoint(MinecraftServer minecraft, Sandclad sandclad)
    {
        var level = VoidDungeons.level(minecraft);
        var target = sandclad.position().add(0, 1.2, 0);
        for (int reach = 7; reach >= 4; reach--)
        {
            for (int step = 0; step < 16; step++)
            {
                double angle = step * Math.PI / 8;
                for (double up = 1.6; up >= 0.6; up -= 0.5)
                {
                    var eye = sandclad.position().add(Math.cos(angle) * reach, up + 0.8, Math.sin(angle) * reach);
                    var feet = BlockPos.containing(eye.x, eye.y - EYE_HEIGHT, eye.z);
                    if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() || !level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty())
                        continue;
                    var hit = level.clip(new net.minecraft.world.level.ClipContext(eye, target, net.minecraft.world.level.ClipContext.Block.VISUAL,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS)
                        return eye;
                }
            }
        }
        System.out.println("[Sandclad] no clear view of it found, looking from above");
        return sandclad.position().add(0.5, 6, 3.5);
    }

    // Helpers --------------------------------------------------------------------------------------------------------------------------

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
