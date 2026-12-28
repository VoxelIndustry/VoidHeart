package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.mob.VoidGhoul;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBalance;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonReinforcements;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A player's wolf among the void's mobs. With no player to fight, a ghoul hunts the wolf, and leaves it for a player in survival once one comes near;
 * bitten by the wolf, it turns on it and stays on it with the player still near. Brought into a dungeon, the wolf brings its share of a wave the first
 * time, the player beside it being the first in and bringing none. What is thrown at the wolf strikes it even once its thrower has turned to another foe,
 * and on the Shores a mob resting with nobody near wakes to it.
 */
public class PetsInTheVoidClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int DUNGEON_TICKS       = 100;
    private static final int NOTICE_TICKS        = 200;
    private static final int HOLD_TICKS          = 60;

    private static final double WOLF_X   = 0.5;
    private static final double GHOUL_X  = 6.5;
    private static final double PLAYER_X = 12.5;
    private static final double LANE_Z   = 0.5;
    private static final double EYE_X    = 4.7;

    private static final int SHOTS      = 4;
    private static final int SHOT_TICKS = 300;

    private static final int DOMINION     = 2;
    private static final int PERCH_HEIGHT = 60;
    private static final int PERCH_LENGTH = 14;
    private static final int REST_TICKS   = 60;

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
                run(context, world, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        freezeTime(server, "noon");
        server.runCommand("gamerule spawn_mobs false");
        server.runCommand("gamemode creative @a");
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        hideGui(context, true);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        context.waitTicks(10);

        huntedForWantOfAPlayer(context, server);
        turnedOnWhenBitten(context, server);
        struckOnceLetGoOf(context, server, VoidHeartEntities.ARCANE_EYE, VoidHeartEntities.ARCANE_BOLT, EYE_X, FLAT_FEET);
        struckOnceLetGoOf(context, server, VoidHeartEntities.MARIONETTE_JESTER, VoidHeartEntities.MARIONETTE_KNIFE, GHOUL_X, FLAT_FEET + 2.6);
        intoADungeon(context, world, server);
        wakesTheResting(context, world, server);
    }

    /** A ghoul with only a creative player near goes for the wolf, and leaves it for the player once they are in survival. */
    private static void huntedForWantOfAPlayer(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, WOLF_X);
        // Facing down the lane, over the ghoul to the wolf
        server.runCommand("tp @a " + PLAYER_X + " " + FLAT_FEET + " " + LANE_Z + " 90 15");
        UUID wolf = server.computeOnServer(minecraft -> standWolf(minecraft, WOLF_X, LANE_Z).getUUID());
        server.runOnServer(minecraft -> standGhoul(minecraft, GHOUL_X, LANE_Z));

        waitFor(context, server, NOTICE_TICKS, "With only a creative player near, the ghoul should hunt the wolf",
                minecraft -> ghoul(minecraft).getTarget() != null && ghoul(minecraft).getTarget().getUUID().equals(wolf));
        context.takeScreenshot("pet-hunted");

        server.runCommand("gamemode survival @a");
        waitFor(context, server, NOTICE_TICKS, "A player in survival should take the ghoul off the wolf",
                minecraft -> ghoul(minecraft).getTarget() == player(minecraft));
        server.runCommand("gamemode creative @a");
        clearScene(server);
        context.waitTicks(2);
    }

    /** Bitten by the wolf while it hunts the player, the ghoul turns on the wolf and keeps on it rather than going back to the player. */
    private static void turnedOnWhenBitten(ClientGameTestContext context, TestServerContext server)
    {
        UUID wolf = server.computeOnServer(minecraft -> standWolf(minecraft, WOLF_X, LANE_Z).getUUID());
        server.runOnServer(minecraft -> standGhoul(minecraft, GHOUL_X, LANE_Z));
        server.runCommand("gamemode survival @a");
        waitFor(context, server, NOTICE_TICKS, "The ghoul should hunt the player in survival",
                minecraft -> ghoul(minecraft).getTarget() == player(minecraft));

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var biter = (Wolf) level.getEntity(wolf);
            var ghoul = ghoul(minecraft);
            expect(ghoul.hurtServer(level, level.damageSources().mobAttack(biter), 1), "The wolf's bite should land");
        });
        waitFor(context, server, 20, "Bitten, the ghoul should turn on the wolf",
                minecraft -> ghoul(minecraft).getTarget() != null && ghoul(minecraft).getTarget().getUUID().equals(wolf));
        context.waitTicks(HOLD_TICKS);
        server.runOnServer(minecraft -> expect(ghoul(minecraft).getTarget() != null && ghoul(minecraft).getTarget().getUUID().equals(wolf),
                "The ghoul should keep on the wolf that bit it with the player still near, found " + ghoul(minecraft).getTarget()));
        context.takeScreenshot("pet-retaliated");
        server.runCommand("gamemode creative @a");
        // Let go of, as by a mob whose foe left the bounds it keeps to, the wolf isn't taken up again; untamed, it isn't hunted as a pet either
        server.runOnServer(minecraft ->
        {
            var biter = (Wolf) minecraft.overworld().getEntity(wolf);
            biter.setTame(false, false);
            biter.setOwner(null);
            ghoul(minecraft).setTarget(null);
        });
        context.waitTicks(10);
        server.runOnServer(minecraft -> expect(ghoul(minecraft).getTarget() == null,
                "Once let go of, the wolf that bit it should not be taken up again, found " + ghoul(minecraft).getTarget()));
        clearScene(server);
        context.waitTicks(2);
    }

    /** Into a dungeon beside the player, the wolf brings its share of a wave the first time, and coming back brings nothing more. */
    private static void intoADungeon(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart dungeon open medium_cathedral 5");
        context.waitTicks(DUNGEON_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        UUID wolf = server.computeOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var player = player(minecraft);
            var pet = EntityTypes.WOLF.create(level, EntitySpawnReason.COMMAND);
            pet.snapTo(player.getX(), player.getY(), player.getZ(), 0, 0);
            pet.tame(player);
            pet.setOrderedToSit(true);
            pet.setNoAi(true);
            pet.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, -1, 4));
            level.addFreshEntity(pet);
            return pet.getUUID();
        });
        waitFor(context, server, 60, "The wolf should bring its share of a wave", minecraft ->
        {
            var party = VoidDungeons.state(minecraft).party(dungeonOf(minecraft));
            return party != null && party.creatures().contains(wolf);
        });
        server.runOnServer(minecraft ->
        {
            var address = dungeonOf(minecraft);
            var party = VoidDungeons.state(minecraft).party(address);
            System.out.println("[PetsInTheVoid] dungeon party " + party + ", pending " + VoidDungeons.state(minecraft).pending(address).size());
            expect(party.arrivals().size() == 1, "Only the player should count as arriving, found " + party.arrivals());
            expect(party.waves() == 1, "The first player brings nothing, so only the wolf's share should count as a wave, found " + party.waves());
            expect(DungeonReinforcements.creatureArrives(minecraft, wolf, DungeonBalance.PET_WAVE_SHARE, address) == 0, "Coming back in should bring nothing more");
        });
        context.takeScreenshot("pet-in-dungeon");
    }

    /** What is thrown at the wolf strikes it though its thrower let go of it while it flew. A few shots are allowed, as a knife may fly wide. */
    private static void struckOnceLetGoOf(ClientGameTestContext context, TestServerContext server, EntityType<? extends Mob> thrower, EntityType<?> thrown,
                                          double x, double y)
    {
        UUID wolf = server.computeOnServer(minecraft ->
        {
            var pet = standWolf(minecraft, WOLF_X, LANE_Z);
            pet.removeEffect(MobEffects.RESISTANCE);
            return pet.getUUID();
        });
        server.runOnServer(minecraft -> spawn(minecraft, thrower, x, y, LANE_Z).getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0));

        boolean struck = false;
        for (int shot = 0; shot < SHOTS && !struck; shot++)
        {
            waitFor(context, server, SHOT_TICKS, "The " + thrower + " should attack the wolf from afar", minecraft ->
            {
                if (minecraft.overworld().getEntities(thrown, Entity::isAlive).isEmpty())
                    return false;
                var mob = first(minecraft, thrower);
                mob.setNoAi(true);
                mob.setTarget(null);
                expect(!wounded(minecraft, wolf), "The wolf should not be struck before its attacker lets go of it");
                return true;
            });
            waitFor(context, server, SHOT_TICKS, "What the " + thrower + " threw should be gone",
                    minecraft -> minecraft.overworld().getEntities(thrown, Entity::isAlive).isEmpty());
            struck = server.computeOnServer(minecraft -> wounded(minecraft, wolf));
            server.runOnServer(minecraft -> first(minecraft, thrower).setNoAi(false));
        }
        expect(struck, "What the " + thrower + " threw at the wolf should strike it once it was let go of, none of " + SHOTS + " did");
        clearScene(server);
        context.waitTicks(2);
    }

    private static boolean wounded(MinecraftServer minecraft, UUID wolf)
    {
        return !(minecraft.overworld().getEntity(wolf) instanceof Wolf pet) || pet.getHealth() < pet.getMaxHealth();
    }

    /** On the Shores, with only a spectator near, a ghoul rests beside a wild wolf, and wakes to hunt it once it is the player's. */
    private static void wakesTheResting(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var perch = VoidShores.landing(DOMINION).above(PERCH_HEIGHT);
        server.runCommand("gamemode spectator @a");
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + (perch.getX() + PLAYER_X) + " " + (perch.getY() + 1) + " "
                          + (perch.getZ() + LANE_Z) + " 90 15");
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);

        UUID[] pair = server.computeOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            for (int x = -2; x <= PERCH_LENGTH; x++)
                for (int z = -2; z <= 2; z++)
                    level.setBlockAndUpdate(perch.offset(x, 0, z), Blocks.STONE.defaultBlockState());
            var wolf = EntityTypes.WOLF.create(level, EntitySpawnReason.COMMAND);
            wolf.snapTo(perch.getX() + WOLF_X, perch.getY() + 1, perch.getZ() + LANE_Z, 0, 0);
            wolf.setNoAi(true);
            wolf.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, -1, 4));
            level.addFreshEntity(wolf);
            var ghoul = VoidHeartEntities.VOID_GHOUL.create(level, EntitySpawnReason.COMMAND);
            ghoul.snapTo(perch.getX() + GHOUL_X, perch.getY() + 1, perch.getZ() + LANE_Z, 90, 0);
            ghoul.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            level.addFreshEntity(ghoul);
            return new UUID[] { wolf.getUUID(), ghoul.getUUID() };
        });
        waitFor(context, server, REST_TICKS, "With only a spectator and a wild wolf near, the ghoul should rest",
                minecraft -> ghoul(VoidShores.level(minecraft), pair[1]).isResting());
        context.waitTicks(REST_TICKS);
        server.runOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            expect(ghoul(level, pair[1]).isResting(), "A wild wolf should not wake the ghoul");
            ((Wolf) level.getEntity(pair[0])).tame(player(minecraft));
        });
        waitFor(context, server, NOTICE_TICKS, "The resting ghoul should wake and hunt the player's wolf", minecraft ->
        {
            var target = ghoul(VoidShores.level(minecraft), pair[1]).getTarget();
            return target != null && target.getUUID().equals(pair[0]);
        });
        context.takeScreenshot("pet-wakes-resting");
    }

    private static VoidGhoul ghoul(ServerLevel level, UUID id)
    {
        if (level.getEntity(id) instanceof VoidGhoul ghoul)
            return ghoul;
        throw new AssertionError("The ghoul should still stand");
    }

    private static Wolf standWolf(MinecraftServer minecraft, double x, double z)
    {
        var wolf = spawn(minecraft, EntityTypes.WOLF, x, FLAT_FEET, z);
        wolf.tame(player(minecraft));
        wolf.setOrderedToSit(true);
        // Held still and unable to fight back, so only the ghoul's choice moves the scene
        wolf.setNoAi(true);
        wolf.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, -1, 4));
        return wolf;
    }

    private static void standGhoul(MinecraftServer minecraft, double x, double z)
    {
        var ghoul = spawn(minecraft, VoidHeartEntities.VOID_GHOUL, x, FLAT_FEET, z);
        ghoul.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
    }

    private static VoidGhoul ghoul(MinecraftServer minecraft)
    {
        return first(minecraft, VoidHeartEntities.VOID_GHOUL);
    }

    private static DungeonAddress dungeonOf(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        var address = DungeonAddress.at(player.getBlockX(), player.getBlockZ());
        expect(address != null, "The player should stand in a dungeon");
        return address;
    }
}
