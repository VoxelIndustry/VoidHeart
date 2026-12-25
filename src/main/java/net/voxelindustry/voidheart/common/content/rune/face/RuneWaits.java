package net.voxelindustry.voidheart.common.content.rune.face;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphReading;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RunePayment;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexRules;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Tells a player looking at a laid rune of theirs, of their covenant's or of a ruin's, what it is waiting for, in one line over the hotbar. The client asks as the
 * player looks, and only then is the reason worked out, from the world as it stands and from what the rune's last try found, so idle runes cost nothing.
 */
public final class RuneWaits
{
    /** How much further than their reach a player may ask from, for what they moved since looking. */
    private static final double SLACK = 2;

    /** A player asking what the rune on this face waits for. */
    public record Ask(BlockPos block, Direction facing) implements CustomPacketPayload
    {
        public static final Type<Ask> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rune_wait"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ask> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Ask::block,
                Direction.STREAM_CODEC, Ask::facing, Ask::new);

        @Override
        public Type<Ask> type()
        {
            return TYPE;
        }
    }

    private RuneWaits()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.serverboundPlay().register(Ask.TYPE, Ask.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Ask.TYPE, (payload, context) -> answer(context.player(), payload));
    }

    private static void answer(ServerPlayer player, Ask ask)
    {
        if (player.isSpectator() || !player.isWithinBlockInteractionRange(ask.block(), SLACK))
            return;
        var level = player.level();
        var laid = LaidComplexes.get(level);
        var graved = laid.gravedOn(new RuneFace(ask.block(), ask.facing()));
        var power = graved == null ? null : laid.power(graved.complex().id());
        if (power == null || !power.ruined() && !player.isCreative() && !Covenants.allied(level.getServer(), power.owner(), player.getUUID()))
            return;
        // Anyone may come upon a ruin's, but only one who has studied the glyphs reads them
        if (power.ruined() && !player.isCreative() && !Knowledge.hasCompleted(level.getServer(), player.getUUID(), GlyphReading.LEY_GLYPHS))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".rune.carving.unread"));
            return;
        }
        var line = line(level, graved.complex(), graved.node(), power);
        if (line != null)
            player.sendOverlayMessage(line);
    }

    /** What a rune waits for, or null for one that does nothing at all. */
    public static @Nullable Component line(ServerLevel level, LaidComplex complex, int n, FacePower power)
    {
        var node = complex.nodes().get(n);
        var cast = RuneEffects.resolveLaid(node.rune(), RuneCarrier.COMPLEX_NODE);
        if (cast == null)
            return null;
        var wait = wait(level, complex, n, power, cast);
        if (wait == null)
        {
            var trigger = ComplexRules.trigger(node.rune());
            return Component.translatable(RuneWait.trigger(trigger, node.rune().single(GlyphRole.TARGET).isPresent(), cast.gives()),
                    Component.translatable(trigger.translationKey()));
        }
        return switch (wait)
        {
            case STARVED -> Component.translatable(wait.key(), Component.translatable(cast.element().translationKey()));
            case NOTHING_KEYED -> Component.translatable(wait.key(), new ItemStack(BuiltInRegistries.ITEM.getValue(node.key())).getHoverName());
            default -> Component.translatable(wait.key());
        };
    }

    /** What stands in a rune's way, or null when it only waits for its trigger. */
    static @Nullable RuneWait wait(ServerLevel level, LaidComplex complex, int n, FacePower power, RuneEffects.Cast cast)
    {
        // Looking into a chunk that doesn't tick could load it, so nothing past this reads one
        if (!FaceRunes.awake(level, complex))
            return RuneWait.ASLEEP;
        var node = complex.nodes().get(n);
        var rune = node.rune();
        var place = FaceRunes.Place.of(node);
        var trigger = ComplexRules.trigger(rune);
        if (trigger == Glyph.TREAD && place.facing() != Direction.UP)
            return RuneWait.UPRIGHT;
        if (ends(complex, n))
            return fedFull(level, complex, n) ? RuneWait.FULL_HERE : RuneWait.END;
        if (cast.element() == Glyph.VOID && !RunePayment.voidReaches(level, place.block()))
            return RuneWait.VOID_FAR;
        if (RuneBalance.corruption(rune) > 0 && level.getServer().getPlayerList().getPlayer(power.owner()) == null)
            return RuneWait.OWNER_AWAY;
        if (!FaceRunes.canPay(level, power, node))
        {
            if (!Tending.paidInItems(rune))
                return RuneWait.STARVED;
            return Carrying.storage(level, place.carrying()) == null ? RuneWait.NO_CONTAINER : RuneWait.EMPTY_CONTAINER;
        }
        var watch = FaceRunes.watch(level, complex.id(), n);
        var target = rune.single(GlyphRole.TARGET).orElse(null);
        if (target == null)
        {
            if (watch.failed && !FaceRunes.findsSomeone(level, complex, n, power, cast, place))
                return RuneWait.NOBODY;
        }
        // What an answering rune acts on is told by the rune upstream, so until that one has woken it there is nothing to look at
        else if (watch.failed || !ComplexRules.answering(rune))
        {
            var found = obstacle(level, complex, n, cast, target, place, watch.failedAt);
            if (found != null && (watch.failed || found.standing()))
                return found == RuneWait.NOTHING && node.key() != null ? RuneWait.NOTHING_KEYED : found;
        }
        if (!FaceTriggers.rested(level.getGameTime(), watch.readyAt))
            return RuneWait.RESTING;
        return trigger == Glyph.SIGNAL && watch.signalled && !watch.rose ? RuneWait.SIGNAL_HELD : null;
    }

    /** Whether a rune is where a line ends: one that would carry items on but has no edge out, fed only by runes that carry. */
    private static boolean ends(LaidComplex complex, int n)
    {
        var rune = complex.nodes().get(n).rune();
        if (!ComplexRules.carries(rune) || !ComplexRules.answering(rune) || rune.single(GlyphRole.TARGET).orElse(null) != Glyph.ITEM
            || complex.lines().stream().anyMatch(line -> line.from() == n && line.to() >= 0))
            return false;
        var upstream = upstream(complex, n);
        return !upstream.isEmpty() && upstream.stream().allMatch(from -> ComplexRules.carries(complex.nodes().get(from).rune()));
    }

    /** Whether a rune carrying here finds every container it carries to full, this one among those that would take what it carries. */
    private static boolean fedFull(ServerLevel level, LaidComplex complex, int n)
    {
        var here = FaceRunes.Place.of(complex.nodes().get(n)).carrying();
        if (Carrying.storage(level, here) == null)
            return false;
        for (int from : upstream(complex, n))
        {
            var rune = complex.nodes().get(from).rune();
            var cast = RuneEffects.resolveLaid(rune, RuneCarrier.COMPLEX_NODE);
            var watch = FaceRunes.watch(level, complex.id(), from);
            var target = rune.single(GlyphRole.TARGET).orElseThrow();
            var place = FaceRunes.Place.of(complex.nodes().get(from));
            if (cast != null && (watch.failed || !ComplexRules.answering(rune))
                && obstacle(level, complex, from, cast, target, place, watch.failedAt) == RuneWait.FULL
                && (target != Glyph.ITEM || fullOf(level, place.carrying(), here)))
                return true;
        }
        return false;
    }

    /** Whether a container takes some of what another gives up but has no room for any, rather than being keyed to other things. */
    private static boolean fullOf(ServerLevel level, Carrying.Place source, Carrying.Place into)
    {
        var from = Carrying.storage(level, source);
        return from != null && Carrying.refusal(level, Carrying.offered(from, source), List.of(into), source) == RuneWait.FULL;
    }

    private static List<Integer> upstream(LaidComplex complex, int n)
    {
        return complex.lines().stream().filter(line -> line.to() == n && line.from() >= 0).map(LaidComplex.Line::from).distinct().toList();
    }

    /**
     * What would keep a rune acting on blocks or items from doing anything if it woke now, found without touching any of them, or null when it would act.
     *
     * @param aimedAt what the rune upstream touched when this one last found nothing, or null for one its own trigger wakes
     */
    private static @Nullable RuneWait obstacle(ServerLevel level, LaidComplex complex, int n, RuneEffects.Cast cast, Glyph target, FaceRunes.Place place,
                                               @Nullable Touched aimedAt)
    {
        var node = complex.nodes().get(n);
        var own = new HashSet<BlockPos>();
        node.faces().forEach(face -> own.add(face.block()));
        var to = FaceRunes.destinations(complex, n);
        if (to.isEmpty())
            to = List.of(place.carrying());
        boolean carries = ComplexRules.carries(node.rune());
        if (target == Glyph.ITEM)
        {
            if (carries && cast.element() == Glyph.SUFFERING && aimedAt == null)
            {
                var here = place.carrying();
                var from = Carrying.storage(level, here);
                if (from != null && to.stream().anyMatch(other -> !other.equals(here)))
                {
                    var kinds = Carrying.offered(from, here);
                    var held = kinds.isEmpty() ? RuneWait.EMPTY_CONTAINER : Carrying.refusal(level, kinds, to, here);
                    // It lifts what lies before it when its container gives nothing
                    return held == null || !WorldVerbs.reachedItems(level, cast, place.front(), place.out(), place.facing(), place.key()).isEmpty() ? null : held;
                }
            }
            boolean any;
            if (aimedAt == null)
                any = !WorldVerbs.reachedItems(level, cast, place.front(), place.out(), place.facing(), place.key()).isEmpty();
            else if (aimedAt.carried())
                any = aimedAt.dropped().stream().anyMatch(dropped -> dropped.place().equals(place.carrying()) && dropped.item().isAlive()
                                                                     && RuneKeys.admits(place.key(), dropped.item().getItem())
                                                                     && WorldVerbs.acts(level, cast, dropped.item().getItem()));
            else
                any = FaceRunes.itemsNear(level, aimedAt).stream().anyMatch(item -> RuneKeys.admits(place.key(), item.getItem())
                                                                                    && WorldVerbs.acts(level, cast, item.getItem()));
            return any ? null : RuneWait.NOTHING;
        }
        if (Tending.paidInItems(node.rune()))
            return Tending.reached(level, cast, aimedAt == null ? null : FaceRunes.blocksOf(aimedAt), place.fronts(), place.facing(), own, place.carrying()).isEmpty()
                   ? RuneWait.NOTHING : null;
        var blocks = aimedAt == null ? WorldVerbs.reachedBlocks(level, cast, place.fronts(), place.facing(), own, place.key())
                                     : WorldVerbs.reachedFrom(level, cast, FaceRunes.blocksOf(aimedAt), place.facing(), own, place.key());
        if (blocks.isEmpty())
            return RuneWait.NOTHING;
        if (!carries)
            return null;
        if (cast.element() == Glyph.SUFFERING)
            return Carrying.roomFor(level, blocks.getFirst(), to, place.carrying()) ? null : RuneWait.FULL;
        return to.stream().anyMatch(other -> Carrying.open(level, other)) ? null : RuneWait.BLOCKED;
    }
}
