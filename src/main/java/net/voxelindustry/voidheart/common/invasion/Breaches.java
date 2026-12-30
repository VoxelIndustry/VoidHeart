package net.voxelindustry.voidheart.common.invasion;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.energy.FoundationBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.invasion.keep.Keeps;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaintState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;

/**
 * Breaks breached nodes and keeps every breach going on the overworld: forms a broken node's breach once its ground loads, feeds one nothing near has
 * loaded as if its gorgers grazed unseen, and keeps its node spent.
 */
public final class Breaches
{
    private static final int    WINDOW_TICKS   = 20;
    private static final double WINDOW_MINUTES = WINDOW_TICKS / 1200D;

    private Breaches()
    {
    }

    public static void install()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD)
                tick(level);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            BreachShapes.clear();
            BreachCoasts.clear();
            BreachWarnings.clear();
        });
        ServerPlayerEvents.LEAVE.register(BreachWarnings::onLeave);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) ->
        {
            if (!(entity.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD)
                return;
            // Its own flesh, which a slumped tentacle may lay in a pool: burst there, it feeds nothing
            if (entity instanceof TentacleValve)
                return;
            if (inAcid(level, entity))
                feed(level, entity.blockPosition(), entity.getMaxHealth() * InvasionBalance.ACID_LIFE_MASS);
            else if (FleshBlocks.isFlesh(level.getBlockState(entity.getOnPos())) || entity.isInWater())
            {
                // What dies on an infestation's flesh is its breach's
                var infestation = InfestationState.get(level).covering(entity.getX(), entity.getZ());
                if (infestation != null)
                    Infestations.feedFrom(level, infestation, entity.getMaxHealth() * InvasionBalance.ACID_LIFE_MASS);
            }
        });
    }

    /**
     * Whether a node has broken, as flesh or as a keep, so its lines carry nothing.
     */
    public static boolean isBroken(ServerLevel level, long node)
    {
        var state = BreachState.get(level);
        if (!state.isEmpty() && state.isBroken(node))
            return true;
        var keeps = KeepState.get(level);
        return !keeps.isEmpty() && keeps.isBroken(node);
    }

    private static void tick(ServerLevel level)
    {
        BreachState.get(level).tickWithering(level, InvasionBalance.WITHER_COLUMNS_PER_TICK);
        long now = level.getGameTime();
        if (now % WINDOW_TICKS != 0)
            return;

        rollBreaks(level, now);
        Keeps.tick(level, WINDOW_MINUTES);
        // Every window, so a node that heals under the line between taint updates is forgotten and warns again
        BreachWarnings.warnOfBreakable(level);
        BreachWarnings.warnOfSkies(level);
        // Before the early return, so the clients hear of the last breach going
        BreachSkies.tick(level);

        var state = BreachState.get(level);
        if (state.isEmpty())
            return;
        var taint = LeyTaintState.get(level);
        for (var breach : state.all())
        {
            taint.set(breach.node(), FoundationBalance.MAX_TAINT);
            if (!breach.isFormed())
            {
                // Grazing unseen from the moment it broke, so it may stand grown the first time anyone comes near
                breach.addMass(InvasionBalance.UNLOADED_MASS_PER_MINUTE * WINDOW_MINUTES);
                state.changed();
                var column = new BlockPos(breach.x(), level.getSeaLevel(), breach.z());
                if (level.isPositionEntityTicking(column))
                    form(level, breach);
                continue;
            }

            var core = breach.core();
            if (!level.isPositionEntityTicking(core))
            {
                breach.addMass(InvasionBalance.UNLOADED_MASS_PER_MINUTE * WINDOW_MINUTES);
                state.changed();
                continue;
            }
            if (!level.getBlockState(core).is(InvasionContent.BREACH_CORE))
                placeCore(level, breach);
        }
    }

    private static void rollBreaks(ServerLevel level, long now)
    {
        var taint = LeyTaintState.get(level);
        var breaches = BreachState.get(level);
        if (!breaches.breaking())
            return;
        var random = level.getRandom();
        var breaking = new ArrayList<Long>();
        for (long node : taint.tainted())
        {
            float value = taint.taint(node);
            if (value < FoundationBalance.BREACHED_FROM || isBroken(level, node))
                continue;
            if (random.nextDouble() < BreachRoll.chance(value, WINDOW_MINUTES))
                breaking.add(node);
        }
        // Where players who have entered the Underway did enough of the tainting, the node may break as a keep instead
        for (long node : breaking)
        {
            if (Keeps.breaksAsKeep(level, node, random))
                Keeps.breakNode(level, node);
            else
                breakNode(level, node);
        }
    }

    /**
     * Breaks a node now. Its breach forms at once if its ground is loaded, or when it next is.
     *
     * @return the breach, or null if the node isn't on the lattice or is already broken
     */
    public static @Nullable Breach breakNode(ServerLevel level, long node)
    {
        var state = BreachState.get(level);
        if (state.isBroken(node) || KeepState.get(level).isBroken(node))
            return null;
        var found = LeyTopology.get(level).flatMap(topology -> topology.node(node));
        if (found.isEmpty())
            return null;

        var breach = Breach.broken(node, found.get().x(), found.get().z(), level.getGameTime(), level.getRandom().nextLong());
        // A scarred node breaks weaker: part of the last breach's mass at once, and a rib fewer at most
        var scar = state.scar(node);
        if (scar != null)
        {
            breach.addMass(BreachClosing.rebreakMass(scar.mass()));
            breach.siege().setMaxRibs(BreachClosing.rebreakRibs(scar.ribs()));
        }
        state.add(breach);
        LeyTaintState.get(level).set(node, FoundationBalance.MAX_TAINT);
        if (level.isPositionEntityTicking(new BlockPos(breach.x(), level.getSeaLevel(), breach.z())))
            form(level, breach);
        return breach;
    }

    /**
     * Opens the tear on the ground at the node.
     */
    static void form(ServerLevel level, Breach breach)
    {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, breach.x(), breach.z());
        // Heightmaps don't see the mod's own blocks, so it climbs past any standing there, as an Old Anchor on its node
        var spot = new BlockPos.MutableBlockPos(breach.x(), y, breach.z());
        while (spot.getY() < level.getMaxY() && !level.getBlockState(spot).isAir() && !level.getBlockState(spot).canBeReplaced())
            spot.move(0, 1, 0);
        y = spot.getY();
        breach.form(y);
        breach.fit(wetShare(level, breach.x(), breach.z()));
        BreachState.get(level).changed();
        placeCore(level, breach);
        // Over water it stands on a raft heart, tethered to the sea floor
        BreachTethers.layCore(level, breach.core());

        var core = breach.core();
        level.playSound(null, core, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 4, 0.4F);
        level.playSound(null, core, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 3, 0.5F);
        BreachWarnings.warnOfOpened(level, core);
    }

    /**
     * The share of the land within a breach's raid range that lies under water, read from the world as it was made, so it needs nothing loaded and a
     * breach's own raft never hides the water from it.
     */
    public static float wetShare(ServerLevel level, int x, int z)
    {
        var generator = level.getChunkSource().getGenerator();
        var randomState = level.getChunkSource().randomState();
        return BreachWaters.wetShare((cx, cz) -> generator.getBaseHeight(cx, cz, Heightmap.Types.WORLD_SURFACE_WG, level, randomState),
                (cx, cz) -> generator.getBaseHeight(cx, cz, Heightmap.Types.OCEAN_FLOOR_WG, level, randomState), x, z, InvasionBalance.RAID_RANGE,
                BreachWaters.SAMPLE_STEP);
    }

    /**
     * Whether the world was made with water over its floor at a column.
     */
    public static boolean wetAt(ServerLevel level, int x, int z)
    {
        var generator = level.getChunkSource().getGenerator();
        var randomState = level.getChunkSource().randomState();
        return BreachWaters.wet(generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, randomState),
                generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, randomState));
    }

    /**
     * Whether a block lies at or under the water's top where the world was made with water over its floor.
     */
    public static boolean underWater(ServerLevel level, BlockPos pos)
    {
        var generator = level.getChunkSource().getGenerator();
        var randomState = level.getChunkSource().randomState();
        int surface = generator.getBaseHeight(pos.getX(), pos.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
        int floor = generator.getBaseHeight(pos.getX(), pos.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, level, randomState);
        return BreachWaters.wet(surface, floor) && pos.getY() <= BreachWaters.waterTop(surface) && pos.getY() >= floor;
    }

    private static void placeCore(ServerLevel level, Breach breach)
    {
        var core = breach.core();
        FleshBlocks.replace(level, core, InvasionContent.BREACH_CORE.defaultBlockState());
        if (level.getBlockEntity(core) instanceof BreachCoreTile tile)
            tile.bind(level, breach);
    }

    /**
     * Closes a sutured breach: the tear is gone, its node is left scarred at its scar's taint, and its flesh and its nexuses' flesh die back from their
     * middles outward. Its creatures, bound to it, wither with it.
     *
     * @return whether a breach was there to close
     */
    public static boolean close(ServerLevel level, long node)
    {
        var state = BreachState.get(level);
        var breach = state.remove(node);
        if (breach == null)
            return false;
        var scar = state.scar(node);
        state.scar(scar == null ? new BreachScar(node, 1, breach.mass(), breach.ribs()) : scar.closedAgain(breach.mass(), breach.ribs()));
        LeyTaintState.get(level).set(node, InvasionBalance.SCAR_TAINT_FLOOR);

        if (breach.isFormed())
        {
            var core = breach.core();
            if (level.isLoaded(core) && level.getBlockState(core).is(InvasionContent.BREACH_CORE))
                level.setBlock(core, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            // Out past the farthest column its front took, as its lobes stretch past its reach, and past its pools once it has ribs to send tentacles from
            int radius = Math.max(farthest(BreachShapes.front(breach), breach.front(), BreachGrowth.reach(breach.ribs())),
                    breach.ribs() > 0 ? InvasionBalance.POOL_REACH : FleshBlocks.DEPTH) + InvasionBalance.WITHER_MARGIN;
            state.wither(new BreachWithering(breach.x(), breach.z(), radius, 0));
            level.playSound(null, core, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.HOSTILE, 3, 0.5F);
            level.playSound(null, core, SoundEvents.WARDEN_DEATH, SoundSource.HOSTILE, 3, 0.4F);
            BreachWarnings.tellNear(level, core, BreachWarnings.CLOSED_KEY);
        }
        var infestations = InfestationState.get(level);
        for (var infestation : java.util.List.copyOf(infestations.all()))
        {
            if (infestation.node() != node)
                continue;
            int radius = farthest(BreachShapes.nexusFront(infestation.nexus()), infestation.front(), InvasionBalance.NEXUS_RADIUS);
            state.wither(new BreachWithering(infestation.nexus().getX(), infestation.nexus().getZ(), radius + InvasionBalance.WITHER_MARGIN, 0));
            infestations.remove(infestation.nexus());
        }
        // The swarm over its flesh leaves with it, though the flesh takes its time
        BreachSkies.syncNow(level);
        return true;
    }

    /**
     * Scars a node whose keep was closed, by the flesh's rules: the node is left at its scar's taint, and a breach breaking there again is weaker. A keep
     * leaves no mass, and a breach after it grows a rib fewer than the most.
     */
    public static void scarKeep(ServerLevel level, long node)
    {
        var state = BreachState.get(level);
        var scar = state.scar(node);
        state.scar(scar == null ? new BreachScar(node, 1, 0, InvasionBalance.RIBS) : scar.closedAgain(0, scar.ribs()));
        LeyTaintState.get(level).set(node, InvasionBalance.SCAR_TAINT_FLOOR);
    }

    /**
     * How far from its middle the farthest column a front took lies, and at least so far.
     */
    private static int farthest(FleshFront front, int taken, int atLeast)
    {
        double farthest = atLeast;
        for (int index = 0; index < Math.min(taken, front.size()); index++)
            farthest = Math.max(farthest, Math.sqrt(front.dx(index) * front.dx(index) + front.dz(index) * front.dz(index)));
        return (int) Math.ceil(farthest);
    }

    /**
     * Whether a closed breach left its scar on a node.
     */
    public static boolean isScarred(ServerLevel level, long node)
    {
        return BreachState.get(level).scar(node) != null;
    }

    /**
     * Removes a breach for review: its core goes and its node heals clean, though the flesh it grew stays, and its record with the remains until its
     * invasion is deleted.
     */
    public static boolean reset(ServerLevel level, long node)
    {
        var state = BreachState.get(level);
        var breach = state.remove(node);
        if (breach == null)
            return false;
        if (breach.isFormed())
            state.leave(breach);
        if (breach.isFormed() && level.getBlockState(breach.core()).is(InvasionContent.BREACH_CORE))
            level.setBlock(breach.core(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        LeyTaintState.get(level).set(node, 0);
        return true;
    }

    public static @Nullable Breach nearest(ServerLevel level, double x, double z)
    {
        Breach best = null;
        double bestDistance = Double.MAX_VALUE;
        for (var breach : BreachState.get(level).all())
        {
            double distance = (breach.x() + 0.5 - x) * (breach.x() + 0.5 - x) + (breach.z() + 0.5 - z) * (breach.z() + 0.5 - z);
            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = breach;
            }
        }
        return best;
    }

    private static boolean inAcid(ServerLevel level, net.minecraft.world.entity.Entity entity)
    {
        var feet = entity.blockPosition();
        return level.getBlockState(feet).is(InvasionContent.BREACH_ACID) || level.getBlockState(feet.above()).is(InvasionContent.BREACH_ACID);
    }

    /**
     * Mass a pool of bile took in, carried to the breach whose reach it lies in, which twitches its tear.
     */
    public static void feed(ServerLevel level, BlockPos at, float mass)
    {
        if (mass <= 0)
            return;
        var breach = reaching(level, at.getX() + 0.5, at.getZ() + 0.5);
        if (breach == null)
            return;
        breach.addMass(mass);
        BreachState.get(level).changed();
        if (level.isLoaded(breach.core()) && level.getBlockEntity(breach.core()) instanceof BreachCoreTile core)
            core.fed(level);
    }

    /**
     * Whether a player stands on a breach's flesh within its reach, where corruption climbs as in the void.
     */
    public static boolean inFlesh(ServerLevel level, ServerPlayer player)
    {
        return FleshBlocks.isFlesh(level.getBlockState(player.getOnPos())) && reaches(level, player.getX(), player.getZ());
    }

    /**
     * The stage of the breach whose flesh a player stands on, within its own reach or an infestation it planted, or null off any.
     */
    public static @Nullable HarvestStage fleshUnder(ServerLevel level, ServerPlayer player)
    {
        if (BreachState.get(level).isEmpty())
            return null;
        var under = level.getBlockState(player.getOnPos());
        // Harvested ground is the harvest's own while its breach lives
        if (under.is(InvasionContent.HARVESTED_GROUND))
        {
            var harvesting = BreachHarvest.harvesting(level, player.getX(), player.getZ());
            return harvesting == null ? null : harvesting.stage();
        }
        if (!FleshBlocks.isFlesh(under))
            return null;
        var breach = reaching(level, player.getX(), player.getZ());
        if (breach != null)
            return breach.stage();
        var infestation = InfestationState.get(level).covering(player.getX(), player.getZ());
        var owner = infestation == null ? null : BreachState.get(level).breach(infestation.node());
        return owner == null ? null : owner.stage();
    }

    /**
     * The furthest stage of the gathering breaches whose overcast hangs over a spot, or null under none.
     */
    public static @Nullable HarvestStage overcastOver(ServerLevel level, double x, double z)
    {
        var state = BreachState.get(level);
        if (state.isEmpty() || level.dimension() != Level.OVERWORLD)
            return null;
        HarvestStage furthest = null;
        double radius = InvasionBalance.OVERCAST_RADIUS;
        for (var breach : state.all())
        {
            if (!breach.isFormed())
                continue;
            var stage = breach.stage();
            if (!stage.atLeast(HarvestStage.GATHERING) || (furthest != null && furthest.atLeast(stage)))
                continue;
            double dx = x - breach.x() - 0.5, dz = z - breach.z() - 0.5;
            if (dx * dx + dz * dz <= radius * radius)
                furthest = stage;
        }
        return furthest;
    }

    /**
     * Whether a spot lies within a standing breach's reach, where its veins creep.
     */
    public static boolean reaches(ServerLevel level, BlockPos pos)
    {
        return reaches(level, pos.getX() + 0.5, pos.getZ() + 0.5);
    }

    private static boolean reaches(ServerLevel level, double x, double z)
    {
        return reaching(level, x, z) != null;
    }

    /**
     * The nearest standing breach whose reach a spot lies in, or null if none reaches it.
     */
    private static @Nullable Breach reaching(ServerLevel level, double x, double z)
    {
        var state = BreachState.get(level);
        if (state.isEmpty() || level.dimension() != Level.OVERWORLD)
            return null;
        Breach best = null;
        double bestDistance = Double.MAX_VALUE;
        for (var breach : state.all())
        {
            int reach = BreachGrowth.reach(breach.ribs());
            if (!breach.isFormed() || reach <= 0)
                continue;
            double dx = x - breach.x() - 0.5, dz = z - breach.z() - 0.5, distance = dx * dx + dz * dz;
            if (distance <= (double) reach * reach && distance < bestDistance)
            {
                bestDistance = distance;
                best = breach;
            }
        }
        return best;
    }
}
