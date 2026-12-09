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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mycosis.CapMother;
import net.voxelindustry.voidheart.common.content.mycosis.CapSowing;
import net.voxelindustry.voidheart.common.content.mycosis.CapSprout;
import net.voxelindustry.voidheart.common.content.mycosis.MycosisContent;
import net.voxelindustry.voidheart.common.content.mycosis.SporePuffballBlock;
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
 * The Mycosis Hell's Cap Mother: posed through its actions, its sprouts through their growth; a volley sown round a player, more once it is hurt; a ripe
 * sprout's burst hurting and burning a pig and the Cap Mother and setting off a puffball; a sprout crushed underfoot and one struck, neither bursting; the
 * Cap Mother stooping to eat a ripe one to heal; its slam; what it drops; and in a real hell, one standing where its plan puts it.
 */
public class CapMotherClientTest implements FabricClientGameTest
{
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int SOUND_DRAWS = 200;
    private static final int MAX_SEARCH = 96;
    private static final int KILLS = 12;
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
            context.runOnClient(CapMotherClientTest::checkSoundsResolve);

            poses(context, server, waitForChunks);
            sprouts(context, server, waitForChunks);
            sowing(context, server, waitForChunks);
            burst(context, server, waitForChunks);
            weeding(context, server, waitForChunks);
            feeding(context, server, waitForChunks);
            slam(context, server, waitForChunks);
            drops(context, server, waitForChunks);
            waitHeard(context, List.of(VoidHeartSounds.CAP_MOTHER_SOW, VoidHeartSounds.CAP_SPORE_ROOT, VoidHeartSounds.CAP_SPROUT_BURST,
                    VoidHeartSounds.CAP_SPROUT_CRUSH, VoidHeartSounds.CAP_MOTHER_EAT, VoidHeartSounds.CAP_MOTHER_RAISE, VoidHeartSounds.CAP_MOTHER_SLAM),
                    "the Cap Mother's scenes");

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            inHell(context, server, seed, waitForChunks);

            server.runCommand("gamemode spectator @a");
            server.runCommand("effect clear @a");
            server.runCommand("clear @a");
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(VoidHeartSounds.CAP_MOTHER.ambient(), VoidHeartSounds.CAP_MOTHER.hurt(), VoidHeartSounds.CAP_MOTHER.death(),
                VoidHeartSounds.CAP_MOTHER.step(), VoidHeartSounds.CAP_MOTHER_SOW, VoidHeartSounds.CAP_MOTHER_RAISE, VoidHeartSounds.CAP_MOTHER_SLAM,
                VoidHeartSounds.CAP_MOTHER_EAT, VoidHeartSounds.CAP_SPORE_ROOT, VoidHeartSounds.CAP_SPROUT_BURST, VoidHeartSounds.CAP_SPROUT_CRUSH);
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

    /** Sounds played on the server reach the client a few ticks later, so the last scene's are given time to arrive. */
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

    private static void pad(ServerLevel level, BlockPos o, int x0, int x1, int z0, int z1, int height)
    {
        for (int x = x0; x <= x1; x++)
        {
            for (int z = z0; z <= z1; z++)
            {
                level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.PACKED_MUD.defaultBlockState());
                for (int y = 0; y <= height; y++)
                    level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static <T extends Mob> T stand(ServerLevel level, EntityType<T> type, double x, double y, double z, float yaw, boolean held)
    {
        var mob = type.create(level, EntitySpawnReason.COMMAND);
        if (mob == null)
            throw new AssertionError("No " + type + " could be made");
        mob.snapTo(x, y, z, yaw, 0);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        if (held)
            mob.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    private static CapMother mother(ServerLevel level, double x, double y, double z, float yaw, boolean held)
    {
        return stand(level, VoidHeartEntities.CAP_MOTHER, x, y, z, yaw, held);
    }

    private static CapSprout sprout(ServerLevel level, double x, double y, double z, long age)
    {
        var sprout = VoidHeartEntities.CAP_SPROUT.create(level, EntitySpawnReason.COMMAND);
        if (sprout == null)
            throw new AssertionError("No sprout could be made");
        sprout.snapTo(x, y, z, 0, 0);
        level.addFreshEntity(sprout);
        sprout.setAge(age);
        return sprout;
    }

    private static CapMother find(MinecraftServer minecraft, int id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof CapMother mother))
            throw new AssertionError("The Cap Mother " + id + " is gone");
        return mother;
    }

    private static float health(MinecraftServer minecraft, int id)
    {
        return minecraft.overworld().getEntity(id) instanceof LivingEntity living ? living.getHealth() : 0;
    }

    private static boolean gone(MinecraftServer minecraft, int id)
    {
        var entity = minecraft.overworld().getEntity(id);
        return entity == null || entity.isRemoved();
    }

    private static Vec3 playerAt(MinecraftServer minecraft)
    {
        return minecraft.getPlayerList().getPlayers().getFirst().position();
    }

    private static void playerFull(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            player.setHealth(player.getMaxHealth());
            player.clearFire();
        });
    }

    /** Sets the Cap Mother partway into an action and waits for the client to see it there. */
    private static void actionTo(ClientGameTestContext context, TestServerContext server, int id, CapMother.Action action, int ticks)
    {
        server.runOnServer(minecraft -> find(minecraft, id).setAction(action, ticks));
        context.waitFor(minecraft -> minecraft.level.getEntity(id) instanceof CapMother seen && seen.action() == action && seen.actionTicks() >= ticks,
                WAIT_LIMIT);
    }

    private static void cleanUp(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode spectator @a");
        server.runCommand("effect clear @a");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    // Poses --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos POSES = new BlockPos(500, 150, 0);

    /** At rest from before, beside and behind; gathering spores to sow; its arms raised and come down in a slam; stooped to eat. */
    private static void poses(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = POSES;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            pad(minecraft.overworld(), o, -6, 6, -6, 6, 5);
            return mother(minecraft.overworld(), o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, true).getId();
        });
        // It faces +z: stand before it
        look(server, o.getX() + 0.5, o.getY() + 2.2, o.getZ() + 4.5, o.getX() + 0.5, o.getY() + 1.4, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("cap-mother-rest");
        look(server, o.getX() + 4.5, o.getY() + 2.4, o.getZ() + 0.5, o.getX() + 0.5, o.getY() + 1.4, o.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("cap-mother-side");
        look(server, o.getX() + 0.5, o.getY() + 4.5, o.getZ() - 3.5, o.getX() + 0.5, o.getY() + 1.5, o.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("cap-mother-back-above");

        look(server, o.getX() + 3, o.getY() + 2.4, o.getZ() + 3.5, o.getX() + 0.5, o.getY() + 1.4, o.getZ() + 0.5);
        context.waitTicks(10);
        actionTo(context, server, id, CapMother.Action.SOW, CapSowing.SOW_THROW - 4);
        context.takeScreenshot("cap-mother-sow-gather");
        actionTo(context, server, id, CapMother.Action.SLAM, CapSowing.SLAM_WINDUP - 6);
        context.takeScreenshot("cap-mother-slam-raised");
        context.waitFor(minecraft -> minecraft.level.getEntity(id) instanceof CapMother seen && seen.action() == CapMother.Action.SLAM
                                     && seen.actionTicks() >= CapSowing.SLAM_WINDUP + 1, WAIT_LIMIT);
        context.takeScreenshot("cap-mother-slam-down");
        actionTo(context, server, id, CapMother.Action.STOOP, 10);
        context.takeScreenshot("cap-mother-stoop");

        server.runCommand("time set midnight");
        context.waitTicks(30);
        look(server, o.getX() + 0.5, o.getY() + 2.2, o.getZ() + 4.5, o.getX() + 0.5, o.getY() + 1.4, o.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("cap-mother-night");
        server.runCommand("time set noon");
        cleanUp(context, server);
    }

    private static final BlockPos SPROUTS = new BlockPos(560, 150, 0);

    /** Four sprouts in a row, from a speck just landed to one about to burst, by day and by night. */
    private static void sprouts(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = SPROUTS;
        arrive(context, server, waitForChunks, o);
        long[] ages = { 4, 50, CapSowing.RIPE_AT - 10, CapSowing.BURST_AT - 12 };
        server.runOnServer(minecraft ->
        {
            pad(minecraft.overworld(), o, -4, 4, -4, 4, 3);
            for (int i = 0; i < ages.length; i++)
                sprout(minecraft.overworld(), o.getX() - 1.5 + i, o.getY(), o.getZ() + 0.5, ages[i]);
        });
        look(server, o.getX() + 0.5, o.getY() + 1.6, o.getZ() + 3.2, o.getX() + 0.5, o.getY() + 0.25, o.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("cap-sprouts-day");
        server.runCommand("time set midnight");
        context.waitTicks(4);
        context.takeScreenshot("cap-sprouts-night");
        server.runCommand("time set noon");
        cleanUp(context, server);
    }

    // Sowing -------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos SOWING = new BlockPos(620, 150, 0);

    /** Whole, it throws two spores that take root in the ring round the player; hurt below a third, four more. */
    private static void sowing(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = SOWING;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            pad(minecraft.overworld(), o, -12, 12, -12, 14, 8);
            var mother = mother(minecraft.overworld(), o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, true);
            mother.setSowCooldown(1000);
            return mother.getId();
        });
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance 600 4 true");
        // The player stands eight blocks before it, watching from the side
        look(server, o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() + 8.5, o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 0.5);
        context.waitTicks(15);
        var foot = server.computeOnServer(CapMotherClientTest::playerAt);
        server.runOnServer(minecraft ->
        {
            var mother = find(minecraft, id);
            mother.setTarget(minecraft.getPlayerList().getPlayers().getFirst());
            mother.setSowCooldown(0);
        });
        context.waitFor(minecraft -> minecraft.level.getEntity(id) instanceof CapMother seen && seen.action() == CapMother.Action.SOW
                                     && seen.actionTicks() >= CapSowing.SOW_THROW + 3, WAIT_LIMIT);
        context.takeScreenshot("cap-mother-spores-flying");
        waitFor(context, server, "two sprouts to take root", minecraft -> sowed(minecraft, id).size() >= 2);
        context.waitTicks(4);
        context.takeScreenshot("cap-mother-sown");
        var first = server.computeOnServer(minecraft -> sowed(minecraft, id).stream().map(sprout -> sprout.position()).toList());
        for (var spot : first)
        {
            double away = Math.hypot(spot.x - foot.x, spot.z - foot.z);
            System.out.println("[Cap Mother] a spore took root " + away + " from the player");
            if (away < CapSowing.LAND_NEAR - 0.8 || away > CapSowing.LAND_FAR + 0.8)
                throw new AssertionError("A spore should land " + CapSowing.LAND_NEAR + " to " + CapSowing.LAND_FAR + " from the player, it landed " + away);
        }
        if (first.size() != CapSowing.volley(1))
            throw new AssertionError("Unhurt it should sow " + CapSowing.volley(1) + " sprouts, it sowed " + first.size());

        server.runOnServer(minecraft ->
        {
            var mother = find(minecraft, id);
            mother.setHealth(mother.getMaxHealth() * 0.3F);
            mother.setSowCooldown(0);
        });
        int expected = first.size() + CapSowing.volley(0.3F);
        waitFor(context, server, "four more sprouts once it is hurt", minecraft -> sowed(minecraft, id).size() >= expected);
        context.waitTicks(10);
        int total = server.computeOnServer(minecraft -> sowed(minecraft, id).size());
        System.out.println("[Cap Mother] hurt, it sowed " + (total - first.size()) + " more");
        if (total != expected)
            throw new AssertionError("Hurt below a third it should sow " + CapSowing.volley(0.3F) + " at once, it sowed " + (total - first.size()));
        cleanUp(context, server);
    }

    private static List<CapSprout> sowed(MinecraftServer minecraft, int id)
    {
        var mother = find(minecraft, id);
        return minecraft.overworld().getEntitiesOfClass(CapSprout.class, mother.getBoundingBox().inflate(24), sprout -> sprout.sowedBy(mother.getUUID()));
    }

    // The burst ----------------------------------------------------------------------------------------------------------------------

    private static final BlockPos BURST = new BlockPos(680, 150, 0);

    /** A sprout about to burst between a pig and the Cap Mother: both are hurt, the pig set alight, and a ripe puffball in reach swells. */
    private static void burst(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = BURST;
        arrive(context, server, waitForChunks, o);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -6, 6, -6, 6, 4);
            level.setBlockAndUpdate(o.offset(-2, 0, 0), MycosisContent.SPORE_PUFFBALL.defaultBlockState());
            var pig = stand(level, EntityTypes.PIG, o.getX() + 1.7, o.getY(), o.getZ() + 0.5, 0, true);
            var mother = mother(level, o.getX() + 0.5, o.getY(), o.getZ() + 2.4, 180, true);
            mother.setSowCooldown(1000);
            var sprout = sprout(level, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, CapSowing.BURST_AT - 20);
            return new int[] { pig.getId(), mother.getId(), sprout.getId() };
        });
        look(server, o.getX() + 0.5, o.getY() + 3, o.getZ() - 4.5, o.getX() + 0.5, o.getY() + 0.5, o.getZ() + 0.5);
        context.waitTicks(4);
        float pigBefore = server.computeOnServer(minecraft -> health(minecraft, ids[0]));
        float motherBefore = server.computeOnServer(minecraft -> health(minecraft, ids[1]));
        context.takeScreenshot("cap-sprout-swollen");
        waitFor(context, server, "the sprout to burst", minecraft -> gone(minecraft, ids[2]));
        context.waitTicks(1);
        context.takeScreenshot("cap-sprout-burst");
        var after = server.computeOnServer(minecraft ->
        {
            var pig = (LivingEntity) minecraft.overworld().getEntity(ids[0]);
            var mother = find(minecraft, ids[1]);
            var puffball = minecraft.overworld().getBlockState(o.offset(-2, 0, 0));
            boolean woke = puffball.is(MycosisContent.SPORE_PUFFBALL) && (puffball.getValue(SporePuffballBlock.SWELLING) || puffball.getValue(SporePuffballBlock.CLOUD));
            return new Object[] { pig == null ? 0F : pig.getHealth(), pig != null && pig.getRemainingFireTicks() > 0, mother.getHealth(),
                    mother.getRemainingFireTicks(), woke };
        });
        float pigTook = pigBefore - (float) after[0];
        float motherTook = motherBefore - (float) after[2];
        System.out.println("[Cap Mother] a burst took " + pigTook + " from a pig, set it alight " + after[1] + ", took " + motherTook
                           + " from the Cap Mother, and woke the puffball " + after[4]);
        if (pigTook < 3)
            throw new AssertionError("A burst should hurt a pig beside it, it took " + pigTook);
        if (!(boolean) after[1])
            throw new AssertionError("A burst should set a pig beside it alight");
        if (motherTook <= 0)
            throw new AssertionError("A burst should hurt the Cap Mother too");
        if ((int) after[3] > 0)
            throw new AssertionError("The Cap Mother should not catch fire");
        if (!(boolean) after[4])
            throw new AssertionError("A burst should set off a ripe puffball in reach");
        context.waitTicks(12);
        context.takeScreenshot("cap-sprout-puffball");
        cleanUp(context, server);
    }

    // Weeding ------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos WEEDING = new BlockPos(740, 150, 0);

    /** A sprout crushed underfoot and one struck go without a burst; a pig beside them is left unhurt. */
    private static void weeding(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = WEEDING;
        arrive(context, server, waitForChunks, o);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -6, 6, -6, 6, 4);
            var pig = stand(level, EntityTypes.PIG, o.getX() + 0.5, o.getY(), o.getZ() + 2.5, 0, true);
            var trodden = sprout(level, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 60);
            var struck = sprout(level, o.getX() + 3.5, o.getY(), o.getZ() + 0.5, 60);
            return new int[] { pig.getId(), trodden.getId(), struck.getId() };
        });
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance 600 4 true");
        look(server, o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() - 2.5, o.getX() + 0.5, o.getY(), o.getZ() + 0.5);
        context.waitTicks(10);
        float pigBefore = server.computeOnServer(minecraft -> health(minecraft, ids[0]));
        // Walked onto
        look(server, o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() + 0.5, o.getX() + 3.5, o.getY(), o.getZ() + 0.5);
        waitFor(context, server, "a sprout trodden on to be crushed", minecraft -> gone(minecraft, ids[1]));
        // Struck
        server.runOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            player.attack(minecraft.overworld().getEntity(ids[2]));
        });
        waitFor(context, server, "a sprout struck to be crushed", minecraft -> gone(minecraft, ids[2]));
        context.waitTicks(5);
        float pigTook = pigBefore - server.computeOnServer(minecraft -> health(minecraft, ids[0]));
        System.out.println("[Cap Mother] two sprouts weeded, a pig beside them took " + pigTook);
        if (pigTook > 0)
            throw new AssertionError("A weeded sprout should not burst, but a pig beside it took " + pigTook);
        cleanUp(context, server);
    }

    // Feeding ------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos FEEDING = new BlockPos(800, 150, 0);

    /** Hurt, it walks to a ripe sprout, stoops and eats it, healing, and the sprout never bursts. */
    private static void feeding(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = FEEDING;
        arrive(context, server, waitForChunks, o);
        int[] ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -6, 6, -6, 6, 4);
            var mother = mother(level, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, false);
            mother.setHealth(60);
            mother.setSowCooldown(1000);
            var sprout = sprout(level, o.getX() + 0.5, o.getY(), o.getZ() + 3.5, CapSowing.RIPE_AT);
            return new int[] { mother.getId(), sprout.getId() };
        });
        look(server, o.getX() + 4.5, o.getY() + 2.6, o.getZ() + 2, o.getX() + 0.5, o.getY() + 1, o.getZ() + 2);
        context.waitFor(minecraft -> minecraft.level.getEntity(ids[0]) instanceof CapMother seen && seen.action() == CapMother.Action.STOOP
                                     && seen.actionTicks() >= 10, WAIT_LIMIT);
        context.takeScreenshot("cap-mother-feeding");
        waitFor(context, server, "the sprout to be eaten", minecraft -> gone(minecraft, ids[1]));
        context.waitTicks(2);
        float healed = server.computeOnServer(minecraft -> health(minecraft, ids[0])) - 60;
        System.out.println("[Cap Mother] it ate a ripe sprout and healed " + healed);
        if (Math.abs(healed - CapSowing.FEED_HEAL) > 0.5F)
            throw new AssertionError("Eating a ripe sprout should heal it " + CapSowing.FEED_HEAL + ", it healed " + healed);
        cleanUp(context, server);
    }

    // The slam -----------------------------------------------------------------------------------------------------------------------

    private static final BlockPos SLAM = new BlockPos(860, 150, 0);

    /** A player close before it is struck for its slam's damage and thrown back. */
    private static void slam(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = SLAM;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            pad(minecraft.overworld(), o, -8, 8, -8, 8, 5);
            var mother = mother(minecraft.overworld(), o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, true);
            mother.setSowCooldown(100000);
            return mother.getId();
        });
        server.runCommand("gamemode survival @a");
        server.runCommand("effect clear @a");
        look(server, o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() + 2.4, o.getX() + 0.5, o.getY() + 1.6, o.getZ() + 0.5);
        context.waitTicks(10);
        playerFull(server);
        var from = server.computeOnServer(CapMotherClientTest::playerAt);
        server.runOnServer(minecraft -> find(minecraft, id).setTarget(minecraft.getPlayerList().getPlayers().getFirst()));
        context.waitFor(minecraft -> minecraft.level.getEntity(id) instanceof CapMother seen && seen.action() == CapMother.Action.SLAM
                                     && seen.actionTicks() >= CapSowing.SLAM_WINDUP - 5, WAIT_LIMIT);
        context.takeScreenshot("cap-mother-slam-windup");
        waitFor(context, server, "the slam to land", minecraft -> find(minecraft, id).actionTicks() >= CapSowing.SLAM_WINDUP);
        context.waitTicks(3);
        float left = server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getHealth());
        context.waitTicks(15);
        var to = server.computeOnServer(CapMotherClientTest::playerAt);
        double thrown = Math.hypot(to.x - from.x, to.z - from.z);
        System.out.println("[Cap Mother] its slam took " + (20 - left) + " and threw the player " + thrown);
        if (Math.abs(20 - left - CapSowing.SLAM_DAMAGE) > 0.5F)
            throw new AssertionError("Its slam should hurt a player before it for " + CapSowing.SLAM_DAMAGE + " on normal, it took " + (20 - left));
        if (thrown < 1)
            throw new AssertionError("Its slam should throw a player back, it moved them " + thrown);
        server.runCommand("effect give @a minecraft:instant_health 1 5 true");
        cleanUp(context, server);
    }

    // Drops --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos DROPS = new BlockPos(920, 150, 0);

    private static void drops(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = DROPS;
        arrive(context, server, waitForChunks, o);
        int[] counts = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -4, 4, -4, 4, 4);
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            int shroomlights = 0, ingots = 0, other = 0, none = 0;
            for (int kill = 0; kill < KILLS; kill++)
            {
                var mother = mother(level, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, true);
                mother.hurtServer(level, level.damageSources().playerAttack(player), 10000);
                if (mother.isAlive())
                    throw new AssertionError("A Cap Mother struck by a player should die");
                int here = 0;
                for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(4)))
                {
                    var stack = item.getItem();
                    if (stack.is(Items.SHROOMLIGHT))
                        here += stack.getCount();
                    else if (stack.is(VoidHeartItems.SEETHING_STEEL_INGOT))
                        ingots += stack.getCount();
                    else
                        other++;
                    item.discard();
                }
                if (here == 0)
                    none++;
                shroomlights += here;
            }
            return new int[] { shroomlights, ingots, other, none };
        });
        System.out.println("[Cap Mother] " + KILLS + " kills dropped " + counts[0] + " shroomlights, " + counts[1] + " seething steel ingots and " + counts[2]
                           + " other items");
        if (counts[3] > 0)
            throw new AssertionError(counts[3] + " Cap Mothers dropped no shroomlight");
        if (counts[1] == 0)
            throw new AssertionError("No Cap Mother in " + KILLS + " dropped the Mycosis Hell's sin metal");
        cleanUp(context, server);
    }

    // A real hell --------------------------------------------------------------------------------------------------------------------

    private record Haunt(DungeonAddress address, BlockPos mother) {}

    private static Haunt haunt(long seed)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.MYCOSIS, 3, index);
            var plan = VoidDungeons.plan(seed, address);
            for (var mob : plan.mobs())
            {
                if (mob.mob() == DungeonMob.CAP_MOTHER)
                    return new Haunt(address, address.origin().offset(mob.x(), mob.y(), mob.z()));
            }
        }
        throw new AssertionError("No hell with a Cap Mother found");
    }

    private static CapMother nearest(MinecraftServer minecraft, BlockPos spot)
    {
        var found = VoidDungeons.level(minecraft).getEntitiesOfClass(CapMother.class, new AABB(spot).inflate(24));
        if (found.isEmpty())
            throw new AssertionError("No Cap Mother stands near " + spot.toShortString());
        return found.stream().min(java.util.Comparator.comparingDouble(mother -> mother.distanceToSqr(Vec3.atBottomCenterOf(spot)))).orElseThrow();
    }

    private static void inHell(ClientGameTestContext context, TestServerContext server, long seed, Runnable waitForChunks)
    {
        var haunt = haunt(seed);
        var spot = haunt.mother();
        System.out.println("[Cap Mother] haunting " + haunt.address() + " at " + spot.toShortString());
        look(server, "voidheart:dungeons", spot.getX() + 0.5, spot.getY() + 8, spot.getZ() + 0.5, spot.getX() + 0.5, spot.getY(), spot.getZ() + 3.5);
        settle(context, waitForChunks);
        waitFor(context, server, "a Cap Mother to stand near its planned spot", minecraft ->
                !VoidDungeons.level(minecraft).getEntitiesOfClass(CapMother.class, new AABB(spot).inflate(24)).isEmpty());
        context.waitTicks(20);
        var position = server.computeOnServer(minecraft ->
        {
            var mother = nearest(minecraft, spot);
            mother.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            return mother.position();
        });
        System.out.println("[Cap Mother] it stands " + Math.sqrt(position.distanceToSqr(Vec3.atBottomCenterOf(spot))) + " from its planned spot");
        var eye = server.computeOnServer(minecraft -> viewpoint(minecraft, nearest(minecraft, spot)));
        look(server, "voidheart:dungeons", eye.x, eye.y, eye.z, position.x, position.y + 1.4, position.z);
        context.waitTicks(20);
        context.takeScreenshot("cap-mother-hell");
    }

    /** The nearest open spot four to eight blocks from it, a little over it, with nothing between, to see it from. */
    private static Vec3 viewpoint(MinecraftServer minecraft, CapMother mother)
    {
        var level = VoidDungeons.level(minecraft);
        var target = mother.position().add(0, 1.4, 0);
        for (int reach = 4; reach <= 8; reach++)
        {
            for (int step = 0; step < 16; step++)
            {
                double angle = step * Math.PI / 8;
                for (double up = 2.4; up >= 1.0; up -= 0.5)
                {
                    var eye = mother.position().add(Math.cos(angle) * reach, up, Math.sin(angle) * reach);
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
        System.out.println("[Cap Mother] no clear view of it found, looking from above");
        return mother.position().add(0.5, 6, 3.5);
    }

    // Helpers ------------------------------------------------------------------------------------------------------------------------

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
