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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.voidtemple.Undertow;
import net.voxelindustry.voidheart.common.content.voidtemple.UndertowBreath;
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
 * The Void Temple's Undertow: posed through its breath; its in-breath pulling a player, less while they sneak, a pig and an item, and bending an arrow
 * toward it; its out-breath throwing a player and hurting them; blows and arrows turned aside until its core opens; what it drops; and in a real temple, one
 * hanging where its plan puts it.
 */
public class UndertowClientTest implements FabricClientGameTest
{
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int SOUND_DRAWS = 200;
    private static final int MAX_SEARCH = 96;
    private static final int KILLS = 12;
    private static final int PULL_TICKS = 30;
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
            context.runOnClient(UndertowClientTest::checkSoundsResolve);

            poses(context, server, waitForChunks);
            pull(context, server, waitForChunks);
            exhale(context, server, waitForChunks);
            shards(context, server, waitForChunks);
            drops(context, server, waitForChunks);
            expectHeard(List.of(VoidHeartSounds.UNDERTOW_INHALE, VoidHeartSounds.UNDERTOW_EXHALE, VoidHeartSounds.UNDERTOW_DEFLECT), "the Undertow's scenes");

            long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
            inTemple(context, server, seed, waitForChunks);

            server.runCommand("gamemode spectator @a");
            server.runCommand("effect clear @a");
            server.runCommand("clear @a");
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(VoidHeartSounds.UNDERTOW.ambient(), VoidHeartSounds.UNDERTOW.hurt(), VoidHeartSounds.UNDERTOW.death(), VoidHeartSounds.UNDERTOW.step(),
                VoidHeartSounds.UNDERTOW_INHALE, VoidHeartSounds.UNDERTOW_EXHALE, VoidHeartSounds.UNDERTOW_DEFLECT);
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

    private static void pad(ServerLevel level, BlockPos o, int x0, int x1, int z0, int z1, int height)
    {
        for (int x = x0; x <= x1; x++)
        {
            for (int z = z0; z <= z1; z++)
            {
                level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                for (int y = 0; y <= height; y++)
                    level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static <T extends Mob> T stand(ServerLevel level, EntityType<T> type, double x, double y, double z, float yaw)
    {
        var mob = type.create(level, EntitySpawnReason.COMMAND);
        if (mob == null)
            throw new AssertionError("No " + type + " could be made");
        mob.snapTo(x, y, z, yaw, 0);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    /** An Undertow held where it is set, hanging at its height over the pad. */
    private static Undertow undertow(ServerLevel level, BlockPos o)
    {
        return stand(level, VoidHeartEntities.UNDERTOW, o.getX() + 0.5, o.getY() + Undertow.HOVER, o.getZ() + 0.5, 0);
    }

    private static Undertow find(MinecraftServer minecraft, int id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof Undertow undertow))
            throw new AssertionError("The Undertow " + id + " is gone");
        return undertow;
    }

    private static float health(MinecraftServer minecraft, int id)
    {
        return minecraft.overworld().getEntity(id) instanceof LivingEntity living ? living.getHealth() : 0;
    }

    private static Vec3 position(MinecraftServer minecraft, int id)
    {
        var entity = minecraft.overworld().getEntity(id);
        if (entity == null)
            throw new AssertionError("Entity " + id + " is gone");
        return entity.position();
    }

    private static Vec3 playerAt(MinecraftServer minecraft)
    {
        return minecraft.getPlayerList().getPlayers().getFirst().position();
    }

    /** Sets the Undertow to a point of its breath and waits for the client to see it there. */
    private static void breathTo(ClientGameTestContext context, TestServerContext server, int id, int tick)
    {
        server.runOnServer(minecraft -> find(minecraft, id).setBreath(tick));
        var phase = UndertowBreath.phaseAt(tick);
        context.waitFor(minecraft -> minecraft.level.getEntity(id) instanceof Undertow seen && seen.phase() == phase, WAIT_LIMIT);
    }

    // Poses --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos POSES = new BlockPos(500, 150, 0);

    /** At rest, drawing breath, just breathed out and breathing out, from before and beside it. */
    private static void poses(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = POSES;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            pad(minecraft.overworld(), o, -5, 5, -5, 5, 5);
            return undertow(minecraft.overworld(), o).getId();
        });
        look(server, o.getX() + 0.5, o.getY() + 1.9, o.getZ() + 3.5, o.getX() + 0.5, o.getY() + 1.6, o.getZ() + 0.5);
        settle(context, waitForChunks);

        breathTo(context, server, id, 10);
        context.takeScreenshot("undertow-rest");
        breathTo(context, server, id, UndertowBreath.inhaleAt() + UndertowBreath.IN_TICKS / 2);
        context.takeScreenshot("undertow-in-half");
        breathTo(context, server, id, UndertowBreath.exhaleAt() - 4);
        context.takeScreenshot("undertow-in-closed");
        context.waitFor(minecraft -> minecraft.level.getEntity(id) instanceof Undertow seen && seen.coreOpen(), WAIT_LIMIT);
        context.waitTicks(3);
        context.takeScreenshot("undertow-out-flung");
        look(server, o.getX() + 3.5, o.getY() + 2.3, o.getZ() + 0.5, o.getX() + 0.5, o.getY() + 1.5, o.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("undertow-out-side");
        server.runCommand("time set midnight");
        context.waitTicks(4);
        breathTo(context, server, id, UndertowBreath.exhaleAt() + 6);
        context.takeScreenshot("undertow-out-night");
        breathTo(context, server, id, 10);
        context.takeScreenshot("undertow-rest-night");
        server.runCommand("time set noon");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    // The in-breath ------------------------------------------------------------------------------------------------------------------

    private static final BlockPos PULL = new BlockPos(560, 150, 0);
    private static final double PULL_FROM = 6;

    /** A player six blocks off is drawn toward it, less while sneaking; a pig and an item too; an arrow passing beside it bends toward it. */
    private static void pull(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = PULL;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            pad(minecraft.overworld(), o, -10, 10, -10, 10, 5);
            return undertow(minecraft.overworld(), o).getId();
        });
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance 120 4 true");

        double plain = drawn(context, server, id, o, false);
        double sneaking = drawn(context, server, id, o, true);
        System.out.println("[Undertow] its in-breath drew a player " + plain + " blocks from " + PULL_FROM + " off, " + sneaking + " while sneaking");
        if (plain < 0.8)
            throw new AssertionError("The in-breath should draw a player in, it drew them " + plain);
        if (sneaking > plain * 0.7)
            throw new AssertionError("Sneaking should halve the pull, it drew " + sneaking + " against " + plain);
        server.runCommand("gamemode spectator @a");

        // A pig and an item, by the server
        int[] others = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var pig = stand(level, EntityTypes.PIG, o.getX() + 0.5 - PULL_FROM, o.getY(), o.getZ() + 0.5, 0);
            var item = new ItemEntity(level, o.getX() + 0.5, o.getY() + 0.2, o.getZ() + 0.5 - 5, new ItemStack(Items.STONE));
            item.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(item);
            return new int[] { pig.getId(), item.getId() };
        });
        Vec3[] before = server.computeOnServer(minecraft -> new Vec3[] { position(minecraft, others[0]), position(minecraft, others[1]) });
        server.runOnServer(minecraft -> find(minecraft, id).setBreath(UndertowBreath.inhaleAt()));
        look(server, o.getX() + 0.5, o.getY() + 6, o.getZ() + 7.5, o.getX() + 0.5, o.getY(), o.getZ() + 0.5);
        context.waitTicks(PULL_TICKS / 2);
        context.takeScreenshot("undertow-pulling");
        context.waitTicks(PULL_TICKS / 2);
        Vec3[] after = server.computeOnServer(minecraft -> new Vec3[] { position(minecraft, others[0]), position(minecraft, others[1]) });
        double pig = after[0].x - before[0].x;
        double item = after[1].z - before[1].z;
        System.out.println("[Undertow] it drew a pig " + pig + " and an item " + item + " blocks");
        if (pig < 0.8 || item < 0.8)
            throw new AssertionError("The in-breath should draw in creatures and items too");

        // An arrow flying past two and a half blocks to the side bends toward it
        server.runOnServer(minecraft -> minecraft.overworld().getEntity(others[1]).discard());
        int arrow = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            find(minecraft, id).setBreath(UndertowBreath.inhaleAt() + 4);
            var core = find(minecraft, id).core();
            var shot = EntityTypes.ARROW.create(level, EntitySpawnReason.COMMAND);
            shot.snapTo(core.x - 8, core.y, core.z + 2.5, 0, 0);
            shot.setDeltaMovement(1.6, 0.05, 0);
            level.addFreshEntity(shot);
            return shot.getId();
        });
        context.waitTicks(4);
        double bent = server.computeOnServer(minecraft ->
        {
            var core = find(minecraft, id).core();
            var shot = minecraft.overworld().getEntity(arrow);
            return shot == null ? 0 : shot.getZ() - core.z;
        });
        System.out.println("[Undertow] an arrow loosed 2.5 blocks to its side was 2.5 -> " + bent + " off after 4 ticks");
        if (bent > 2.2)
            throw new AssertionError("Its in-breath should bend a passing arrow toward it");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    /** How far a player standing six blocks off is drawn in by one in-breath, sneaking or not. */
    private static double drawn(ClientGameTestContext context, TestServerContext server, int id, BlockPos o, boolean sneak)
    {
        server.runOnServer(minecraft -> find(minecraft, id).setBreath(10));
        look(server, o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() + 0.5 + PULL_FROM, o.getX() + 0.5, o.getY() + 1.3, o.getZ() + 0.5);
        context.waitTicks(15);
        if (sneak)
        {
            context.getInput().holdKey(options -> options.keyShift);
            context.waitTicks(5);
        }
        double from = server.computeOnServer(UndertowClientTest::playerAt).z;
        server.runOnServer(minecraft -> find(minecraft, id).setBreath(UndertowBreath.inhaleAt()));
        context.waitTicks(PULL_TICKS);
        double to = server.computeOnServer(UndertowClientTest::playerAt).z;
        if (sneak)
            context.getInput().releaseKey(options -> options.keyShift);
        server.runOnServer(minecraft -> find(minecraft, id).setBreath(10));
        return from - to;
    }

    // The out-breath -----------------------------------------------------------------------------------------------------------------

    private static final BlockPos EXHALE = new BlockPos(620, 150, 0);

    /** A player two blocks from it is thrown and hurt as it breathes out. */
    private static void exhale(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = EXHALE;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            pad(minecraft.overworld(), o, -12, 12, -12, 12, 5);
            var undertow = undertow(minecraft.overworld(), o);
            undertow.setBreath(10);
            return undertow.getId();
        });
        server.runCommand("gamemode survival @a");
        server.runCommand("effect clear @a");
        look(server, o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() + 2.5, o.getX() + 0.5, o.getY() + 1.3, o.getZ() + 0.5);
        context.waitTicks(15);
        server.runOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            player.setHealth(player.getMaxHealth());
        });
        var from = server.computeOnServer(UndertowClientTest::playerAt);
        server.runOnServer(minecraft -> find(minecraft, id).setBreath(UndertowBreath.exhaleAt() - 2));
        context.waitTicks(6);
        // Read before a full stomach heals it back
        float left = server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getHealth());
        context.takeScreenshot("undertow-throw");
        context.waitTicks(20);
        var to = server.computeOnServer(UndertowClientTest::playerAt);
        double thrown = to.z - from.z;
        System.out.println("[Undertow] its out-breath threw a player " + thrown + " blocks and took " + (20 - left) + " health");
        if (thrown < 2)
            throw new AssertionError("Its out-breath should throw a player standing by it, it threw them " + thrown);
        if (Math.abs(20 - left - Undertow.THROW_DAMAGE) > 0.5F)
            throw new AssertionError("Its throw should hurt a player beside it for " + Undertow.THROW_DAMAGE + " on normal, it took " + (20 - left));
        server.runCommand("gamemode spectator @a");
        server.runCommand("effect give @a minecraft:instant_health 1 5 true");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    // The shards ---------------------------------------------------------------------------------------------------------------------

    private static final BlockPos SHARDS = new BlockPos(680, 150, 0);

    /** A player's blow and an arrow turned aside while its core is shut, both landing while it stands open. */
    private static void shards(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = SHARDS;
        arrive(context, server, waitForChunks, o);
        int id = server.computeOnServer(minecraft ->
        {
            pad(minecraft.overworld(), o, -6, 6, -6, 6, 5);
            return undertow(minecraft.overworld(), o).getId();
        });
        look(server, o.getX() + 0.5, o.getY() + 2, o.getZ() + 3.5, o.getX() + 0.5, o.getY() + 1.3, o.getZ() + 0.5);
        settle(context, waitForChunks);
        float[] blows = new float[4];
        int[] stages = { 10, UndertowBreath.inhaleAt() + 10, UndertowBreath.exhaleAt() + 4 };
        for (int i = 0; i < stages.length; i++)
        {
            int stage = stages[i];
            int at = i;
            blows[at] = server.computeOnServer(minecraft ->
            {
                var undertow = find(minecraft, id);
                undertow.setBreath(stage);
                undertow.damageCooldownTime = 0;
                float before = undertow.getHealth();
                var player = minecraft.getPlayerList().getPlayers().getFirst();
                undertow.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player), 6);
                return before - undertow.getHealth();
            });
            context.waitTicks(12);
        }
        context.takeScreenshot("undertow-struck-open");
        System.out.println("[Undertow] a blow of 6 took " + blows[0] + " at rest, " + blows[1] + " drawing breath and " + blows[2] + " with its core open");
        if (blows[0] > 0 || blows[1] > 0)
            throw new AssertionError("Its shards should turn a blow aside while its core is shut");
        if (blows[2] < 4)
            throw new AssertionError("A blow should land while its core stands open, it took " + blows[2]);

        // A real arrow, shot at it at rest and again with its core open
        float[] arrows = new float[2];
        int[] arrowStages = { 5, UndertowBreath.exhaleAt() + 2 };
        for (int i = 0; i < arrowStages.length; i++)
        {
            int stage = arrowStages[i];
            float before = server.computeOnServer(minecraft ->
            {
                var undertow = find(minecraft, id);
                undertow.setBreath(stage);
                undertow.damageCooldownTime = 0;
                var level = minecraft.overworld();
                var core = undertow.core();
                var shot = EntityTypes.ARROW.create(level, EntitySpawnReason.COMMAND);
                shot.snapTo(core.x, core.y, core.z + 4, 180, 0);
                shot.setDeltaMovement(0, 0.04, -2);
                level.addFreshEntity(shot);
                return undertow.getHealth();
            });
            context.waitTicks(8);
            arrows[i] = before - server.computeOnServer(minecraft -> health(minecraft, id));
        }
        System.out.println("[Undertow] an arrow took " + arrows[0] + " at rest and " + arrows[1] + " with its core open");
        if (arrows[0] > 0)
            throw new AssertionError("Its shards should turn an arrow aside while its core is shut");
        if (arrows[1] <= 0)
            throw new AssertionError("An arrow should land while its core stands open");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    // Drops --------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos DROPS = new BlockPos(740, 150, 0);

    private static void drops(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = DROPS;
        arrive(context, server, waitForChunks, o);
        int[] counts = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            pad(level, o, -4, 4, -4, 4, 4);
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            int shards = 0, ingots = 0, other = 0, none = 0;
            for (int kill = 0; kill < KILLS; kill++)
            {
                var undertow = undertow(level, o);
                undertow.setBreath(UndertowBreath.exhaleAt() + 5);
                undertow.hurtServer(level, level.damageSources().playerAttack(player), 10000);
                if (undertow.isAlive())
                    throw new AssertionError("An Undertow struck open by a player should die");
                int here = 0;
                for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(4)))
                {
                    var stack = item.getItem();
                    if (stack.is(VoidHeartItems.OBSIDIAN_SHARD))
                        here += stack.getCount();
                    else if (stack.is(VoidHeartItems.LISTLESS_LEAD_INGOT))
                        ingots += stack.getCount();
                    else
                        other++;
                    item.discard();
                }
                if (here == 0)
                    none++;
                shards += here;
            }
            return new int[] { shards, ingots, other, none };
        });
        System.out.println("[Undertow] " + KILLS + " kills dropped " + counts[0] + " obsidian shards, " + counts[1] + " listless lead ingots and " + counts[2]
                           + " other items");
        if (counts[3] > 0)
            throw new AssertionError(counts[3] + " Undertows dropped no shard");
        if (counts[1] == 0)
            throw new AssertionError("No Undertow in " + KILLS + " dropped the Temple's sin metal");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(2);
    }

    // A real temple ------------------------------------------------------------------------------------------------------------------

    private record Haunt(DungeonAddress address, BlockPos undertow) {}

    private static Haunt haunt(long seed)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.TEMPLE, 3, index);
            var plan = VoidDungeons.plan(seed, address);
            for (var mob : plan.mobs())
            {
                if (mob.mob() == DungeonMob.UNDERTOW)
                    return new Haunt(address, address.origin().offset(mob.x(), mob.y(), mob.z()));
            }
        }
        throw new AssertionError("No temple with an Undertow found");
    }

    private static Undertow nearest(MinecraftServer minecraft, BlockPos spot)
    {
        var found = VoidDungeons.level(minecraft).getEntitiesOfClass(Undertow.class, new AABB(spot).inflate(24));
        if (found.isEmpty())
            throw new AssertionError("No Undertow hangs near " + spot.toShortString());
        return found.stream().min(java.util.Comparator.comparingDouble(undertow -> undertow.distanceToSqr(Vec3.atBottomCenterOf(spot)))).orElseThrow();
    }

    private static void inTemple(ClientGameTestContext context, TestServerContext server, long seed, Runnable waitForChunks)
    {
        var haunt = haunt(seed);
        var spot = haunt.undertow();
        System.out.println("[Undertow] haunting " + haunt.address() + " at " + spot.toShortString());
        look(server, "voidheart:dungeons", spot.getX() + 0.5, spot.getY() + 8, spot.getZ() + 0.5, spot.getX() + 0.5, spot.getY(), spot.getZ() + 3.5);
        settle(context, waitForChunks);
        waitFor(context, server, "an Undertow to hang near its planned spot", minecraft ->
                !VoidDungeons.level(minecraft).getEntitiesOfClass(Undertow.class, new AABB(spot).inflate(24)).isEmpty());
        context.waitTicks(20);
        var position = server.computeOnServer(minecraft ->
        {
            var undertow = nearest(minecraft, spot);
            undertow.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            return undertow.position();
        });
        System.out.println("[Undertow] it hangs " + Math.sqrt(position.distanceToSqr(Vec3.atBottomCenterOf(spot))) + " from its planned spot, "
                           + (position.y - spot.getY()) + " over its floor");
        var eye = server.computeOnServer(minecraft -> viewpoint(minecraft, nearest(minecraft, spot)));
        look(server, "voidheart:dungeons", eye.x, eye.y, eye.z, position.x, position.y + 0.6, position.z);
        context.waitTicks(20);
        context.takeScreenshot("undertow-temple");
        server.runOnServer(minecraft -> nearest(minecraft, spot).setBreath(UndertowBreath.exhaleAt() + 3));
        context.waitTicks(4);
        context.takeScreenshot("undertow-temple-open");
    }

    /** The nearest open spot three to seven blocks from it, a little over it, with nothing between, to see it from. */
    private static Vec3 viewpoint(MinecraftServer minecraft, Undertow undertow)
    {
        var level = VoidDungeons.level(minecraft);
        var target = undertow.core();
        for (int reach = 3; reach <= 7; reach++)
        {
            for (int step = 0; step < 16; step++)
            {
                double angle = step * Math.PI / 8;
                for (double up = 2.2; up >= 0.6; up -= 0.5)
                {
                    var eye = undertow.position().add(Math.cos(angle) * reach, up + 0.8, Math.sin(angle) * reach);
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
        System.out.println("[Undertow] no clear view of it found, looking from above");
        return undertow.position().add(0.5, 6, 3.5);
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
