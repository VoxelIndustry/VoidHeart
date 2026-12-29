package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.atelier.mess.HurledAnvil;
import net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessCatch;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessCatch.Phase;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStar;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarBalance;
import net.voxelindustry.voidheart.common.content.kleinstar.RadiantCover;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;
import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What the Kernacian Mess takes out of the air: a Klein Star, thrown back at whoever sent it, and an anvil dropped on it, thrown at the nearest player.
 * Stepping aside in time spares them, a second star gets through while its hand is full, and an anvil in its hand is never lost.
 */
public class MessCatchClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 2400;
    private static final int FLOOR = UnderwayLevels.MIN_Y + FOUNDRY_FLOOR;
    /** A spot of the chart clear of its plinths and the gantry, from its middle, near enough for the Mess not to leap at it. */
    private static final Vec3 OPEN = new Vec3(10, 0, 3);
    /** Where the Mess is stood, from the middle, out from under its gantry. */
    private static final Vec3 CLEAR = new Vec3(4, 0, 2);
    private static final float STURDY = 1000;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        var config = VoidHeartConfig.get();
        float savedDamage = config.kleinStarDamage, savedRadius = config.kleinStarRadius;
        config.kleinStarDamage = 60;
        config.kleinStarRadius = 6;
        try (var world = context.worldBuilder().create())
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("difficulty normal");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule keep_inventory true");
            server.runCommand("gamemode creative @a");
            server.runCommand("execute as @a run voidheart atelier enter");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            var site = server.computeOnServer(minecraft -> Ateliers.at(VoidDaedalus.level(minecraft).getSeed(),
                    DistrictPos.at(player(minecraft).getBlockX(), player(minecraft).getBlockZ())));
            expect(site != null, "Not in an atelier");
            var middle = Vec3.atBottomCenterOf(new BlockPos(site.worldX(CENTRE_X, CENTRE_Z), FLOOR + 1, site.worldZ(CENTRE_X, CENTRE_Z)));
            stand(server, middle.add(0, GALLERY_FLOOR - FOUNDRY_FLOOR, 26), middle);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            server.runCommand("execute as @a run voidheart atelier lights on");
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            server.runCommand("attribute @p minecraft:max_health base set " + STURDY);

            throwsTheStarBack(context, server, middle);
            missesWhoRuns(context, server, middle);
            oneAtATime(context, server, middle);
            catchesAsItCuts(context, server, middle);
            throwsTheAnvil(context, server, middle);
            anvilMissesWhoStepsAside(context, server, middle);
            keepsTheAnvil(context, server, middle);
            pictures(context, server, middle);
            server.runCommand("attribute @p minecraft:max_health base set 20");
            server.runCommand("effect clear @a");
        }
        finally
        {
            config.kleinStarDamage = savedDamage;
            config.kleinStarRadius = savedRadius;
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    /** A new Mess, awake and rooted, with the player before it: long before its first leap and its hall's first guns. */
    private static void fresh(ClientGameTestContext context, TestServerContext server, Vec3 middle, GameType mode)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart atelier mess reset");
        server.runCommand("execute as @a run voidheart atelier mess wake");
        stand(server, middle.add(OPEN), middle.add(0, 3, 0));
        server.runOnServer(minecraft ->
        {
            mess(minecraft, middle).getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            VoidDaedalus.level(minecraft).getEntitiesOfClass(ItemEntity.class, around(middle)).forEach(ItemEntity::discard);
        });
        waitFor(context, server, WAKE_TICKS + 20, "The Mess never woke", minecraft -> mess(minecraft, middle).action() == Action.STALKING);
        server.runOnServer(minecraft ->
        {
            // The light the last scene's star left would burn this Mess
            RadiantCover.clear();
            mess(minecraft, middle).snapTo(middle.add(CLEAR));
            player(minecraft).setGameMode(mode);
            player(minecraft).setHealth(STURDY);
        });
    }

    /** Has the player send a star that has all but grown. */
    private static void send(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var star = new KleinStar(VoidDaedalus.level(minecraft), player(minecraft), true, false);
            star.tickCount = KleinStarBalance.GROW_TICKS - 3;
            VoidDaedalus.level(minecraft).addFreshEntity(star);
        });
    }

    private static void drop(TestServerContext server, Vec3 middle)
    {
        server.runOnServer(minecraft -> FallingBlockEntity.fall(VoidDaedalus.level(minecraft), mess(minecraft, middle).blockPosition().above(12), Blocks.ANVIL.defaultBlockState())
                .setHurtsEntities(2, 40));
    }

    private static void caught(ClientGameTestContext context, TestServerContext server, Vec3 middle, String what)
    {
        waitFor(context, server, 60, "The Mess never caught " + what, minecraft -> mess(minecraft, middle).catching() == Phase.HOLDING);
    }

    private static void throwsTheStarBack(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        fresh(context, server, middle, GameType.SURVIVAL);
        send(server);
        caught(context, server, middle, "the star");
        shot(context, "mess-catch-star-held-from-its-caster");
        context.waitTicks(6);
        server.runOnServer(minecraft ->
        {
            var star = stars(minecraft, middle).getFirst();
            expect(star.holder() == mess(minecraft, middle), "The star should be in the Mess's hand");
            expect(star.center().distanceTo(mess(minecraft, middle).hand(1)) < 0.5, "The star should be where its hand is, it is at " + star.center());
        });
        context.waitTicks(4);
        shot(context, "mess-catch-star-wound-back");
        burst(context, server, middle, true);
        shot(context, "mess-catch-star-burst");
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft, middle);
            expect(mess.getHealth() == mess.getMaxHealth(), "Caught and thrown back, the star shouldn't have harmed the Mess, it is at " + mess.getHealth());
        });
    }

    /** Waits for the star to burst, watching for its blast on the player. @return what the blast took from them */
    private static float burst(ClientGameTestContext context, TestServerContext server, Vec3 middle, boolean struck)
    {
        float lost = 0;
        for (int tick = 0; tick < 80; tick++)
        {
            float before = server.computeOnServer(minecraft -> player(minecraft).getHealth());
            context.waitTick();
            if (!server.computeOnServer(minecraft -> stars(minecraft, middle).isEmpty()))
                continue;
            lost = before - server.computeOnServer(minecraft -> player(minecraft).getHealth());
            var source = server.computeOnServer(minecraft -> player(minecraft).getLastDamageSource());
            boolean byStar = lost > 0 && source != null && source.is(KleinStar.DAMAGE) && source.getEntity() instanceof KernacianMess;
            System.out.println("MESS its thrown star took " + lost + " from the player" + (byStar ? "" : ", of " + source));
            if (struck)
                expect(byStar && lost > 20, "The star thrown back should strike its caster where they stand, they lost " + lost + " to " + source);
            return lost;
        }
        throw new AssertionError("The star the Mess caught never burst");
    }

    private static void missesWhoRuns(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        fresh(context, server, middle, GameType.SURVIVAL);
        send(server);
        caught(context, server, middle, "the star");
        context.waitTicks(MessCatch.STAR_LOCK + 1);
        stand(server, middle.add(2, 0, 11), middle);
        for (int tick = 0; tick < 80 && !server.computeOnServer(minecraft -> stars(minecraft, middle).isEmpty()); tick++)
            context.waitTick();
        expect(server.computeOnServer(minecraft -> stars(minecraft, middle).isEmpty()), "The star the Mess caught never burst");
        var source = server.computeOnServer(minecraft -> player(minecraft).getLastDamageSource());
        expect(source == null || !source.is(KleinStar.DAMAGE), "A star thrown at where the player no longer is should miss them");
    }

    /** With one star in its hand, another sent right after bursts on it. */
    private static void oneAtATime(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        fresh(context, server, middle, GameType.CREATIVE);
        send(server);
        context.waitTicks(2);
        send(server);
        waitFor(context, server, 80, "The second star should get through while its hand is full", minecraft -> mess(minecraft, middle).getHealth() < mess(minecraft, middle).getMaxHealth() - 20);
        expect(server.computeOnServer(minecraft -> stars(minecraft, middle).size()) == 1, "The first star should still be in its hand or on its way back");
    }

    /** In the middle of a cut it catches with its arbalest arm, and its swords go on. */
    private static void catchesAsItCuts(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        fresh(context, server, middle, GameType.SURVIVAL);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var star = new KleinStar(level, player(minecraft), true, false);
            star.tickCount = KleinStarBalance.GROW_TICKS;
            level.addFreshEntity(star);
            mess(minecraft, middle).perform(Action.TWIN_CUT);
        });
        caught(context, server, middle, "the star as it cut");
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft, middle);
            expect(mess.action() == Action.TWIN_CUT && mess.catchArm() == MessCatch.Arm.LOWER_LEFT, "It should catch with its arbalest arm as it cuts, it caught with "
                    + mess.catchArm() + " in " + mess.action());
        });
        context.waitTicks(5);
        shot(context, "mess-catch-star-as-it-cuts");
        burst(context, server, middle, true);
    }

    private static void throwsTheAnvil(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        fresh(context, server, middle, GameType.SURVIVAL);
        drop(server, middle);
        caught(context, server, middle, "the anvil");
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft, middle);
            expect(mess.heldAnvil() != null && mess.heldAnvil().is(Blocks.ANVIL), "The anvil should be in its hand");
            expect(mess.getHealth() == mess.getMaxHealth(), "The anvil shouldn't have harmed the Mess, it lost " + (mess.getMaxHealth() - mess.getHealth()));
        });
        context.waitTicks(8);
        shot(context, "mess-catch-anvil-wound-back");
        waitFor(context, server, MessCatch.HOLD, "The Mess never threw the anvil", minecraft -> !anvils(minecraft, middle).isEmpty());
        context.waitTicks(3);
        shot(context, "mess-catch-anvil-in-flight");
        for (int tick = 0; tick < 40; tick++)
        {
            float before = server.computeOnServer(minecraft -> player(minecraft).getHealth());
            context.waitTick();
            if (!server.computeOnServer(minecraft -> anvils(minecraft, middle).isEmpty()))
                continue;
            float lost = before - server.computeOnServer(minecraft -> player(minecraft).getHealth());
            var source = server.computeOnServer(minecraft -> player(minecraft).getLastDamageSource());
            System.out.println("MESS its thrown anvil took " + lost + " from an unarmoured player");
            expect(lost > 20 && source != null && source.getDirectEntity() instanceof HurledAnvil && source.getEntity() instanceof KernacianMess,
                    "The anvil should strike a player who stands still, they lost " + lost + " to " + source);
            waitFor(context, server, 5, "The anvil should lie where it struck", minecraft -> hasAnvil(minecraft, middle));
            return;
        }
        throw new AssertionError("The thrown anvil never landed");
    }

    private static void anvilMissesWhoStepsAside(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        fresh(context, server, middle, GameType.SURVIVAL);
        drop(server, middle);
        waitFor(context, server, 80, "The Mess never threw the anvil", minecraft -> !anvils(minecraft, middle).isEmpty());
        stand(server, middle.add(OPEN).add(0, 0, 3), middle);
        waitFor(context, server, 40, "The thrown anvil never landed", minecraft -> anvils(minecraft, middle).isEmpty());
        var source = server.computeOnServer(minecraft -> player(minecraft).getLastDamageSource());
        expect(source == null || !(source.getDirectEntity() instanceof HurledAnvil), "Three blocks aside the anvil should miss the player");
    }

    /** Saved with an anvil in its hand it still has it, and slain it drops it. */
    private static void keepsTheAnvil(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        fresh(context, server, middle, GameType.CREATIVE);
        drop(server, middle);
        caught(context, server, middle, "the anvil");
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, minecraft.registryAccess());
            mess(minecraft, middle).saveWithoutId(output);
            var read = VoidHeartEntities.KERNACIAN_MESS.create(level, EntitySpawnReason.COMMAND);
            read.load(TagValueInput.create(ProblemReporter.DISCARDING, minecraft.registryAccess(), output.buildResult()));
            expect(read.heldAnvil() != null && read.catching() == Phase.HOLDING, "Loaded again it should still hold its anvil");
            mess(minecraft, middle).kill(level);
        });
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> hasAnvil(minecraft, middle)), "Slain, it should drop the anvil in its hand");
        context.waitTicks(DEATH_COLLAPSE + 10);
    }

    /** Both from the side, a frame every few ticks, with the player only looking on. */
    private static void pictures(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        var aside = middle.add(CLEAR).add(1, 1, 9);
        for (boolean star : new boolean[] { true, false })
        {
            fresh(context, server, middle, GameType.CREATIVE);
            if (star)
                send(server);
            else
                drop(server, middle);
            waitFor(context, server, 60, "The Mess never reached for it", minecraft -> mess(minecraft, middle).catching() != Phase.NONE);
            server.runCommand("tick freeze");
            stand(server, aside, middle.add(CLEAR).add(0, 4, 0));
            context.waitTicks(3);
            for (int frame = 0; frame < 14; frame++)
            {
                shot(context, "mess-catch-" + (star ? "star" : "anvil") + "-side-" + (char) ('a' + frame));
                server.runCommand("tick step 2");
                context.waitTicks(4);
            }
            server.runCommand("tick unfreeze");
        }
    }

    private static AABB around(Vec3 middle)
    {
        return new AABB(middle, middle).inflate(ARENA_RADIUS + 6, 30, ARENA_RADIUS + 6);
    }

    private static List<KleinStar> stars(MinecraftServer minecraft, Vec3 middle)
    {
        return VoidDaedalus.level(minecraft).getEntitiesOfClass(KleinStar.class, around(middle));
    }

    private static List<HurledAnvil> anvils(MinecraftServer minecraft, Vec3 middle)
    {
        return VoidDaedalus.level(minecraft).getEntitiesOfClass(HurledAnvil.class, around(middle));
    }

    private static boolean hasAnvil(MinecraftServer minecraft, Vec3 middle)
    {
        return player(minecraft).getInventory().contains(stack -> stack.is(Items.ANVIL))
               || !VoidDaedalus.level(minecraft).getEntitiesOfClass(ItemEntity.class, around(middle), item -> item.getItem().is(Items.ANVIL)).isEmpty();
    }

    private static KernacianMess mess(MinecraftServer minecraft, Vec3 middle)
    {
        var found = VoidDaedalus.level(minecraft).getEntitiesOfClass(KernacianMess.class, around(middle));
        expect(!found.isEmpty(), "No Kernacian Mess on the star chart");
        return found.getFirst();
    }

    private static void stand(TestServerContext server, Vec3 at, Vec3 towards)
    {
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(at.x, at.y, at.z, towards.x, towards.y, towards.z));
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }
}
