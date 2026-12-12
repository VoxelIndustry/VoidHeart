package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachCoasts;
import net.voxelindustry.voidheart.common.invasion.BreachGrowth;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.BreachThroat;
import net.voxelindustry.voidheart.common.invasion.BreachWaters;
import net.voxelindustry.voidheart.common.invasion.Breaches;
import net.voxelindustry.voidheart.common.invasion.CoastFinder;
import net.voxelindustry.voidheart.common.invasion.FeederSplit;
import net.voxelindustry.voidheart.common.invasion.FleshBlocks;
import net.voxelindustry.voidheart.common.invasion.Gorger;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.Lamprey;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A breach on a real node off a coast feeds from the sea and the land at once: it shares its feeders between gorgers and lampreys, a lamprey wells up
 * out of its throat, latches onto a cod and eats it, crops the top off a kelp stalk leaving it to grow back, fastens onto a player who struck it and
 * draws them down, lets go of anyone in a boat, and full swims back to burst in the throat, feeding the breach. A gorger swims across to the coast,
 * comes ashore, and full swims home to burst. Run it alone with -PgameTest=BreachFeeders.
 */
public class BreachFeedersClientTest implements FabricClientGameTest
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

            var node = coastalNode(server);
            expect(node != null, "Expected a ley node in the sea off a coast near the spawn");
            int x = node.x(), z = node.z();
            int reach = InvasionBalance.RAID_RANGE + 8;
            server.runCommand("forceload add " + (x - reach) + " " + (z - reach) + " " + (x + reach) + " " + (z + reach));
            server.runOnServer(minecraft ->
            {
                var player = GameTestKit.player(minecraft);
                player.teleportTo(x + 0.5, 90, z + 0.5);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 20 * 60 * 30, 0, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 60 * 30, 0, false, false));
            });
            world.getConnection().waitForChunksRender();

            server.runCommand("execute as @a at @a run voidheart invasion break");
            waitFor(context, server, 200, "The breach off the coast should form", minecraft -> breach(minecraft, node) != null && breach(minecraft, node).isFormed());
            // Two ribs, so its raft and throat are laid and it has room for feeders of both kinds; held there, so nothing more grows
            server.runCommand("execute as @a run voidheart invasion mass " + (InvasionBalance.RIB_MASS[1] + 1));
            for (int round = 0; round < 20; round++)
            {
                server.runCommand("execute as @a run voidheart invasion grow");
                context.waitTicks(10);
            }
            checkSplit(server, node);

            lamprey(context, server, node);
            raid(context, server, node);
            look(context, server, node);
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

    /**
     * The node nearest the spawn standing in water at least 8 deep, with a coast within its raid range and between a third and nine tenths of its land
     * wet.
     */
    private static LeyNode coastalNode(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var lattice = LeyTopology.get(level).map(topology -> topology.lattice()).orElse(null);
            if (lattice == null)
                return null;
            var spawn = GameTestKit.player(minecraft).blockPosition();
            var generator = level.getChunkSource().getGenerator();
            var random = level.getChunkSource().randomState();
            for (int ring = 0; ring <= 40; ring++)
                for (int dx = -ring; dx <= ring; dx++)
                    for (int dz = -ring; dz <= ring; dz++)
                    {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != ring)
                            continue;
                        var candidate = lattice.nearestNode(spawn.getX() + dx * 64, spawn.getZ() + dz * 64).orElse(null);
                        if (candidate == null || depth(level, candidate.x(), candidate.z()) < 8)
                            continue;
                        float wet = Breaches.wetShare(level, candidate.x(), candidate.z());
                        if (wet < 0.35F || wet > 0.9F)
                            continue;
                        var landings = CoastFinder.landings(new CoastFinder.Column()
                        {
                            @Override
                            public int surface(int cx, int cz)
                            {
                                return generator.getBaseHeight(cx, cz, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                            }

                            @Override
                            public int floor(int cx, int cz)
                            {
                                return generator.getBaseHeight(cx, cz, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                            }
                        }, candidate.x(), candidate.z(), InvasionBalance.RAID_RANGE);
                        if (!landings.isEmpty() && landings.getFirst().distance() > 30)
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

    /** Both kinds have places, and the coast has landings. */
    private static void checkSplit(TestServerContext server, LeyNode node)
    {
        var failure = server.computeOnServer(minecraft ->
        {
            var breach = breach(minecraft, node);
            var split = FeederSplit.of(BreachGrowth.gorgerCap(breach.ribs()), breach.wetShare());
            if (split.gorgers() < 1 || split.lampreys() < 1)
                return "a coastal breach should send both gorgers and lampreys, sends " + split + " at " + breach.wetShare() + " wet";
            if (BreachCoasts.landings(minecraft.overworld(), breach).isEmpty())
                return "a coastal breach should have landings";
            var core = breach.core();
            var middle = BreachThroat.middle(breach.yaw());
            var throat = core.offset(middle[0], -1, middle[1]);
            // Open water, or the sea's own ice the raft leaves over it
            var open = minecraft.overworld().getBlockState(throat);
            if (!open.is(Blocks.WATER) && !open.is(Blocks.ICE))
                return "its throat should lie open, found " + minecraft.overworld().getBlockState(throat);
            return null;
        });
        expect(failure == null, "Breach feeders: " + failure);
    }

    private static Lamprey lamprey(MinecraftServer minecraft, int id)
    {
        return minecraft.overworld().getEntity(id) instanceof Lamprey lamprey ? lamprey : null;
    }

    private static void lamprey(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            // Others out already are cleared, so only this one is watched
            level.getEntities(InvasionContent.LAMPREY, lamprey -> true).forEach(net.minecraft.world.entity.Entity::discard);
            level.getEntities(InvasionContent.GORGER, gorger -> true).forEach(net.minecraft.world.entity.Entity::discard);
            var lamprey = net.voxelindustry.voidheart.common.invasion.Gorgers.sendOutLamprey(level, breach(minecraft, node));
            return lamprey == null ? -1 : lamprey.getId();
        });
        expect(id >= 0, "A lamprey should well up out of the throat");
        waitFor(context, server, 20, "The lamprey should come out into the water", minecraft -> lamprey(minecraft, id).isInWater());

        // A cod beside it is hunted, latched onto and eaten
        int codId = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var lamprey = lamprey(minecraft, id);
            var cod = EntityTypes.COD.create(level, EntitySpawnReason.COMMAND);
            // In open water a few blocks off, clear of the tethers
            var at = lamprey.blockPosition();
            search:
            for (int distance = 3; distance <= 6; distance++)
                for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL)
                {
                    var spot = lamprey.blockPosition().relative(side, distance);
                    if (level.getBlockState(spot).is(Blocks.WATER) && level.getBlockState(spot.above()).is(Blocks.WATER))
                    {
                        at = spot;
                        break search;
                    }
                }
            cod.snapTo(at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, 0, 0);
            level.addFreshEntity(cod);
            return cod.getId();
        });
        waitFor(context, server, 600, () -> "The lamprey should latch onto the cod: " + server.computeOnServer(minecraft ->
        {
            var lamprey = lamprey(minecraft, id);
            var cod = minecraft.overworld().getEntity(codId);
            return "lamprey at " + lamprey.position() + " in water " + lamprey.isInWater() + " target " + lamprey.getTarget() + " goals "
                    + lamprey.getGoalSelector().getAvailableGoals().stream().filter(goal -> goal.isRunning()).map(goal -> goal.getGoal().getClass().getSimpleName()).toList()
                    + "; cod " + (cod == null ? "gone" : cod.position() + " in water " + cod.isInWater());
        }), minecraft -> lamprey(minecraft, id).isLatched() || minecraft.overworld().getEntity(codId) == null);
        server.runOnServer(minecraft -> aimAt(minecraft, lamprey(minecraft, id)));
        context.waitTicks(4);
        hideGui(context, true);
        context.takeScreenshot("breach-lamprey-latched");
        hideGui(context, false);
        waitFor(context, server, 600, "The lamprey should eat the cod", minecraft -> minecraft.overworld().getEntity(codId) == null && lamprey(minecraft, id).mass() > 0);

        // A patch of kelp round it: a stalk loses its top, keeping its root to grow back
        var stalks = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var lamprey = lamprey(minecraft, id);
            // The sea's own plants round it cleared first, so the kelp is all there is to crop
            var center = lamprey.blockPosition();
            var cursor = new BlockPos.MutableBlockPos();
            for (int dx = -20; dx <= 20; dx++)
                for (int dz = -20; dz <= 20; dz++)
                    for (int dy = -24; dy <= 6; dy++)
                    {
                        cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                        var state = level.getBlockState(cursor);
                        if (state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS) || state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT))
                            level.setBlock(cursor, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
            var planted = new java.util.ArrayList<BlockPos>();
            for (int dx = -4; dx <= 4; dx += 2)
                for (int dz = -4; dz <= 4; dz += 2)
                {
                    var floor = lamprey.blockPosition().offset(dx, 0, dz);
                    if (!level.getBlockState(floor).is(Blocks.WATER))
                        continue;
                    while (level.getBlockState(floor.below()).is(Blocks.WATER))
                        floor = floor.below();
                    if (lamprey.getY() - floor.getY() < 4)
                        continue;
                    for (int i = 0; i < 3; i++)
                        level.setBlock(floor.above(i), Blocks.KELP_PLANT.defaultBlockState(), Block.UPDATE_CLIENTS);
                    level.setBlock(floor.above(3), Blocks.KELP.defaultBlockState(), Block.UPDATE_CLIENTS);
                    planted.add(floor);
                }
            return planted;
        });
        expect(!stalks.isEmpty(), "Kelp should be planted round the lamprey");
        float before = server.computeOnServer(minecraft -> lamprey(minecraft, id).mass());
        waitFor(context, server, 1200, () -> "The lamprey should crop a kelp top: " + server.computeOnServer(minecraft ->
        {
            var lamprey = lamprey(minecraft, id);
            return lamprey == null ? "lamprey gone" : "lamprey at " + lamprey.blockPosition().toShortString() + " chewing " + lamprey.isChewing() + " mass "
                    + lamprey.mass() + ", " + stalks.size() + " stalks round " + stalks.getFirst().toShortString();
        }), minecraft ->
        {
            var level = minecraft.overworld();
            for (var floor : stalks)
                if (level.getBlockState(floor.above(3)).is(Blocks.WATER) && level.getBlockState(floor.above(2)).is(Blocks.KELP))
                    return true;
            return false;
        });
        float after = server.computeOnServer(minecraft -> lamprey(minecraft, id).mass());
        expect(after > before, "Cropping kelp should feed the lamprey, " + before + " to " + after);

        // Struck by a swimming player it fastens on and draws them down; in a boat they are let go
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var player = GameTestKit.player(minecraft);
            var lamprey = lamprey(minecraft, id);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.teleportTo(lamprey.getX() + 1.2, lamprey.getY(), lamprey.getZ());
            lamprey.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player), 1);
        });
        float health = server.computeOnServer(minecraft -> GameTestKit.player(minecraft).getHealth());
        waitFor(context, server, 200, "The lamprey should fasten onto the player who struck it", minecraft -> lamprey(minecraft, id).isLatched());
        waitFor(context, server, 200, "The lamprey should drain the player", minecraft -> GameTestKit.player(minecraft).getHealth() < health);
        var boatFailure = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = GameTestKit.player(minecraft);
            var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.COMMAND);
            boat.snapTo(player.getX(), player.getY(), player.getZ(), 0, 0);
            level.addFreshEntity(boat);
            player.startRiding(boat, true, true);
            return lamprey(minecraft, id).canAttack(player) ? "the lamprey shouldn't take hold of a player in a boat" : null;
        });
        expect(boatFailure == null, "Breach feeders: " + boatFailure);
        waitFor(context, server, 60, "The lamprey should let go of a player in a boat", minecraft -> !lamprey(minecraft, id).isLatched());
        server.runOnServer(minecraft ->
        {
            var player = GameTestKit.player(minecraft);
            player.stopRiding();
            player.teleportTo(player.getX(), 90, player.getZ());
            lamprey(minecraft, id).setTarget(null);
        });
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft ->
        {
            var player = GameTestKit.player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });

        // Full, it swims back to the throat and bursts there, feeding the breach
        double mass = server.computeOnServer(minecraft -> breach(minecraft, node).mass());
        server.runOnServer(minecraft -> lamprey(minecraft, id).fill());
        waitFor(context, server, 2400, "The full lamprey should burst in the throat", minecraft -> lamprey(minecraft, id) == null);
        double fed = server.computeOnServer(minecraft -> breach(minecraft, node).mass());
        expect(fed >= mass + InvasionBalance.GORGER_CAPACITY - 0.01, "The lamprey's burst should feed the breach, " + mass + " to " + fed);
    }

    /** Sent out from the raft, a gorger swims ashore; full, it swims home and bursts at the tear. */
    private static void raid(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        int id = server.computeOnServer(minecraft ->
        {
            var gorger = net.voxelindustry.voidheart.common.invasion.Gorgers.sendOut(minecraft.overworld(), breach(minecraft, node));
            return gorger == null ? -1 : gorger.getId();
        });
        expect(id >= 0, "A gorger should come out of the tear");
        expect(server.computeOnServer(minecraft -> gorger(minecraft, id).isRaider()), "A gorger of a breach off a coast should raid it");
        var core = server.computeOnServer(minecraft -> breach(minecraft, node).core());

        // Out on the water or the ice on its way, seen from beside it
        waitFor(context, server, 2400, "The gorger should set off across the water", minecraft -> gorger(minecraft, id) != null
                && gorger(minecraft, id).distanceToSqr(core.getX() + 0.5, gorger(minecraft, id).getY(), core.getZ() + 0.5) > 14 * 14);
        server.runOnServer(minecraft -> aimAt(minecraft, gorger(minecraft, id)));
        context.waitTicks(4);
        hideGui(context, true);
        context.takeScreenshot("breach-gorger-swimming");
        hideGui(context, false);

        var track = new java.util.ArrayList<String>();
        waitFor(context, server, 6000, () -> "The gorger should swim ashore: " + String.join(" ; ", track.subList(Math.max(0, track.size() - 12), track.size())), minecraft ->
        {
            var gorger = gorger(minecraft, id);
            if (gorger == null)
                return false;
            if (minecraft.overworld().getGameTime() % 400 == 0)
            {
                var landings = BreachCoasts.landings(minecraft.overworld(), breach(minecraft, node));
                var landing = CoastFinder.nearest(landings, gorger.getX(), gorger.getZ());
                track.add(String.format(java.util.Locale.ROOT, "%.0f %.0f %.0f water %s goal %s landing %d %d (%.0f)", gorger.getX(), gorger.getY(), gorger.getZ(),
                        gorger.isInWater(), gorger.getGoalSelector().getAvailableGoals().stream().filter(goal -> goal.isRunning())
                                .map(goal -> goal.getGoal().getClass().getSimpleName()).toList(), landing.x(), landing.z(),
                        Math.sqrt(gorger.distanceToSqr(landing.x() + 0.5, gorger.getY(), landing.z() + 0.5))));
            }
            var on = minecraft.overworld().getBlockState(gorger.getOnPos());
            return gorger.onGround() && !gorger.isInWater() && !FleshBlocks.isFlesh(on) && !on.isAir() && !on.is(net.minecraft.tags.BlockTags.ICE)
                    && gorger.distanceToSqr(core.getX(), gorger.getY(), core.getZ()) > 25 * 25;
        });
        server.runOnServer(minecraft -> aimAt(minecraft, gorger(minecraft, id)));
        context.waitTicks(4);
        hideGui(context, true);
        context.takeScreenshot("breach-gorger-ashore");
        hideGui(context, false);

        double mass = server.computeOnServer(minecraft -> breach(minecraft, node).mass());
        server.runOnServer(minecraft -> gorger(minecraft, id).fill());
        waitFor(context, server, 8000, "The full gorger should swim home and burst", minecraft -> gorger(minecraft, id) == null);
        double fed = server.computeOnServer(minecraft -> breach(minecraft, node).mass());
        expect(fed >= mass + InvasionBalance.GORGER_CAPACITY - 0.01, "The gorger's burst should feed the breach, " + mass + " to " + fed);
    }

    /** A still lamprey in open water off the raft, seen mouth on and from its flank, then full, its sac swollen. */
    private static void look(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        var spot = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var core = breach(minecraft, node).core();
            // Open water at least six deep, outside the breach's reach
            for (int out = 30; out <= 60; out += 3)
                for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL)
                {
                    var top = core.relative(side, out).below();
                    boolean open = true;
                    for (int down = 0; down < 7 && open; down++)
                        open = level.getBlockState(top.below(down)).is(Blocks.WATER);
                    if (open)
                        return top.below(4);
                }
            return null;
        });
        expect(spot != null, "Expected open water off the breach for a look at a lamprey");
        int id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var lamprey = InvasionContent.LAMPREY.create(level, EntitySpawnReason.COMMAND);
            lamprey.snapTo(spot.getX() + 0.5, spot.getY() + 0.2, spot.getZ() + 0.5, 90, 0);
            lamprey.setNoAi(true);
            level.addFreshEntity(lamprey);
            return lamprey.getId();
        });
        hideGui(context, true);
        for (var shot : new String[] { "mouth", "flank", "full" })
        {
            server.runOnServer(minecraft ->
            {
                var lamprey = lamprey(minecraft, id);
                if (shot.equals("full"))
                    lamprey.fill();
                var player = GameTestKit.player(minecraft);
                double fx = shot.equals("flank") ? lamprey.getX() - 2.6 : lamprey.getX() + 0.4, fz = shot.equals("flank") ? lamprey.getZ() + 0.3 : lamprey.getZ() + 2.4;
                double fy = lamprey.getY() - 1.2;
                var pose = GameTestKit.aimedPose(fx, fy, fz, lamprey.getX(), lamprey.getY() + 0.25, lamprey.getZ()).split(" ");
                player.teleportTo(minecraft.overworld(), fx, fy, fz, java.util.Set.of(), Float.parseFloat(pose[3]), Float.parseFloat(pose[4]), true);
            });
            context.waitTicks(10);
            context.takeScreenshot("breach-lamprey-" + shot);
        }
        hideGui(context, false);
    }

    private static Gorger gorger(MinecraftServer minecraft, int id)
    {
        return minecraft.overworld().getEntity(id) instanceof Gorger gorger ? gorger : null;
    }

    /** The player put a few blocks off a creature, looking at it. */
    private static void aimAt(MinecraftServer minecraft, net.minecraft.world.entity.Entity creature)
    {
        var player = GameTestKit.player(minecraft);
        double fx = creature.getX() + 3.5, fy = creature.getY() + 0.6, fz = creature.getZ() + 2.5;
        var pose = GameTestKit.aimedPose(fx, fy, fz, creature.getX(), creature.getY() + creature.getBbHeight() * 0.5, creature.getZ()).split(" ");
        player.teleportTo(minecraft.overworld(), fx, fy, fz, java.util.Set.of(), Float.parseFloat(pose[3]), Float.parseFloat(pose[4]), true);
    }
}
