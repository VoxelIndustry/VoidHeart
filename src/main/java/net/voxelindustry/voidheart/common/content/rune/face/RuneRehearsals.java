package net.voxelindustry.voidheart.common.content.rune.face;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneCasting;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome;
import net.voxelindustry.voidheart.common.content.rune.RuneTempering;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexGraph;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexLayout;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexRules;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexSurfaces;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A rehearsal of a face rune or a Graven Tablet, asked for from the Graving Table's Foresight: the table closes and, for a while, wherever the player looks
 * the rune or the complex is shown as a ghost on that face, laid as it would be, with the real blocks its target glyph would act on and the reach in which it
 * wakes and acts. Nothing is laid and nothing is paid; it ends when the player sneaks, opens something, walks off or after a while.
 * <p>
 * The server works it out, since only the server knows what each element can do to a block, and the client draws what it is told.
 */
public final class RuneRehearsals
{
    /** How often the player's aim is looked at, and how often an unchanged aim is worked out again, for blocks that changed meanwhile. */
    static final int LOOK_TICKS    = 2;
    static final int REFRESH_TICKS = 20;
    static final int LASTS_TICKS   = 90 * 20;
    /** Ticks after the start during which the table's own menu, closing, doesn't end it. */
    static final int SETTLE_TICKS  = 20;
    static final double ROAM       = 24;

    // How a rehearsal plays each rune firing, on a loop, in the Foresight film's own pace: when a rune wakes, how fast its forms travel and how long each shows
    public static final int   WAKE_TICKS  = 10;
    public static final float BOLT_SPEED  = 1.1F;
    public static final int   BEAM_GROW   = 4;
    public static final int   BEAM_HOLD   = 6;
    public static final int   FADE_TICKS  = 4;
    public static final int   CHAIN_HOPS  = 3;
    public static final int   CHAIN_STEP  = 4;
    public static final int   TOUCH_TICKS = 8;
    public static final int   RING_OPEN   = 10;
    public static final int   WARD_HOLD   = 30;
    /**
     * The loop the runes fire on: past the last of them, a pause, then again. A long answering chain runs as long as it takes, up to a bound only a
     * degenerate graph reaches.
     */
    public static final int   LOOP_PAUSE  = 20;
    public static final int   LOOP_LEAST  = 40;
    public static final int   LOOP_MOST   = 400;
    /** Ticks a message takes along a link of the complex, at least, and per block of the link. */
    public static final int   LEAST_FEED  = 4;

    /** What a mark in the world stands for: the reach in which the rune wakes, or the one in which it acts. */
    public static final int WAKES = 0;
    public static final int ACTS  = 1;

    private record Rehearsal(ResourceKey<Level> dimension, BlockPos table, List<Rune> runes, ComplexGraph graph, boolean tablet, long startedAt,
                             @Nullable RuneFace shown, long shownAt)
    {
        Rehearsal showing(@Nullable RuneFace face, long now)
        {
            return new Rehearsal(dimension, table, runes, graph, tablet, startedAt, face, now);
        }
    }

    private static final Map<UUID, Rehearsal> REHEARSING = new HashMap<>();

    /**
     * A ring on the ground around a point, as far as the rune wakes or acts.
     */
    public record Mark(int kind, Vec3 centre, float radius, int rgb)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Mark> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Mark::kind,
                Vec3.STREAM_CODEC, Mark::centre,
                ByteBufCodecs.FLOAT, Mark::radius,
                ByteBufCodecs.INT, Mark::rgb,
                Mark::new);
    }

    /**
     * One rune of what is rehearsed firing, as the rehearsal plays it on a loop.
     *
     * @param node     which rune of the complex
     * @param form     the form glyph's ordinal
     * @param from     where the form leaves: the middle of the rune's face, a little out from it
     * @param dir      which way it goes: out from the face
     * @param reach    how far a Bolt, Beam or Chain runs before a wall stops it, or how wide a Burst, Gullet or Ward opens, in blocks
     * @param rgb      the element's colour
     * @param glyph    the element's character of the script
     * @param waits    ticks a Still rune gathers before it acts
     * @param delay    ticks into the loop it wakes
     * @param fedFrom  where the message that wakes it comes from, the middle of the rune feeding it, for a rune woken along a link
     * @param feed     ticks that message takes to arrive, ending as it wakes
     * @param reached  the blocks its target glyph acts on, each lit as its form reaches it
     */
    public record Fire(int node, int form, Vec3 from, Vec3 dir, float reach, int rgb, int glyph, int waits, int delay, Optional<Vec3> fedFrom, int feed,
                       List<BlockPos> reached)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Fire> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Fire::node,
                ByteBufCodecs.VAR_INT, Fire::form,
                Vec3.STREAM_CODEC, Fire::from,
                Vec3.STREAM_CODEC, Fire::dir,
                ByteBufCodecs.FLOAT, Fire::reach,
                ByteBufCodecs.INT, Fire::rgb,
                ByteBufCodecs.VAR_INT, Fire::glyph,
                ByteBufCodecs.VAR_INT, Fire::waits,
                ByteBufCodecs.VAR_INT, Fire::delay,
                ByteBufCodecs.optional(Vec3.STREAM_CODEC), Fire::fedFrom,
                ByteBufCodecs.VAR_INT, Fire::feed,
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), Fire::reached,
                Fire::new);

        public Glyph shape()
        {
            return Glyph.values()[form];
        }

        /** The tick its form lands, after its wait. */
        public int landsAt()
        {
            return delay + waits + lands(shape(), reach);
        }

        /** The tick the last of it is gone. */
        public int endsAt()
        {
            return delay + waits + lasts(shape(), reach);
        }
    }

    /** How long the loop these runes fire on runs: until the last of them is gone, then a pause. */
    public static int loopTicks(List<Fire> fires)
    {
        int last = fires.stream().mapToInt(Fire::endsAt).max().orElse(0);
        return Math.clamp(last + LOOP_PAUSE, LOOP_LEAST, LOOP_MOST);
    }

    /** Ticks from a rune acting until its form lands. */
    public static int lands(Glyph form, float reach)
    {
        return switch (form)
        {
            case BOLT -> Math.max(2, (int) Math.ceil(reach / BOLT_SPEED));
            case BEAM -> BEAM_GROW;
            case CHAIN -> CHAIN_HOPS * CHAIN_STEP;
            case BURST, GULLET, WARD -> RING_OPEN;
            default -> 2;
        };
    }

    /** Ticks from a rune acting until the last of its form is gone. */
    public static int lasts(Glyph form, float reach)
    {
        return switch (form)
        {
            case BOLT -> lands(form, reach) + FADE_TICKS;
            case BEAM -> BEAM_GROW + BEAM_HOLD + FADE_TICKS;
            case CHAIN -> CHAIN_HOPS * CHAIN_STEP + BEAM_HOLD;
            case BURST -> RING_OPEN + FADE_TICKS;
            case GULLET -> 2 * RING_OPEN;
            case WARD -> RING_OPEN + WARD_HOLD + FADE_TICKS;
            default -> TOUCH_TICKS;
        };
    }

    /**
     * What the player's aim shows: the ghost, if they look at a face, red where it didn't fit; the blocks it would act on; its reach; and each rune firing.
     */
    public record Shown(Optional<LaidComplex> complex, boolean refused, List<BlockPos> reached, List<Mark> marks, List<Fire> fires, int secondsLeft)
            implements CustomPacketPayload
    {
        public static final Type<Shown> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rune_rehearsal"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Shown> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(LaidComplex.STREAM_CODEC), Shown::complex,
                ByteBufCodecs.BOOL, Shown::refused,
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), Shown::reached,
                Mark.STREAM_CODEC.apply(ByteBufCodecs.list()), Shown::marks,
                Fire.STREAM_CODEC.apply(ByteBufCodecs.list()), Shown::fires,
                ByteBufCodecs.VAR_INT, Shown::secondsLeft,
                Shown::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** The rehearsal is over. */
    public record End() implements CustomPacketPayload
    {
        public static final Type<End> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rune_rehearsal_end"));

        public static final StreamCodec<RegistryFriendlyByteBuf, End> STREAM_CODEC = StreamCodec.unit(new End());

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private RuneRehearsals()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Shown.TYPE, Shown.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(End.TYPE, End.STREAM_CODEC);
        ServerTickEvents.END_SERVER_TICK.register(RuneRehearsals::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> REHEARSING.clear());
    }

    /**
     * Starts a rehearsal of these runes, laid as the graph joins them: one face rune, or a tablet's whole complex.
     */
    public static boolean start(ServerPlayer player, BlockPos table, List<Rune> runes, ComplexGraph graph, boolean tablet)
    {
        if (runes.isEmpty())
            return false;
        var level = player.level();
        REHEARSING.put(player.getUUID(), new Rehearsal(level.dimension(), table.immutable(), List.copyOf(runes), graph, tablet, level.getGameTime(), null,
                Long.MIN_VALUE));
        ServerPlayNetworking.send(player, new Shown(Optional.empty(), false, List.of(), List.of(), List.of(), LASTS_TICKS / 20));
        return true;
    }

    public static boolean rehearsing(ServerPlayer player)
    {
        return REHEARSING.containsKey(player.getUUID());
    }

    public static void stop(ServerPlayer player)
    {
        if (REHEARSING.remove(player.getUUID()) != null)
            ServerPlayNetworking.send(player, new End());
    }

    private static void tick(MinecraftServer server)
    {
        if (REHEARSING.isEmpty() || server.getTickCount() % LOOK_TICKS != 0)
            return;
        for (var uuid : List.copyOf(REHEARSING.keySet()))
        {
            var rehearsal = REHEARSING.get(uuid);
            var player = server.getPlayerList().getPlayer(uuid);
            if (player == null)
            {
                REHEARSING.remove(uuid);
                continue;
            }
            var level = player.level();
            long now = level.getGameTime();
            if (over(player, rehearsal, now))
            {
                stop(player);
                continue;
            }
            look(player, level, rehearsal, now);
        }
    }

    private static boolean over(ServerPlayer player, Rehearsal rehearsal, long now)
    {
        return player.level().dimension() != rehearsal.dimension()
                || now - rehearsal.startedAt() > LASTS_TICKS
                || now < rehearsal.startedAt()
                || player.isShiftKeyDown()
                || player.position().distanceTo(Vec3.atCenterOf(rehearsal.table())) > ROAM
                || now - rehearsal.startedAt() > SETTLE_TICKS && player.containerMenu != player.inventoryMenu;
    }

    private static void look(ServerPlayer player, ServerLevel level, Rehearsal rehearsal, long now)
    {
        var hit = player.pick(player.blockInteractionRange(), 1, false);
        RuneFace face = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? new RuneFace(block.getBlockPos().immutable(),
                block.getDirection()) : null;
        if (Objects.equals(face, rehearsal.shown()) && now - rehearsal.shownAt() < REFRESH_TICKS)
            return;
        REHEARSING.put(player.getUUID(), rehearsal.showing(face, now));
        int secondsLeft = (int) Math.max(0, (LASTS_TICKS - (now - rehearsal.startedAt())) / 20);
        if (face == null)
        {
            ServerPlayNetworking.send(player, new Shown(Optional.empty(), false, List.of(), List.of(), List.of(), secondsLeft));
            return;
        }
        ServerPlayNetworking.send(player, shown(level, rehearsal, face, secondsLeft));
    }

    /**
     * Laid as {@link FaceInscribing} or {@link ComplexInscribing} would lay it from this face, and what each rune would reach from where it lies.
     */
    private static Shown shown(ServerLevel level, Rehearsal rehearsal, RuneFace start, int secondsLeft)
    {
        var graph = rehearsal.graph();
        ComplexLayout layout;
        if (rehearsal.tablet())
            layout = ComplexLayout.solve(graph, ComplexSurfaces.around(level, start.block(), ComplexLayout.Reach.DEFAULT.steps()), start);
        else
        {
            int span = graph.span(0);
            layout = ComplexLayout.solve(graph, ComplexSurfaces.around(level, start.block(), span), start, new ComplexLayout.Reach(0, span + 1));
        }
        var complex = LaidComplex.of(-1, rehearsal.runes(), graph, layout);
        if (!layout.complete())
            return new Shown(Optional.of(complex), true, List.of(), List.of(), List.of(), secondsLeft);

        var carrier = rehearsal.tablet() ? RuneCarrier.COMPLEX_NODE : RuneCarrier.FACE;
        boolean inVoid = VoidGrafts.isVoid(level.dimension());
        var reached = new ArrayList<BlockPos>();
        var marks = new ArrayList<Mark>();
        var fires = new ArrayList<Fire>();
        for (int index = 0; index < complex.nodes().size(); index++)
        {
            var node = complex.nodes().get(index);
            var rune = node.rune();
            var cast = RuneEffects.resolveLaid(rune, carrier);
            if (cast == null)
                continue;
            var place = FaceRunes.Place.of(node);
            var aimsAt = rune.single(GlyphRole.TARGET).orElse(null);
            var hit = List.<BlockPos>of();
            if (aimsAt == Glyph.BLOCK)
            {
                var own = new HashSet<BlockPos>();
                node.faces().forEach(covered -> own.add(covered.block()));
                hit = WorldVerbs.reachedBlocks(level, cast, place.block().relative(place.facing()), place.facing(), own);
                reached.addAll(hit);
            }
            var trigger = rune.single(GlyphRole.TRIGGER).orElse(null);
            var tempering = RuneTempering.of(cast, inVoid);
            marks.addAll(marks(cast, tempering, trigger, aimsAt, place.middle(), place.out()));
            var from = place.middle().add(place.normal().scale(FIRE_LIFT));
            fires.add(new Fire(index, cast.form().ordinal(), from, place.normal(), shownReach(level, cast, tempering, from, place.normal()),
                    RuneCasting.rgb(cast.element()), RuneCasting.character(cast.element()), RuneOutcome.reach(cast, tempering).waits(), 0, Optional.empty(), 0,
                    List.copyOf(hit)));
        }
        return new Shown(Optional.of(complex), false, List.copyOf(reached), List.copyOf(marks), timed(fires, complex), secondsLeft);
    }

    /** Out from the face, so what leaves it isn't hidden in the stone. */
    private static final double FIRE_LIFT = 0.05;

    /**
     * How far a rune's form shows: a Bolt, Beam or Chain as far as it runs before a wall stops it, a Burst, Gullet or Ward as wide as it opens.
     */
    private static float shownReach(ServerLevel level, RuneEffects.Cast cast, RuneTempering tempering, Vec3 from, Vec3 dir)
    {
        var reach = RuneOutcome.reach(cast, tempering);
        return switch (cast.form())
        {
            case BOLT, BEAM, CHAIN ->
            {
                var end = from.add(dir.scale(reach.reach()));
                var wall = level.clip(new ClipContext(from.add(dir.scale(0.1)), end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
                yield (float) (wall.getType() == HitResult.Type.BLOCK ? from.distanceTo(wall.getLocation()) : reach.reach());
            }
            case BURST, GULLET, WARD -> (float) reach.radius();
            default -> (float) RuneBalance.FACE_TOUCH_REACH;
        };
    }

    /**
     * When each rune fires in the loop: those that wake on their own at once, and those woken along a link of the complex once a message from what feeds
     * them has run its length, after the feeding rune's form lands: the first message for an Answer, the last for a Concord. A rune nothing wakes doesn't fire.
     */
    static List<Fire> timed(List<Fire> fires, LaidComplex complex)
    {
        var byNode = new HashMap<Integer, Fire>();
        var answering = new HashSet<Integer>();
        for (var fire : fires)
        {
            // A node with no trigger glyph answers, as the laid complex has it
            if (ComplexRules.answering(complex.nodes().get(fire.node()).rune()))
                answering.add(fire.node());
            else
                byNode.put(fire.node(), withDelay(fire, WAKE_TICKS, Optional.empty(), 0));
        }
        // Each pass wakes what the runes already timed feed; a complex holds few enough runes that passes as many as its runes settle it
        for (int pass = 0; pass < complex.nodes().size() && !answering.isEmpty(); pass++)
        {
            for (var node : List.copyOf(answering))
            {
                var fire = fires.stream().filter(candidate -> candidate.node() == node).findFirst().orElseThrow();
                boolean concord = ComplexRules.trigger(complex.nodes().get(node).rune()) == Glyph.CONCORD;
                var feeding = complex.lines().stream().filter(line -> line.to() == node).toList();
                if (feeding.isEmpty())
                {
                    answering.remove(node);
                    continue;
                }
                int wakes = concord ? Integer.MIN_VALUE : Integer.MAX_VALUE;
                LaidComplex.Line by = null;
                boolean ready = true;
                for (var line : feeding)
                {
                    var source = byNode.get(line.from());
                    if (source == null)
                    {
                        if (concord)
                            ready = false;
                        continue;
                    }
                    int arrives = source.landsAt() + Math.max(LEAST_FEED, line.faces().size());
                    if (concord ? arrives > wakes : arrives < wakes)
                    {
                        wakes = arrives;
                        by = line;
                    }
                }
                if (!ready || by == null)
                    continue;
                var source = byNode.get(by.from());
                byNode.put(node, withDelay(fire, wakes, Optional.of(source.from()), wakes - source.landsAt()));
                answering.remove(node);
            }
        }
        return byNode.values().stream().sorted(Comparator.comparingInt(Fire::node)).toList();
    }

    private static Fire withDelay(Fire fire, int delay, Optional<Vec3> fedFrom, int feed)
    {
        return new Fire(fire.node(), fire.form(), fire.from(), fire.dir(), fire.reach(), fire.rgb(), fire.glyph(), fire.waits(), delay, fedFrom, feed, fire.reached());
    }

    /**
     * The rings a laid rune shows: how near a creature must come to wake it, for the triggers that sense one, and how far its form acts from it. A rune that
     * names a block shows the blocks instead, and one that names items the room it gathers them from.
     */
    static List<Mark> marks(RuneEffects.Cast cast, RuneTempering tempering, @Nullable Glyph trigger, @Nullable Glyph aimsAt, Vec3 middle, Vec3 out)
    {
        int rgb = RuneCasting.rgb(cast.element());
        var marks = new ArrayList<Mark>();
        double wakes = trigger == null ? 0 : switch (trigger)
        {
            case APPROACH -> RuneBalance.APPROACH_RADIUS;
            case HARM -> RuneBalance.HARM_RADIUS;
            case GAZE -> RuneBalance.GAZE_RANGE;
            // Those that answer no one in particular go at whoever stands in front
            case SIGNAL, TIDE, REST, CHANGE -> aimsAt == null ? RuneBalance.FACE_SIGNAL_REACH : 0;
            default -> 0;
        };
        if (wakes > 0)
            marks.add(new Mark(WAKES, middle, (float) wakes, rgb));
        if (aimsAt == Glyph.ITEM)
        {
            marks.add(new Mark(ACTS, out, (float) RuneBalance.TARGET_ITEM_RADIUS, rgb));
            return marks;
        }
        if (aimsAt != null)
            return marks;
        var reach = RuneOutcome.reach(cast, tempering);
        double acts = switch (cast.form())
        {
            case TOUCH -> RuneBalance.FACE_TOUCH_REACH;
            case BURST, GULLET, WARD -> reach.radius();
            default -> 0;
        };
        if (acts > 0)
            marks.add(new Mark(ACTS, out, (float) acts, rgb));
        return marks;
    }
}
