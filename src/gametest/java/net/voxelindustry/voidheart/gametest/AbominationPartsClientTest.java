package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.abomination.SensedFoes;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.CombatStance;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.MovementStance;
import net.voxelindustry.voidheart.common.content.underway.security.UnderwayShots;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Tooth and Talon's weapons and Watchful Flesh's senses. Horns lower the head, run at a foe in range and throw it; ridden, a sprint into a mob rams it.
 * Spit is a gob that hurts and corrodes armour, and a ridden spitter spits at what its rider strikes. Spines prick a monster that strikes the body but
 * never its maker. Ears hear a sprinting monster through a wall and show it to the maker as a silhouette; eyes see an invisible one in plain view. A
 * carapace adds armour and holds against knockback. Ferocity and Vigil turn on a monster unbidden, and a struck companion's cry brings its fellow
 * companions but not a labourer. Bellows draw monsters hunting the maker's side onto the body. Every new part is drawn on each form, and their reagents
 * drop for killers who know their research.
 */
public class AbominationPartsClientTest implements FabricClientGameTest
{
    private static final double RAM_X    = 200.5;
    private static final double SPIT_X   = 230.5;
    private static final double SPINE_X  = 260.5;
    private static final int    SENSE_X  = 290;
    private static final double RIDE_X   = 320.5;
    private static final double LOOKS_X  = 360.5;
    private static final double STOPS_X  = 400.5;
    private static final double BELLOW_X = 470.5;
    private static final double SCENE_Z  = 0.5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                run(context, server);
            }
            finally
            {
                context.getInput().releaseKey(options -> options.keyUp);
                context.getInput().releaseKey(options -> options.keySprint);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(ClientGameTestContext context, TestServerContext server)
    {
        freezeTime(server, "noon");
        server.runCommand("gamerule spawn_mobs false");
        server.runCommand("gamemode creative @a");
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 0");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, true);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var knowledge = knowledge(minecraft);
            for (var research : List.of("maker_of_life", "sinew_and_joint", "tooth_and_talon", "second_rank", "third_rank"))
                knowledge.grant(id(research));
        });

        ramming(context, server);
        spitting(context, server);
        spines(context, server);
        senses(context, server);
        carapace(context, server);
        stops(context, server);
        ridden(context, server);
        looks(context, server);
        bellows(context, server);
        reagents(context, server);
    }

    /** A horned body lowers its head, runs at a foe eight blocks off and throws it well past where it stood. */
    private static void ramming(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, RAM_X + 4, FLAT_FEET + 3, SCENE_Z - 7, RAM_X + 4, FLAT_FEET, SCENE_Z, 3);
        place(context, server, "medium flesh horns", FrameSize.MEDIUM, RAM_X, SCENE_Z);
        var start = new Vec3(RAM_X + 8, FLAT_FEET, SCENE_Z);
        server.runOnServer(minecraft ->
        {
            var foe = foe(minecraft, start.x, start.z);
            var body = body(minecraft, FrameSize.MEDIUM);
            body.setTarget(foe);
            expect(body.getTarget() == foe, "Expected the horned body to take the husk as its target");
        });
        boolean seenRamming = false;
        for (int tick = 0; tick < 80 && !seenRamming; tick++)
        {
            context.waitTicks(1);
            seenRamming = context.computeOnClient(minecraft -> clientBody(minecraft, FrameSize.MEDIUM).isRamming());
        }
        expect(seenRamming, "Expected the horned body to lower its head and run at its foe");
        context.waitTicks(4);
        context.takeScreenshot("abomination-parts-ram");
        waitFor(context, server, 80, () -> "Expected the ram to throw the husk, at " + server.computeOnServer(minecraft -> husk(minecraft).position()),
                minecraft -> horizontal(husk(minecraft).position(), start) > 3);
        server.runOnServer(minecraft ->
        {
            var foe = husk(minecraft);
            expect(foe.getHealth() < foe.getMaxHealth(), "Expected the ram to hurt the husk");
            var body = body(minecraft, FrameSize.MEDIUM);
            foe.discard();
            body.setTarget(null);
        });
        waitFor(context, server, 40, "Expected the run to end once its foe is gone", minecraft -> !body(minecraft, FrameSize.MEDIUM).isRamming());
        discardBodies(server);
    }

    /** A spitter spits a gob at a foe ten blocks off, which hurts it and corrodes its armour, and harms no block. */
    private static void spitting(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, SPIT_X + 5, FLAT_FEET + 2, SCENE_Z - 6, SPIT_X + 5, FLAT_FEET + 1, SCENE_Z, 3);
        place(context, server, "small flesh spit", FrameSize.SMALL, SPIT_X, SCENE_Z);
        server.runOnServer(minecraft ->
        {
            var foe = foe(minecraft, SPIT_X + 10, SCENE_Z);
            foe.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        });
        // Worn armour counts from the husk's next tick
        context.waitTicks(2);
        double armor = server.computeOnServer(minecraft ->
        {
            var foe = husk(minecraft);
            body(minecraft, FrameSize.SMALL).setTarget(foe);
            return foe.getAttributeValue(Attributes.ARMOR);
        });
        waitFor(context, server, 120, "Expected the spitter to spit a gob at its foe",
                minecraft -> !minecraft.overworld().getEntities(AbominationContent.ACID_GOB, gob -> true).isEmpty());
        context.waitTicks(3);
        context.takeScreenshot("abomination-parts-spit");
        waitFor(context, server, 80, "Expected the gob to corrode the husk", minecraft -> husk(minecraft).hasEffect(VoidHeartEffects.CORRODED));
        server.runOnServer(minecraft ->
        {
            var foe = husk(minecraft);
            expect(foe.getHealth() < foe.getMaxHealth(), "Expected the gob to hurt the husk");
            double corroded = foe.getAttributeValue(Attributes.ARMOR);
            expect(corroded < armor, "Expected corroded armour below " + armor + ", got " + corroded);
            var ground = new BlockPos((int) Math.floor(foe.getX()), FLAT_GROUND, (int) Math.floor(foe.getZ()));
            expect(!minecraft.overworld().getBlockState(ground).isAir(), "Expected the gob to leave the ground whole");
            foe.discard();
        });
        discardBodies(server);
    }

    /** Spines prick a husk that strikes the body by a share of its blow, and never the maker striking it. */
    private static void spines(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, SPINE_X - 3, FLAT_FEET, SCENE_Z - 3, SPINE_X, FLAT_FEET + 0.8, SCENE_Z, 3);
        place(context, server, "medium metal spines", FrameSize.MEDIUM, SPINE_X, SCENE_Z);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var body = body(minecraft, FrameSize.MEDIUM);
            body.setStaying(true);
            var foe = foe(minecraft, SPINE_X + 1.6, SCENE_Z);
            float before = foe.getHealth();
            float bodyBefore = body.getHealth();
            expect(foe.doHurtTarget(level, body), "Expected the husk's blow to land");
            float dealt = bodyBefore - body.getHealth();
            float pricked = before - foe.getHealth();
            expect(dealt > 0, "Expected the husk to hurt the body");
            expect(pricked > 0, "Expected the spines to prick the husk, it lost " + pricked + " of a " + dealt + " blow");
            foe.discard();

            var player = player(minecraft);
            player.setGameMode(GameType.SURVIVAL);
            player.setHealth(player.getMaxHealth());
            body.damageCooldownTime = 0;
            float struck = body.getHealth();
            player.attack(body);
            expect(body.getHealth() < struck, "Expected the maker's blow to land on the body");
            expect(player.getHealth() == player.getMaxHealth(), "Expected the spines never to prick the maker, health " + player.getHealth());
            player.setGameMode(GameType.CREATIVE);
        });
        context.waitTicks(1);
        context.takeScreenshot("abomination-parts-spines-bristle");
        discardBodies(server);
    }

    /**
     * Ears catch a sprinting husk behind a wall and show it to the maker, and lose it once it stops; eyes catch an invisible husk in plain view and
     * nothing behind the wall.
     */
    private static void senses(ClientGameTestContext context, TestServerContext server)
    {
        int wall = SENSE_X + 4;
        server.runCommand("fill " + wall + " " + FLAT_FEET + " -5 " + wall + " " + (FLAT_FEET + 4) + " 5 minecraft:stone_bricks");
        aimFrom(context, server, SENSE_X - 2.5, FLAT_FEET, SCENE_Z, wall + 3.5, FLAT_FEET + 1, SCENE_Z, 3);
        place(context, server, "medium flesh ears", FrameSize.MEDIUM, SENSE_X + 0.5, SCENE_Z - 3);
        var behind = server.computeOnServer(minecraft ->
        {
            body(minecraft, FrameSize.MEDIUM).setStaying(true);
            var foe = foe(minecraft, wall + 3.5, SCENE_Z);
            foe.setSprinting(true);
            return foe.getId();
        });
        aimFrom(context, server, SENSE_X - 2.5, FLAT_FEET, SCENE_Z, wall + 3.5, FLAT_FEET + 1, SCENE_Z, 3);
        waitForClient(context, 40, "Expected ears to catch the sprinting husk behind the wall", minecraft -> SensedFoes.senses(behind));
        context.waitTicks(3);
        context.takeScreenshot("abomination-parts-heard-through-wall");
        server.runOnServer(minecraft -> husk(minecraft).setSprinting(false));
        waitForClient(context, 40, "Expected ears to lose the husk once it stopped sprinting", minecraft -> !SensedFoes.senses(behind));

        place(context, server, "medium flesh eyes", FrameSize.MEDIUM, SENSE_X + 0.5, SCENE_Z - 3);
        aimFrom(context, server, SENSE_X - 2.5, FLAT_FEET, SCENE_Z, wall + 3.5, FLAT_FEET + 1, SCENE_Z, 3);
        var unseen = server.computeOnServer(minecraft ->
        {
            body(minecraft, FrameSize.MEDIUM).setStaying(true);
            husk(minecraft).setSprinting(true);
            var foe = foe(minecraft, SENSE_X + 0.5, SCENE_Z + 6);
            foe.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 2000, 0, false, false));
            return foe.getId();
        });
        waitForClient(context, 40, "Expected eyes to see the invisible husk in plain view", minecraft -> SensedFoes.senses(unseen));
        context.waitTicks(10);
        aimFrom(context, server, SENSE_X - 2.5, FLAT_FEET, SCENE_Z, SENSE_X + 0.5, FLAT_FEET + 1, SCENE_Z + 6, 3);
        context.takeScreenshot("abomination-parts-seen-invisible");
        expectClient(context, "Expected eyes not to see the husk behind the wall, sprinting or not", minecraft -> !SensedFoes.senses(behind));
        server.runOnServer(minecraft ->
        {
            for (var husk : minecraft.overworld().getEntities(EntityTypes.HUSK, LivingEntity::isAlive))
                husk.discard();
        });
        discardBodies(server);
        waitForClient(context, 40, "Expected the sensed foes cleared once the body is gone", minecraft -> !SensedFoes.senses(unseen));
    }

    /**
     * Ferocity goes after a monster it sees and Vigil after one set on it, where a plain companion waits to be struck. A struck companion's cry brings its
     * fellow companion but not the labourer beside them, and only a guardian with eyes makes out an invisible monster in its ring.
     */
    private static void stops(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, STOPS_X - 3, FLAT_FEET, SCENE_Z, STOPS_X + 6, FLAT_FEET + 1, SCENE_Z, 3);
        unbidden(context, server, "small flesh none", false, false, "Expected a plain companion to leave an idle husk be");
        unbidden(context, server, "small flesh none ferocity", false, true, "Expected a Ferocious companion to go after a husk it sees");
        unbidden(context, server, "small flesh none", true, false, "Expected a plain companion to wait for a husk set on it to strike");
        unbidden(context, server, "small flesh none vigil", true, true, "Expected a Vigilant companion to turn on a husk set on it");

        place(context, server, "small flesh", FrameSize.SMALL, STOPS_X, SCENE_Z - 2);
        place(context, server, "medium flesh", FrameSize.MEDIUM, STOPS_X, SCENE_Z + 2);
        place(context, server, "large flesh none labourer", FrameSize.LARGE, STOPS_X - 2, SCENE_Z + 5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var foe = foe(minecraft, STOPS_X + 6, SCENE_Z);
            body(minecraft, FrameSize.SMALL).hurtServer(level, level.damageSources().mobAttack(foe), 1);
        });
        waitFor(context, server, 40, "Expected the struck companion to turn on the husk", minecraft -> body(minecraft, FrameSize.SMALL).getTarget() instanceof Husk);
        waitFor(context, server, 40, "Expected its cry to bring its fellow companion", minecraft -> body(minecraft, FrameSize.MEDIUM).getTarget() instanceof Husk);
        server.runOnServer(minecraft -> expect(body(minecraft, FrameSize.LARGE).getTarget() == null, "Expected the labourer to keep to its work through the cry"));
        clearHusks(server);
        discardBodies(server);

        for (var eyes : List.of(false, true))
        {
            place(context, server, eyes ? "large flesh eyes guardian" : "large flesh none guardian", FrameSize.LARGE, STOPS_X, SCENE_Z);
            server.runOnServer(minecraft -> foe(minecraft, STOPS_X + 4, SCENE_Z + 1).addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 2000, 0, false, false)));
            if (eyes)
                waitFor(context, server, 60, "Expected a guardian with eyes to make out the invisible husk in its ring",
                        minecraft -> body(minecraft, FrameSize.LARGE).getTarget() instanceof Husk);
            else
            {
                context.waitTicks(60);
                server.runOnServer(minecraft -> expect(body(minecraft, FrameSize.LARGE).getTarget() == null, "Expected a guardian without eyes to miss the invisible husk"));
            }
            clearHusks(server);
            discardBodies(server);
        }
    }

    /** Sets a husk six blocks before a Small body, set on it or idle, and checks whether the body turns on it before it strikes. */
    private static void unbidden(ClientGameTestContext context, TestServerContext server, String design, boolean setOnIt, boolean turns, String message)
    {
        place(context, server, design, FrameSize.SMALL, STOPS_X, SCENE_Z);
        server.runOnServer(minecraft ->
        {
            var foe = foe(minecraft, STOPS_X + 6, SCENE_Z);
            if (setOnIt)
                foe.setTarget(body(minecraft, FrameSize.SMALL));
        });
        if (turns)
            waitFor(context, server, 60, message, minecraft -> body(minecraft, FrameSize.SMALL).getTarget() instanceof Husk);
        else
        {
            context.waitTicks(60);
            server.runOnServer(minecraft -> expect(body(minecraft, FrameSize.SMALL).getTarget() == null, message));
        }
        clearHusks(server);
        discardBodies(server);
    }

    private static void clearHusks(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            for (var husk : minecraft.overworld().getEntities(EntityTypes.HUSK, LivingEntity::isAlive))
                husk.discard();
        });
    }

    /** A carapace adds its armour and holds the body half against knockback. */
    private static void carapace(ClientGameTestContext context, TestServerContext server)
    {
        place(context, server, "large earth carapace", FrameSize.LARGE, SENSE_X + 0.5, SCENE_Z - 10);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.LARGE);
            double armor = body.getAttributeValue(Attributes.ARMOR);
            expect(armor == body.stats().armor(), "Expected the body's armour to be its stats', " + armor + " against " + body.stats().armor());
            expect(armor >= AbominationBalance.carapaceArmor(FrameSize.LARGE), "Expected a Large carapace's armour at least, got " + armor);
            double steady = body.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            expect(steady == AbominationBalance.CARAPACE_KNOCKBACK, "Expected a carapace to hold against knockback, got " + steady);
        });
        discardBodies(server);
    }

    /** Ridden, a horned mount rams the husk it is sprinted into, and a spitting mount spits at the husk its rider strikes. */
    private static void ridden(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, RIDE_X - 3, FLAT_FEET, SCENE_Z - 3, RIDE_X, FLAT_FEET, SCENE_Z, 3);
        place(context, server, "medium flesh horns+saddle_back mount", FrameSize.MEDIUM, RIDE_X, SCENE_Z);
        var start = new Vec3(RIDE_X, FLAT_FEET, SCENE_Z + 7);
        server.runOnServer(minecraft ->
        {
            foe(minecraft, start.x, start.z);
            expect(player(minecraft).startRiding(body(minecraft, FrameSize.MEDIUM)), "Expected the player seated on the horned mount");
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        look(context, 0, 10);
        context.waitTicks(5);
        context.getInput().holdKey(options -> options.keyUp);
        context.getInput().holdKey(options -> options.keySprint);
        waitFor(context, server, 100, () -> "Expected a sprint into the husk to ram it, husk at " + server.computeOnServer(minecraft -> husk(minecraft).position())
                                            + ", rider sprinting " + server.computeOnServer(minecraft -> player(minecraft).isSprinting()),
                minecraft -> horizontal(husk(minecraft).position(), start) > 2.5);
        context.getInput().releaseKey(options -> options.keySprint);
        context.getInput().releaseKey(options -> options.keyUp);
        server.runOnServer(minecraft ->
        {
            player(minecraft).stopRiding();
            husk(minecraft).discard();
        });

        place(context, server, "medium flesh spit+saddle_back mount", FrameSize.MEDIUM, RIDE_X + 10, SCENE_Z);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.startRiding(body(minecraft, FrameSize.MEDIUM)), "Expected the player seated on the spitting mount");
            var foe = foe(minecraft, RIDE_X + 10, SCENE_Z + 8);
            player.attack(foe);
        });
        waitFor(context, server, 40, "Expected the mount to spit at what its rider struck",
                minecraft -> !minecraft.overworld().getEntities(AbominationContent.ACID_GOB, gob -> true).isEmpty());
        waitFor(context, server, 60, "Expected the rider's foe corroded", minecraft -> husk(minecraft).hasEffect(VoidHeartEffects.CORRODED));
        server.runOnServer(minecraft ->
        {
            player(minecraft).stopRiding();
            husk(minecraft).discard();
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        discardBodies(server);
    }

    /** Every new part at once on each form, held still: from the side, from the front, and the spines raised by a blow. */
    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        var parts = "horns+spines+spit+eyes+ears+carapace";
        aimFrom(context, server, LOOKS_X + 5, FLAT_FEET + 0.5, SCENE_Z + 6.5, LOOKS_X + 5, FLAT_FEET + 1, SCENE_Z, 3);
        place(context, server, "small flesh " + parts, FrameSize.SMALL, LOOKS_X, SCENE_Z);
        place(context, server, "medium earth " + parts, FrameSize.MEDIUM, LOOKS_X + 5, SCENE_Z);
        place(context, server, "large metal " + parts + "+maw", FrameSize.LARGE, LOOKS_X + 11, SCENE_Z);
        server.runOnServer(minecraft ->
        {
            for (var size : FrameSize.values())
            {
                var body = body(minecraft, size);
                body.setNoAi(true);
                body.snapTo(body.getX(), body.getY(), body.getZ(), 90, 0);
                body.setYHeadRot(90);
                body.setYBodyRot(90);
            }
        });
        context.waitTicks(5);
        aimFrom(context, server, LOOKS_X + 5, FLAT_FEET + 0.5, SCENE_Z + 6.5, LOOKS_X + 5, FLAT_FEET + 1, SCENE_Z, 5);
        context.takeScreenshot("abomination-parts-side");
        aimFrom(context, server, LOOKS_X + 2.6, FLAT_FEET + 0.4, SCENE_Z + 0.4, LOOKS_X + 5, FLAT_FEET + 0.8, SCENE_Z, 5);
        context.takeScreenshot("abomination-parts-medium-front");
        aimFrom(context, server, LOOKS_X - 2.2, FLAT_FEET + 0.1, SCENE_Z + 0.4, LOOKS_X, FLAT_FEET + 0.4, SCENE_Z, 5);
        context.takeScreenshot("abomination-parts-small-front");
        aimFrom(context, server, LOOKS_X + 7.4, FLAT_FEET + 0.8, SCENE_Z + 0.4, LOOKS_X + 11, FLAT_FEET + 1.2, SCENE_Z, 5);
        context.takeScreenshot("abomination-parts-large-front");
        aimFrom(context, server, LOOKS_X + 11, FLAT_FEET + 4.5, SCENE_Z + 4.5, LOOKS_X + 11, FLAT_FEET + 1.5, SCENE_Z, 5);
        context.takeScreenshot("abomination-parts-large-above");
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.LARGE);
            body.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 1);
        });
        context.waitTicks(2);
        context.takeScreenshot("abomination-parts-large-bristling");
        discardBodies(server);
    }

    /**
     * A Medium body's bellows draw onto it a husk hunting its fellow creature and an idle husk that sees it, and turn the hunter back when it looks away;
     * a husk past its reach and an elder guardian, a boss, stay as they were. Made passive, it lets go of them. An Underway bolt strikes the body in its way.
     */
    private static void bellows(ClientGameTestContext context, TestServerContext server)
    {
        var reach = AbominationBalance.bellowsReach(FrameSize.MEDIUM);
        aimFrom(context, server, BELLOW_X + 3, FLAT_FEET + 1, SCENE_Z + 6, BELLOW_X, FLAT_FEET + 1.4, SCENE_Z);
        place(context, server, "small flesh", FrameSize.SMALL, BELLOW_X + 6, SCENE_Z - 4);
        place(context, server, "medium flesh bellows", FrameSize.MEDIUM, BELLOW_X, SCENE_Z);
        server.runOnServer(minecraft ->
        {
            body(minecraft, FrameSize.MEDIUM).setMovement(MovementStance.STAY);
            body(minecraft, FrameSize.SMALL).setMovement(MovementStance.STAY);
            var hunter = unharmed(foe(minecraft, BELLOW_X + 9, SCENE_Z - 4));
            hunter.setTarget(body(minecraft, FrameSize.SMALL));
            unharmed(foe(minecraft, BELLOW_X - 8, SCENE_Z));
            unharmed(foe(minecraft, BELLOW_X - reach - 6, SCENE_Z));
            var boss = unharmed(spawn(minecraft, EntityTypes.ELDER_GUARDIAN, BELLOW_X - 3, FLAT_FEET, SCENE_Z - 6));
            boss.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20000, 9, false, false));
            boss.setPersistenceRequired();
        });
        waitFor(context, server, AbominationBalance.BELLOWS_INTERVAL + 20, "Expected the bellows to draw the hunter and the idle husk onto the body",
                minecraft -> husksOn(minecraft, body(minecraft, FrameSize.MEDIUM)) == 2);

        boolean swelling = false;
        for (int tick = 0; tick < AbominationBalance.BELLOWS_INTERVAL + 10 && !swelling; tick++)
        {
            context.waitTicks(1);
            swelling = context.computeOnClient(minecraft -> clientBody(minecraft, FrameSize.MEDIUM).bellow(0) > 0.7F);
        }
        expect(swelling, "Expected the client to see the throat sacs swell with a bellow");
        context.takeScreenshot("abomination-parts-bellow");

        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            var far = nearestHusk(minecraft, BELLOW_X - reach - 6, SCENE_Z);
            expect(far.getTarget() == null, "Expected a husk past the bellows' reach to stay idle, it hunts " + far.getTarget());
            var boss = minecraft.overworld().getEntities(EntityTypes.ELDER_GUARDIAN, LivingEntity::isAlive).getFirst();
            expect(boss.getTarget() != body, "Expected the bellows to leave a boss be");
            nearestHusk(minecraft, BELLOW_X + 9, SCENE_Z - 4).setTarget(body(minecraft, FrameSize.SMALL));
        });
        waitFor(context, server, AbominationBalance.BELLOWS_HOLD_EVERY * 2 + 2, "Expected the bellows to turn the hunter back onto the body",
                minecraft -> nearestHusk(minecraft, BELLOW_X + 9, SCENE_Z - 4).getTarget() == body(minecraft, FrameSize.MEDIUM));

        server.runOnServer(minecraft -> body(minecraft, FrameSize.MEDIUM).setCombat(CombatStance.PASSIVE));
        waitFor(context, server, 10, "Expected a passive body to let go of what its bellows drew",
                minecraft -> husksOn(minecraft, body(minecraft, FrameSize.MEDIUM)) == 0);

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var body = body(minecraft, FrameSize.MEDIUM);
            body.damageCooldownTime = 0;
            float before = body.getHealth();
            var shooter = nearestHusk(minecraft, BELLOW_X - 8, SCENE_Z);
            UnderwayShots.fire(level, shooter, new Vec3(BELLOW_X, FLAT_FEET + 1, SCENE_Z + 8), body.position().add(0, 1, 0), 16, 0.1, 6);
            expect(body.getHealth() < before, "Expected an Underway bolt to strike the body in its way, health " + before + " -> " + body.getHealth());
        });
        clearHusks(server);
        server.runOnServer(minecraft ->
        {
            for (var guardian : minecraft.overworld().getEntities(EntityTypes.ELDER_GUARDIAN, LivingEntity::isAlive))
                guardian.discard();
        });
        discardBodies(server);
    }

    private static <T extends LivingEntity> T unharmed(T mob)
    {
        mob.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20000, 4, false, false));
        return mob;
    }

    private static int husksOn(MinecraftServer minecraft, LivingEntity body)
    {
        return minecraft.overworld().getEntities(EntityTypes.HUSK, husk -> husk.isAlive() && husk.getTarget() == body).size();
    }

    private static Husk nearestHusk(MinecraftServer minecraft, double x, double z)
    {
        var at = new Vec3(x, FLAT_FEET, z);
        return minecraft.overworld().getEntities(EntityTypes.HUSK, LivingEntity::isAlive).stream()
                .min(Comparator.comparingDouble(husk -> husk.position().distanceToSqr(at))).orElseThrow();
    }

    /**
     * For a killer who knows Tooth and Talon, the Aurochs always gives up a Knurled Horn and the Cap Mother an Acrid Gland, and Wraith Scarabs now and
     * then a Barbed Elytron; the Sandclad's Tarnished Scute waits for Watchful Flesh, after which the Crier always gives up a Whorled Cochlea and Arcane
     * Eyes now and then an Unlidded Eye, and once Bellows is known a Bellowing Larynx.
     */
    private static void reagents(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            player.teleportTo(420.5, FLAT_FEET, 100.5);
            var at = new BlockPos(430, FLAT_FEET, 100);
            always(minecraft, level, player, VoidHeartEntities.AUROCHS, at, AbominationContent.KNURLED_HORN, 1);
            always(minecraft, level, player, VoidHeartEntities.CAP_MOTHER, at, AbominationContent.ACRID_GLAND, 1);
            int elytra = sometimes(minecraft, level, player, VoidHeartEntities.WRAITH_SCARAB, at, AbominationContent.BARBED_ELYTRON, 40);
            expect(elytra > 0 && elytra < 40, "Expected Wraith Scarabs to give up a Barbed Elytron now and then, gave " + elytra + " from 40");
            always(minecraft, level, player, VoidHeartEntities.SANDCLAD, at, AbominationContent.TARNISHED_SCUTE, 0);

            knowledge(minecraft).grant(id("watchful_flesh"));
            always(minecraft, level, player, VoidHeartEntities.SANDCLAD, at, AbominationContent.TARNISHED_SCUTE, 1);
            always(minecraft, level, player, VoidHeartEntities.CRIER, at, AbominationContent.WHORLED_COCHLEA, 1);
            int eyes = sometimes(minecraft, level, player, VoidHeartEntities.ARCANE_EYE, at, AbominationContent.UNLIDDED_EYE, 40);
            expect(eyes > 0 && eyes < 40, "Expected Arcane Eyes to give up an Unlidded Eye now and then, gave " + eyes + " from 40");

            always(minecraft, level, player, VoidHeartEntities.CRIER, at, AbominationContent.BELLOWING_LARYNX, 0);
            knowledge(minecraft).grant(id("bellows"));
            always(minecraft, level, player, VoidHeartEntities.CRIER, at, AbominationContent.BELLOWING_LARYNX, 1);
        });
    }

    private static void always(MinecraftServer minecraft, ServerLevel level, ServerPlayer player, EntityType<? extends Mob> type, BlockPos at, Item reagent,
                               int expected)
    {
        slay(level, player, spawn(minecraft, type, at.getX() + 0.5, at.getY(), at.getZ() + 0.5));
        int count = dropped(level, at, reagent);
        expect(count == expected, "Expected " + type.getDescriptionId() + " to give up " + expected + " " + reagent + ", gave " + count);
        clearItems(level, at);
    }

    private static int sometimes(MinecraftServer minecraft, ServerLevel level, ServerPlayer player, EntityType<? extends Mob> type, BlockPos at, Item reagent,
                                 int kills)
    {
        int count = 0;
        for (int kill = 0; kill < kills; kill++)
        {
            slay(level, player, spawn(minecraft, type, at.getX() + 0.5, at.getY(), at.getZ() + 0.5));
            count += dropped(level, at, reagent);
            clearItems(level, at);
        }
        return count;
    }

    private static void slay(ServerLevel level, ServerPlayer player, LivingEntity mob)
    {
        var source = level.damageSources().source(DamageTypes.GENERIC_KILL, player);
        for (int blow = 0; blow < 20 && mob.isAlive(); blow++)
        {
            mob.damageCooldownTime = 0;
            mob.hurtServer(level, source, 100_000);
        }
        expect(!mob.isAlive(), "Expected " + mob.getType().getDescriptionId() + " to die");
    }

    private static int dropped(ServerLevel level, BlockPos at, Item item)
    {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(6), entity -> entity.getItem().is(item)).stream()
                .mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    private static void clearItems(ServerLevel level, BlockPos at)
    {
        for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(6)))
            item.discard();
    }

    // Helpers ---------------------------------------------------------------------------------------------------------

    /** Forms a creature by command at a point on the ground, facing south and free to act. Any body of the same size is replaced. */
    private static void place(ClientGameTestContext context, TestServerContext server, String design, FrameSize size, double x, double z)
    {
        server.runOnServer(minecraft ->
        {
            for (var old : minecraft.overworld().getEntities(Abomination.typeOf(size), Abomination::isAlive))
                old.discard();
        });
        server.runCommand("execute as @a at @a run voidheart abomination spawn " + design);
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, size);
            body.teleportTo(x, FLAT_FEET, z);
            body.setYRot(0);
            body.setYHeadRot(0);
            body.setYBodyRot(0);
        });
        var at = new Vec3(x, FLAT_FEET, z);
        waitFor(context, server, 40, () -> "Expected the " + size + " body where it was set, server has it at "
                                           + server.computeOnServer(minecraft -> body(minecraft, size).position()), minecraft -> body(minecraft, size).position().distanceTo(at) < 0.6);
        waitForClient(context, 40, "Expected the client to see the " + size + " body where it was set",
                minecraft -> seen(minecraft, size) instanceof Abomination body && body.position().distanceTo(at) < 0.6);
    }

    private static @Nullable Abomination seen(net.minecraft.client.Minecraft minecraft, FrameSize size)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity instanceof Abomination body && body.getType() == Abomination.typeOf(size))
                return body;
        return null;
    }

    /** A husk that stays where it stands unless thrown, and doesn't burn in the sun. */
    private static Husk foe(MinecraftServer minecraft, double x, double z)
    {
        var husk = spawn(minecraft, EntityTypes.HUSK, x, FLAT_FEET, z);
        husk.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20000, 9, false, false));
        husk.setPersistenceRequired();
        return husk;
    }

    private static Husk husk(MinecraftServer minecraft)
    {
        var husks = minecraft.overworld().getEntities(EntityTypes.HUSK, LivingEntity::isAlive);
        if (husks.size() != 1)
            throw new AssertionError("Expected one husk, found " + husks.size());
        return husks.getFirst();
    }

    private static double horizontal(Vec3 a, Vec3 b)
    {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    private static void look(ClientGameTestContext context, float yaw, float pitch)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.player.setYRot(yaw);
            minecraft.player.setXRot(pitch);
            minecraft.player.yRotO = yaw;
            minecraft.player.xRotO = pitch;
        });
    }

    private static void discardBodies(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            player(minecraft).stopRiding();
            for (var size : FrameSize.values())
                for (var body : minecraft.overworld().getEntities(Abomination.typeOf(size), Abomination::isAlive))
                    body.discard();
        });
    }

    private static Abomination body(MinecraftServer minecraft, FrameSize size)
    {
        var bodies = new ArrayList<>(minecraft.overworld().getEntities(Abomination.typeOf(size), Abomination::isAlive));
        if (bodies.size() != 1)
            throw new AssertionError("Expected one " + size + " body in the overworld, found " + bodies.size());
        return bodies.getFirst();
    }

    private static Abomination clientBody(net.minecraft.client.Minecraft minecraft, FrameSize size)
    {
        var body = seen(minecraft, size);
        if (body == null)
            throw new AssertionError("Expected a " + size + " body on the client");
        return body;
    }
}
