package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.jar.JarredAbomination;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.daedalus.ArcCollarBlock;
import net.voxelindustry.voidheart.common.content.mob.Conductor;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.daedalus.ArcCycle;
import net.voxelindustry.voidheart.common.world.daedalus.ConductorRing;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusArcs;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusReinforcements;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonReinforcements;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Abominations out in the world beside their maker. A Metal creature is a lightning rod: a Conductor's ring stops at it, sparing the player and a husk
 * past it. A companion is carried along over a long jump, into a dungeon and into the Daedalus, and the first time it comes into each it brings a
 * quarter of a wave there, the player beside it being the first and bringing none. In a gallery an arc jumps to it alone, sparing a zombie in the
 * aisle, which the arc strikes once it is gone. A mate's creature let out of its jar by the player is lent to them: it follows the player over a jump,
 * and once the mate is ejected from the covenant the loan ends and it waits for its maker.
 */
public class AbominationExpeditionClientTest implements FabricClientGameTest
{
    private static final UUID MATE = UUID.fromString("b2b2b2b2-0000-4000-8000-0000000000b2");

    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int ARRIVAL_TICKS       = 40;
    private static final int DUNGEON_TICKS       = 100;

    private static final double CONDUCTOR_X = 0.5;
    private static final double RING_Z      = 0.5;
    private static final double ROD_X       = 3.5;
    private static final double PLAYER_X    = 6.5;
    private static final double HUSK_X      = -5.5;

    private static final double JUMP_Z       = 30.5;
    private static final double JUMP_FROM_X  = 0.5;
    private static final double JUMP_TO_X    = 40.5;
    private static final String ARC_WITNESS  = "rod_witness";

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
        hideGui(context, true);
        context.waitTicks(10);

        ringStopsAtTheRod(context, server);
        UUID rod = carriedOverAJump(context, server);
        lent(context, server);
        intoADungeon(context, world, server, rod);
        intoTheDaedalus(context, world, server, rod);
        arcJumpsToTheRod(context, world, server, rod);
    }

    /** A Conductor's ring runs out to a Metal creature between it and the player, and goes no farther. */
    private static void ringStopsAtTheRod(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a " + PLAYER_X + " " + FLAT_FEET + " " + RING_Z + " 90 0");
        server.runCommand("execute as @a at @a run voidheart abomination spawn small metal");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft.overworld(), FrameSize.SMALL);
            body.setStaying(true);
            body.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            body.teleportTo(ROD_X, FLAT_FEET, RING_Z);
            var conductor = stand(minecraft, VoidHeartEntities.CONDUCTOR, CONDUCTOR_X, RING_Z);
            conductor.setCharge(ConductorRing.MAX_CHARGE);
            stand(minecraft, EntityTypes.HUSK, HUSK_X, RING_Z);
        });
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance infinite 0 true");
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(10);
        float before = server.computeOnServer(minecraft -> player(minecraft).getHealth());

        server.runCommand("execute as @a run voidheart daedalus warden strike");
        waitFor(context, server, 40, "The Conductor should plant its staff", minecraft -> first(minecraft, VoidHeartEntities.CONDUCTOR).plantTicks() > 0);
        waitFor(context, server, ConductorRing.TELL_TICKS + ConductorRing.RUN_TICKS + 10, "The ring should strike the Metal creature",
                minecraft -> body(minecraft.overworld(), FrameSize.SMALL).isStunned());
        context.takeScreenshot("abomination-rod-ring");
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft.overworld(), FrameSize.SMALL);
            expect(body.getHealth() < body.getMaxHealth(), "The ring should hurt the Metal creature it goes to ground through");
            expect(body.hasEffect(MobEffects.SLOWNESS), "The ring should slow the Metal creature");
            expect(first(minecraft, VoidHeartEntities.CONDUCTOR).ringTicks() == 0, "The ring should stop at the Metal creature");
        });
        waitFor(context, server, ConductorRing.TELL_TICKS + ConductorRing.RUN_TICKS + Conductor.RECOVER_TICKS + 10, "The Conductor should lift its staff again",
                minecraft -> first(minecraft, VoidHeartEntities.CONDUCTOR).plantTicks() == 0);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).getHealth() == before, "The ring should stop before the player past the Metal creature, who has " + player(minecraft).getHealth());
            var husk = first(minecraft, EntityTypes.HUSK);
            expect(husk.getHealth() == husk.getMaxHealth() && !husk.hasEffect(MobEffects.SLOWNESS), "The ring should stop before the husk farther out on the other side");
        });
        // Gone before it plants again
        server.runCommand("kill @e[type=voidheart:conductor]");
        server.runCommand("kill @e[type=minecraft:husk]");
        waitFor(context, server, AbominationBalance.STUN_TICKS + 10, "The Metal creature should come back to itself",
                minecraft -> !body(minecraft.overworld(), FrameSize.SMALL).isStunned());
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
    }

    /** A companion standing near where its maker was is carried to their side when they jump far in a tick. */
    private static UUID carriedOverAJump(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a " + JUMP_FROM_X + " " + FLAT_FEET + " " + JUMP_Z + " 90 0");
        var id = server.computeOnServer(minecraft ->
        {
            var body = body(minecraft.overworld(), FrameSize.SMALL);
            body.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(body.stats().speed());
            body.setStaying(false);
            body.setHealth(body.getMaxHealth());
            body.teleportTo(JUMP_FROM_X - 2, FLAT_FEET, JUMP_Z);
            return body.getUUID();
        });
        context.waitTicks(5);
        server.runCommand("tp @a " + JUMP_TO_X + " " + FLAT_FEET + " " + JUMP_Z + " 90 0");
        waitFor(context, server, 10, () -> "The companion should be carried over its maker's jump", minecraft ->
                body(minecraft.overworld(), FrameSize.SMALL).distanceTo(player(minecraft)) < 6);
        return id;
    }

    /**
     * A mate's creature let out by the player follows the player, and goes back to waiting for its maker once the mate is ejected from the covenant.
     */
    private static void lent(ClientGameTestContext context, TestServerContext server)
    {
        var lentId = server.computeOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            var covenants = Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(self, MATE)).done() && covenants.change(book -> book.accept(MATE, self)).done(),
                    "The player should found a covenant with their mate");

            // The mate's own creature, in a jar the mate handed over
            var level = minecraft.overworld();
            var body = Abomination.typeOf(FrameSize.MEDIUM).create(level, EntitySpawnReason.COMMAND);
            var design = new AbominationDesign(FrameSize.MEDIUM, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of(), Calling.COMPANION, 77);
            body.form(design, null);
            var jar = new net.minecraft.world.item.ItemStack(AbominationContent.GLASS_JAR);
            try (var reporter = new ProblemReporter.ScopedCollector(body.problemPath(), org.slf4j.LoggerFactory.getLogger("AbominationExpedition")))
            {
                var output = TagValueOutput.createWithContext(reporter, body.registryAccess());
                body.saveWithoutId(output);
                var tag = output.buildResult();
                tag.put("Maker", new IntArrayTag(UUIDUtil.uuidToIntArray(MATE)));
                jar.set(VoidHeartDataComponents.JARRED, new JarredAbomination(design, MATE, body.getUUID(), CustomData.of(tag)));
            }
            var player = player(minecraft);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, jar);
            useOn(player, new BlockPos((int) Math.floor(JUMP_TO_X) + 2, FLAT_GROUND, (int) Math.floor(JUMP_Z)));
            return body.getUUID();
        });
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var body = lentBody(minecraft, lentId);
            expect(MATE.equals(body.makerId()), "The lent creature should still be the mate's, found " + body.makerId());
            expect(player(minecraft).getUUID().equals(body.borrowerId()), "Let out by the player, the mate's creature should be lent to them");
            expect(body.followed() == player(minecraft), "The lent creature should follow the player");
        });

        server.runCommand("tp @a " + (JUMP_TO_X + 30) + " " + FLAT_FEET + " " + JUMP_Z + " 90 0");
        waitFor(context, server, 10, () -> "The lent creature should be carried over the player's jump", minecraft ->
                lentBody(minecraft, lentId).distanceTo(player(minecraft)) < 6);

        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            expect(Covenants.get(minecraft).change(book -> book.eject(self, MATE)).done(), "The player should eject the mate");
        });
        waitFor(context, server, AbominationBalance.PLACE_INTERVAL + 5, "The loan should end with the mate ejected", minecraft -> lentBody(minecraft, lentId).borrowerId() == null);
        var left = server.computeOnServer(minecraft -> lentBody(minecraft, lentId).position());
        server.runCommand("tp @a " + (JUMP_TO_X + 60) + " " + FLAT_FEET + " " + JUMP_Z + " 90 0");
        // The small companion is carried along and the lent one is not
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var body = lentBody(minecraft, lentId);
            expect(body.followed() == null, "With its maker away, the creature back from its loan should follow no one");
            expect(body.position().distanceTo(left) < 3, "The creature back from its loan should wait where it was, moved " + body.position().distanceTo(left));
            body.discard();
        });
        server.runCommand("tp @a " + JUMP_TO_X + " " + FLAT_FEET + " " + JUMP_Z + " 90 0");
        waitFor(context, server, 10, () -> "The companion should be carried back", minecraft ->
                body(minecraft.overworld(), FrameSize.SMALL).distanceTo(player(minecraft)) < 6);
    }

    /** Opening a dungeon carries the companion in with its maker, and the first time in it brings its quarter of a wave. */
    private static void intoADungeon(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, UUID rod)
    {
        server.runCommand("execute as @a run voidheart dungeon open medium_cathedral 5");
        context.waitTicks(DUNGEON_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The companion should come into the dungeon with its maker", minecraft ->
                VoidDungeons.level(minecraft).getEntity(rod) instanceof Abomination body && body.distanceTo(player(minecraft)) < 6);
        waitFor(context, server, ARRIVAL_TICKS, "The companion should bring its share of a wave", minecraft ->
        {
            var party = VoidDungeons.state(minecraft).party(dungeonOf(minecraft));
            return party != null && party.creatures().contains(rod);
        });
        server.runOnServer(minecraft ->
        {
            var address = dungeonOf(minecraft);
            var party = VoidDungeons.state(minecraft).party(address);
            System.out.println("[AbominationExpedition] dungeon party " + party + ", pending " + VoidDungeons.state(minecraft).pending(address).size()
                               + " of a wave of " + VoidDungeons.plan(VoidDungeons.level(minecraft).getSeed(), address).reinforcements(0).size());
            expect(party.arrivals().size() == 1, "Only the player should count as arriving, found " + party.arrivals());
            expect(party.waves() == 1, "The first player brings nothing, so only the companion's share should count as a wave, found " + party.waves());
            expect(DungeonReinforcements.creatureArrives(minecraft, rod, AbominationBalance.waveShare(FrameSize.SMALL), address) == 0,
                    "Coming back in should bring nothing more");
        });
        context.takeScreenshot("abomination-in-dungeon");
    }

    /** Into a gallery district of the Daedalus the same: carried along onto a bridge and into the district, and a share of a wave the first time in. */
    private static void intoTheDaedalus(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, UUID rod)
    {
        server.runCommand("execute as @a run voidheart daedalus visit gallery");
        context.waitTicks(ARRIVAL_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The companion should come into the Daedalus with its maker", minecraft ->
                VoidDaedalus.level(minecraft).getEntity(rod) instanceof Abomination body && body.distanceTo(player(minecraft)) < 6);
        // Off the bridge it lands on, down into the district to the nearest arc
        server.runCommand("execute as @a run voidheart daedalus hazard arc");
        context.waitTicks(ARRIVAL_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The companion should follow its maker into the district", minecraft ->
                VoidDaedalus.level(minecraft).getEntity(rod) instanceof Abomination body && body.distanceTo(player(minecraft)) < 6);
        waitFor(context, server, ARRIVAL_TICKS * 2, "The companion should bring its share of a wave into the district", minecraft ->
        {
            var body = (Abomination) VoidDaedalus.level(minecraft).getEntity(rod);
            var district = DaedalusReinforcements.districtAt(body.getBlockX(), body.getBlockY(), body.getBlockZ());
            var party = district == null ? null : DaedalusReinforcements.state(minecraft).party(district);
            return party != null && party.creatures().contains(rod);
        });
        server.runOnServer(minecraft ->
        {
            var body = (Abomination) VoidDaedalus.level(minecraft).getEntity(rod);
            var district = DaedalusReinforcements.districtAt(body.getBlockX(), body.getBlockY(), body.getBlockZ());
            var party = DaedalusReinforcements.state(minecraft).party(district);
            System.out.println("[AbominationExpedition] district party " + party);
            expect(party.waves() == 1, "Only the companion's share should count as a wave in the district, found " + party.waves());
        });
    }

    /** An arc whose reach holds a Metal creature jumps to it alone; once it is gone, the zombie in the aisle is struck. */
    private static void arcJumpsToTheRod(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, UUID rod)
    {
        var pair = server.computeOnServer(minecraft -> VoidDaedalus.nearestArc(player(minecraft)));
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The leading collar should be loaded",
                minecraft -> VoidDaedalus.level(minecraft).getBlockEntity(lead(pair)) instanceof net.voxelindustry.voidheart.common.content.daedalus.ArcCollarTile);
        setArc(context, server, pair, ArcCycle.Phase.REST);
        server.runCommand("execute as @a at @s run kill @e[type=!minecraft:player,type=!voidheart:small_abomination,distance=..64]");
        var middle = VoidDaedalus.arcMiddle(pair);
        double sideX = pair.alongX() ? 0 : -5, sideZ = pair.alongX() ? -5 : 0;
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(middle.x + sideX, middle.y + 1.2, middle.z + sideZ, middle.x, middle.y + 1, middle.z));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        context.waitTicks(5);

        // The rod in the aisle at one end of the line, a zombie at the other
        double offX = pair.alongX() ? 1.5 : 0, offZ = pair.alongX() ? 0 : 1.5;
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var body = (Abomination) level.getEntity(rod);
            body.setStaying(true);
            body.setHealth(body.getMaxHealth());
            body.removeAllEffects();
            body.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            body.teleportTo(middle.x + offX, middle.y, middle.z + offZ);
            var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            zombie.snapTo(middle.x - offX, middle.y, middle.z - offZ, 0, 0);
            zombie.setNoAi(true);
            zombie.setPersistenceRequired();
            zombie.addTag(ARC_WITNESS);
            level.addFreshEntity(zombie);
        });
        context.waitTicks(5);
        setArc(context, server, pair, ArcCycle.Phase.ARC);
        context.takeScreenshot("abomination-rod-arc");
        server.runOnServer(minecraft ->
        {
            var body = (Abomination) VoidDaedalus.level(minecraft).getEntity(rod);
            expect(body.getHealth() < body.getMaxHealth() && body.isStunned(), "The arc should jump to the Metal creature and stun it");
            var zombie = witness(minecraft, pair);
            expect(zombie.getHealth() == zombie.getMaxHealth(), "The arc should spare the zombie in the aisle while the Metal creature draws it");
        });

        // Without it, the same arc strikes the zombie
        setArc(context, server, pair, ArcCycle.Phase.REST);
        server.runOnServer(minecraft -> VoidDaedalus.level(minecraft).getEntity(rod).discard());
        context.waitTicks(3);
        setArc(context, server, pair, ArcCycle.Phase.ARC);
        server.runOnServer(minecraft ->
        {
            var zombie = witness(minecraft, pair);
            expect(zombie.getHealth() < zombie.getMaxHealth(), "With no Metal creature by, the arc should strike the zombie in the aisle");
        });
        setArc(context, server, pair, ArcCycle.Phase.REST);
        server.runCommand("kill @e[tag=" + ARC_WITNESS + "]");
    }

    // Helpers ---------------------------------------------------------------------------------------------------------

    private static Abomination body(ServerLevel level, FrameSize size)
    {
        var bodies = level.getEntities(Abomination.typeOf(size), Abomination::isAlive);
        if (bodies.size() != 1)
            throw new AssertionError("Expected one " + size + " body in " + level.dimension().identifier() + ", found " + bodies.size());
        return bodies.getFirst();
    }

    private static Abomination lentBody(MinecraftServer minecraft, UUID id)
    {
        if (minecraft.overworld().getEntity(id) instanceof Abomination body && body.isAlive())
            return body;
        throw new AssertionError("Expected the lent creature in the overworld");
    }

    private static <T extends Mob> T stand(MinecraftServer minecraft, net.minecraft.world.entity.EntityType<T> type, double x, double z)
    {
        var mob = spawn(minecraft, type, x, FLAT_FEET, z);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        return mob;
    }

    private static DungeonAddress dungeonOf(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        var address = DungeonAddress.at(player.getBlockX(), player.getBlockZ());
        expect(address != null, "The player should stand in a dungeon");
        return address;
    }

    private static BlockPos lead(DaedalusArcs.Pair pair)
    {
        return new BlockPos(pair.x(), pair.y(), pair.z());
    }

    private static Mob witness(MinecraftServer minecraft, DaedalusArcs.Pair pair)
    {
        var found = VoidDaedalus.level(minecraft).getEntitiesOfClass(Mob.class, new AABB(lead(pair)).inflate(12), mob -> mob.entityTags().contains(ARC_WITNESS));
        expect(found.size() == 1, "Expected the zombie witness by the arc, found " + found.size());
        return found.getFirst();
    }

    private static void setArc(ClientGameTestContext context, TestServerContext server, DaedalusArcs.Pair pair, ArcCycle.Phase phase)
    {
        server.runCommand("execute as @a run voidheart daedalus hazard arc " + phase.getSerializedName());
        waitFor(context, server, 20, () -> "The arc pair should show " + phase, minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            boolean[] all = { true };
            pair.forEachCollar((x, y, z, lead) -> all[0] &= level.getBlockState(new BlockPos(x, y, z)).getValue(ArcCollarBlock.PHASE) == phase);
            return all[0];
        });
        context.waitTicks(3);
    }
}
