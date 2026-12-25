package net.voxelindustry.voidheart.common.content.rune.face;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.essence.EssenceReceivers;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.OfferingHarvest;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.rune.FormDelivery;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneCasting;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RunePayment;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexFiring;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexRules;
import net.voxelindustry.voidheart.common.content.rune.complex.EdgeTracks;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.LinePath;
import net.voxelindustry.voidheart.common.content.rune.complex.NodeSquare;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.energy.LeyPower;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.ley.flow.LatticeLeyFlow;
import net.voxelindustry.voidheart.common.ley.flow.LeyFlowMath;
import net.voxelindustry.voidheart.mixin.ExperienceOrbAccessor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * The game side of runes graved on block faces, alone or joined into complexes. Every few ticks each rune in a loaded chunk looks at what stands before it:
 * Tread answers what steps on a floor rune, Approach the nearest creature near it, Gaze a player who holds their look on it, Signal a rising redstone
 * signal on its block, Tide a steady beat that follows the moon's tide on a ley line, Rest an item come to rest on it, Change a change to its block or the one
 * in front. Harm answers a creature hurt near it, from the damage event. A harming rune answers whoever isn't on its owner's side, an Offering answers those
 * who are, and a rune acting on blocks or items answers its owner's side as well. Each answer is paid from the complex's charge and followed by a rest; a
 * complex any of whose runes lost its face is erased.
 * <p>
 * When a rune of a complex acts, a message runs along each of its edges, and when it arrives the rune it reaches hears what the first one touched: an Answer
 * rune acts at once, aimed at it, and a Concord rune once every rune upstream of it has acted within a short window. A rune no edge leaves gives a redstone
 * pulse from its face as it acts. Looking about and acting draw on a budget every complex in every level shares each tick, taken in turns.
 * <p>
 * Charge comes from relays at any rune's open block, slowly from ley under each rune, from void energy for Void, and from experience orbs drunk in front of
 * an Offering rune.
 */
public final class FaceRunes
{
    private static final Map<ResourceKey<Level>, Map<Long, Watch>>    WATCHES  = new HashMap<>();
    private static final Map<ResourceKey<Level>, List<Message>>       MESSAGES = new HashMap<>();
    private static final Map<ResourceKey<Level>, Integer>             CURSORS  = new HashMap<>();
    /** Each complex's edge tracks, which time its messages as the clients draw them. */
    private static final Map<LaidComplex, List<@Nullable List<LinePath.Point>>> TRACKS = new HashMap<>();

    /** Set while a rune acts, so its own harm never answers a Harm rune. */
    private static boolean acting;
    /** What is left of this tick's work for every complex. */
    private static int     budget = RuneBalance.COMPLEX_TICK_BUDGET;

    private FaceRunes()
    {
    }

    static final class Watch
    {
        long readyAt = Long.MIN_VALUE;
        /** Whether the signal was read once, so one already on when the rune is first watched isn't taken for a rising one. */
        boolean primed;
        boolean signalled;
        /** Whether the signal rose since the rune last answered it. */
        boolean rose;
        final Map<UUID, Integer> gazes = new HashMap<>();
        /** Whether the rune could pay when last scanned, unknown until its first scan so a rune found charged on load doesn't wake aloud. */
        @Nullable Boolean awake;
        /** When a Tide rune beats next. */
        long nextBeat = Long.MIN_VALUE;
        /** The items a Rest rune already answered, while they still lie on it. */
        final Set<UUID> rested = new HashSet<>();
        /** What a Change rune last saw of its blocks and those in front, or null before it first looked. */
        @Nullable List<BlockState> seen;
        /** When each rune upstream of a Concord rune last acted. */
        final Map<Integer, Long> heard = new HashMap<>();
        /** The glebe lineage a Tilth rune watches, found in front of it, and the number of the last tillage of it the rune answered. */
        int  lineage     = net.voxelindustry.voidheart.common.content.glebe.Glebe.NONE;
        long tilledUpTo  = Long.MIN_VALUE;
        /** Whether its last try found nothing to act on, and what it was aimed at then, for {@link RuneWaits} to say why. */
        boolean failed;
        @Nullable Touched failedAt;

        void failed(@Nullable Touched aimedAt)
        {
            failed = true;
            failedAt = aimedAt;
        }
    }

    /** A message running along a complex's line, due at the rune it reaches. */
    private record Message(int complex, int line, int to, long due, Touched touched)
    {
    }

    /**
     * Where a rune lies: its middle on the face, the point half a block out from it, the room just in front of its faces, the blocks there, and the kind it
     * is keyed to.
     */
    record Place(BlockPos block, Direction facing, Vec3 middle, Vec3 out, AABB front, List<BlockPos> fronts, @Nullable Identifier key)
    {
        static Place of(LaidComplex.Node node)
        {
            var square = NodeSquare.of(node);
            int span = node.span();
            var middle = square.corner().add(square.across().add(square.down()).scale(span / 2.0));
            var facing = square.normal();
            var normal = unit(facing);
            AABB front = null;
            var fronts = new ArrayList<BlockPos>();
            for (var face : node.faces())
            {
                var ahead = face.block().relative(face.facing());
                fronts.add(ahead);
                var room = new AABB(ahead);
                front = front == null ? room : front.minmax(room);
            }
            return new Place(node.faces().getFirst().block(), facing, middle, middle.add(normal.scale(0.5)), front, List.copyOf(fronts), node.key());
        }

        Vec3 normal()
        {
            return unit(facing);
        }

        Carrying.Place carrying()
        {
            return new Carrying.Place(block, facing, key);
        }

        private static Vec3 unit(Direction direction)
        {
            return new Vec3(direction.getStepX(), direction.getStepY(), direction.getStepZ());
        }
    }

    public static void register()
    {
        ServerTickEvents.START_SERVER_TICK.register(server -> budget = RuneBalance.COMPLEX_TICK_BUDGET);
        ServerTickEvents.END_LEVEL_TICK.register(FaceRunes::tick);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(FaceRunes::onDamage);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ComplexInscribing.forget(handler.getPlayer().getUUID()));
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) ->
        {
            if (level instanceof ServerLevel server)
                LaidComplexes.get(server).eraseOn(server, pos);
        });
        EssenceReceivers.install(new EssenceReceivers.Unblocked()
        {
            @Override
            public @Nullable IEssenceReceiver at(ServerLevel level, BlockPos pos)
            {
                var laid = LaidComplexes.get(level);
                var runes = new ArrayList<Fed>();
                for (var complex : laid.inFront(pos))
                {
                    var power = laid.power(complex.id());
                    if (power != null)
                        runes.add(new Fed(complex, power));
                }
                return runes.isEmpty() ? null : new Receiver(level, laid, List.copyOf(runes));
            }

            @Override
            public List<BlockPos> within(ServerLevel level, BlockPos origin, int range)
            {
                return LaidComplexes.get(level).frontsWithin(origin, range);
            }
        });
    }

    public static void clear()
    {
        WATCHES.clear();
        MESSAGES.clear();
        CURSORS.clear();
        TRACKS.clear();
        budget = RuneBalance.COMPLEX_TICK_BUDGET;
        ComplexInscribing.clear();
        RuneOutputs.clear();
    }

    static Watch watch(ServerLevel level, int complex, int node)
    {
        return WATCHES.computeIfAbsent(level.dimension(), key -> new HashMap<>()).computeIfAbsent(key(complex, node), key -> new Watch());
    }

    private static long key(int complex, int node)
    {
        return (long) complex << 8 | node;
    }

    /** How many of a complex's runes hold this element, which is how much of it the complex holds. */
    private static int runesOf(LaidComplex complex, Glyph element)
    {
        int count = 0;
        for (var node : complex.nodes())
            if (node.rune().single(GlyphRole.ELEMENT).orElse(null) == element)
                count++;
        return Math.max(1, count);
    }

    private static boolean spend(int cost)
    {
        if (budget < cost)
            return false;
        budget -= cost;
        return true;
    }

    private static void tick(ServerLevel level)
    {
        // A frozen world holds its runes still too, as it holds every block and creature
        if (!level.tickRateManager().runsNormally())
            return;
        RuneOutputs.tick(level);
        var laid = LaidComplexes.get(level);
        if (laid.isEmpty())
        {
            MESSAGES.remove(level.dimension());
            return;
        }
        long now = level.getGameTime();
        // Messages first, so a chain already running keeps moving while scans wait their turn
        var changed = new HashSet<Integer>();
        deliver(level, laid, now, changed);
        var complexes = laid.complexes();
        // A delivery may have erased the last of them
        int start = complexes.isEmpty() ? 0 : Math.floorMod(CURSORS.merge(level.dimension(), 1, Integer::sum), complexes.size());
        for (int i = 0; i < complexes.size(); i++)
        {
            var complex = complexes.get((start + i) % complexes.size());
            var power = laid.power(complex.id());
            if (power == null || complex.nodes().isEmpty() || !awake(level, complex))
                continue;
            // A signal is watched every tick, so a pulse shorter than a scan still reaches the rune
            for (int n = 0; n < complex.nodes().size(); n++)
                if (complex.nodes().get(n).rune().single(GlyphRole.TRIGGER).orElse(null) == Glyph.SIGNAL)
                    sampleSignal(level, complex, n);
            if (Math.floorMod(now + complex.id(), RuneBalance.FACE_SCAN_TICKS) != 0)
                continue;
            if (!standing(level, complex))
            {
                laid.erase(level, complex.id());
                continue;
            }
            boolean refill = Math.floorMod(now + complex.id(), RuneBalance.FACE_REFILL_TICKS) == 0;
            boolean charged = false;
            for (int n = 0; n < complex.nodes().size(); n++)
            {
                if (!spend(RuneBalance.COMPLEX_LOOK_COST))
                    break;
                var node = complex.nodes().get(n);
                var place = Place.of(node);
                if (refill)
                    charged |= refill(level, complex, node, power, place);
                charged |= drinkOrbs(level, complex, node, power, place);
                charged |= wake(level, complex, n, power, place);
                charged |= look(level, complex, n, power, place, now);
            }
            if (charged)
                changed.add(complex.id());
        }
        if (!changed.isEmpty())
            laid.powerChanged(level, changed);
        var watches = WATCHES.get(level.dimension());
        if (watches != null && Math.floorMod(now, 200) == 0)
            watches.keySet().removeIf(key -> laid.power((int) (key >> 8)) == null);
        if (Math.floorMod(now, 1200) == 0)
            TRACKS.keySet().removeIf(complex -> laid.power(complex.id()) == null);
    }

    /**
     * Whether a rune here may look about and act: only in a chunk that ticks, as block entities do. A chunk that is merely loaded may be held only by the
     * reads of the tick before, and a rune reading blocks there each tick would keep it, and the chunks beside it, from ever unloading.
     */
    private static boolean awake(ServerLevel level, BlockPos pos)
    {
        return level.shouldTickBlocksAt(ChunkPos.pack(pos));
    }

    /**
     * Whether every face of a complex, its runes' and its lines', is in a ticking chunk, since a complex may straddle a chunk edge, reading a face in an
     * unloaded chunk would load it, and one rune acting may carry to another's place.
     */
    static boolean awake(ServerLevel level, LaidComplex complex)
    {
        return faces(complex).allMatch(face -> awake(level, face.block()));
    }

    /** Whether every block a complex is cut into, under its runes and its lines, still bears it. */
    private static boolean standing(ServerLevel level, LaidComplex complex)
    {
        return faces(complex).allMatch(face -> !level.isLoaded(face.block()) || level.getBlockState(face.block()).isFaceSturdy(level, face.block(), face.facing()));
    }

    private static Stream<RuneFace> faces(LaidComplex complex)
    {
        return Stream.concat(complex.nodes().stream().flatMap(node -> node.faces().stream()), complex.lines().stream().flatMap(line -> line.faces().stream()));
    }

    /**
     * Looks at what stands before the rune and answers its trigger when something does. Signal and Gaze keep watching while the rune rests; Answer and
     * Concord runes wait for messages instead.
     */
    private static boolean look(ServerLevel level, LaidComplex complex, int n, FacePower power, Place place, long now)
    {
        var node = complex.nodes().get(n);
        var rune = node.rune();
        var cast = RuneEffects.resolveLaid(rune, RuneCarrier.COMPLEX_NODE);
        var trigger = ComplexRules.trigger(rune);
        if (cast == null || ComplexRules.answering(rune))
            return false;
        // With too little of the budget left to act, the rune doesn't look either, so what would wake it stays to be seen on a later scan
        if (budget < RuneBalance.COMPLEX_ACT_COST)
            return false;
        var watch = watch(level, complex.id(), n);
        var act = act(level, complex, cast, power);
        boolean onWorld = rune.single(GlyphRole.TARGET).isPresent();
        boolean rested = FaceTriggers.rested(now, watch.readyAt);
        LivingEntity target = null;
        ItemEntity restingItem = null;
        GlebeState.Tillage tillage = null;
        boolean answered = false;
        switch (trigger.kind())
        {
            // A signal that rose while the rune rested is held until it can answer, so a clock quicker than its rest still drives it
            case SIGNAL -> answered = watch.rose && rested;
            case TREAD ->
            {
                if (rested && place.facing() == Direction.UP)
                    target = treading(level, act, cast, onWorld, place);
                answered = target != null;
            }
            case APPROACH ->
            {
                if (rested)
                    target = nearest(level, act, cast, onWorld, place, RuneBalance.APPROACH_RADIUS, false);
                answered = target != null;
            }
            case GAZE ->
            {
                target = gazing(level, act, cast, onWorld, node, place, watch);
                answered = target != null && rested;
                if (answered)
                    watch.gazes.remove(target.getUUID());
            }
            case TIDE ->
            {
                if (now >= watch.nextBeat)
                {
                    watch.nextBeat = now + beat(level, place);
                    answered = rested;
                }
            }
            case REST ->
            {
                restingItem = resting(level, place, watch);
                answered = restingItem != null && rested;
            }
            case CHANGE -> answered = changed(level, node, watch) && rested;
            case TILTH ->
            {
                tillage = tilled(level, place, watch, now);
                answered = tillage != null && rested;
            }
            case null, default ->
            {
            }
        }
        // Triggers that answer no one in particular go at whoever stands in front, if anyone
        if (answered && target == null && !onWorld && (trigger == Glyph.SIGNAL || trigger == Glyph.TIDE || trigger == Glyph.REST || trigger == Glyph.CHANGE
                                                     || trigger == Glyph.TILTH))
            target = nearest(level, act, cast, false, place, RuneBalance.FACE_SIGNAL_REACH, true);
        if (!answered || !spend(RuneBalance.COMPLEX_ACT_COST))
            return false;
        if (trigger == Glyph.SIGNAL)
            watch.rose = false;
        // A Tilth rune naming a target acts on the cell that ripened, was reaped or lost, as it would on what a rune upstream touched
        Touched cell = null;
        if (tillage != null && onWorld)
        {
            var at = BlockPos.of(tillage.tilled().position());
            cell = new Touched(null, List.of(at), List.of(), Vec3.atCenterOf(at));
        }
        boolean acted = answer(level, complex, n, power, place, act, target, cell, -1, watch, now) != null;
        // Answered or not, it is done with: what found nothing to act on, such as a cell that ripened before an Offering, isn't tried again and again
        if (tillage != null)
            watch.tilledUpTo = tillage.number();
        // An item the rune couldn't pay to answer stays to be answered once it can
        if (acted && restingItem != null)
            watch.rested.add(restingItem.getUUID());
        // What the rune did to its own blocks is not a change for it to answer
        if (acted && trigger == Glyph.CHANGE && aroundLoaded(level, node))
            watch.seen = seen(level, node);
        return acted;
    }

    /**
     * The first thing that befell the glebe lineage in front of a Tilth rune since it last answered: a cell ripening, reaped or drained, lost to a rival, to
     * breach flesh or to a blade, or a sport budding. The rune keeps to the lineage it first found, whose cells may come and go, and looks for another only
     * once that lineage is gone with nothing left to answer.
     */
    private static GlebeState.@Nullable Tillage tilled(ServerLevel level, Place place, Watch watch, long now)
    {
        if (!GlebeState.growsIn(level))
            return null;
        var state = GlebeState.get(level);
        var glebe = state.glebe();
        if (watch.lineage != net.voxelindustry.voidheart.common.content.glebe.Glebe.NONE)
        {
            var found = state.tillageAfter(watch.lineage, watch.tilledUpTo, now);
            if (found != null || glebe.lineage(watch.lineage) != null)
                return found;
            watch.lineage = net.voxelindustry.voidheart.common.content.glebe.Glebe.NONE;
        }
        for (var front : place.fronts())
        {
            int lineage = glebe.lineageAt(front.asLong());
            if (lineage != net.voxelindustry.voidheart.common.content.glebe.Glebe.NONE)
            {
                // Only what befalls it from now on, never what came before the rune found it
                watch.lineage = lineage;
                watch.tilledUpTo = state.lastTillage();
                return null;
            }
        }
        return null;
    }

    /** Ticks between a Tide rune's beats: steady off the ley, quicker or slower with the moon's tide on a line. */
    private static int beat(ServerLevel level, Place place)
    {
        if (LeyPower.supply(level, place.block(), RuneBalance.FACE_LEY_NEED) <= 0)
            return RuneBalance.TIDE_TICKS;
        return Math.max(1, (int) Math.round(RuneBalance.TIDE_TICKS / LeyFlowMath.tide(LatticeLeyFlow.moonPhase(level))));
    }

    /** An item that came to rest before the rune and that it hasn't answered yet. */
    private static @Nullable ItemEntity resting(ServerLevel level, Place place, Watch watch)
    {
        var items = level.getEntitiesOfClass(ItemEntity.class, place.front(), ItemEntity::isAlive);
        var present = new HashSet<UUID>();
        ItemEntity found = null;
        for (var item : items)
        {
            present.add(item.getUUID());
            if (found == null && !watch.rested.contains(item.getUUID()) && FaceTriggers.atRest(item.onGround(), item.getDeltaMovement().lengthSqr()))
                found = item;
        }
        watch.rested.retainAll(present);
        return found;
    }

    /** Whether every block next to the rune's faces is in a loaded chunk, so looking at them loads nothing. */
    private static boolean aroundLoaded(ServerLevel level, LaidComplex.Node node)
    {
        for (var face : node.faces())
            if (!level.hasChunksAt(face.block().offset(-1, 0, -1), face.block().offset(1, 0, 1)))
                return false;
        return true;
    }

    private static List<BlockState> seen(ServerLevel level, LaidComplex.Node node)
    {
        var states = new ArrayList<BlockState>();
        for (var face : node.faces())
        {
            states.add(level.getBlockState(face.block()));
            states.add(level.getBlockState(face.block().relative(face.facing())));
        }
        return states;
    }

    /** Whether a Change rune's blocks, or those in front of it, changed since it last looked. Its first look only learns them. */
    private static boolean changed(ServerLevel level, LaidComplex.Node node, Watch watch)
    {
        if (!aroundLoaded(level, node))
            return false;
        var now = seen(level, node);
        var before = watch.seen;
        watch.seen = now;
        return before != null && !before.equals(now);
    }

    private static void onDamage(LivingEntity entity, DamageSource source, float baseDamage, float damage, boolean blocked)
    {
        if (acting || RuneAct.isLanding() || blocked || damage <= 0 || !(entity.level() instanceof ServerLevel level))
            return;
        var laid = LaidComplexes.get(level);
        if (laid.isEmpty())
            return;
        long now = level.getGameTime();
        var hurt = entity.getBoundingBox().getCenter();
        var changed = new HashSet<Integer>();
        for (var complex : laid.complexes())
        {
            var power = laid.power(complex.id());
            if (power == null)
                continue;
            for (int n = 0; n < complex.nodes().size(); n++)
            {
                var node = complex.nodes().get(n);
                if (node.rune().single(GlyphRole.TRIGGER).orElse(null) != Glyph.HARM)
                    continue;
                var place = Place.of(node);
                var cast = RuneEffects.resolveLaid(node.rune(), RuneCarrier.COMPLEX_NODE);
                var watch = watch(level, complex.id(), n);
                // A complex with a face outside a ticking chunk sleeps, as it does for its scan
                if (cast == null || place.middle().distanceTo(hurt) > RuneBalance.HARM_RADIUS || !FaceTriggers.rested(now, watch.readyAt) || !awake(level, complex))
                    continue;
                var act = act(level, complex, cast, power);
                boolean onWorld = node.rune().single(GlyphRole.TARGET).isPresent();
                var attacker = source.getEntity() instanceof LivingEntity living && living != entity && answers(act, cast, onWorld, living) ? living : null;
                LivingEntity target;
                if (onWorld)
                    target = answers(act, cast, true, entity) ? entity : attacker;
                else if (cast.gives())
                    target = answers(act, cast, false, entity) ? entity : null;
                else
                    target = attacker;
                if (target != null && spend(RuneBalance.COMPLEX_ACT_COST) && answer(level, complex, n, power, place, act, target, null, -1, watch, now) != null)
                    changed.add(complex.id());
            }
        }
        if (!changed.isEmpty())
            laid.powerChanged(level, changed);
    }

    private static RuneAct act(ServerLevel level, LaidComplex complex, RuneEffects.Cast cast, FacePower power)
    {
        var laid = LaidComplexes.get(level);
        int capacity = FacePower.capacity(runesOf(complex, cast.element()));
        return RuneAct.laid(level, cast, power.owner(), amount ->
        {
            // What comes back goes to the charge the complex holds when it lands; with its home chunk unloaded by then there is none, and it is lost, as a
            // message running down a line is
            var current = laid.power(complex.id());
            if (current != null && current.fill(cast.element(), amount, capacity) > 0)
                laid.powerChanged(level, complex.id());
        });
    }

    // Messages

    /**
     * Hands every message that has arrived to the rune it reaches, while the budget lasts; the rest wait for the next tick.
     */
    private static void deliver(ServerLevel level, LaidComplexes laid, long now, Set<Integer> changed)
    {
        var messages = MESSAGES.get(level.dimension());
        if (messages == null || messages.isEmpty())
            return;
        var byId = new HashMap<Integer, LaidComplex>();
        for (var complex : laid.complexes())
            byId.put(complex.id(), complex);
        var due = messages.stream().filter(message -> message.due() <= now).sorted(Comparator.comparingLong(Message::due)).toList();
        for (var message : due)
        {
            var complex = byId.get(message.complex());
            if (complex == null || message.to() >= complex.nodes().size())
            {
                messages.remove(message);
                continue;
            }
            // A complex with a face in a chunk that is not ticking sleeps, as it does for its scan, and its messages wait for it, since the rune they reach
            // may carry to another's place
            if (!awake(level, complex))
                continue;
            // A complex whose rune or line lost its block since the last scan is erased now rather than answering once more
            if (!standing(level, complex))
            {
                laid.erase(level, complex.id());
                byId.remove(complex.id());
                messages.remove(message);
                continue;
            }
            if (!spend(RuneBalance.COMPLEX_ACT_COST))
                break;
            messages.remove(message);
            if (hear(level, laid, complex, message, now))
                changed.add(complex.id());
        }
    }

    /**
     * A rune hearing that one upstream of it acted: an Answer rune acts on what that one touched, and a Concord rune once all upstream of it have acted
     * close enough together. A rune with a trigger of its own pays the message no mind.
     */
    private static boolean hear(ServerLevel level, LaidComplexes laid, LaidComplex complex, Message message, long now)
    {
        var power = laid.power(complex.id());
        if (power == null)
            return false;
        int n = message.to();
        var rune = complex.nodes().get(n).rune();
        var watch = watch(level, complex.id(), n);
        var trigger = ComplexRules.trigger(rune);
        if (trigger == Glyph.CONCORD)
        {
            watch.heard.put(complex.lines().get(message.line()).from(), now);
            var upstream = new HashSet<Integer>();
            for (var line : complex.lines())
                if (line.to() == n && line.from() >= 0)
                    upstream.add(line.from());
            if (!FaceTriggers.concord(upstream, watch.heard, now, RuneBalance.CONCORD_WINDOW))
                return false;
        }
        else if (trigger != Glyph.ANSWER)
            return false;
        if (!FaceTriggers.rested(now, watch.readyAt))
            return false;
        var cast = RuneEffects.resolveLaid(rune, RuneCarrier.COMPLEX_NODE);
        if (cast == null)
            return false;
        var act = act(level, complex, cast, power);
        var touched = message.touched();
        LivingEntity target = null;
        if (rune.single(GlyphRole.TARGET).isEmpty())
        {
            var creature = touched.creature();
            target = creature != null && creature.isAlive() && answers(act, cast, false, creature) ? creature
                     : nearestAround(level, act, cast, touched.point(), RuneBalance.APPROACH_RADIUS);
        }
        boolean acted = answer(level, complex, n, power, Place.of(complex.nodes().get(n)), act, target, touched, message.line(), watch, now) != null;
        if (acted)
            watch.heard.clear();
        return acted;
    }

    /**
     * Sends a message down every line leaving the rune, timed to reach the next rune as the clients draw it, and gives a redstone pulse from a rune no line
     * leaves.
     */
    private static void passOn(ServerLevel level, LaidComplex complex, int n, int entry, Touched touched, long now)
    {
        var lines = complex.lines();
        boolean output = complex.nodes().size() > 1;
        ComplexFiring firing = null;
        for (int line = 0; line < lines.size(); line++)
        {
            var joined = lines.get(line);
            if (joined.from() != n || joined.to() < 0)
                continue;
            output = false;
            if (firing == null)
                firing = ComplexFiring.of(complex, TRACKS.computeIfAbsent(complex, EdgeTracks::of), n, entry, false);
            float arrives = firing.arrives(line);
            long delay = Float.isNaN(arrives) ? RuneBalance.FACE_SCAN_TICKS : Math.max(1, (long) Math.ceil(arrives));
            MESSAGES.computeIfAbsent(level.dimension(), key -> new ArrayList<>()).add(new Message(complex.id(), line, joined.to(), now + delay, touched));
        }
        if (output)
            RuneOutputs.pulse(level, complex.nodes().get(n).faces(), now + RuneBalance.OUTPUT_PULSE_TICKS);
    }

    // Acting

    /**
     * Lets the rune go at its target, or where its form spreads, when it can pay: a Touch only reaches so far, a Touch or Chain needs someone to land on,
     * a Void rune answers only where the void reaches, and a profane one, Fouled or holding a Deities glyph, only while its owner is about to be corrupted by it.
     * A rune answering one upstream of it is aimed at what that one touched, its edge carrying a Touch or a Chain however far.
     *
     * @param aimedAt what the rune upstream touched, or null when the rune's own trigger woke it
     * @param entry   the line that brought the message, or -1
     * @return what it touched, or null when it did not act
     */
    private static @Nullable Touched answer(ServerLevel level, LaidComplex complex, int n, FacePower power, Place place, RuneAct act,
                                            @Nullable LivingEntity target, @Nullable Touched aimedAt, int entry, Watch watch, long now)
    {
        var cast = act.cast();
        var node = complex.nodes().get(n);
        var rune = node.rune();
        var aimsAt = rune.single(GlyphRole.TARGET).orElse(null);
        RuneCasting.Aim aim = null;
        if (aimsAt == null)
        {
            aim = aimedAt == null ? aim(level, cast, place, target) : aimAlong(cast, place, target, aimedAt.point());
            if (aim == null)
            {
                watch.failed(null);
                return null;
            }
        }
        if (cast.element() == Glyph.VOID && !RunePayment.voidReaches(level, place.block()))
            return null;
        var owner = level.getServer().getPlayerList().getPlayer(power.owner());
        int corruption = RuneBalance.corruption(rune);
        if (corruption > 0 && owner == null || !power.canPay(rune))
            return null;
        Touched touched;
        acting = true;
        try
        {
            if (aimsAt == null)
            {
                // Paid before it goes, as a staff is, so what Wrung or Suffering pour back lands on what is left
                power.pay(rune);
                RuneCasting.release(act, aim);
                touched = Touched.creature(target, aim.point());
            }
            else
            {
                touched = actOnWorld(level, complex, n, cast, aimsAt, place, aimedAt);
                if (touched == null)
                {
                    watch.failed(aimedAt);
                    return null;
                }
                power.pay(rune);
            }
        }
        finally
        {
            acting = false;
        }
        if (corruption > 0)
        {
            RunePayment.fouledSound(level, place.out().x, place.out().y, place.out().z);
            if (!owner.isCreative())
                Corruption.raise(owner, corruption);
        }
        watch.readyAt = now + FaceTriggers.rest(rune);
        watch.failed = false;
        watch.failedAt = null;
        // Told now whether paying left it dark, so charge brought back before the next scan still wakes it aloud; a rune still dark, recharged and answering
        // before that scan, stays dark until the scan has played its cue
        watch.awake = !Boolean.FALSE.equals(watch.awake) && canPay(level, power, node);
        LaidComplexes.fire(level, complex, n, entry, false);
        level.playSound(null, place.out().x, place.out().y, place.out().z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.7F, 1.3F);
        passOn(level, complex, n, entry, touched, now);
        return touched;
    }

    /**
     * Acts on the blocks or items its form reaches, or those the rune upstream touched, for a rune naming a target. Suffering and Void move them along the
     * rune's edges instead.
     *
     * @return what it acted on, or null when it found nothing, which is all it pays for
     */
    private static @Nullable Touched actOnWorld(ServerLevel level, LaidComplex complex, int n, RuneEffects.Cast cast, Glyph aimsAt, Place place,
                                                @Nullable Touched aimedAt)
    {
        var node = complex.nodes().get(n);
        var own = new HashSet<BlockPos>();
        node.faces().forEach(face -> own.add(face.block()));
        var key = place.key();
        if (ComplexRules.carries(node.rune()))
        {
            var to = destinations(complex, n);
            if (to.isEmpty())
                to = List.of(place.carrying());
            if (aimsAt == Glyph.ITEM)
            {
                // Taking from its own container needs somewhere else to give to; with none, or with the container empty, it lifts what lies before it
                if (cast.element() == Glyph.SUFFERING && aimedAt == null && Carrying.storage(level, place.carrying()) != null
                        && to.stream().anyMatch(other -> !other.equals(place.carrying())))
                {
                    var taken = Carrying.takeItems(level, List.of(), place.carrying(), to);
                    if (taken != null)
                        return taken;
                }
                // What the rune upstream carried here goes on, what the container took and what it had no room for, and nothing else it holds or that lies
                // about: with all of it gone, nothing goes on
                if (aimedAt != null)
                {
                    var here = place.carrying();
                    var delivered = aimedAt.stored().stream().filter(stored -> stored.place().equals(here)).toList();
                    var laidHere = aimedAt.dropped().stream().filter(dropped -> dropped.place().equals(here)).toList();
                    if (!delivered.isEmpty() || !laidHere.isEmpty())
                    {
                        boolean fold = cast.element() == Glyph.VOID;
                        var passed = delivered.isEmpty() ? null : Carrying.passStored(level, delivered, here, to, fold);
                        // Only what this rune is keyed to goes on: a kind it turned away and that was laid before it stays
                        var left = Carrying.stillLying(level, laidHere).stream().filter(item -> RuneKeys.admits(key, item.getItem())).toList();
                        var onward = to.stream().filter(other -> !other.equals(here)).toList();
                        var moved = left.isEmpty() || onward.isEmpty() ? null
                                    : fold ? Carrying.foldItems(level, left, onward) : Carrying.takeItems(level, left, null, onward);
                        return passed == null ? moved : moved == null ? passed : passed.and(moved);
                    }
                    // A delivery made to other runes is theirs alone to pass on, and one nothing was kept of passes nothing on
                    if (aimedAt.carried())
                        return null;
                }
                var items = aimedAt == null ? WorldVerbs.reachedItems(level, cast, place.front(), place.out(), place.facing(), key)
                                             : itemsNear(level, aimedAt).stream().filter(item -> RuneKeys.admits(key, item.getItem())).toList();
                return cast.element() == Glyph.SUFFERING ? Carrying.takeItems(level, items, null, to) : Carrying.foldItems(level, items, to);
            }
            // Never the blocks the rune itself lies on, wherever the rune upstream touched
            var blocks = aimedAt == null ? WorldVerbs.reachedBlocks(level, cast, place.fronts(), place.facing(), own, key)
                                         : WorldVerbs.reachedFrom(level, cast, blocksOf(aimedAt), place.facing(), own, key);
            return cast.element() == Glyph.SUFFERING ? Carrying.harvest(level, blocks, to, place.carrying()) : Carrying.foldBlock(level, blocks, to);
        }
        if (aimsAt == Glyph.ITEM)
        {
            List<ItemEntity> items;
            if (aimedAt == null)
                items = WorldVerbs.onItems(level, cast, place.front(), place.out(), place.facing(), key);
            else if (aimedAt.carried())
            {
                // A delivery is answered only in what of it was laid before this rune and lies there still, never in other items it merged with
                var here = place.carrying();
                var laidHere = aimedAt.dropped().stream().filter(dropped -> dropped.place().equals(here)).toList();
                items = laidHere.isEmpty() ? List.of() : WorldVerbs.onItemsIn(level, cast, Carrying.stillLying(level, laidHere), key);
            }
            else
                items = WorldVerbs.onItemsIn(level, cast, itemsNear(level, aimedAt), key);
            return items.isEmpty() ? null : new Touched(null, List.of(), items, items.getFirst().position());
        }
        List<BlockPos> blocks;
        if (Tending.paidInItems(node.rune()))
            blocks = Tending.tend(level, cast, aimedAt == null ? null : blocksOf(aimedAt), place.fronts(), place.facing(), own, place.carrying());
        else
            blocks = aimedAt == null ? WorldVerbs.onBlocks(level, cast, place.fronts(), place.facing(), own, key)
                                     : WorldVerbs.onBlocksFrom(level, cast, blocksOf(aimedAt), place.facing(), own, key);
        return blocks.isEmpty() ? null : new Touched(null, blocks, List.of(), Vec3.atCenterOf(blocks.getFirst()));
    }

    /** The places of the runes this one's lines lead to, in line order. */
    static List<Carrying.Place> destinations(LaidComplex complex, int n)
    {
        var places = new ArrayList<Carrying.Place>();
        for (var line : complex.lines())
            if (line.from() == n && line.to() >= 0)
            {
                var place = Place.of(complex.nodes().get(line.to())).carrying();
                if (!places.contains(place))
                    places.add(place);
            }
        return places;
    }

    /** The blocks a rune upstream touched, or the block at the point it acted around. */
    static List<BlockPos> blocksOf(Touched touched)
    {
        return touched.blocks().isEmpty() ? List.of(BlockPos.containing(touched.point())) : touched.blocks();
    }

    /** The items a rune upstream touched still lying about, and those lying where its blocks were, or around its point when it touched neither. */
    static List<ItemEntity> itemsNear(ServerLevel level, Touched touched)
    {
        var found = new LinkedHashSet<ItemEntity>();
        touched.items().stream().filter(ItemEntity::isAlive).forEach(found::add);
        for (var pos : touched.blocks())
            found.addAll(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1), ItemEntity::isAlive));
        if (found.isEmpty())
            found.addAll(level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(touched.point(), 2 * RuneBalance.TARGET_ITEM_RADIUS,
                    2 * RuneBalance.TARGET_ITEM_RADIUS, 2 * RuneBalance.TARGET_ITEM_RADIUS), ItemEntity::isAlive));
        return List.copyOf(found);
    }

    private static RuneCasting.@Nullable Aim aim(ServerLevel level, RuneEffects.Cast cast, Place place, @Nullable LivingEntity target)
    {
        var normal = place.normal();
        var heading = target == null ? normal : target.getBoundingBox().getCenter().subtract(place.out());
        return switch (cast.form().delivery())
        {
            case TOUCH -> target != null && target.getBoundingBox().getCenter().distanceTo(place.middle()) <= RuneBalance.FACE_TOUCH_REACH + target.getBbWidth() / 2
                          ? new RuneCasting.Aim(place.out(), null, target, place.out(), heading) : null;
            case CHAIN -> target == null ? null : new RuneCasting.Aim(place.out(), null, target, place.out(), heading);
            case WARD -> new RuneCasting.Aim(place.out(), null, target, ground(level, place), heading);
            default -> new RuneCasting.Aim(place.out(), null, target, place.out(), heading);
        };
    }

    /**
     * Aims a rune answering one upstream at what that one touched: a Touch or a Chain lands on the creature however far, a Bolt or a Beam flies at it or at
     * the point, and a Burst or a Ward opens around it.
     */
    private static RuneCasting.@Nullable Aim aimAlong(RuneEffects.Cast cast, Place place, @Nullable LivingEntity target, Vec3 point)
    {
        var at = target == null ? point : target.getBoundingBox().getCenter();
        var heading = at.subtract(place.out());
        if (heading.lengthSqr() < 1.0E-6)
            heading = place.normal();
        return switch (cast.form().delivery())
        {
            case TOUCH, CHAIN -> target == null ? null : new RuneCasting.Aim(at, null, target, at, heading);
            case BURST, WARD -> new RuneCasting.Aim(place.out(), null, target, target == null ? point : target.position(), heading);
            default -> new RuneCasting.Aim(place.out(), null, target, place.out(), heading);
        };
    }

    /**
     * Whether a rune aimed at no block or item would find someone to act on were it to wake now. One waking to a gaze or to a rune upstream can't be told
     * from here, as whom it goes at comes with what wakes it.
     */
    static boolean findsSomeone(ServerLevel level, LaidComplex complex, int n, FacePower power, RuneEffects.Cast cast, Place place)
    {
        var act = act(level, complex, cast, power);
        var target = switch (ComplexRules.trigger(complex.nodes().get(n).rune()).kind())
        {
            case TREAD -> place.facing() == Direction.UP ? treading(level, act, cast, false, place) : null;
            case APPROACH -> nearest(level, act, cast, false, place, RuneBalance.APPROACH_RADIUS, false);
            case SIGNAL, TIDE, REST, CHANGE, TILTH -> nearest(level, act, cast, false, place, RuneBalance.FACE_SIGNAL_REACH, true);
            case null, default -> null;
        };
        return target != null && aim(level, cast, place, target) != null;
    }

    /** Where a Ward lies: on the rune itself on a floor, else on the ground below the point in front of it. */
    static Vec3 ground(ServerLevel level, Place place)
    {
        if (place.facing() == Direction.UP)
            return place.middle();
        var below = level.clip(new ClipContext(place.out(), place.out().add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, (Entity) null));
        return below.getType() == HitResult.Type.MISS ? place.out() : below.getLocation();
    }

    private static boolean answers(RuneAct act, RuneEffects.Cast cast, boolean onWorld, LivingEntity living)
    {
        if (!living.isAlive() || living.isSpectator())
            return false;
        if (living.getType().getCategory() == MobCategory.MISC && !(living instanceof Player))
            return false;
        boolean allied = act.allied(living);
        if (!allied && living instanceof Player player && player.isCreative())
            return false;
        return FaceTriggers.answers(cast.gives(), allied, onWorld);
    }

    private static @Nullable LivingEntity nearest(ServerLevel level, RuneAct act, RuneEffects.Cast cast, boolean onWorld, Place place, double radius,
                                                  boolean inFront)
    {
        var normal = place.normal();
        return level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(place.middle(), radius * 2, radius * 2, radius * 2), living -> answers(act, cast, onWorld, living))
                .stream()
                .filter(living -> living.getBoundingBox().getCenter().distanceTo(place.middle()) <= radius)
                .filter(living -> !inFront || living.getBoundingBox().getCenter().subtract(place.middle()).dot(normal) > 0)
                .min(Comparator.comparingDouble(living -> living.getBoundingBox().getCenter().distanceToSqr(place.middle())))
                .orElse(null);
    }

    /** The creature its rune answers nearest a point, for a rune aimed where one upstream touched no creature it answers. */
    private static @Nullable LivingEntity nearestAround(ServerLevel level, RuneAct act, RuneEffects.Cast cast, Vec3 point, double radius)
    {
        return level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(point, radius * 2, radius * 2, radius * 2), living -> answers(act, cast, false, living))
                .stream()
                .filter(living -> living.getBoundingBox().getCenter().distanceTo(point) <= radius)
                .min(Comparator.comparingDouble(living -> living.getBoundingBox().getCenter().distanceToSqr(point)))
                .orElse(null);
    }

    private static @Nullable LivingEntity treading(ServerLevel level, RuneAct act, RuneEffects.Cast cast, boolean onWorld, Place place)
    {
        var top = place.front().minY;
        var step = new AABB(place.front().minX, top - 0.01, place.front().minZ, place.front().maxX, top + 0.25, place.front().maxZ);
        return level.getEntitiesOfClass(LivingEntity.class, step, living -> living.onGround() && answers(act, cast, onWorld, living)).stream().findFirst().orElse(null);
    }

    /**
     * Counts the ticks each player near the rune has held their look on it, and gives back the one who held it long enough.
     */
    private static @Nullable LivingEntity gazing(ServerLevel level, RuneAct act, RuneEffects.Cast cast, boolean onWorld, LaidComplex.Node node, Place place,
                                                 Watch watch)
    {
        ServerPlayer held = null;
        var seen = new HashSet<UUID>();
        for (var player : level.players())
        {
            if (player.distanceToSqr(place.middle()) > RuneBalance.GAZE_RANGE * RuneBalance.GAZE_RANGE || !answers(act, cast, onWorld, player))
                continue;
            boolean looking = player.pick(RuneBalance.GAZE_RANGE, 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                              && hit.getDirection() == place.facing() && node.faces().stream().anyMatch(face -> face.block().equals(hit.getBlockPos()));
            int gazed = FaceTriggers.gazed(watch.gazes.getOrDefault(player.getUUID(), 0), looking, RuneBalance.FACE_SCAN_TICKS);
            if (gazed > 0)
            {
                watch.gazes.put(player.getUUID(), gazed);
                seen.add(player.getUUID());
            }
            if (held == null && FaceTriggers.gazeHeld(gazed))
                held = player;
        }
        watch.gazes.keySet().retainAll(seen);
        return held;
    }

    private static void sampleSignal(ServerLevel level, LaidComplex complex, int n)
    {
        // Reading a signal across into a chunk that isn't loaded would load it, and keep it and the rune's own chunk from ever unloading
        if (!aroundLoaded(level, complex.nodes().get(n)))
            return;
        var watch = watch(level, complex.id(), n);
        boolean signalled = signalled(level, complex.nodes().get(n));
        if (watch.primed && FaceTriggers.signalRose(watch.signalled, signalled))
            watch.rose = true;
        watch.signalled = signalled;
        watch.primed = true;
    }

    private static boolean signalled(ServerLevel level, LaidComplex.Node node)
    {
        for (var face : node.faces())
            // The rune's own pulse, if it gives one, is not a signal for it to answer
            if (level.hasNeighborSignal(face.block()) && !RuneOutputs.emits(level, face.block(), face.facing().getOpposite()))
                return true;
        return false;
    }

    private static boolean refill(ServerLevel level, LaidComplex complex, LaidComplex.Node node, FacePower power, Place place)
    {
        var element = node.rune().single(GlyphRole.ELEMENT).orElse(null);
        if (element == null)
            return false;
        int capacity = FacePower.capacity(runesOf(complex, element));
        if (power.spaceFor(element, capacity) <= 0)
            return false;
        if (GravingTableTile.drawsLey(element))
        {
            float met = LeyPower.supply(level, place.block(), RuneBalance.FACE_LEY_NEED);
            return power.fill(element, Math.round(RuneBalance.FACE_LEY_CHARGE * met), capacity) > 0;
        }
        if (element != Glyph.VOID)
            return false;
        long affordable = VoidEnergy.available(level, place.block()) / RuneBalance.PEDESTAL_VOID_PER_CHARGE;
        int pour = (int) Math.min(Math.min(RuneBalance.FACE_VOID_POUR, power.spaceFor(element, capacity)), affordable);
        if (pour <= 0)
            return false;
        long drawn = VoidEnergy.draw(level, place.block(), pour * RuneBalance.PEDESTAL_VOID_PER_CHARGE);
        return power.fill(element, (int) (drawn / RuneBalance.PEDESTAL_VOID_PER_CHARGE), capacity) > 0;
    }

    /**
     * A dark rune that can pay again lights with a beacon's hum.
     *
     * @return whether a rune paid from its container went dark or lit, which no change of charge would tell the players
     */
    private static boolean wake(ServerLevel level, LaidComplex complex, int n, FacePower power, Place place)
    {
        var watch = watch(level, complex.id(), n);
        var node = complex.nodes().get(n);
        boolean awake = canPay(level, power, node);
        if (Boolean.FALSE.equals(watch.awake) && awake)
            level.playSound(null, place.out().x, place.out().y, place.out().z, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.5F, 1.6F);
        // Its first look counts too, since it was published by what it held when laid and may have been filled since
        boolean flipped = Tending.paidInItems(node.rune()) && (watch.awake == null || watch.awake != awake);
        watch.awake = awake;
        return flipped;
    }

    /**
     * Whether a laid rune can pay to act: from its complex's charge, or for one paid in what it takes from its container, only while a container stands at
     * its place with something in it.
     */
    public static boolean canPay(ServerLevel level, FacePower power, LaidComplex.Node node)
    {
        if (!power.canPay(node.rune()))
            return false;
        if (!Tending.paidInItems(node.rune()))
            return true;
        var store = Carrying.storage(level, Place.of(node).carrying());
        return store != null && store.nonEmptyViews().iterator().hasNext();
    }

    /** An Offering rune drinks the experience orbs that come to rest before it, whole or not at all, as a collector turns them into Offering. */
    private static boolean drinkOrbs(ServerLevel level, LaidComplex complex, LaidComplex.Node node, FacePower power, Place place)
    {
        if (node.rune().single(GlyphRole.ELEMENT).orElse(null) != Glyph.OFFERING)
            return false;
        boolean drank = false;
        int capacity = FacePower.capacity(runesOf(complex, Glyph.OFFERING));
        for (var orb : level.getEntitiesOfClass(ExperienceOrb.class, place.front()))
        {
            // A merged orb stands for several of its value, all drunk with it
            long points = (long) orb.getValue() * ((ExperienceOrbAccessor) orb).voidheart$count();
            int charge = (int) Math.min(Integer.MAX_VALUE, OfferingHarvest.essenceOf(points));
            if (orb.isRemoved() || charge > power.spaceFor(Glyph.OFFERING, capacity))
                continue;
            power.fill(Glyph.OFFERING, charge, capacity);
            orb.discard();
            drank = true;
        }
        if (drank)
            level.playSound(null, place.out().x, place.out().y, place.out().z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.4F, 0.8F);
        return drank;
    }

    /** One complex fed through the open block in front of one of its runes, each essence going to the element it pays. */
    private record Fed(LaidComplex complex, FacePower power)
    {
        private @Nullable Glyph element(EssenceType type)
        {
            for (var node : complex.nodes())
            {
                var element = node.rune().single(GlyphRole.ELEMENT).orElse(null);
                if (element != null && GravingTableTile.essenceOf(element) == type)
                    return element;
            }
            return null;
        }

        int spaceFor(EssenceType type)
        {
            var element = element(type);
            return element == null ? 0 : power.spaceFor(element, FacePower.capacity(runesOf(complex, element)));
        }

        int receive(EssenceType type, int amount)
        {
            var element = element(type);
            return element == null || amount <= 0 ? 0 : power.fill(element, amount, FacePower.capacity(runesOf(complex, element)));
        }
    }

    /**
     * The runes on faces as relays see them, answering for the open block in front of them: each takes the essence of its element until full, and none
     * gives any back.
     */
    private record Receiver(ServerLevel level, LaidComplexes laid, List<Fed> runes) implements IEssenceReceiver
    {
        @Override
        public int spaceFor(EssenceType type)
        {
            int space = 0;
            for (var rune : runes)
                space += rune.spaceFor(type);
            return space;
        }

        @Override
        public int receive(EssenceType type, int amount)
        {
            int taken = 0;
            var fed = new HashSet<Integer>();
            for (var rune : runes)
            {
                int given = rune.receive(type, amount - taken);
                if (given > 0)
                    fed.add(rune.complex().id());
                taken += given;
            }
            if (!fed.isEmpty())
                laid.powerChanged(level, fed);
            return taken;
        }

        @Override
        public int amountOf(EssenceType type)
        {
            return 0;
        }

        @Override
        public int extract(EssenceType type, int amount)
        {
            return 0;
        }
    }
}
