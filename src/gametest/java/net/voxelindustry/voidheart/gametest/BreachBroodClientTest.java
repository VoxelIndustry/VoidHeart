package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.BileTentacle;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachCocoon;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.Gorgers;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.Lamprey;
import net.voxelindustry.voidheart.common.invasion.Skate;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * What a grown breach over the sea breeds: a tentacle beside each tether grabs a swimmer and holds them under, but leaves a rider in a boat; a full
 * lamprey lays roe under the raft or on a tether; roe woken hatches a skate at whoever woke it; a skate leaps out of the water at someone on the raft and
 * strikes them; and one stranded on the raft flops back into the water. Run it alone with -PgameTest=BreachBrood.
 */
public class BreachBroodClientTest implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("breach-at-sea"))
                .create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("difficulty normal");
            server.runCommand("gamerule spawn_mobs false");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            var node = oceanNode(server);
            expect(node != null, "Expected a ley node over deep ocean near the spawn");
            int x = node.x(), z = node.z();
            int reach = InvasionBalance.REACH_LAST + 8;
            server.runCommand("forceload add " + (x - reach) + " " + (z - reach) + " " + (x + reach) + " " + (z + reach));
            server.runOnServer(minecraft ->
            {
                var player = GameTestKit.player(minecraft);
                player.teleportTo(x + 0.5, 90, z + 0.5);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 20 * 60 * 30, 0, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 60 * 30, 0, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 60 * 30, 2, false, false));
            });
            world.getConnection().waitForChunksRender();

            server.runCommand("execute as @a at @a run voidheart invasion break");
            waitFor(context, server, 200, "The breach over the sea should form", minecraft -> breach(minecraft, node) != null && breach(minecraft, node).isFormed());
            server.runCommand("execute as @a run voidheart invasion mass " + (InvasionBalance.RIB_MASS[InvasionBalance.RIBS - 1] + 1));
            for (int round = 0; round < 60 && !server.computeOnServer(minecraft -> breach(minecraft, node).isStageDone()); round++)
            {
                server.runCommand("execute as @a run voidheart invasion grow");
                context.waitTicks(10);
            }
            expect(server.computeOnServer(minecraft -> breach(minecraft, node).ribs()) == InvasionBalance.RIBS, "The breach should raise every rib");
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                level.getEntities(InvasionContent.LAMPREY, lamprey -> true).forEach(Entity::discard);
                level.getEntities(InvasionContent.GORGER, gorger -> true).forEach(Entity::discard);
            });

            tetherTentacles(context, server, node);
            roe(context, server, node);
            leap(context, server, node);
            stranded(context, server, node);
            buoy(context, server, node);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    private static Breach breach(MinecraftServer minecraft, LeyNode node)
    {
        return BreachState.get(minecraft.overworld()).breach(node.id());
    }

    private static LeyNode oceanNode(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var lattice = LeyTopology.get(level).map(topology -> topology.lattice()).orElse(null);
            if (lattice == null)
                return null;
            var spawn = GameTestKit.player(minecraft).blockPosition();
            for (int ring = 0; ring <= 40; ring++)
                for (int dx = -ring; dx <= ring; dx++)
                    for (int dz = -ring; dz <= ring; dz++)
                    {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != ring)
                            continue;
                        var candidate = lattice.nearestNode(spawn.getX() + dx * 64, spawn.getZ() + dz * 64).orElse(null);
                        if (candidate != null && depth(level, candidate.x(), candidate.z()) >= 12
                                && depth(level, candidate.x() + 30, candidate.z()) > 0 && depth(level, candidate.x() - 30, candidate.z()) > 0
                                && depth(level, candidate.x(), candidate.z() + 30) > 0 && depth(level, candidate.x(), candidate.z() - 30) > 0)
                            return candidate;
                    }
            return null;
        });
    }

    private static int depth(ServerLevel level, int x, int z)
    {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        return generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random) - generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
    }

    private static void place(MinecraftServer minecraft, double x, double y, double z)
    {
        GameTestKit.player(minecraft).teleportTo(minecraft.overworld(), x, y, z, Set.of(), 0, 0, true);
    }

    /** The player put a few blocks off a point, looking at it. */
    private static void look(MinecraftServer minecraft, Vec3 at, double offX, double offY, double offZ)
    {
        double fx = at.x + offX, fy = at.y + offY, fz = at.z + offZ;
        var pose = GameTestKit.aimedPose(fx, fy, fz, at.x, at.y, at.z).split(" ");
        var player = GameTestKit.player(minecraft);
        player.teleportTo(minecraft.overworld(), fx, fy, fz, Set.of(), Float.parseFloat(pose[3]), Float.parseFloat(pose[4]), true);
        // A creative camera hangs where it is put, as a landing earlier may have ended its flight
        if (player.isCreative())
        {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
    }

    private static void survival(TestServerContext server, boolean on)
    {
        server.runCommand("gamemode " + (on ? "survival" : "creative") + " @a");
        server.runOnServer(minecraft ->
        {
            var player = GameTestKit.player(minecraft);
            player.getAbilities().flying = !on;
            player.onUpdateAbilities();
            player.setHealth(player.getMaxHealth());
        });
    }

    /** A tentacle beside a tether grabs a swimmer and holds them under, and leaves a rider in a boat. */
    private static void tetherTentacles(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        server.runCommand("execute as @a run voidheart invasion tentacles");
        int id = server.computeOnServer(minecraft ->
        {
            var core = breach(minecraft, node).core();
            var tethers = minecraft.overworld().getEntitiesOfClass(BileTentacle.class, new AABB(core).inflate(16), BileTentacle::isTether);
            return tethers.isEmpty() ? -1 : tethers.getFirst().getId();
        });
        expect(id >= 0, "A tentacle should rise beside a tether once every rib stands");

        // In a boat over it, it is left be
        survival(server, true);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var tentacle = level.getEntity(id);
            var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.COMMAND);
            boat.snapTo(tentacle.getX() + 1, breach(minecraft, node).core().getY() - 0.6, tentacle.getZ(), 0, 0);
            level.addFreshEntity(boat);
            GameTestKit.player(minecraft).startRiding(boat, true, true);
        });
        context.waitTicks(60);
        expect(server.computeOnServer(minecraft -> ((BileTentacle) minecraft.overworld().getEntity(id)).victim() == null),
                "A tether tentacle shouldn't grab a rider in a boat");

        // Swimming beside it, they are grabbed and held under
        server.runOnServer(minecraft ->
        {
            var player = GameTestKit.player(minecraft);
            var vehicle = player.getVehicle();
            player.stopRiding();
            if (vehicle != null)
                vehicle.discard();
            var tentacle = minecraft.overworld().getEntity(id);
            place(minecraft, tentacle.getX() + 1.5, tentacle.getY() + 1, tentacle.getZ());
        });
        waitFor(context, server, 200, "A tether tentacle should grab a swimmer", minecraft ->
                ((BileTentacle) minecraft.overworld().getEntity(id)).victim() == GameTestKit.player(minecraft)
                        && ((BileTentacle) minecraft.overworld().getEntity(id)).mood() == BileTentacle.Mood.HOLDING);
        // Seen from out past it, away from the ribcage, its tether behind it
        server.runOnServer(minecraft ->
        {
            var tentacle = minecraft.overworld().getEntity(id).position();
            var core = Vec3.atCenterOf(breach(minecraft, node).core());
            var out = tentacle.subtract(core).multiply(1, 0, 1).normalize();
            look(minecraft, tentacle.add(0, 1, 0), out.x * 5 + out.z * 1.5, 0.3, out.z * 5 - out.x * 1.5);
        });
        hideGui(context, true);
        context.waitTicks(4);
        context.takeScreenshot("breach-tether-tentacle");
        hideGui(context, false);
        survival(server, false);
        server.runOnServer(minecraft -> minecraft.overworld().getEntity(id).discard());
    }

    /** A full lamprey lays roe under the raft or on a tether; woken, it hatches a skate at whoever woke it. */
    private static void roe(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        int count = server.computeOnServer(minecraft -> minecraft.overworld().getEntities(InvasionContent.ROE, roe -> true).size());
        int lamprey = server.computeOnServer(minecraft ->
        {
            var spawned = Gorgers.sendOutLamprey(minecraft.overworld(), breach(minecraft, node));
            if (spawned == null)
                return -1;
            spawned.spawnWhenFull();
            spawned.fill();
            return spawned.getId();
        });
        expect(lamprey >= 0, "A lamprey should come out of the throat");
        waitFor(context, server, 1200, "The full lamprey should lay roe", minecraft -> minecraft.overworld().getEntity(lamprey) == null
                && minecraft.overworld().getEntities(InvasionContent.ROE, roe -> true).size() > count);
        var roeAt = server.computeOnServer(minecraft ->
        {
            var roe = minecraft.overworld().getEntities(InvasionContent.ROE, found -> true).getLast();
            var cling = roe.cling();
            var support = roe.blockPosition().relative(cling);
            expect(cling != null, "Roe should hang from something");
            expect(minecraft.overworld().getBlockState(support).is(InvasionContent.BREACH_BLOAT) || minecraft.overworld().getBlockState(support).is(InvasionContent.RIB_SINEW),
                    "Roe should hang from the raft or a tether, hangs from " + minecraft.overworld().getBlockState(support));
            expect(minecraft.overworld().getFluidState(roe.blockPosition()).is(net.minecraft.tags.FluidTags.WATER), "Roe should hang in the water, hangs in "
                    + minecraft.overworld().getBlockState(roe.blockPosition()));
            roe.setGrowth(0.6F);
            return roe.position();
        });
        server.runOnServer(minecraft -> look(minecraft, roeAt.add(0, 0.4, 0), 2.2, -0.6, 1.6));
        hideGui(context, true);
        context.waitTicks(10);
        context.takeScreenshot("breach-roe");
        hideGui(context, false);

        // Woken by a swimmer's noise, it hatches a skate turned on them
        int skate = server.computeOnServer(minecraft ->
        {
            var roe = (BreachCocoon) minecraft.overworld().getEntities(InvasionContent.ROE, found -> true).getLast();
            roe.hear(InvasionBalance.COCOON_WAKE * 2, GameTestKit.player(minecraft));
            return roe.getId();
        });
        survival(server, true);
        waitFor(context, server, 200, "Woken roe should hatch a skate", minecraft -> minecraft.overworld().getEntity(skate) == null
                && !minecraft.overworld().getEntitiesOfClass(Skate.class, new AABB(BlockPos.containing(roeAt)).inflate(8)).isEmpty());
        var target = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(Skate.class, new AABB(BlockPos.containing(roeAt)).inflate(8)).getFirst().getTarget());
        expect(target != null, "The skate should be turned on whoever woke the roe");
        survival(server, false);
        server.runOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(Skate.class, new AABB(BlockPos.containing(roeAt)).inflate(16)).forEach(Entity::discard));
    }

    /**
     * A platform of stone at the water's top out on open sea past the breach's reach, clear of its tentacles: where a skate leaps at someone and where one
     * is stranded.
     */
    private static BlockPos platform(TestServerContext server, LeyNode node)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var core = breach(minecraft, node).core();
            int top = core.getY() - 1;
            for (int out = InvasionBalance.REACH_LAST + 10; out <= InvasionBalance.REACH_LAST + 30; out += 2)
                for (var side : Direction.Plane.HORIZONTAL)
                {
                    var spot = core.relative(side, out).atY(top);
                    boolean open = true;
                    for (int dx = -5; dx <= 5 && open; dx++)
                        for (int dz = -5; dz <= 5 && open; dz++)
                            open = level.getBlockState(spot.offset(dx, 0, dz)).is(Blocks.WATER) && level.getBlockState(spot.offset(dx, -3, dz)).is(Blocks.WATER);
                    if (!open)
                        continue;
                    for (int dx = -2; dx <= 2; dx++)
                        for (int dz = -2; dz <= 2; dz++)
                            level.setBlockAndUpdate(spot.offset(dx, 0, dz), Blocks.STONE.defaultBlockState());
                    return spot;
                }
            return null;
        });
    }

    /** A skate in the water leaps at someone standing just off it out of the water and strikes them. */
    private static void leap(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        var stand = platform(server, node);
        expect(stand != null, "Expected open water off the breach for a platform");
        survival(server, true);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var water = Vec3.atCenterOf(stand.offset(5, -2, 0));
            double fx = stand.getX() + 0.5, fy = stand.getY() + 1, fz = stand.getZ() + 0.5;
            var pose = GameTestKit.aimedPose(fx, fy, fz, water.x, water.y + 1.5, water.z).split(" ");
            GameTestKit.player(minecraft).teleportTo(level, fx, fy, fz, Set.of(), Float.parseFloat(pose[3]), Float.parseFloat(pose[4]), true);
            var skate = InvasionContent.SKATE.create(level, EntitySpawnReason.COMMAND);
            skate.snapTo(water.x, water.y - 0.3, water.z, 0, 0);
            level.addFreshEntity(skate);
            skate.setTarget(GameTestKit.player(minecraft));
            return skate.getId();
        });
        float health = server.computeOnServer(minecraft -> GameTestKit.player(minecraft).getHealth());
        waitFor(context, server, 400, () -> "The skate should leap out of the water: " + server.computeOnServer(minecraft ->
        {
            var skate = (Skate) minecraft.overworld().getEntity(id);
            var player = GameTestKit.player(minecraft);
            return skate == null ? "gone" : "skate at " + skate.position() + " in water " + skate.isInWater() + " target " + skate.getTarget() + " goals "
                    + skate.getGoalSelector().getAvailableGoals().stream().filter(goal -> goal.isRunning()).map(goal -> goal.getGoal().getClass().getSimpleName()).toList()
                    + "; player at " + player.position() + " in water " + player.isInWater();
        }), minecraft -> ((Skate) minecraft.overworld().getEntity(id)).isLeaping());
        hideGui(context, true);
        context.waitTicks(3);
        context.takeScreenshot("breach-skate-leap");
        hideGui(context, false);
        waitFor(context, server, 200, "The skate's leap should strike the player on the raft", minecraft -> GameTestKit.player(minecraft).getHealth() < health);
        survival(server, false);
        server.runOnServer(minecraft -> minecraft.overworld().getEntity(id).discard());
    }

    /**
     * A spreader with only open water in reach plants a buoy: tethered to the sea floor, laying an islet of raft half its reach across; a cod swimming over
     * it dissolves and a turtle turns into a lamprey.
     */
    private static void buoy(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        var spot = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var core = breach(minecraft, node).core();
            for (int out = 80; out <= 110; out += 5)
                for (var side : Direction.Plane.HORIZONTAL)
                {
                    var top = core.relative(side, out).atY(core.getY() - 1);
                    if (depth(level, top.getX(), top.getZ()) >= 8 && depth(level, top.getX() + 12, top.getZ()) > 3 && depth(level, top.getX() - 12, top.getZ()) > 3
                            && depth(level, top.getX(), top.getZ() + 12) > 3 && depth(level, top.getX(), top.getZ() - 12) > 3)
                        return top;
                }
            return null;
        });
        expect(spot != null, "Expected open sea past the breach for a buoy");
        int radius = InvasionBalance.NEXUS_RADIUS + 4;
        server.runCommand("forceload add " + (spot.getX() - radius) + " " + (spot.getZ() - radius) + " " + (spot.getX() + radius) + " " + (spot.getZ() + radius));
        int before = server.computeOnServer(minecraft -> net.voxelindustry.voidheart.common.invasion.Infestations.planted(minecraft.overworld(), node.id()));
        server.runOnServer(minecraft ->
        {
            var spreader = net.voxelindustry.voidheart.common.invasion.Spreader.release(minecraft.overworld(), Vec3.atCenterOf(spot).add(3, 6, 0), node.id());
            spreader.seek(Vec3.atCenterOf(spot));
        });
        waitFor(context, server, 1200, "The spreader should plant a buoy on the open water",
                minecraft -> net.voxelindustry.voidheart.common.invasion.Infestations.planted(minecraft.overworld(), node.id()) > before);
        var nexus = server.computeOnServer(minecraft -> net.voxelindustry.voidheart.common.invasion.InfestationState.get(minecraft.overworld()).all().stream()
                .filter(infestation -> infestation.node() == node.id()).map(infestation -> infestation.nexus())
                .min(java.util.Comparator.comparingDouble(pos -> pos.distSqr(spot))).orElseThrow());
        waitFor(context, server, 100, "The buoy should tether itself to the sea floor", minecraft -> minecraft.overworld().getBlockState(nexus.below()).is(InvasionContent.RIB_SINEW));
        server.runOnServer(minecraft ->
        {
            if (minecraft.overworld().getBlockEntity(nexus) instanceof net.voxelindustry.voidheart.common.invasion.FleshNexusTile tile)
                tile.hurry();
        });
        context.waitTicks(10);
        var islet = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            int near = 0, rafted = 0, far = 0;
            int half = InvasionBalance.NEXUS_RADIUS / 2;
            for (int dx = -InvasionBalance.NEXUS_RADIUS; dx <= InvasionBalance.NEXUS_RADIUS; dx++)
                for (int dz = -InvasionBalance.NEXUS_RADIUS; dz <= InvasionBalance.NEXUS_RADIUS; dz++)
                {
                    var top = nexus.offset(dx, 0, dz);
                    boolean raft = level.getBlockState(top).is(InvasionContent.BREACH_BLOAT);
                    double distance = Math.sqrt(dx * dx + dz * dz);
                    if (distance <= half - 1)
                    {
                        near++;
                        if (raft)
                            rafted++;
                    }
                    else if (distance > half + 1 && raft)
                        far++;
                }
            return new int[] { near, rafted, far };
        });
        expect(islet[1] > islet[0] / 2, "The buoy should lay an islet of raft round it, laid " + islet[1] + " of " + islet[0]);
        expect(islet[2] == 0, "The buoy's raft should stay within half its reach, " + islet[2] + " blocks lie past it");
        server.runOnServer(minecraft -> look(minecraft, Vec3.atCenterOf(nexus), 10, 9, 7));
        hideGui(context, true);
        context.waitTicks(10);
        context.takeScreenshot("breach-buoy");
        hideGui(context, false);

        // Swimmers over it: a cod dissolves, a turtle turns into a lamprey
        var ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var water = nexus.offset(InvasionBalance.NEXUS_RADIUS / 2 + 3, -2, 0);
            var cod = EntityTypes.COD.create(level, EntitySpawnReason.COMMAND);
            cod.snapTo(water.getX() + 0.5, water.getY() + 0.2, water.getZ() + 0.5, 0, 0);
            level.addFreshEntity(cod);
            var turtle = EntityTypes.TURTLE.create(level, EntitySpawnReason.COMMAND);
            turtle.snapTo(water.getX() + 0.5, water.getY() - 1, water.getZ() + 2.5, 0, 0);
            turtle.setNoAi(true);
            level.addFreshEntity(turtle);
            var body = net.voxelindustry.voidheart.common.content.abomination.AbominationContent.MEDIUM_ABOMINATION.create(level, EntitySpawnReason.COMMAND);
            body.snapTo(water.getX() + 0.5, water.getY() - 1, water.getZ() - 2.5, 0, 0);
            body.setNoAi(true);
            level.addFreshEntity(body);
            return new int[] { cod.getId(), turtle.getId(), body.getId() };
        });
        int lampreys = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(Lamprey.class, new AABB(nexus).inflate(InvasionBalance.NEXUS_RADIUS)).size());
        waitFor(context, server, 300, "A cod swimming over the buoy's ground should dissolve", minecraft -> minecraft.overworld().getEntity(ids[0]) == null);
        waitFor(context, server, 100, "An abomination over the buoy's ground should dissolve a little at a time rather than turn", minecraft ->
                minecraft.overworld().getEntity(ids[2]) instanceof net.minecraft.world.entity.LivingEntity body && body.isAlive() && body.getHealth() < body.getMaxHealth());
        waitFor(context, server, 600, "A turtle swimming over the buoy's ground should turn into a lamprey", minecraft -> minecraft.overworld().getEntity(ids[1]) == null
                && minecraft.overworld().getEntitiesOfClass(Lamprey.class, new AABB(nexus).inflate(InvasionBalance.NEXUS_RADIUS)).size() > lampreys);
    }

    /** A skate stranded on the platform flops back into the water. */
    private static void stranded(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        var stand = platform(server, node);
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var skate = InvasionContent.SKATE.create(level, EntitySpawnReason.COMMAND);
            skate.snapTo(stand.getX() + 0.5, stand.getY() + 1, stand.getZ() + 0.5, 0, 0);
            level.addFreshEntity(skate);
            look(minecraft, skate.position(), 3, 1.5, 2);
            return skate.getId();
        });
        hideGui(context, true);
        context.waitTicks(12);
        context.takeScreenshot("breach-skate-stranded");
        hideGui(context, false);
        var track = new java.util.ArrayList<String>();
        waitFor(context, server, 600, () -> "A stranded skate should flop back into the water: " + String.join(" ; ", track), minecraft ->
        {
            var skate = (Skate) minecraft.overworld().getEntity(id);
            if (minecraft.overworld().getGameTime() % 30 == 0)
                track.add(skate == null ? "gone" : String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f ground %s hp %.0f air %d %s", skate.getX(), skate.getY(), skate.getZ(),
                        skate.onGround(), skate.getHealth(), skate.getAirSupply(), skate.getGoalSelector().getAvailableGoals().stream().filter(goal -> goal.isRunning())
                                .map(goal -> goal.getGoal().getClass().getSimpleName()).toList()));
            return skate != null && skate.isInWater();
        });
        server.runOnServer(minecraft ->
        {
            var skate = minecraft.overworld().getEntity(id);
            skate.setNoGravity(false);
            look(minecraft, skate.position().add(0, 0.2, 0), 2.5, 0.2, 2);
        });
        hideGui(context, true);
        context.waitTicks(10);
        context.takeScreenshot("breach-skate-swimming");
        hideGui(context, false);
    }
}
