package net.voxelindustry.voidheart.common.content.works;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.hoard.HoardKey;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Where an order's ingredients come from. A member the covenant's owner let draw takes from their own hoard first and the covenant's after, whichever
 * hoard the order crafts into; anyone else takes from their own hoard alone, and can't order into the covenant's at all.
 */
public final class Drawing
{
    private Drawing()
    {
    }

    /**
     * @return the covenant whose hoard the player's works may draw on: theirs, if they are its owner or the owner let them
     */
    public static Optional<UUID> drawnBy(MinecraftServer server, UUID player)
    {
        return Covenants.of(server, player).filter(covenant -> covenant.mayDraw(player)).map(covenant -> covenant.id());
    }

    /**
     * @return whether the player may order into that hoard: their own always, a covenant's only if it is theirs and they may draw on it
     */
    public static boolean mayOrderInto(MinecraftServer server, HoardKey scope, UUID orderer)
    {
        if (!scope.isCovenant())
            return scope.id().equals(orderer);
        return drawnBy(server, orderer).filter(scope.id()::equals).isPresent();
    }

    static Stock<ItemVariant> of(PocketHoard.Hoard hoard)
    {
        return new Stock<>()
        {
            @Override
            public long count(ItemVariant kind)
            {
                return hoard.count(kind);
            }

            @Override
            public long extract(ItemVariant kind, long amount)
            {
                return hoard.extract(kind, amount);
            }

            @Override
            public Map<ItemVariant, Long> view()
            {
                return hoard.view();
            }
        };
    }

    /**
     * @param scope   the hoard the order crafts into
     * @param orderer who placed it
     * @return what its crafts take from, or null when the orderer may not order into that hoard
     */
    static @Nullable Stock<ItemVariant> stock(MinecraftServer server, HoardKey scope, UUID orderer)
    {
        return stock(server, scope, orderer, null);
    }

    /**
     * @param borrowed if not null, counts what is taken from the hoard other than the one the order crafts into, so it can go back there
     */
    static @Nullable Stock<ItemVariant> stock(MinecraftServer server, HoardKey scope, UUID orderer, @Nullable Map<ItemVariant, Long> borrowed)
    {
        if (!mayOrderInto(server, scope, orderer))
            return null;
        var hoards = PocketHoard.get(server);
        // What the orderer's own rebuilds wait to lay is never crafted away
        Stock<ItemVariant> own = Stock.holding(of(hoards.of(orderer)), OfficiantTile.buildingHeld(server, orderer));
        var covenant = drawnBy(server, orderer);
        if (covenant.isEmpty())
            return own;
        Stock<ItemVariant> shared = of(hoards.ofCovenant(covenant.get()));
        if (borrowed != null && scope.isCovenant())
            own = Stock.recording(own, borrowed);
        else if (borrowed != null)
            shared = Stock.recording(shared, borrowed);
        return Stock.firstThen(own, shared);
    }

    /**
     * @return how many matching items the player could pay with out of their hoard and the covenant's they may draw on, see {@link Purse}
     */
    public static long payable(ServerPlayer player, Predicate<ItemVariant> matches)
    {
        return Purse.of(player).map(purse -> purse.count(matches)).orElse(0L);
    }

    /**
     * Pays out of the player's hoard, then the covenant's they may draw on.
     *
     * @return how many were taken
     */
    public static long pay(ServerPlayer player, Predicate<ItemVariant> matches, long amount)
    {
        return take(player, matches, null, amount).values().stream().mapToLong(Long::longValue).sum();
    }

    /**
     * Pays like {@link #pay}, telling which items were taken.
     *
     * @param order which matching kinds of a hoard to take first, or null when it makes no difference
     */
    public static Map<ItemVariant, Long> take(ServerPlayer player, Predicate<ItemVariant> matches, @Nullable Comparator<ItemVariant> order, long amount)
    {
        return Purse.of(player).map(purse -> purse.take(matches, order, amount)).orElse(Map.of());
    }

    /**
     * @return the hoard an order's crafts borrow from besides the one they craft into: the orderer's own for a covenant's order, the covenant's they
     * may draw on for their own order, or none
     */
    static Optional<HoardKey> borrowedFrom(MinecraftServer server, HoardKey scope, UUID orderer)
    {
        if (scope.isCovenant())
            return Optional.of(HoardKey.personal(orderer));
        return drawnBy(server, orderer).map(HoardKey::covenant);
    }
}
