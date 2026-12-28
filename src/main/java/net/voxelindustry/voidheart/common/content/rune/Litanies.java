package net.voxelindustry.voidheart.common.content.rune;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.LOGGER;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The litanies, from data/voidheart/voidheart/litany, each naming by its id the code it runs. A rune whose arrangement is a litany its holder knows answers as
 * that litany; to anyone else it stays an ordinary rune. A player knows a litany they were taught, or one a research they finished teaches. Each client is
 * told which litanies its player knows, so a staff answers a click and names its litany the same way on both sides.
 */
public final class Litanies
{
    public static final ResourceKey<Registry<Litany>> REGISTRY = ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MODID, "litany"));

    private static final int RECHECK_TICKS = 20;

    private static final Map<Identifier, LitanyCast> CASTS = new HashMap<>();
    /** Litanies that answer only from a Graven Mark in flesh, which a staff refuses to cast. */
    private static final Set<Identifier>             GRAVEN = new HashSet<>();

    /** What a staff holding a graven litany does: nothing, telling its caster why. */
    private static final LitanyCast GRAVEN_CAST = new LitanyCast()
    {
        @Override
        public int cost(net.minecraft.world.level.Level level)
        {
            return 0;
        }

        @Override
        public int demand()
        {
            return 0;
        }

        @Override
        public int cooldown()
        {
            return 0;
        }

        @Override
        public void cast(net.minecraft.server.level.ServerLevel level, Player caster, net.minecraft.world.InteractionHand hand)
        {
        }

        @Override
        public String refusal(net.minecraft.server.level.ServerLevel level, Player caster)
        {
            return "graven";
        }
    };

    /**
     * A rune answering as a litany: which, and what it does.
     */
    public record Answer(Identifier id, LitanyCast cast)
    {
    }

    public record Known(List<Identifier> litanies) implements CustomPacketPayload
    {
        public static final Type<Known> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "known_litanies"));

        public static final StreamCodec<ByteBuf, Known> CODEC = Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()).map(Known::new, Known::litanies);

        @Override
        public Type<Known> type()
        {
            return TYPE;
        }
    }

    // What the server last said, on a client
    private static volatile Set<Identifier>    told = Set.of();
    // The arrangements of the litanies with code, from the registries last seen on this side, for what a staff holds where no level is at hand
    private static volatile Map<Identifier, Litany> arrangements = Map.of();
    // What this server last said to each player
    private static final Map<UUID, Set<Identifier>> SENT = new HashMap<>();

    /**
     * Whether an item may take a litany's name on the calling thread, set by the client. Never on an integrated server's thread, which shares what its host was
     * told and would name everyone's items by it.
     */
    public static BooleanSupplier namesItems = () -> false;

    private Litanies()
    {
    }

    public static void register()
    {
        DynamicRegistries.registerSynced(REGISTRY, Litany.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Known.TYPE, Known.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
        {
            SENT.remove(handler.getPlayer().getUUID());
            tell(server, handler.getPlayer().getUUID());
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SENT.remove(handler.getPlayer().getUUID()));
        ServerTickEvents.END_SERVER_TICK.register(Litanies::tickServer);
        ServerLifecycleEvents.SERVER_STARTED.register(server -> remember(server.registryAccess()));
    }

    /**
     * Keeps the litanies' arrangements from these registries: a server's on starting, a client's on joining.
     */
    public static void remember(HolderLookup.Provider registries)
    {
        var found = new HashMap<Identifier, Litany>();
        registries.lookup(REGISTRY).ifPresent(lookup -> lookup.listElements().forEach(entry -> found.put(entry.key().identifier(), entry.value())));
        arrangements = Map.copyOf(found);
        for (var clash : clashes(found))
            LOGGER.warning("Litanies " + clash + " hold the same glyphs; only the first answers");
        for (var id : unjoined(found))
            LOGGER.warning("Litany " + id + "'s touches leave some of its glyphs apart; laid as its page shows, it never answers");
    }

    /**
     * Litanies whose touches don't join all their glyphs, sorted, for warning that the arrangement their page shows and the table lays is no litany.
     */
    static List<Identifier> unjoined(Map<Identifier, Litany> litanies)
    {
        return litanies.entrySet().stream().filter(entry -> !entry.getValue().touchesJoinAll()).map(Map.Entry::getKey).sorted(Litanies::byId).toList();
    }

    /**
     * Litanies holding the same glyphs, each group in the order they are matched, for warning of all but the first never answering: a rune answers by its
     * glyphs alone, however they touch.
     */
    static List<List<Identifier>> clashes(Map<Identifier, Litany> litanies)
    {
        var byArrangement = new java.util.LinkedHashMap<java.util.Set<Glyph>, List<Identifier>>();
        litanies.keySet().stream().sorted(Litanies::byId).forEach(id -> byArrangement.computeIfAbsent(litanies.get(id).glyphs(), any -> new java.util.ArrayList<>()).add(id));
        return byArrangement.values().stream().filter(ids -> ids.size() > 1).toList();
    }

    private static int byId(net.minecraft.core.Holder.Reference<Litany> one, net.minecraft.core.Holder.Reference<Litany> other)
    {
        return byId(one.key().identifier(), other.key().identifier());
    }

    /** The mod's own first, then by id. */
    static int byId(Identifier one, Identifier other)
    {
        boolean ownOne = one.getNamespace().equals(MODID);
        boolean ownOther = other.getNamespace().equals(MODID);
        if (ownOne != ownOther)
            return ownOne ? -1 : 1;
        return one.toString().compareTo(other.toString());
    }

    /**
     * The most a cast of a litany this rune is draws, whoever holds it, or 0 when it is no litany.
     */
    public static int demand(Rune rune)
    {
        int most = 0;
        for (var entry : arrangements.entrySet())
        {
            var cast = CASTS.get(entry.getKey());
            if (cast != null && entry.getValue().matches(rune))
                most = Math.max(most, cast.demand());
        }
        return most;
    }

    /**
     * Names the code a litany of this id runs.
     */
    public static void cast(Identifier litany, LitanyCast cast)
    {
        CASTS.put(litany, cast);
    }

    /**
     * Makes the litany of this id one that answers only from a Graven Mark in flesh, whatever that mark's trigger, and never casts.
     */
    public static void graven(Identifier litany)
    {
        cast(litany, GRAVEN_CAST);
        GRAVEN.add(litany);
    }

    public static boolean isGraven(Identifier litany)
    {
        return GRAVEN.contains(litany);
    }

    /**
     * The graven litany a mark answers as for whoever bears it, known to them through their research, or null when it is an ordinary mark to them.
     */
    public static @Nullable Identifier gravenAs(MinecraftServer server, UUID bearer, Rune mark)
    {
        if (GRAVEN.isEmpty())
            return null;
        var answer = matching(server.registryAccess(), mark, RuneCarrier.BODY,
                id -> KnowledgeState.get(server).of(bearer).knowsLitany(id, Knowledge.tree(server.registryAccess())));
        return answer == null ? null : answer.id();
    }

    /**
     * The litany a rune answers as for its holder on a carrier, or null when it is an ordinary rune to them.
     */
    public static @Nullable Answer answering(Player holder, Rune rune, RuneCarrier carrier)
    {
        return matching(holder.level().registryAccess(), rune, carrier, litany -> knows(holder, litany));
    }

    /**
     * The litany known to this client's player that a rune is, for what foretells it, or null.
     */
    public static @Nullable Answer shown(HolderLookup.@Nullable Provider registries, Rune rune, RuneCarrier carrier)
    {
        return registries == null ? null : matching(registries, rune, carrier, told::contains);
    }

    /**
     * The name of the litany known to this client's player that a rune is, or null. For what has no level at hand, such as an item's name.
     */
    public static @Nullable Component shownName(Rune rune, RuneCarrier carrier)
    {
        if (!namesItems.getAsBoolean() || !RuneGrammar.reads(rune, carrier))
            return null;
        return arrangements.entrySet().stream()
                .filter(entry -> told.contains(entry.getKey()) && CASTS.containsKey(entry.getKey())
                        && (carrier != RuneCarrier.BODY || GRAVEN.contains(entry.getKey())) && entry.getValue().matches(rune))
                .map(Map.Entry::getKey)
                .min(Litanies::byId)
                .map(Litanies::name)
                .orElse(null);
    }

    public static @Nullable Answer matching(HolderLookup.Provider registries, Rune rune, RuneCarrier carrier, Predicate<Identifier> known)
    {
        if (!RuneGrammar.reads(rune, carrier))
            return null;
        var lookup = registries.lookup(REGISTRY);
        if (lookup.isEmpty())
            return null;
        // In a fixed order, the mod's own first, so two addons' litanies of the same glyphs always settle the same way
        for (var entry : lookup.get().listElements().sorted(Litanies::byId).toList())
        {
            var id = entry.key().identifier();
            var cast = CASTS.get(id);
            // Flesh answers as graven litanies alone, while a staff answers as either, to refuse a graven one
            if (cast != null && (carrier != RuneCarrier.BODY || GRAVEN.contains(id)) && entry.value().matches(rune) && known.test(id))
                return new Answer(id, cast);
        }
        return null;
    }

    public static boolean knows(Player player, Identifier litany)
    {
        if (player.level().isClientSide())
            return told.contains(litany);
        return known(player.level().getServer(), player.getUUID()).contains(litany);
    }

    /**
     * The code a litany runs, or null when none was given for it.
     */
    public static @Nullable LitanyCast castOf(Identifier litany)
    {
        return CASTS.get(litany);
    }

    public static Component name(Identifier litany)
    {
        return Component.translatable("litany." + litany.getNamespace() + "." + litany.getPath());
    }

    /** The key of what its research page says it does: {@code <namespace>.page.litany.<path>}. */
    public static String pageKey(Identifier litany)
    {
        return litany.getNamespace() + ".page.litany." + litany.getPath();
    }

    /** The key of what the Graving Table foretells it does: {@code <namespace>.foretell.litany.does.<path>}. */
    public static String doesKey(Identifier litany)
    {
        return litany.getNamespace() + ".foretell.litany.does." + litany.getPath();
    }

    private static Set<Identifier> known(MinecraftServer server, UUID player)
    {
        var data = KnowledgeState.get(server).of(player);
        var tree = Knowledge.tree(server.registryAccess());
        var known = new HashSet<Identifier>();
        server.registryAccess().lookupOrThrow(REGISTRY).listElements().forEach(entry ->
        {
            var id = entry.key().identifier();
            if (data.knowsLitany(id, tree))
                known.add(id);
        });
        return known;
    }

    private static void tickServer(MinecraftServer server)
    {
        if (server.getTickCount() % RECHECK_TICKS != 0)
            return;
        for (var player : server.getPlayerList().getPlayers())
            tell(server, player.getUUID());
    }

    /**
     * Tells a player at once which litanies they know, after something taught or took one.
     */
    public static void tell(ServerPlayer player)
    {
        tell(player.level().getServer(), player.getUUID());
    }

    private static void tell(MinecraftServer server, UUID id)
    {
        var player = server.getPlayerList().getPlayer(id);
        if (player == null)
            return;
        var now = known(server, id);
        if (now.equals(SENT.get(id)))
            return;
        SENT.put(id, now);
        ServerPlayNetworking.send(player, new Known(List.copyOf(now)));
    }

    /** On a client, the server's word. */
    public static void accept(Known fromServer)
    {
        told = Set.copyOf(fromServer.litanies());
    }

    /** On a client, on leaving a server. */
    public static void forget()
    {
        told = Set.of();
    }

    /** On a server, on stopping. */
    public static void clear()
    {
        SENT.clear();
    }
}
