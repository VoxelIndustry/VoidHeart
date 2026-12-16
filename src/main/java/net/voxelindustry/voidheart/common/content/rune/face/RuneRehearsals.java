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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.content.rune.FormDelivery;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Glyphs;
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
    /** The box a rune's form gathers items from, where it is no ring: in front of a Touch, along a Bolt's or a Beam's open line. */
    public static final int ROOM  = 2;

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
     * A ring on the ground around a point, as far as the rune wakes or acts, or for a {@link #ROOM} a box this size around it.
     */
    public record Mark(int kind, Vec3 centre, float radius, int rgb, Vec3 size)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Mark> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Mark::kind,
                Vec3.STREAM_CODEC, Mark::centre,
                ByteBufCodecs.FLOAT, Mark::radius,
                ByteBufCodecs.INT, Mark::rgb,
                Vec3.STREAM_CODEC, Mark::size,
                Mark::new);

        public Mark(int kind, Vec3 centre, float radius, int rgb)
        {
            this(kind, centre, radius, rgb, Vec3.ZERO);
        }

        static Mark room(AABB box, int rgb)
        {
            return new Mark(ROOM, box.getCenter(), 0, rgb, new Vec3(box.getXsize(), box.getYsize(), box.getZsize()));
        }
    }

    /**
     * One rune of what is rehearsed firing, as the rehearsal plays it on a loop.
     *
     * @param node     which rune of the complex
     * @param form     the form glyph's id in the registry, see Glyphs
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
            return Glyphs.byRawId(form);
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
        return switch (form.delivery())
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
        return switch (form.delivery())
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
        // Nothing shown yet is always shown, before the sentinel's subtraction could overflow into a refresh that never comes
        if (rehearsal.shownAt() != Long.MIN_VALUE && Objects.equals(face, rehearsal.shown()) && now - rehearsal.shownAt() < REFRESH_TICKS)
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
        {
            // With no room for even the first rune its ghost would be empty, so it shows the square that rune would cover, as graving it does
            if (complex.nodes().isEmpty())
                complex = new LaidComplex(-1, List.of(new LaidComplex.Node(rehearsal.runes().getFirst(), FaceInscribing.square(start, graph.span(0)))), List.of());
            return new Shown(Optional.of(complex), true, List.of(), List.of(), List.of(), secondsLeft);
        }

        var carrier = rehearsal.tablet() ? RuneCarrier.COMPLEX_NODE : RuneCarrier.FACE;
        boolean inVoid = VoidGrafts.isVoid(level.dimension());
        var marks = new ArrayList<Mark>();
        var fires = new ArrayList<Fire>();
        var hits = upstreamHits(level, complex, carrier);
        var reached = new ArrayList<BlockPos>();
        for (int index = 0; index < complex.nodes().size(); index++)
        {
            var node = complex.nodes().get(index);
            var rune = node.rune();
            var cast = RuneEffects.resolveLaid(rune, carrier);
            if (cast == null)
                continue;
            var place = FaceRunes.Place.of(node);
            var aimsAt = rune.single(GlyphRole.TARGET).orElse(null);
            var hit = hits.getOrDefault(index, List.of());
            for (var pos : hit)
                if (!reached.contains(pos))
                    reached.add(pos);
            var trigger = rune.single(GlyphRole.TRIGGER).orElse(null);
            var tempering = RuneTempering.of(cast, inVoid);
            // A node answering another that names a target acts on what that one touched, not on what lies in front of it, so it shows no reach of its own
            if (aimsAt == null || !fed(complex, index))
            {
                var room = aimsAt == Glyph.ITEM ? itemRoom(level, cast, place) : null;
                // A Ward settles on the ground under its face, as it does laid
                var acting = cast.form().delivery() == FormDelivery.WARD && aimsAt == null ? FaceRunes.ground(level, place) : place.out();
                marks.addAll(marks(cast, tempering, trigger, aimsAt, place.middle(), acting, room));
            }
            var from = place.middle().add(place.normal().scale(FIRE_LIFT));
            fires.add(new Fire(index, Glyphs.rawId(cast.form()), from, place.normal(), shownReach(level, cast, tempering, from, place.normal(), hit),
                    RuneCasting.rgb(cast.element()), RuneCasting.character(cast.element()), RuneOutcome.reach(cast, tempering).waits(), 0, Optional.empty(), 0,
                    List.copyOf(hit)));
        }
        return new Shown(Optional.of(complex), false, List.copyOf(reached), List.copyOf(marks), timed(fires, complex), secondsLeft);
    }

    /**
     * Where a rune naming items gathers them, as {@link WorldVerbs#reachedItems} looks: in front of it for a Touch, along the open line ahead for a Bolt or a
     * Beam, and around its front on every side but behind its face for the rest.
     */
    private static AABB itemRoom(ServerLevel level, RuneEffects.Cast cast, FaceRunes.Place place)
    {
        var facing = place.facing();
        var front = place.front();
        return switch (cast.form().delivery())
        {
            case TOUCH -> front;
            case BOLT, BEAM -> front.expandTowards(place.normal().scale(WorldVerbs.openAhead(level, BlockPos.containing(front.getCenter()), facing)));
            default -> WorldVerbs.burstItemReach(front, facing);
        };
    }

    /** Whether a rune answers another along a line of the complex, so that one wakes it and hands it what it touched. */
    private static boolean fed(LaidComplex complex, int node)
    {
        return ComplexRules.answering(complex.nodes().get(node).rune()) && complex.lines().stream().anyMatch(line -> line.to() == node);
    }

    /**
     * The blocks each rune naming blocks acts on: those its own form reaches from its face, or for one answering another, those the one feeding it reached,
     * as a laid complex hands them on along its lines. What the first did to them, ice frozen from water, is not foreseen: only where.
     */
    private static Map<Integer, List<BlockPos>> upstreamHits(ServerLevel level, LaidComplex complex, RuneCarrier carrier)
    {
        var hits = new HashMap<Integer, List<BlockPos>>();
        var waiting = new HashSet<Integer>();
        for (int index = 0; index < complex.nodes().size(); index++)
        {
            var node = complex.nodes().get(index);
            var cast = RuneEffects.resolveLaid(node.rune(), carrier);
            if (cast == null || node.rune().single(GlyphRole.TARGET).orElse(null) != Glyph.BLOCK)
                continue;
            if (fed(complex, index))
            {
                waiting.add(index);
                continue;
            }
            hits.put(index, reached(level, node, cast, null));
        }
        // Handed on down the lines, a pass per rune at most, each spreading its own form from what the one feeding it reached
        for (int pass = 0; pass < complex.nodes().size() && !waiting.isEmpty(); pass++)
            for (var node : List.copyOf(waiting))
                for (var line : complex.lines())
                    if (line.to() == node && hits.containsKey(line.from()))
                    {
                        var laid = complex.nodes().get(node);
                        hits.put(node, reached(level, laid, RuneEffects.resolveLaid(laid.rune(), carrier), hits.get(line.from())));
                        waiting.remove(node);
                        break;
                    }
        return hits;
    }

    /** The blocks one rune naming blocks reaches, from its faces or from what a rune upstream reached; for a tending rune, where it would plant too. */
    private static List<BlockPos> reached(ServerLevel level, LaidComplex.Node node, RuneEffects.Cast cast, @Nullable List<BlockPos> aimed)
    {
        var place = FaceRunes.Place.of(node);
        var own = new HashSet<BlockPos>();
        node.faces().forEach(covered -> own.add(covered.block()));
        if (Tending.paidInItems(node.rune()))
            return Tending.reached(level, cast, aimed, place.fronts(), place.facing(), own, place.carrying());
        return aimed == null ? WorldVerbs.reachedBlocks(level, cast, place.fronts(), place.facing(), own, place.key())
                             : WorldVerbs.reachedFrom(level, cast, aimed, place.facing(), own, place.key());
    }

    /** Out from the face, so what leaves it isn't hidden in the stone. */
    private static final double FIRE_LIFT = 0.05;

    /**
     * How far a rune's form shows: a Bolt, Beam or Chain as far as it runs before a wall stops it, a Burst, Gullet or Ward as wide as it opens.
     */
    private static float shownReach(ServerLevel level, RuneEffects.Cast cast, RuneTempering tempering, Vec3 from, Vec3 dir, List<BlockPos> hit)
    {
        var reach = RuneOutcome.reach(cast, tempering);
        // A rune naming blocks runs as far as the farthest block it reaches, past what it acts on, which stops a creature's line
        if (!hit.isEmpty() && (cast.form().delivery() == FormDelivery.BOLT || cast.form().delivery() == FormDelivery.BEAM))
        {
            double farthest = 0;
            for (var pos : hit)
                farthest = Math.max(farthest, Vec3.atCenterOf(pos).subtract(from).dot(dir) + 0.5);
            return (float) farthest;
        }
        return switch (cast.form().delivery())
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
        // Each pass wakes what the runes already timed feed, and wakes again sooner one a message reaches sooner by another way, as the first message to arrive
        // is the one it answers; a complex holds few enough runes that passes as many as its runes, and one more, settle it
        boolean changed = true;
        for (int pass = 0; pass <= complex.nodes().size() && changed; pass++)
        {
            changed = false;
            for (var node : answering)
            {
                var fire = fires.stream().filter(candidate -> candidate.node() == node).findFirst().orElseThrow();
                boolean concord = ComplexRules.trigger(complex.nodes().get(node).rune()) == Glyph.CONCORD;
                var feeding = complex.lines().stream().filter(line -> line.to() == node).toList();
                if (feeding.isEmpty())
                    continue;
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
                var timed = byNode.get(node);
                if (timed != null && timed.delay() == wakes)
                    continue;
                var source = byNode.get(by.from());
                byNode.put(node, withDelay(fire, wakes, Optional.of(source.from()), wakes - source.landsAt()));
                changed = true;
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
        return marks(cast, tempering, trigger, aimsAt, middle, out, null);
    }

    /**
     * @param out  where the form acts around: out from the face, or under it for a Ward
     * @param room where a rune naming items gathers them, which a Touch, Bolt or Beam shows as a box rather than a ring
     */
    static List<Mark> marks(RuneEffects.Cast cast, RuneTempering tempering, @Nullable Glyph trigger, @Nullable Glyph aimsAt, Vec3 middle, Vec3 out,
                            @Nullable AABB room)
    {
        int rgb = RuneCasting.rgb(cast.element());
        var marks = new ArrayList<Mark>();
        double wakes = trigger == null ? 0 : switch (trigger.kind())
        {
            case APPROACH -> RuneBalance.APPROACH_RADIUS;
            case HARM -> RuneBalance.HARM_RADIUS;
            case GAZE -> RuneBalance.GAZE_RANGE;
            // Those that answer no one in particular go at whoever stands in front
            case SIGNAL, TIDE, REST, CHANGE, TILTH -> aimsAt == null ? RuneBalance.FACE_SIGNAL_REACH : 0;
            case null, default -> 0;
        };
        if (wakes > 0)
            marks.add(new Mark(WAKES, middle, (float) wakes, rgb));
        if (aimsAt == Glyph.ITEM)
        {
            var form = cast.form();
            boolean line = form.delivery() == FormDelivery.TOUCH || form.delivery() == FormDelivery.BOLT || form.delivery() == FormDelivery.BEAM;
            if (room != null)
                marks.add(Mark.room(room, rgb));
            else
                marks.add(new Mark(ACTS, out, line ? (float) RuneBalance.TARGET_ITEM_RADIUS : RuneBalance.TARGET_ITEM_BURST_BLOCKS + 0.5F, rgb));
            return marks;
        }
        if (aimsAt != null)
            return marks;
        var reach = RuneOutcome.reach(cast, tempering);
        double acts = switch (cast.form().delivery())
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
