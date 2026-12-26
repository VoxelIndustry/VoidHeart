package net.voxelindustry.voidheart.common.energy.reactor;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.VoidWounds;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureBalance;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureTile;
import net.voxelindustry.voidheart.common.energy.grid.GridLayout;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.energy.pearl.PearlBalance;
import net.voxelindustry.voidheart.common.energy.pearl.PearlContent;
import net.voxelindustry.voidheart.common.energy.pearl.PearlSeeds;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorCycle.Event;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorCycle.Phase;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorCycle.Refusal;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorCycle.Situation;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorLayout.Part;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorLayout.Slit;
import net.voxelindustry.voidheart.common.ley.Ley;
import net.voxelindustry.voidheart.common.ley.LeyLattice;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The core of a Contravoid reactor. Lit with void energy, it cancels Contravoid from one intake against an essence from the other and offers the
 * energy through {@link VoidEnergy#offer}, burning what the network takes and never less than the minimum. Fed allicium instead of an essence, it
 * burns {@link ReactorBalance#FUSION_KINDLING} Contravoid as it lights, then burns the allicium alone.
 * <p>
 * Its mistakes and their countdown are in {@link ReactorCycle}. It only moves on while every chunk of its shell ticks, so an unloaded reactor, or one
 * whose shell is half loaded, freezes where it was. A failure opens a void wound where the core stood, taints the nearest ley node, loses the fuel and
 * leaves a {@link ReactorScar}: a dead zone its {@link ReactorPulse} goes out through at once, and the aftermath of what it burned.
 */
public class ContravoidReactorTile extends TileBase
{
    /**
     * Burn shown to clients, in steps: 0 is cold, the last is the fullest burn.
     */
    public static final int ACTIVITY_STEPS = 8;

    private static final int    CHECK_PERIOD     = 20;
    private static final int    TARGET_SCAN      = 40;
    private static final int    COUNTDOWN_SYNC   = 20;
    private static final double SMOOTHING        = 0.1;
    private static final int    MAX_ARC_TARGETS  = 6;
    private static final int    DRAWING_TICKS    = 10;

    /**
     * The client's sounds, installed by the client registrar so the server never loads them.
     */
    public static Consumer<ContravoidReactorTile> clientSounds = tile ->
    {
    };

    private final ReactorCycle cycle = new ReactorCycle();
    private Direction.Axis axis = Direction.Axis.X;
    private boolean complete;
    private boolean powered;
    private double  credit;
    /** Whoever first lit it: the taint and the wound its failure leaves are theirs. */
    private @Nullable UUID owner;
    /**
     * Pairs cancelled toward the next fractal seed.
     */
    private double  seedPairs;
    private @Nullable ReactorEssence burning;
    /**
     * Index into {@link ReactorLayout#intakes} of the intake holding Contravoid, or -1 before either has held any.
     */
    private int     contravoidSide = -1;
    private boolean checkRequested = true;

    // Server only
    private long   lastOutput;
    private double lastBurned;
    private double averageOutput;
    private double averageBurn;
    private long   wasted;
    private int    ticksSinceDraw = DRAWING_TICKS;
    private long   targetsScannedAt = -TARGET_SCAN;
    private int    syncedCountdownAt;

    // Synced to clients
    private List<BlockPos> targets = List.of();
    private int     shownActivity;
    private int     shownCharge;
    private boolean shownDrawing;

    // Client only
    private final ReactorAnimation animation = new ReactorAnimation();

    public ContravoidReactorTile(BlockPos pos, BlockState state)
    {
        super(ContravoidReactorContent.CONTRAVOID_REACTOR_TILE, pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ContravoidReactorTile tile)
    {
        if (level instanceof ServerLevel serverLevel)
            tile.serverTick(serverLevel);
        else
            tile.clientTick();
    }

    //
    // Server
    //

    private void serverTick(ServerLevel level)
    {
        if (!isShellTicking(level))
            return;

        var phase = cycle.phase();
        var active = phase != Phase.COLD && phase != Phase.FAILED;
        if (checkRequested || active || (level.getGameTime() + worldPosition.asLong()) % CHECK_PERIOD == 0)
        {
            checkRequested = false;
            checkShell(level);
            powered = isPowered(level);
        }

        var fuel = fuel(level);
        var situation = situation(fuel);
        long drawn = 0;
        if (phase == Phase.IGNITING && complete && !powered)
        {
            var wanted = Math.min(ReactorBalance.IGNITION_DRAW, cycle.ignitionWanted());
            if (wanted > 0)
                drawn = VoidEnergy.draw(level, worldPosition, wanted);
        }
        ticksSinceDraw = drawn > 0 ? 0 : Math.min(DRAWING_TICKS, ticksSinceDraw + 1);

        var event = cycle.tick(situation, drawn);
        if (drawn > 0)
            setChanged();
        if (event == Event.FAILED)
        {
            fail(level, fuel);
            return;
        }
        // A fusion burns its kindling as it lights, the only Contravoid it takes
        if (event == Event.LIT && situation.fusion() && fuel.contravoid() != null)
            fuel.contravoid().burnContravoid(ReactorBalance.FUSION_KINDLING);
        if (event == Event.LIT && situation.fusion())
        {
            Milestone.ALLICIUM_FUSION.reach(level.getServer(), owner);
            Milestone.ALLICIUM_FUSION.reachNear(level, Vec3.atCenterOf(worldPosition), 16);
        }
        onEvent(level, event);

        if (cycle.burns())
            burn(level, fuel);
        else
        {
            lastOutput = 0;
            lastBurned = 0;
        }
        averageOutput += (lastOutput - averageOutput) * SMOOTHING;
        averageBurn += (lastBurned - averageBurn) * SMOOTHING;

        updateShown(level);
    }

    private void onEvent(ServerLevel level, Event event)
    {
        switch (event)
        {
            case NONE ->
            {
                return;
            }
            case LIT -> level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.2F, 0.7F);
            case SHUT_DOWN ->
            {
                // A falling tone, calm and unlike failing
                level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.2F, 0.6F);
                credit = 0;
            }
            case RECOVERED -> level.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.8F, 0.7F);
            default ->
            {
            }
        }
        syncedCountdownAt = cycle.countdown();
        setChanged();
        sync();
    }

    private Situation situation(Fuel fuel)
    {
        return new Situation(complete, powered, fuel.contravoid() == null ? 0 : fuel.contravoid().amount(),
                fuel.essence() == null ? 0 : fuel.essence().fuel(), credit, fuel.essence() != null && fuel.essence().holdsAllicium());
    }

    private void burn(ServerLevel level, Fuel fuel)
    {
        var essence = fuel.essence() != null ? fuel.essence().burnable() : burning;
        if (essence == null)
            essence = ReactorEssence.FIERY;

        var step = ReactorBurn.step(essence, fuel.contravoid() == null ? 0 : fuel.contravoid().amount(), fuel.essence() == null ? 0 : fuel.essence().fuel(),
                credit, amount -> VoidEnergy.offer(level, worldPosition, amount));
        if (step.pairs() > 0)
        {
            if (essence.consumesContravoid() && fuel.contravoid() != null)
                fuel.contravoid().burn(step.pairs());
            if (fuel.essence() != null)
                fuel.essence().burn(step.pairs());
        }
        if (step.pairs() > 0 || step.credit() != credit || essence != burning)
            setChanged();
        if (essence != burning)
            sync();
        burning = essence;
        credit = step.credit();
        lastOutput = step.energy();
        lastBurned = step.burned();
        wasted = Math.max(0, Math.round(step.burned() * essence.pairEnergy()) - step.energy());

        var seeds = PearlSeeds.add(seedPairs, step.burned());
        seedPairs = seeds.progress();
        for (int i = 0; i < seeds.seeds(); i++)
            throwSeed(level);
    }

    /**
     * Brings the count to a few ticks of burning short of the next seed, for review.
     */
    public void primeSeed()
    {
        seedPairs = Math.max(0, PearlBalance.SEED_PAIRS - ReactorBalance.MIN_PAIRS * 5);
        setChanged();
    }

    /**
     * A fractal seed thrown off the burn, out through the top of the shell: into a container standing on it, or onto it.
     */
    private void throwSeed(ServerLevel level)
    {
        var top = worldPosition.above(2);
        var seed = new ItemStack(PearlContent.FRACTAL_RUBRUM_SEED);
        var storage = ItemStorage.SIDED.find(level, top, Direction.DOWN);
        if (storage != null && storage.supportsInsertion())
        {
            try (var transaction = Transaction.openOuter())
            {
                var inserted = storage.insert(ItemVariant.of(seed), 1, transaction);
                transaction.commit();
                if (inserted > 0)
                    seed = ItemStack.EMPTY;
            }
        }
        if (!seed.isEmpty())
            Block.popResource(level, top, seed);
        level.playSound(null, top, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1F, 0.6F);
    }

    /**
     * Fails it at once, for review, its scar sized by what its intakes hold, or by the fills and fuel given.
     */
    public ReactorScar failNow(ServerLevel level, @Nullable Float contravoidFill, @Nullable Float essenceFill, @Nullable ReactorEssence aftermath)
    {
        var fuel = fuel(level);
        var scar = scarOf(level, fuel);
        scar = new ReactorScar(scar.id(), scar.x(), scar.y(), scar.z(), scar.start(),
                contravoidFill != null ? ReactorScar.deadRadius(contravoidFill) : scar.radius(),
                contravoidFill != null ? contravoidFill : scar.contravoidFill(),
                essenceFill != null ? essenceFill : scar.essenceFill(),
                aftermath != null ? aftermath : scar.aftermath(), false);
        fail(level, fuel, scar);
        return scar;
    }

    /**
     * The scar its failure leaves now, read from its intakes before they lose their fuel.
     */
    private ReactorScar scarOf(ServerLevel level, Fuel fuel)
    {
        var contravoidFill = fuel.contravoid() == null ? 0F : (float) fuel.contravoid().amount() / ReactorBalance.INTAKE_TANK;
        float essenceFill = 0;
        var aftermath = burning;
        if (fuel.essence() != null)
        {
            var held = fuel.essence().burnable();
            if (held != null)
                aftermath = held;
            essenceFill = held == ReactorEssence.ALLICIUM
                          ? (float) fuel.essence().fuel() / ((long) ReactorBalance.INTAKE_SHARDS * ReactorBalance.SHARD_PAIRS)
                          : (float) fuel.essence().amount() / ReactorBalance.INTAKE_TANK;
        }
        var pos = worldPosition;
        return ReactorScar.left(ReactorScars.get(level).nextId(), pos.getX(), pos.getY(), pos.getZ(), level.getGameTime(),
                contravoidFill, essenceFill, aftermath);
    }

    private void fail(ServerLevel level, Fuel fuel)
    {
        fail(level, fuel, scarOf(level, fuel));
    }

    private void fail(ServerLevel level, Fuel fuel, ReactorScar scar)
    {
        var pos = worldPosition;
        // In a pocket, the dead zone covers the whole pocket
        var pocket = ReactorWays.pocketAt(level, pos);
        if (pocket != null)
            scar = ReactorWays.coverPocket(scar, pocket);
        VoidHeart.LOGGER.info("A Contravoid reactor failed at " + pos.toShortString() + " in " + level.dimension().identifier()
                              + ", leaving a dead zone of " + Math.round(scar.radius()) + " blocks and " + scar.aftermath() + "'s aftermath");
        ReactorScars.get(level).add(level, scar);

        if (fuel.contravoid() != null)
            fuel.contravoid().loseFuel();
        if (fuel.essence() != null)
            fuel.essence().loseFuel();
        for (var offset : ReactorLayout.intakes(axis))
        {
            if (level.getBlockEntity(pos.offset(offset)) instanceof ReactorIntakeTile intake)
                intake.loseFuel();
        }

        // No blast: a deep thump, and the core gone into the wound where it stood
        level.playSound(null, pos, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 4F, 0.5F);
        level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 2F, 0.5F);
        setSlits(level, false);

        // The wound takes the core's place inside the shell, which stays standing. Should no wound open, the core still goes.
        VoidWounds.open(level, pos, VoidFissureBalance.WOUND_SIZE);
        if (owner != null && level.getBlockEntity(pos) instanceof VoidFissureTile wound)
            wound.claim(owner);
        if (level.getBlockState(pos).is(ContravoidReactorContent.CONTRAVOID_REACTOR_CORE))
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        LeyLattice.get(level).flatMap(lattice -> lattice.nearestNode(pos.getX(), pos.getZ()))
                .ifPresent(node -> Ley.addTaint(level, node.id(), ReactorBalance.FAILURE_TAINT, owner));

        // The pulse goes out through the dead zone once the core is gone, so it never strikes the reactor itself
        var struck = ReactorPulse.strike(level, scar);
        VoidHeart.LOGGER.info("The pulse shut down " + struck.shutDown().size() + " blocks, fouled " + struck.fouled().size() + " bundles and stalled "
                              + struck.stalled().size() + " players");

        // The blast goes out through every open way in its reach, once: an exit scar never sends it on
        for (var exit : ReactorWays.from(level, scar, pocket))
        {
            var exitScars = ReactorScars.get(exit.level());
            var exitScar = scar.exitAt(exitScars.nextId(), exit.pos().getX(), exit.pos().getY(), exit.pos().getZ());
            exitScars.add(exit.level(), exitScar);
            var exitStruck = ReactorPulse.strike(exit.level(), exitScar, true);
            // Red arcs tear out of the opening on both sides, and a door slams
            ReactorPulsePayload.sendWay(level, ReactorWays.rim(level, exit.from()));
            ReactorPulsePayload.sendWay(exit.level(), ReactorWays.rim(exit.level(), exit.pos()));
            if (exit.door())
            {
                level.playSound(null, exit.from(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1F, 0.6F);
                exit.level().playSound(null, exit.pos(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1F, 0.6F);
            }
            VoidHeart.LOGGER.info("The blast came out through a " + exit.through() + " at " + exit.pos().toShortString() + " in "
                                  + exit.level().dimension().identifier() + ", shutting down " + exitStruck.shutDown().size() + " blocks");
        }
    }

    /**
     * Every chunk the shell touches must tick, or nothing moves on: unloading never makes a reactor fail.
     */
    private boolean isShellTicking(ServerLevel level)
    {
        for (var dx = -1; dx <= 1; dx += 2)
        {
            for (var dz = -1; dz <= 1; dz += 2)
            {
                var corner = worldPosition.offset(dx, 0, dz);
                if (!level.shouldTickBlocksAt(corner))
                    return false;
            }
        }
        return true;
    }

    private boolean isPowered(ServerLevel level)
    {
        if (level.hasNeighborSignal(worldPosition))
            return true;
        for (var expected : ReactorLayout.shell(axis))
        {
            if (level.hasNeighborSignal(worldPosition.offset(expected.offset())))
                return true;
        }
        return false;
    }

    //
    // Structure
    //

    public void requestCheck()
    {
        checkRequested = true;
    }

    public static @Nullable Part partAt(Level level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (state.is(ContravoidReactorContent.REACTOR_CONTAINMENT))
            return Part.CONTAINMENT;
        if (state.is(ContravoidReactorContent.REACTOR_INTAKE))
            return Part.INTAKE;
        return null;
    }

    /**
     * The axis its intakes stand along: locked while it runs, else read from the world.
     */
    public Direction.Axis axisIn(Level level)
    {
        if (cycle.phase() != Phase.COLD || level == null)
            return axis;
        return ReactorLayout.inferAxis(offset -> partAt(level, worldPosition.offset(offset)) == Part.INTAKE);
    }

    public List<ReactorLayout.Expected> missing(Level level)
    {
        var shellAxis = axisIn(level);
        return ReactorLayout.missing(shellAxis, offset -> partAt(level, worldPosition.offset(offset)));
    }

    private void checkShell(ServerLevel level)
    {
        var newAxis = axisIn(level);
        var nowComplete = missing(level).isEmpty();
        if (newAxis != axis || nowComplete != complete)
        {
            axis = newAxis;
            complete = nowComplete;
            setChanged();
            sync();
        }
        setSlits(level, complete || cycle.phase() != Phase.COLD);
    }

    /**
     * The slits open on the four face centers once the reactor stands whole, and stay open while it runs. Only blocks whose state changes are touched.
     */
    private void setSlits(Level level, boolean open)
    {
        for (var offset : faceCenters())
        {
            var pos = worldPosition.offset(offset);
            var state = level.getBlockState(pos);
            if (!state.is(ContravoidReactorContent.REACTOR_CONTAINMENT))
                continue;
            var slit = open ? ReactorLayout.slitAt(axis, offset) : Slit.NONE;
            if (state.getValue(ReactorContainmentBlock.SLIT) != slit)
                level.setBlock(pos, state.setValue(ReactorContainmentBlock.SLIT, slit), Block.UPDATE_CLIENTS);
        }
    }

    private static List<BlockPos> faceCenters()
    {
        var out = new ArrayList<BlockPos>(6);
        for (var direction : Direction.values())
            out.add(BlockPos.ZERO.relative(direction));
        return out;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level != null && !level.isClientSide())
            setSlits(level, false);
        super.preRemoveSideEffects(pos, state);
    }

    /**
     * The core a shell block belongs to: the nearest within the 3x3x3 cube around it.
     */
    public static @Nullable ContravoidReactorTile coreAround(Level level, BlockPos shellPos)
    {
        ContravoidReactorTile best = null;
        var bestDistance = Integer.MAX_VALUE;
        for (var dx = -1; dx <= 1; dx++)
        {
            for (var dy = -1; dy <= 1; dy++)
            {
                for (var dz = -1; dz <= 1; dz++)
                {
                    var distance = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                    if (distance == 0 || distance >= bestDistance)
                        continue;
                    if (level.getBlockEntity(shellPos.offset(dx, dy, dz)) instanceof ContravoidReactorTile core)
                    {
                        best = core;
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }

    //
    // Fuel
    //

    record Fuel(@Nullable ReactorIntakeTile contravoid, @Nullable ReactorIntakeTile essence)
    {
    }

    private Fuel fuel(Level level)
    {
        ReactorIntakeTile contravoid = null;
        ReactorIntakeTile essence = null;
        var intakes = ReactorLayout.intakes(axis);
        for (var side = 0; side < intakes.size(); side++)
        {
            if (!(level.getBlockEntity(worldPosition.offset(intakes.get(side))) instanceof ReactorIntakeTile intake))
                continue;
            if (intake.holdsContravoid() && contravoid == null)
            {
                contravoid = intake;
                if (contravoidSide != side)
                {
                    contravoidSide = side;
                    setChanged();
                    sync();
                }
            }
            else if (intake.holdsEssence() && essence == null)
                essence = intake;
        }
        return new Fuel(contravoid, essence);
    }

    //
    // Use
    //

    /**
     * A use on any of its blocks: lights a cold reactor, or says what holds it back or what it is doing.
     */
    public void use(Player player)
    {
        if (!(level instanceof ServerLevel serverLevel))
            return;
        checkShell(serverLevel);
        powered = isPowered(serverLevel);

        if (cycle.phase() != Phase.COLD)
        {
            player.sendOverlayMessage(statusLine());
            return;
        }

        var situation = situation(fuel(serverLevel));
        // Only one who has studied it can light a fusion; once lit, it burns for anyone
        if (situation.fusion() && !net.voxelindustry.voidheart.common.content.research.Knowledge.hasCompleted(serverLevel.getServer(), player.getUUID(),
                net.voxelindustry.voidheart.common.content.allicium.AlliciumContent.RESEARCH))
        {
            player.sendOverlayMessage(Component.translatable("voidheart.reactor.refused.unknown_fusion"));
            return;
        }
        var refusal = cycle.light(situation);
        if (refusal == ReactorCycle.Refusal.NONE && owner == null)
        {
            owner = player.getUUID();
            setChanged();
        }
        player.sendOverlayMessage(switch (refusal)
        {
            case NONE -> Component.translatable("voidheart.reactor.igniting");
            case INCOMPLETE -> Component.translatable("voidheart.reactor.refused.incomplete", missing(serverLevel).size());
            case POWERED -> Component.translatable("voidheart.reactor.refused.powered");
            case NO_FUEL -> Component.translatable("voidheart.reactor.refused.fuel");
            case NO_KINDLING -> Component.translatable("voidheart.reactor.refused.kindling", ReactorBalance.FUSION_KINDLING);
            case RUNNING -> statusLine();
        });
        if (refusal == Refusal.NONE)
        {
            serverLevel.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1F, 0.5F);
            setChanged();
            sync();
        }
    }

    /**
     * What a failure burning this would leave, named for the countdown and Jade: a dead zone, and the essence's aftermath when there is one.
     */
    public static Component aftermathName(@Nullable ReactorEssence essence)
    {
        return Component.translatable("voidheart.reactor.aftermath." + (essence == null ? "none" : essence.name().toLowerCase(java.util.Locale.ROOT)));
    }

    public Component statusLine()
    {
        return switch (cycle.phase())
        {
            case COLD -> Component.translatable(complete ? "voidheart.reactor.cold" : "voidheart.reactor.incomplete");
            case IGNITING -> Component.translatable("voidheart.reactor.igniting.progress", Math.round(cycle.charge() * 100F / ReactorBalance.IGNITION));
            case LIT -> Component.translatable("voidheart.reactor.lit", Math.round(averageOutput));
            case FAILING -> Component.translatable("voidheart.reactor.failing", Math.max(1, (cycle.countdown() + 19) / 20), aftermathName(burning));
            case COLLAPSING, FAILED -> Component.translatable("voidheart.reactor.collapsing");
        };
    }

    //
    // Looks
    //

    private void updateShown(ServerLevel level)
    {
        var phase = cycle.phase();
        var running = phase.isRunning();
        var newActivity = running ? Math.clamp(Math.round(averageBurn / ReactorBalance.MAX_PAIRS * ACTIVITY_STEPS), 1, ACTIVITY_STEPS) : 0;
        var newCharge = phase == Phase.IGNITING ? (int) (cycle.charge() * 100 / ReactorBalance.IGNITION) : 0;
        var newDrawing = phase == Phase.IGNITING && ticksSinceDraw < DRAWING_TICKS;

        var newTargets = targets;
        if (!running && phase != Phase.IGNITING)
            newTargets = List.of();
        else if (level.getGameTime() - targetsScannedAt >= TARGET_SCAN || targets.isEmpty() && level.getGameTime() - targetsScannedAt >= 5)
        {
            targetsScannedAt = level.getGameTime();
            newTargets = findTargets(level, worldPosition);
        }

        var countdownDrift = phase == Phase.FAILING && Math.abs(syncedCountdownAt - cycle.countdown()) >= COUNTDOWN_SYNC;
        if (newActivity == shownActivity && newCharge == shownCharge && newDrawing == shownDrawing && Objects.equals(newTargets, targets) && !countdownDrift)
            return;
        shownActivity = newActivity;
        shownCharge = newCharge;
        shownDrawing = newDrawing;
        targets = newTargets;
        syncedCountdownAt = cycle.countdown();
        setChanged();
        sync();
    }

    /**
     * Where its arcs land: each creative well whose field covers it, and the bundle of each pylon whose field covers it, nearest first.
     */
    static List<BlockPos> findTargets(ServerLevel level, BlockPos pos)
    {
        var center = Vec3.atCenterOf(pos);
        var out = new ArrayList<>(VoidGrid.creativeWellsCovering(level, pos));
        VoidGrid.pylonsCovering(level, pos).stream().map(GridLayout.Pylon::bundle).forEach(out::add);
        out.sort(Comparator.comparingDouble(target -> target.distToCenterSqr(center)));
        return out.size() > MAX_ARC_TARGETS ? List.copyOf(out.subList(0, MAX_ARC_TARGETS)) : List.copyOf(out);
    }

    private void clientTick()
    {
        if (animation.tick(cycle.phase(), cycle.causes(), cycle.countdown(), shownActivity / (float) ACTIVITY_STEPS, shownCharge / 100F, shownDrawing, targets,
                worldPosition.asLong()))
            level.playLocalSound(worldPosition, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.8F, 0.5F, false);
        clientSounds.accept(this);
    }

    //
    // Accessors
    //

    public ReactorCycle cycle()
    {
        return cycle;
    }

    public Phase phase()
    {
        return cycle.phase();
    }

    public Direction.Axis axis()
    {
        return axis;
    }

    public boolean isComplete()
    {
        return complete;
    }

    public boolean isPowered()
    {
        return powered;
    }

    public @Nullable ReactorEssence burning()
    {
        return burning;
    }

    public int contravoidSide()
    {
        return contravoidSide;
    }

    public long lastOutput()
    {
        return lastOutput;
    }

    public double averageOutput()
    {
        return averageOutput;
    }

    public double averageBurn()
    {
        return averageBurn;
    }

    public long wasted()
    {
        return wasted;
    }

    public double credit()
    {
        return credit;
    }

    public List<BlockPos> targets()
    {
        return targets;
    }

    public int shownActivity()
    {
        return shownActivity;
    }

    public ReactorAnimation animation()
    {
        return animation;
    }

    /**
     * Its two intakes, in {@link ReactorLayout#intakes} order, either missing.
     */
    public List<@Nullable ReactorIntakeTile> intakes()
    {
        var out = new ArrayList<@Nullable ReactorIntakeTile>(2);
        for (var offset : ReactorLayout.intakes(axisIn(level)))
            out.add(level != null && level.getBlockEntity(worldPosition.offset(offset)) instanceof ReactorIntakeTile intake ? intake : null);
        return out;
    }

    //
    // Saving
    //

    private static final Codec<Phase>          PHASE_CODEC   = Codec.STRING.xmap(name -> parse(Phase.class, name, Phase.COLD), Phase::name);
    private static final Codec<ReactorEssence> ESSENCE_CODEC = Codec.STRING.xmap(name -> parse(ReactorEssence.class, name, ReactorEssence.FIERY),
            ReactorEssence::name);

    private static <E extends Enum<E>> E parse(Class<E> type, String name, E fallback)
    {
        try
        {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException unknown)
        {
            return fallback;
        }
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        cycle.restore(tag.read("phase", PHASE_CODEC).orElse(Phase.COLD), tag.getLongOr("charge", 0L), tag.getIntOr("countdown", 0),
                tag.getIntOr("causes", 0), tag.getIntOr("collapse", 0));
        axis = tag.getStringOr("axis", "x").equals("z") ? Direction.Axis.Z : Direction.Axis.X;
        complete = tag.getBooleanOr("complete", false);
        credit = Math.clamp(tag.getDoubleOr("credit", 0), 0, 0.999999);
        seedPairs = PearlSeeds.add(tag.getDoubleOr("seedPairs", 0), 0).progress();
        burning = tag.read("burning", ESSENCE_CODEC).orElse(null);
        contravoidSide = Math.clamp(tag.getIntOr("contravoidSide", -1), -1, 1);
        targets = List.copyOf(tag.read("targets", BlockPos.CODEC.listOf()).orElse(List.of()));
        shownActivity = Math.clamp(tag.getIntOr("activity", 0), 0, ACTIVITY_STEPS);
        shownCharge = Math.clamp(tag.getIntOr("chargeShown", 0), 0, 100);
        shownDrawing = tag.getBooleanOr("drawing", false);
        owner = tag.read("owner", UUIDUtil.CODEC).orElse(null);
        syncedCountdownAt = cycle.countdown();
        checkRequested = true;
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        tag.store("phase", PHASE_CODEC, cycle.phase());
        tag.putLong("charge", cycle.charge());
        tag.putInt("countdown", cycle.countdown());
        tag.putInt("causes", cycle.causes());
        tag.putInt("collapse", cycle.collapse());
        tag.putString("axis", axis == Direction.Axis.Z ? "z" : "x");
        tag.putBoolean("complete", complete);
        tag.putDouble("credit", credit);
        tag.putDouble("seedPairs", seedPairs);
        if (burning != null)
            tag.store("burning", ESSENCE_CODEC, burning);
        tag.putInt("contravoidSide", contravoidSide);
        tag.store("targets", BlockPos.CODEC.listOf(), targets);
        tag.putInt("activity", shownActivity);
        tag.putInt("chargeShown", shownCharge);
        tag.putBoolean("drawing", shownDrawing);
        tag.storeNullable("owner", UUIDUtil.CODEC, owner);
    }

    /**
     * Puts allicium shards straight into whichever intake takes them, for the review command and tests.
     *
     * @return what went in
     */
    public int fillAllicium(int shards)
    {
        var stack = new ItemStack(net.voxelindustry.voidheart.common.content.allicium.AlliciumContent.ALLICIUM_SHARD, Math.min(shards, ReactorBalance.INTAKE_SHARDS));
        var before = stack.getCount();
        for (var intake : intakes())
        {
            if (intake != null && !stack.isEmpty())
                intake.insertShards(stack);
        }
        return before - stack.getCount();
    }

    /**
     * Fills an intake straight away, for the review command and tests. Contravoid goes to the intake holding it or an empty one, an essence likewise.
     *
     * @return how many went in
     */
    public int fill(net.voxelindustry.voidheart.common.content.essence.EssenceType type, int amount)
    {
        var filled = 0;
        for (var intake : intakes())
        {
            if (intake != null && filled < amount)
                filled += intake.receive(type, amount - filled);
        }
        return filled;
    }
}
