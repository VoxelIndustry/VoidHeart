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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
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
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexSurfaces;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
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
     * What the player's aim shows: the ghost, if they look at a face, red where it didn't fit; the blocks it would act on; its reach.
     */
    public record Shown(Optional<LaidComplex> complex, boolean refused, List<BlockPos> reached, List<Mark> marks, int secondsLeft)
            implements CustomPacketPayload
    {
        public static final Type<Shown> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rune_rehearsal"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Shown> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(LaidComplex.STREAM_CODEC), Shown::complex,
                ByteBufCodecs.BOOL, Shown::refused,
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), Shown::reached,
                Mark.STREAM_CODEC.apply(ByteBufCodecs.list()), Shown::marks,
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
        ServerPlayNetworking.send(player, new Shown(Optional.empty(), false, List.of(), List.of(), LASTS_TICKS / 20));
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
            ServerPlayNetworking.send(player, new Shown(Optional.empty(), false, List.of(), List.of(), secondsLeft));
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
            return new Shown(Optional.of(complex), true, List.of(), List.of(), secondsLeft);

        var carrier = rehearsal.tablet() ? RuneCarrier.COMPLEX_NODE : RuneCarrier.FACE;
        boolean inVoid = VoidGrafts.isVoid(level.dimension());
        var reached = new ArrayList<BlockPos>();
        var marks = new ArrayList<Mark>();
        for (var node : complex.nodes())
        {
            var rune = node.rune();
            var cast = RuneEffects.resolveLaid(rune, carrier);
            if (cast == null)
                continue;
            var place = FaceRunes.Place.of(node);
            var aimsAt = rune.single(GlyphRole.TARGET).orElse(null);
            if (aimsAt == Glyph.BLOCK)
            {
                var own = new HashSet<BlockPos>();
                node.faces().forEach(covered -> own.add(covered.block()));
                reached.addAll(WorldVerbs.reachedBlocks(level, cast, place.block().relative(place.facing()), place.facing(), own));
            }
            var trigger = rune.single(GlyphRole.TRIGGER).orElse(null);
            marks.addAll(marks(cast, RuneTempering.of(cast, inVoid), trigger, aimsAt, place.middle(), place.out()));
        }
        return new Shown(Optional.of(complex), false, List.copyOf(reached), List.copyOf(marks), secondsLeft);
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
