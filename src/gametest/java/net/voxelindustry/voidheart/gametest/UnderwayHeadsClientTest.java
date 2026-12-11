package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import net.voxelindustry.voidheart.common.content.research.Discoveries;
import net.voxelindustry.voidheart.common.content.research.Discovery;
import net.voxelindustry.voidheart.common.content.underway.SecurityBalance;
import net.voxelindustry.voidheart.common.content.underway.MarshalLampBlock;
import net.voxelindustry.voidheart.common.content.underway.StokerWhistleBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.voxelindustry.voidheart.common.content.underway.security.Marshal;
import net.voxelindustry.voidheart.common.content.underway.security.MountedUnit;
import net.voxelindustry.voidheart.common.content.underway.security.SecurityMob;
import net.voxelindustry.voidheart.common.content.underway.security.Stoker;
import net.voxelindustry.voidheart.common.energy.storage.RubrumBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayFort;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNode;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayRuin;
import net.voxelindustry.voidheart.common.world.underway.UnderwayUnit;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A station's head unit, the Stoker, posted asleep in its power plant when its fort is written, and never refitted. A cell wakes it, and while it fights it
 * burns the cell about six times as fast, faster and harder the fuller the cell, and rams what it hunts after drawing back. Pulled from its cell with the
 * alarm sounding, it banks: slow, its blows halved, its firebox door open and every blow telling twice. Slain by a player it drops its whistle and an
 * Epiphany, counts as a wreck of its section and is remembered as a discovery; the whistle, set down and powered, shrills.
 * <p>
 * A hub's head unit, the Marshal, posted asleep in its control room. Woken, it signals a player it sees and marks them, ringed in amber on every client,
 * and its section's units turn on them; the mark fades once it has lost sight of them, and a blow on it marks whoever struck. At half health it calls its
 * section's reserve once, its lamp sweeping the ceiling. Slain by a player it drops its lamp and an Epiphany; the lamp, set down and powered, flashes.
 */
public class UnderwayHeadsClientTest implements FabricClientGameTest
{
    private static final int SEARCH = 12;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final String TAG = "underway_heads_staged";
    /** Long enough to tell its burn from the section's own drain, which is a sixth of it. */
    private static final int BURN_TICKS = 100;
    private static final float TEST_BLOW = 10;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("difficulty normal");
            server.runCommand("gamemode creative @a");
            server.runCommand("gamerule advance_time false");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            boolean hudWasHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
            if (!hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);

            var fort = server.computeOnServer(minecraft -> findFort(VoidDaedalus.level(minecraft).getSeed(), UnderwayNode.STATION));
            int index = headIndex(fort);
            var unit = fort.units().get(index);
            var post = new BlockPos(fort.frame().x(unit.along(), unit.across()), unit.y(), fort.frame().z(unit.along(), unit.across()));
            var key = new UnderwaySecurity.Key(fort.pos().x(), fort.pos().z(), unit.section());
            System.out.println("[UnderwayHeads] " + fort.node() + " " + fort.ruin() + " under " + fort.pos() + ": its Stoker, unit " + index + ", posted at " + post.toShortString());

            var front = front(fort, unit, post, 5);
            aim(context, server, front.x, front.y, front.z, post.getX() + 0.5, post.getY() + 1.6, post.getZ() + 0.5);
            int x0 = fort.pos().originX();
            int z0 = fort.pos().originZ();
            server.runCommand("execute in voidheart:daedalus run forceload add " + x0 + " " + z0 + " " + (x0 + DistrictPos.SIZE - 1) + " " + (z0 + DistrictPos.SIZE - 1));
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The Stoker was never posted", minecraft -> stoker(minecraft, fort, index) != null);

            asleep(context, server, fort, index);
            live(context, server, fort, index, key, front, post);
            banked(context, server, fort, index, key, front, post);
            slain(context, server, fort, index, key, front);
            whistle(context, server, front);
            server.runCommand("execute in voidheart:daedalus run forceload remove all");

            marshal(context, world, server);

            server.runCommand("tick unfreeze");
            server.runCommand("kill @e[tag=" + TAG + "]");
            server.runCommand("execute in voidheart:daedalus run forceload remove all");
            server.runCommand("effect clear @a");
            server.runCommand("gamemode creative @a");
            if (!hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    /** Posted asleep, unrefitted, at its full health and armour; the rest of the fort's guard is taken away, so only it answers what follows. */
    private static void asleep(ClientGameTestContext context, TestServerContext server, UnderwayFort fort, int index)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var stoker = stoker(minecraft, fort, index);
            expect(!stoker.isAwake(), "The Stoker was awake in a dark section");
            expect(!EliteMobs.isElite(stoker), "The Stoker was refitted");
            expect(stoker.getMaxHealth() == SecurityBalance.STOKER_HEALTH, "The Stoker has " + stoker.getMaxHealth() + " health, not " + SecurityBalance.STOKER_HEALTH);
            expect(stoker.getAttributeValue(Attributes.ARMOR) == SecurityBalance.STOKER_ARMOUR, "The Stoker has " + stoker.getAttributeValue(Attributes.ARMOR) + " armour");
            level.getEntitiesOfClass(Mob.class, district(fort), mob -> (mob instanceof SecurityMob || mob instanceof MountedUnit) && mob != stoker).forEach(Entity::discard);
        });
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("underway-stoker-asleep").withSize(1280, 720));
    }

    /**
     * A cell wakes it. Hunting a pig, it burns the cell about six times as fast as the section alone, moves and hits harder on a full cell, and rams the
     * pig after drawing back.
     */
    private static void live(ClientGameTestContext context, TestServerContext server, UnderwayFort fort, int index, UnderwaySecurity.Key key, Vec3 front, BlockPos post)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            UnderwaySecurity.of(level).insertCell(level, key, RubrumBalance.CELL_CAPACITY);
        });
        waitFor(context, server, SecurityBalance.STOKER_WAKE_TICKS + 40, "A cell did not wake the Stoker", minecraft -> stoker(minecraft, fort, index).isUnderPressure());
        context.waitTicks(15);
        context.takeScreenshot(TestScreenshotOptions.of("underway-stoker-live").withSize(1280, 720));

        server.runOnServer(minecraft ->
        {
            var stoker = stoker(minecraft, fort, index);
            expect(stoker.fill() > 0.95F, "The Stoker reads its cell " + stoker.fill() + " full");
            double speed = stoker.getAttributeValue(Attributes.MOVEMENT_SPEED) / stoker.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
            double damage = stoker.getAttributeValue(Attributes.ATTACK_DAMAGE) / stoker.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
            System.out.println("[UnderwayHeads] on a full cell it moves " + speed + " and hits " + damage + " times as hard");
            expect(Math.abs(speed - SecurityBalance.STOKER_STOKE_FULL) < 0.02, "On a full cell the Stoker moves " + speed + " times as fast, not " + SecurityBalance.STOKER_STOKE_FULL);
            expect(Math.abs(damage - SecurityBalance.STOKER_STOKE_FULL) < 0.02, "On a full cell the Stoker hits " + damage + " times as hard, not " + SecurityBalance.STOKER_STOKE_FULL);
            // A blow on it lands whole while it burns
            stoker.setInvulnerableTime(0);
            float before = stoker.getHealth();
            stoker.hurtServer(VoidDaedalus.level(minecraft), stoker.damageSources().magic(), TEST_BLOW);
            expect(Math.abs(before - stoker.getHealth() - TEST_BLOW) < 0.01, "A blow of " + TEST_BLOW + " took " + (before - stoker.getHealth()) + " from the live Stoker");
            stoker.setHealth(stoker.getMaxHealth());
        });

        // A pig to hunt, too tough for one ram, stood where it can't walk off, a few blocks in front of the Stoker
        var preyAt = front(fort, fort.units().get(index), post, 4);
        var prey = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var pig = stage(level, preyAt);
            var stoker = stoker(minecraft, fort, index);
            stoker.setTarget(pig);
            return pig.getId();
        });
        server.runCommand("gamemode spectator @a");
        var camera = front(fort, fort.units().get(index), post, 9);
        aim(context, server, camera.x, camera.y + 1, camera.z, post.getX() + 0.5, post.getY() + 1.2, post.getZ() + 0.5);

        long start = server.computeOnServer(minecraft -> UnderwaySecurity.of(VoidDaedalus.level(minecraft)).charge(key));
        context.waitTicks(BURN_TICKS);
        server.runOnServer(minecraft ->
        {
            long burnt = start - UnderwaySecurity.of(VoidDaedalus.level(minecraft)).charge(key);
            double times = burnt / (double) (SecurityBalance.DRAIN_PER_TICK * BURN_TICKS);
            System.out.println("[UnderwayHeads] fighting, it burnt " + times + " times what the section draws");
            expect(times > SecurityBalance.STOKER_BURN - 1.5 && times < SecurityBalance.STOKER_BURN + 0.5, "Fighting, the Stoker burnt its cell " + times + " times as fast, not about "
                    + SecurityBalance.STOKER_BURN);
        });

        waitFor(context, server, 200, "The Stoker never drew back to ram", minecraft -> stoker(minecraft, fort, index).ramPhase() == Stoker.RAM_WIND);
        server.runCommand("tick freeze");
        watch(context, server, minecraft -> stoker(minecraft, fort, index), 4.5, 1.5, 1.3);
        context.takeScreenshot(TestScreenshotOptions.of("underway-stoker-ram-tell").withSize(1280, 720));
        server.runCommand("tick unfreeze");
        var health = server.computeOnServer(minecraft ->
        {
            var pig = (Pig) VoidDaedalus.level(minecraft).getEntity(prey);
            var stoker = stoker(minecraft, fort, index);
            System.out.println("[UnderwayHeads] drawing back " + stoker.distanceTo(pig) + " from the pig, at " + stoker.position() + " and " + pig.position() + ", the pig on " + pig.getHealth());
            return pig.getHealth();
        });
        waitFor(context, server, SecurityBalance.STOKER_RAM_WIND_TICKS + SecurityBalance.STOKER_RAM_LUNGE_TICKS + 10, "The Stoker's ram never struck the pig",
                minecraft -> ((Pig) VoidDaedalus.level(minecraft).getEntity(prey)).getHealth() < health);
        server.runOnServer(minecraft ->
        {
            var pig = (Pig) VoidDaedalus.level(minecraft).getEntity(prey);
            float lost = health - pig.getHealth();
            System.out.println("[UnderwayHeads] its ram took " + lost + " from the pig");
            // A ram of 50 on a full cell
            expect(lost > 40, "The Stoker's ram on a full cell took only " + lost + " from the pig");
            pig.discard();
            stoker(minecraft, fort, index).setTarget(null);
        });
    }

    /** Its cell pulled with the alarm sounding, it banks: slower, its blows halved, its door open, and a blow on it tells twice. */
    private static void banked(ClientGameTestContext context, TestServerContext server, UnderwayFort fort, int index, UnderwaySecurity.Key key, Vec3 front, BlockPos post)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var security = UnderwaySecurity.of(level);
            security.removeCell(level, key);
            security.raiseAlarm(level, key);
            var stoker = stoker(minecraft, fort, index);
            stoker.teleportTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
            stoker.setYRot(Compass.yaw(fort.frame().compass(fort.units().get(index).faceAlong(), fort.units().get(index).faceAcross())));
        });
        waitFor(context, server, 40, "Without its cell, the alarm sounding, the Stoker did not bank", minecraft -> stoker(minecraft, fort, index).isBanked());
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var stoker = stoker(minecraft, fort, index);
            expect(stoker.isAwake() && stoker.isUnderPressure(), "The banked Stoker fell asleep");
            double speed = stoker.getAttributeValue(Attributes.MOVEMENT_SPEED) / stoker.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
            double damage = stoker.getAttributeValue(Attributes.ATTACK_DAMAGE) / stoker.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
            System.out.println("[UnderwayHeads] banked it moves " + speed + " and hits " + damage + " times as hard");
            expect(Math.abs(speed - SecurityBalance.STOKER_BANKED_SPEED) < 0.02, "Banked, the Stoker moves " + speed + " times as fast");
            expect(Math.abs(damage - SecurityBalance.STOKER_BANKED_DAMAGE) < 0.02, "Banked, the Stoker hits " + damage + " times as hard");
            stoker.setInvulnerableTime(0);
            float before = stoker.getHealth();
            stoker.hurtServer(VoidDaedalus.level(minecraft), stoker.damageSources().magic(), TEST_BLOW);
            float lost = before - stoker.getHealth();
            expect(Math.abs(lost - TEST_BLOW * SecurityBalance.STOKER_BANKED_HURT) < 0.01, "A blow of " + TEST_BLOW + " took " + lost + " from the banked Stoker");
            stoker.setHealth(stoker.getMaxHealth());
        });
        expectClient(context, "The banked Stoker's firebox door did not open on the client", minecraft ->
                minecraft.level.getEntitiesOfClass(Stoker.class, new AABB(post).inflate(8)).stream().anyMatch(stoker -> stoker.door > 0.9F));
        // Long past the flush of the blow, held still before its open door
        context.waitTicks(20);
        server.runCommand("tick freeze");
        watch(context, server, minecraft -> stoker(minecraft, fort, index), 1.2, 3.2, 1.3);
        context.takeScreenshot(TestScreenshotOptions.of("underway-stoker-banked").withSize(1280, 720));
        server.runCommand("tick unfreeze");
    }

    /** Slain by a player, it drops its whistle and an Epiphany, counts as a wreck of its section, and is remembered. */
    private static void slain(ClientGameTestContext context, TestServerContext server, UnderwayFort fort, int index, UnderwaySecurity.Key key, Vec3 front)
    {
        var discovery = server.computeOnServer(minecraft -> Discoveries.all(minecraft.registryAccess()).get(id("stoker")));
        expect(discovery != null && discovery.kind() == Discovery.Kind.SLAY, "Slaying the Stoker should be a discovery, got " + discovery);
        expect(!server.computeOnServer(minecraft -> knowledge(minecraft).getDiscovered().contains(id("stoker"))), "The Stoker was remembered before it fell");
        server.runCommand("gamemode survival @a");
        var at = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var player = player(minecraft);
            var stoker = stoker(minecraft, fort, index);
            var where = stoker.position();
            stoker.hurtServer(level, player.damageSources().playerAttack(player), 100000);
            expect(!stoker.isAlive(), "The Stoker did not fall");
            return where;
        });
        var box = new AABB(at, at).inflate(4);
        waitFor(context, server, 40, "The Stoker dropped nothing", minecraft -> !items(VoidDaedalus.level(minecraft), box).isEmpty());
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var dropped = items(level, box);
            System.out.println("[UnderwayHeads] the Stoker dropped " + dropped);
            expect(dropped.getOrDefault("voidheart:stoker_whistle", 0) == 1, "The Stoker should drop its whistle, dropped " + dropped);
            expect(dropped.getOrDefault("voidheart:epiphany", 0) == 1, "The Stoker should drop an Epiphany, dropped " + dropped);
            expect(dropped.getOrDefault("voidheart:fractal_rubrum_seed", 0) <= 1, "The Stoker dropped more than one seed: " + dropped);
            expect(UnderwaySecurity.of(level).isDestroyed(key, index), "The fallen Stoker was not counted a wreck of its section");
            expect(knowledge(minecraft).getDiscovered().contains(id("stoker")), "Slaying the Stoker was not remembered");
        });
        server.runCommand("kill @e[type=minecraft:item]");
        server.runCommand("gamemode creative @a");
    }

    /** Its whistle, set down and powered, shrills and breathes steam. */
    private static void whistle(ClientGameTestContext context, TestServerContext server, Vec3 front)
    {
        var at = BlockPos.containing(front).above();
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            level.setBlockAndUpdate(at, VoidHeartBlocks.STOKER_WHISTLE.defaultBlockState());
            level.setBlockAndUpdate(at.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            expect(level.getBlockState(at).getValue(StokerWhistleBlock.POWERED), "The whistle did not take the signal under it");
        });
        aim(context, server, at.getX() + 2.0, at.getY() - 1, at.getZ() + 2.0, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("underway-stoker-whistle").withSize(1280, 720));
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(at.below(), Blocks.AIR.defaultBlockState());
        });
    }

    /**
     * Stands the camera by a head unit wherever it now is, to its side and before it by so many blocks, looking at it at a height; failing that, at the
     * first of a few other places round it with a clear view of it.
     */
    private static void watch(ClientGameTestContext context, TestServerContext server, Function<MinecraftServer, ? extends Mob> who, double side, double ahead, double height)
    {
        var pose = server.computeOnServer(minecraft -> spot(VoidDaedalus.level(minecraft), who.apply(minecraft), side, ahead, height));
        aim(context, server, pose[0].x, pose[0].y, pose[0].z, pose[1].x, pose[1].y, pose[1].z);
    }

    /** @return where to stand, and the point looked at, to see a unit from its side and before it, or failing that from a few other places round it */
    private static Vec3[] spot(ServerLevel level, Mob unit, double side, double ahead, double height)
    {
        var forward = Vec3.directionFromRotation(0, unit.yBodyRot);
        var right = new Vec3(-forward.z, 0, forward.x);
        var target = unit.position().add(0, height, 0);
        double[][] tries = { { side, ahead }, { -side, ahead }, { 0, 4 }, { 3, 3 }, { -3, 3 }, { 4, 0 }, { -4, 0 }, { 0, -4 } };
        for (var spot : tries)
        {
            var feet = unit.position().add(forward.scale(spot[1])).add(right.scale(spot[0]));
            var at = BlockPos.containing(feet);
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()
                    || level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty())
                continue;
            var eye = feet.add(0, 1.62, 0);
            var hit = level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
            if (hit.getType() == HitResult.Type.MISS)
                return new Vec3[] { new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5), target };
        }
        return new Vec3[] { unit.position().add(forward.scale(ahead)), target };
    }

    /**
     * The hub's Marshal, from asleep to slain, then its lamp. The player stands in survival where it sees them, kept from harm, while it and the walkers
     * of its section are held where they stand and the rest of the fort's guard is taken away.
     */
    private static void marshal(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var fort = server.computeOnServer(minecraft -> findFort(VoidDaedalus.level(minecraft).getSeed(), UnderwayNode.HUB));
        int index = headIndex(fort);
        var unit = fort.units().get(index);
        var post = new BlockPos(fort.frame().x(unit.along(), unit.across()), unit.y(), fort.frame().z(unit.along(), unit.across()));
        var key = new UnderwaySecurity.Key(fort.pos().x(), fort.pos().z(), unit.section());
        System.out.println("[UnderwayHeads] " + fort.node() + " " + fort.ruin() + " under " + fort.pos() + ": its Marshal, unit " + index + ", posted at " + post.toShortString()
                + " in its " + unit.section() + " section");
        Function<MinecraftServer, Marshal> marshal = minecraft -> marshal(minecraft, fort, index);

        server.runCommand("gamemode creative @a");
        var near = front(fort, unit, post, 4);
        aim(context, server, near.x, near.y, near.z, post.getX() + 0.5, post.getY() + 1.6, post.getZ() + 0.5);
        int x0 = fort.pos().originX();
        int z0 = fort.pos().originZ();
        server.runCommand("execute in voidheart:daedalus run forceload add " + x0 + " " + z0 + " " + (x0 + DistrictPos.SIZE - 1) + " " + (z0 + DistrictPos.SIZE - 1));
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The Marshal was never posted", minecraft -> marshal.apply(minecraft) != null);

        // Asleep, unrefitted, at its full health and armour, its lance held up as a standard
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var head = marshal.apply(minecraft);
            expect(!head.isAwake(), "The Marshal was awake in a dark section");
            expect(!EliteMobs.isElite(head), "The Marshal was refitted");
            expect(head.getMaxHealth() == SecurityBalance.MARSHAL_HEALTH, "The Marshal has " + head.getMaxHealth() + " health, not " + SecurityBalance.MARSHAL_HEALTH);
            expect(head.getAttributeValue(Attributes.ARMOR) == SecurityBalance.MARSHAL_ARMOUR, "The Marshal has " + head.getAttributeValue(Attributes.ARMOR) + " armour");
            // Only the walkers of its own section stay, and they and it stand where they are, so the player stays in sight and out of reach
            level.getEntitiesOfClass(Mob.class, district(fort), mob -> mob instanceof MountedUnit || mob instanceof SecurityMob walker && mob != head
                    && !key.equals(walker.link().key())).forEach(Entity::discard);
            for (var walker : level.getEntitiesOfClass(SecurityMob.class, district(fort), mob -> true))
                walker.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        });
        context.waitTicks(10);
        watch(context, server, marshal, 2.5, 4.5, 1.8);
        context.takeScreenshot(TestScreenshotOptions.of("underway-marshal-asleep").withSize(1280, 720));

        // The player stands before it where it sees them, kept from harm, and a cell wakes it
        var stand = server.computeOnServer(minecraft -> spot(VoidDaedalus.level(minecraft), marshal.apply(minecraft), 1.5, 6, Marshal.LAMP_HEIGHT));
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        server.runCommand("effect give @a minecraft:regeneration infinite 4 true");
        server.runCommand("gamemode survival @a");
        aim(context, server, stand[0].x, stand[0].y, stand[0].z, stand[1].x, stand[1].y, stand[1].z);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            UnderwaySecurity.of(level).insertCell(level, key, RubrumBalance.CELL_CAPACITY);
        });
        waitFor(context, server, SecurityBalance.MARSHAL_WAKE_TICKS + 40, "A cell did not wake the Marshal", minecraft -> marshal.apply(minecraft).isUnderPressure());

        // Within a signal's round it signals the player, its shutters clattering, then marks them
        waitFor(context, server, SecurityBalance.MARSHAL_SIGNAL_EVERY + 40, "The Marshal never signalled the player", minecraft -> marshal.apply(minecraft).signalTicks() > 0);
        context.waitTicks(SecurityBalance.MARSHAL_SIGNAL_TICKS / 2);
        context.takeScreenshot(TestScreenshotOptions.of("underway-marshal-signal").withSize(1280, 720));
        waitFor(context, server, SecurityBalance.MARSHAL_SIGNAL_TICKS + 20, "The Marshal signalled the player but never marked them",
                minecraft -> UnderwaySecurity.of(VoidDaedalus.level(minecraft)).marked(VoidDaedalus.level(minecraft), key) == player(minecraft));
        int playerId = server.computeOnServer(minecraft -> player(minecraft).getId());
        waitForClient(context, 20, "The client never learnt whom the Marshal marked",
                minecraft -> minecraft.level.getEntitiesOfClass(Marshal.class, new AABB(post).inflate(16)).stream().anyMatch(head -> head.markedId() == playerId));

        // Every walker of its section turns on whom it marked, whether it sees them or not
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var player = player(minecraft);
            var head = marshal.apply(minecraft);
            // Held where they were posted, so their place is their post; a Fitter and a ram cart hunt no one
            var walkers = level.getEntitiesOfClass(SecurityMob.class, district(fort), mob -> mob != head && mob.isUnderPressure() && key.equals(mob.link().key())
                    && !(mob instanceof net.voxelindustry.voidheart.common.content.underway.security.Fitter) && !(mob instanceof net.voxelindustry.voidheart.common.content.underway.security.RamCart)
                    && player.blockPosition().closerThan(mob.blockPosition(), SecurityBalance.AUTOMATON_LEASH));
            int hunting = 0;
            int unseen = 0;
            for (var walker : walkers)
            {
                if (walker.getTarget() == player)
                {
                    hunting++;
                    if (!walker.hasLineOfSight(player))
                        unseen++;
                }
            }
            System.out.println("[UnderwayHeads] marked, " + hunting + " of " + walkers.size() + " walkers of the section hunt the player, " + unseen + " without seeing them");
            expect(hunting == walkers.size(), hunting + " of " + walkers.size() + " walkers of the Marshal's section turned on whom it marked");
            expect(head.getTarget() == player, "The Marshal does not hunt whom it marked");
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(5);
        context.takeScreenshot(TestScreenshotOptions.of("underway-marshal-marked").withSize(1280, 720));
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

        // Walled in out of its sight, the player's mark fades
        var walled = server.computeOnServer(minecraft -> wallIn(VoidDaedalus.level(minecraft), player(minecraft).blockPosition()));
        waitFor(context, server, SecurityBalance.MARSHAL_MARK_FADE + 40, "The mark did not fade out of the Marshal's sight",
                minecraft -> UnderwaySecurity.of(VoidDaedalus.level(minecraft)).marked(VoidDaedalus.level(minecraft), key) == null);
        server.runOnServer(minecraft -> walled.forEach((pos, state) -> VoidDaedalus.level(minecraft).setBlockAndUpdate(pos, state)));
        waitForClient(context, 20, "The client still drew the faded mark",
                minecraft -> minecraft.level.getEntitiesOfClass(Marshal.class, new AABB(post).inflate(16)).stream().allMatch(head -> head.markedId() < 0));

        // Up close, awake: its shutters open on its lit lens, its lance couched
        server.runCommand("gamemode spectator @a");
        watch(context, server, marshal, 1.5, 3.5, 2.2);
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("underway-marshal-awake").withSize(1280, 720));
        server.runCommand("gamemode survival @a");
        aim(context, server, stand[0].x, stand[0].y, stand[0].z, stand[1].x, stand[1].y, stand[1].z);

        // A blow marks whoever struck it, and the first to bring it to half health makes it call its reserve, once
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var security = UnderwaySecurity.of(level);
            var player = player(minecraft);
            var head = marshal.apply(minecraft);
            int waves = security.party(key).waves();
            float half = head.getMaxHealth() * SecurityBalance.MARSHAL_RESERVE_AT;
            head.setHealth(half + 3);
            head.setInvulnerableTime(0);
            head.hurtServer(level, player.damageSources().playerAttack(player), 1);
            expect(security.marked(level, key) == player, "A blow did not mark whoever struck the Marshal");
            expect(!head.hasCalledReserve(), "The Marshal called its reserve above half health, at " + head.getHealth());
            // Through its armour, a blow of 40 takes about 33
            head.setInvulnerableTime(0);
            head.hurtServer(level, player.damageSources().playerAttack(player), 40);
            System.out.println("[UnderwayHeads] struck down to " + head.getHealth() + " of " + head.getMaxHealth() + ", half being " + half);
            expect(head.getHealth() <= half, "The test blow left the Marshal above half health, at " + head.getHealth());
            expect(head.hasCalledReserve() && head.callTicks() > 0, "At half health the Marshal did not call its reserve");
            int called = security.party(key).waves();
            System.out.println("[UnderwayHeads] at half health it called wave " + called + " of " + fort.waveCount(unit.section()) + ", " + security.owed().getOrDefault(key, java.util.Set.of()).size()
                    + " units owed");
            expect(called == waves + 1 || waves >= fort.waveCount(unit.section()), "Calling its reserve took the section from wave " + waves + " to " + called);
            head.setInvulnerableTime(0);
            head.hurtServer(level, player.damageSources().playerAttack(player), 10);
            expect(security.party(key).waves() == called, "The Marshal called its reserve twice");
        });
        server.runCommand("gamemode spectator @a");
        // Past the flush of the blows, its lamp still sweeping
        context.waitTicks(12);
        server.runCommand("tick freeze");
        watch(context, server, marshal, 4.5, 2.5, 2.2);
        context.takeScreenshot(TestScreenshotOptions.of("underway-marshal-call").withSize(1280, 720));
        server.runCommand("tick unfreeze");

        // Slain by a player, it drops its lamp and an Epiphany, counts as a wreck, is remembered, and its mark goes with it
        var discovery = server.computeOnServer(minecraft -> Discoveries.all(minecraft.registryAccess()).get(id("marshal")));
        expect(discovery != null && discovery.kind() == Discovery.Kind.SLAY, "Slaying the Marshal should be a discovery, got " + discovery);
        server.runCommand("gamemode survival @a");
        var at = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var player = player(minecraft);
            var head = marshal.apply(minecraft);
            var where = head.position();
            head.setInvulnerableTime(0);
            head.hurtServer(level, player.damageSources().playerAttack(player), 100000);
            expect(!head.isAlive(), "The Marshal did not fall");
            return where;
        });
        var box = new AABB(at, at).inflate(4);
        waitFor(context, server, 40, "The Marshal dropped nothing", minecraft -> !items(VoidDaedalus.level(minecraft), box).isEmpty());
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var dropped = items(level, box);
            System.out.println("[UnderwayHeads] the Marshal dropped " + dropped);
            expect(dropped.getOrDefault("voidheart:marshal_lamp", 0) == 1, "The Marshal should drop its lamp, dropped " + dropped);
            expect(dropped.getOrDefault("voidheart:epiphany", 0) == 1, "The Marshal should drop an Epiphany, dropped " + dropped);
            expect(!dropped.containsKey("voidheart:fractal_rubrum_seed"), "The Marshal burns no rubrum and should drop no seed: " + dropped);
            expect(UnderwaySecurity.of(level).isDestroyed(key, index), "The fallen Marshal was not counted a wreck of its section");
            expect(UnderwaySecurity.of(level).marked(level, key) == null, "The fallen Marshal's mark outlived it");
            expect(knowledge(minecraft).getDiscovered().contains(id("marshal")), "Slaying the Marshal was not remembered");
        });
        server.runCommand("kill @e[type=minecraft:item]");
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");

        lamp(context, server, near);
        server.runCommand("execute in voidheart:daedalus run forceload remove all");
    }

    /** Its lamp, set down and powered, flashes: its shutters open on its lit lens and shut again, over and over, and it gives light while open. */
    private static void lamp(ClientGameTestContext context, TestServerContext server, Vec3 near)
    {
        var at = BlockPos.containing(near).above();
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            level.setBlockAndUpdate(at, VoidHeartBlocks.MARSHAL_LAMP.defaultBlockState());
            level.setBlockAndUpdate(at.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            expect(level.getBlockState(at).getValue(MarshalLampBlock.POWERED), "The lamp did not take the signal under it");
        });
        // Its lens faces north, the way it stands unturned
        aim(context, server, at.getX() + 1.5, at.getY() - 1, at.getZ() - 1.5, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
        var seen = new HashMap<Boolean, Integer>();
        for (int tick = 0; tick < 3 * (MarshalLampBlock.OPEN_TICKS + MarshalLampBlock.SHUT_TICKS); tick++)
        {
            server.runOnServer(minecraft ->
            {
                var state = VoidDaedalus.level(minecraft).getBlockState(at);
                seen.merge(state.getValue(MarshalLampBlock.LIT), 1, Integer::sum);
                if (state.getValue(MarshalLampBlock.LIT))
                    expect(state.getLightEmission() == MarshalLampBlock.LIGHT, "The open lamp gives " + state.getLightEmission() + " light");
            });
            context.waitTicks(1);
        }
        System.out.println("[UnderwayHeads] powered, the lamp stood lit and dark for " + seen + " ticks");
        expect(seen.getOrDefault(true, 0) > 0 && seen.getOrDefault(false, 0) > 0, "The powered lamp did not flash: " + seen);
        for (boolean lit : new boolean[] { true, false })
        {
            waitFor(context, server, 20, "The lamp never stood " + (lit ? "lit" : "dark"), minecraft -> VoidDaedalus.level(minecraft).getBlockState(at).getValue(MarshalLampBlock.LIT) == lit);
            server.runCommand("tick freeze");
            context.waitTicks(3);
            context.takeScreenshot(TestScreenshotOptions.of("underway-marshal-lamp-" + (lit ? "lit" : "dark")).withSize(1280, 720));
            server.runCommand("tick unfreeze");
        }
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(at.below(), Blocks.AIR.defaultBlockState());
        });
    }

    /** Walls a player in, out of every unit's sight, and returns what the wall took the place of. */
    private static Map<BlockPos, BlockState> wallIn(ServerLevel level, BlockPos feet)
    {
        var taken = new HashMap<BlockPos, BlockState>();
        for (int y = -1; y <= 2; y++)
        {
            for (int dz = -1; dz <= 1; dz++)
            {
                for (int dx = -1; dx <= 1; dx++)
                {
                    if (dx == 0 && dz == 0 && (y == 0 || y == 1))
                        continue;
                    var pos = feet.offset(dx, y, dz);
                    taken.put(pos, level.getBlockState(pos));
                    level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                }
            }
        }
        return taken;
    }

    private static Marshal marshal(MinecraftServer minecraft, UnderwayFort fort, int index)
    {
        return VoidDaedalus.level(minecraft).getEntitiesOfClass(Marshal.class, district(fort), marshal -> marshal.link().unit() == index).stream().findFirst().orElse(null);
    }

    private static int headIndex(UnderwayFort fort)
    {
        for (int index = 0; index < fort.units().size(); index++)
        {
            if (fort.units().get(index).kind().isHead())
                return index;
        }
        throw new AssertionError("The " + fort.node() + " under " + fort.pos() + " has no head unit");
    }

    private static Stoker stoker(MinecraftServer minecraft, UnderwayFort fort, int index)
    {
        return VoidDaedalus.level(minecraft).getEntitiesOfClass(Stoker.class, district(fort), stoker -> stoker.link().unit() == index).stream().findFirst().orElse(null);
    }

    private static AABB district(UnderwayFort fort)
    {
        return new AABB(fort.pos().originX(), UnderwayLevels.MIN_Y, fort.pos().originZ(), fort.pos().originX() + DistrictPos.SIZE, UnderwayLevels.TOP_Y,
                fort.pos().originZ() + DistrictPos.SIZE);
    }

    /** @return a place on the floor some blocks before where a unit is posted, the way it faces */
    private static Vec3 front(UnderwayFort fort, UnderwayUnit unit, BlockPos post, double away)
    {
        int facing = fort.frame().compass(unit.faceAlong(), unit.faceAcross());
        return new Vec3(post.getX() + 0.5 + Compass.dx(facing) * away, post.getY(), post.getZ() + 0.5 + Compass.dz(facing) * away);
    }

    /** A pig that stands where it is put, too tough to fall to one ram; it never strikes back, so the Stoker shows no flush of its blows. */
    private static Pig stage(ServerLevel level, Vec3 at)
    {
        var pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        pig.snapTo(at.x, at.y, at.z, 0, 0);
        pig.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        pig.setHealth(400);
        pig.setPersistenceRequired();
        pig.addTag(TAG);
        level.addFreshEntity(pig);
        return pig;
    }

    private static Map<String, Integer> items(ServerLevel level, AABB box)
    {
        var counts = new TreeMap<String, Integer>();
        for (var item : level.getEntities(EntityTypes.ITEM, box, ItemEntity::isAlive))
            counts.merge(BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).toString(), item.getItem().getCount(), Integer::sum);
        return counts;
    }

    /** @return the nearest fort of that kind that kept its guard and whose cells are not sealed, so a cell gives it power and pulling it takes it away */
    private static UnderwayFort findFort(long seed, UnderwayNode node)
    {
        for (int radius = 0; radius <= SEARCH; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    var fort = UnderwayPlans.fort(seed, new DistrictPos(x, z));
                    if (fort.node() == node && fort.ruin() == UnderwayRuin.DRY && fort.units().stream().anyMatch(unit -> unit.kind().isHead()))
                        return fort;
                }
            }
        }
        throw new AssertionError("No dry " + node + " within " + SEARCH + " districts");
    }

    private static void aim(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(5);
    }
}
