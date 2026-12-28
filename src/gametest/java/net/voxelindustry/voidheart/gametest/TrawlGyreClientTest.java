package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.EyeMaw;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Gyre;
import net.voxelindustry.voidheart.common.content.trawler.visitation.GyreBrood;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Visitation;
import net.voxelindustry.voidheart.common.content.trawler.visitation.VisitationBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.TrawlVisitKit.*;

/**
 * The brood's visitation at an anchor set in a cathedral bubble: it comes with the wave nearest half the charge, its Gyre and a flock of three maws
 * for one defender, all going for the anchor, with the power's line; the Gyre's thread on a follower shows and snaps at a blow; let go, it buds a maw
 * of its brood; it flares at a player under it, and at a pet of theirs alone; and slain, its brood withers and the player who fought it gets an Epiphany.
 */
public class TrawlGyreClientTest implements FabricClientGameTest
{
    private static @Nullable DungeonAddress bubble;
    private static @Nullable UUID pet;
    private static double gyreSpeed;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                context.waitTicks(20);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                bubble = setAnchorIn(context, world, "cathedral");
                expect(Visitation.of(bubble.theme()) == Visitation.BROOD, "a cathedral bubble should draw the brood");

                checkTiming(context, server);
                checkLook(context, server);
                checkBrood(context, server);
                checkFlare(context, server);
                checkFlareOnPet(context, server);
                checkSlaying(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static List<Gyre> gyres(MinecraftServer minecraft)
    {
        return VoidDungeons.level(minecraft).getEntitiesOfClass(Gyre.class, new AABB(site(minecraft, bubble)).inflate(96), Mob::isAlive);
    }

    /** The maws that came as the Gyre's followers or the bubble's own, none of its brood. */
    private static List<EyeMaw> followers(MinecraftServer minecraft)
    {
        return VoidDungeons.level(minecraft).getEntitiesOfClass(EyeMaw.class, new AABB(site(minecraft, bubble)).inflate(96), maw -> maw.isAlive() && !maw.wasSpat());
    }

    private static Gyre gyre(MinecraftServer minecraft)
    {
        return gyres(minecraft).getFirst();
    }

    /** Before its wave none comes; with it, the line, the Gyre and its flock, all going for the anchor. */
    private static void checkTiming(ClientGameTestContext context, TestServerContext server)
    {
        skipToVisitation(context, server, bubble);
        expect(server.computeOnServer(minecraft -> gyres(minecraft).isEmpty()), "no gyre should come before its wave");
        waitForClient(context, 120, "the power's line should show as its visitation comes",
                minecraft -> overlay(minecraft).equals(Component.translatable("voidheart.trawl_anchor.visitation.brood").getString()));
        waitFor(context, server, 400, "the Gyre and its followers should take shape",
                minecraft -> gyres(minecraft).size() == 1 && followers(minecraft).size() >= Visitation.followerCount(1));
        server.runOnServer(minecraft ->
        {
            var anchor = anchor(minecraft, bubble);
            var gyre = gyre(minecraft);
            expect(gyre.getTarget() == anchor, "the Gyre should go for the anchor");
            expect(gyre.getUUID().equals(anchor.visitHead()), "the anchor should know its visitation's head");
            expect(Math.abs(gyre.getMaxHealth() - Gyre.HEALTH) < 0.01, "a depth 1 Gyre should have its plain health, has " + gyre.getMaxHealth());
        });
    }

    /** The Gyre over the stage, its thread on a follower beside it, then gathering a flare; a blow snaps the thread. */
    private static void checkLook(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var gyre = gyre(minecraft);
            var follower = followers(minecraft).getFirst();
            for (var mob : waveMobs(minecraft, bubble))
            {
                if (mob != gyre && mob != follower)
                    mob.discard();
            }
            clearStage(minecraft, bubble, VoidHeartBlocks.VOIDSTONE_POLISHED.defaultBlockState());
            var stage = stage(minecraft, bubble);
            gyre.setNoAi(true);
            gyre.snapTo(stage.getX() + 0.5, stage.getY() + Gyre.HOVER, stage.getZ() + 0.5, 180, 0);
            gyre.setYHeadRot(180);
            gyre.setYBodyRot(180);
            follower.setNoAi(true);
            follower.snapTo(stage.getX() + 3.5, stage.getY() + 1.5, stage.getZ() + 1.5, 90, 0);
            gyre.bless(follower);
        });
        // A mob held still is only sent where it went now and then
        context.waitTicks(20);
        hideGui(context, true);
        aimAtStage(context, server, bubble, 0, 2.6, -6, 3.2);
        context.takeScreenshot("trawl-visitation-gyre-front");
        aimAtStage(context, server, bubble, 6, 2.6, 0, 3.2);
        context.takeScreenshot("trawl-visitation-gyre-side");
        aimAtStage(context, server, bubble, -2, 3.5, -6, 2.8);
        context.takeScreenshot("trawl-visitation-gyre-thread");
        server.runOnServer(minecraft -> VoidDungeons.level(minecraft).broadcastEntityEvent(gyre(minecraft), Gyre.EVENT_FLARE));
        context.waitTicks(GyreBrood.FLARE_WINDUP - 3);
        context.takeScreenshot("trawl-visitation-gyre-flare");
        hideGui(context, false);

        server.runOnServer(minecraft ->
        {
            var gyre = gyre(minecraft);
            expect(gyre.threadId() >= 0, "the thread should hold while nothing strikes the Gyre");
            gyre.hurtServer(VoidDungeons.level(minecraft), gyre.damageSources().playerAttack(player(minecraft)), 1);
            expect(gyre.threadId() < 0, "a blow should snap the Gyre's thread");
        });
    }

    /** Let go, it blesses the follower near it or lays from its halo, and a maw of its brood comes out already hunting. */
    private static void checkBrood(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            gyre(minecraft).setNoAi(false);
            followers(minecraft).forEach(maw -> maw.setNoAi(false));
        });
        standAtSite(context, server, bubble);
        waitFor(context, server, 600, "the Gyre should bud a maw of its brood",
                minecraft -> gyre(minecraft).aliveBrood(VoidDungeons.level(minecraft)) >= 1);
        server.runOnServer(minecraft ->
        {
            var budded = VoidDungeons.level(minecraft).getEntitiesOfClass(EyeMaw.class, new AABB(site(minecraft, bubble)).inflate(96), maw -> maw.isAlive() && maw.wasSpat());
            expect(!budded.isEmpty(), "its brood should be maws that drop nothing");
            expect(budded.stream().allMatch(maw -> maw.getTarget() != null), "its brood should come out hunting");
        });
    }

    /** A player standing under it is struck and thrown by its flare. */
    private static void checkFlare(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var gyre = gyre(minecraft);
            var stage = stage(minecraft, bubble);
            gyre.snapTo(stage.getX() + 0.5, stage.getY() + Gyre.HOVER, stage.getZ() + 0.5, 180, 0);
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.setHealth(player.getMaxHealth());
        });
        server.runCommand("execute in " + DUNGEONS + " run tp @a " + server.computeOnServer(minecraft ->
        {
            var stage = stage(minecraft, bubble);
            return (stage.getX() + 1.2) + " " + stage.getY() + " " + (stage.getZ() + 0.5);
        }));
        var stood = server.computeOnServer(minecraft -> player(minecraft).position());
        waitFor(context, server, 120, "the Gyre's flare should strike the player under it",
                minecraft -> player(minecraft).getHealth() < player(minecraft).getMaxHealth());
        waitFor(context, server, 40, () -> "the Gyre's flare should throw the player out from under it, from " + stood,
                minecraft -> player(minecraft).position().multiply(1, 0, 1).distanceTo(stood.multiply(1, 0, 1)) > 1.5);
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> player(minecraft).setHealth(player(minecraft).getMaxHealth()));
    }

    /** A wolf of the player's under it, the player in creative, draws its flare alone and is struck and thrown by it. */
    private static void checkFlareOnPet(ClientGameTestContext context, TestServerContext server)
    {
        var stood = server.computeOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var gyre = gyre(minecraft);
            var stage = stage(minecraft, bubble);
            gyre.snapTo(stage.getX() + 0.5, stage.getY() + Gyre.HOVER, stage.getZ() + 0.5, 180, 0);
            // Held over the wolf, as it would drift back out to its ring round the anchor
            gyreSpeed = gyre.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
            gyre.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            gyre.setDeltaMovement(Vec3.ZERO);
            var wolf = EntityTypes.WOLF.create(level, EntitySpawnReason.COMMAND);
            wolf.snapTo(stage.getX() + 1.2, stage.getY(), stage.getZ() + 0.5, 0, 0);
            wolf.tame(player(minecraft));
            wolf.setOrderedToSit(true);
            // Kept from walking off, though a push still moves it
            wolf.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            wolf.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, -1, 2));
            level.addFreshEntity(wolf);
            pet = wolf.getUUID();
            return wolf.position();
        });
        server.runCommand("execute in " + DUNGEONS + " run tp @a " + server.computeOnServer(minecraft ->
        {
            var stage = stage(minecraft, bubble);
            return (stage.getX() + 8.5) + " " + stage.getY() + " " + (stage.getZ() + 0.5);
        }));
        waitFor(context, server, 120, "the Gyre's flare should strike the wolf under it", minecraft ->
                VoidDungeons.level(minecraft).getEntity(pet) instanceof Wolf wolf && wolf.getLastDamageSource() != null
                && wolf.getLastDamageSource().getEntity() == gyre(minecraft));
        waitFor(context, server, 40, () -> "the Gyre's flare should throw the wolf out from under it, from " + stood, minecraft ->
                VoidDungeons.level(minecraft).getEntity(pet) instanceof Wolf wolf && wolf.position().multiply(1, 0, 1).distanceTo(stood.multiply(1, 0, 1)) > 1.5);
        server.runOnServer(minecraft ->
        {
            if (VoidDungeons.level(minecraft).getEntity(pet) instanceof Wolf wolf)
                wolf.discard();
            gyre(minecraft).getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(gyreSpeed);
        });
    }

    /** Slain by the player, its brood withers with it and the player is given an Epiphany. */
    private static void checkSlaying(ClientGameTestContext context, TestServerContext server)
    {
        int before = server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(VoidHeartItems.EPIPHANY));
        var brood = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft)
                .getEntitiesOfClass(EyeMaw.class, new AABB(site(minecraft, bubble)).inflate(96), maw -> maw.isAlive() && maw.wasSpat())
                .stream().map(Mob::getUUID).toList());
        expect(!brood.isEmpty(), "the Gyre should have a brood alive to wither");
        server.runOnServer(minecraft ->
        {
            var gyre = gyre(minecraft);
            gyre.hurtServer(VoidDungeons.level(minecraft), gyre.damageSources().playerAttack(player(minecraft)), Float.MAX_VALUE);
        });
        waitFor(context, server, 40, "the Gyre should fall", minecraft -> gyres(minecraft).isEmpty());
        server.runOnServer(minecraft ->
        {
            for (UUID id : brood)
            {
                var maw = VoidDungeons.level(minecraft).getEntity(id);
                expect(maw == null || !maw.isAlive(), "its brood should wither with it");
            }
            var anchor = anchor(minecraft, bubble);
            expect(anchor.visited(), "the anchor should know its visitation's head was slain");
            int now = player(minecraft).getInventory().countItem(VoidHeartItems.EPIPHANY);
            expect(now == before + VisitationBalance.EPIPHANIES, "the player who fought it should get an Epiphany, has " + now + " from " + before);
            waveMobs(minecraft, bubble).forEach(Mob::discard);
        });
    }
}
