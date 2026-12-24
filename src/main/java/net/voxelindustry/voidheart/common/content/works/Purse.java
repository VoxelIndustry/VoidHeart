package net.voxelindustry.voidheart.common.content.works;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.hoard.HoardLedger;
import net.voxelindustry.voidheart.common.content.hoard.HoardLogs;
import net.voxelindustry.voidheart.common.content.hoard.HoardReach;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * What a player pays with out of hoards, by hand from where they stand or through a machine that works for them: their own while they have a pocket,
 * less what their rebuilds wait to lay, then their covenant's if they may draw on it, whose log keeps what they took. Made for one payment or one count,
 * and not kept.
 */
public final class Purse
{
    private final MinecraftServer               server;
    private final UUID                          payer;
    private final PocketHoard.@Nullable Hoard   own;
    private final PocketHoard.@Nullable Hoard   covenant;
    private final Map<ItemVariant, Long>        held;
    /** Items taken out of the covenant's hoard and not yet in its log. */
    private final Map<ItemVariant, Long>        fromCovenant = new HashMap<>();
    /** Their own hoard's stock, then the covenant's, whichever they have. */
    private final List<Stock<ItemVariant>>      stocks;

    private Purse(MinecraftServer server, UUID payer, PocketHoard.@Nullable Hoard own, PocketHoard.@Nullable Hoard covenant)
    {
        this.server = server;
        this.payer = payer;
        this.own = own;
        this.covenant = covenant;
        this.held = own == null ? Map.of() : OfficiantTile.buildingHeld(server, payer);
        var mine = own == null ? null : Stock.holding(Drawing.of(own), held);
        var shared = covenant == null ? null : Stock.recording(Drawing.of(covenant), fromCovenant);
        this.stocks = mine == null ? List.of(shared) : shared == null ? List.of(mine) : List.of(mine, shared);
    }

    /**
     * @return the player's purse, or nothing where hoards can't be reached or they have none to draw on
     */
    public static Optional<Purse> of(ServerPlayer player)
    {
        return of(player.level(), player.getUUID());
    }

    /**
     * @param level where what they pay for stands, for a machine that goes on drawing on their hoards once they have left
     * @return the purse of a player who may be away, or nothing where hoards can't be reached or they have none to draw on
     */
    public static Optional<Purse> of(ServerLevel level, UUID payer)
    {
        if (HoardReach.forbidden(level))
            return Optional.empty();
        var server = level.getServer();
        var hoards = PocketHoard.get(server);
        var own = VoidPocketState.getVoidPocketState(level).hasPocket(payer) ? hoards.of(payer) : null;
        var covenant = Drawing.drawnBy(server, payer).map(hoards::ofCovenant).orElse(null);
        return own == null && covenant == null ? Optional.empty() : Optional.of(new Purse(server, payer, own, covenant));
    }

    /** Whether there is nothing to show of it yet: no coffer, nothing kept, no vessel and no essence owed back to a reserve. */
    public boolean isBare()
    {
        return isBare(own) && isBare(covenant);
    }

    private static boolean isBare(PocketHoard.@Nullable Hoard hoard)
    {
        return hoard == null || hoard.cofferCount() == 0 && hoard.total() == 0 && hoard.reserve().slots().isEmpty()
                                && hoard.reserve().amounts().values().stream().allMatch(amount -> amount <= 0);
    }

    /** Equal to an earlier one's while a purse holds the same, so counts of it can be kept. */
    public Object stamp()
    {
        return Arrays.asList(own, own == null ? 0L : own.version(), covenant, covenant == null ? 0L : covenant.version(), Map.copyOf(held));
    }

    public Map<ItemVariant, Long> view()
    {
        return stocks.stream().reduce(Stock::firstThen).orElseThrow().view();
    }

    public long count(Predicate<ItemVariant> matches)
    {
        return view().entrySet().stream().filter(entry -> matches.test(entry.getKey())).mapToLong(Map.Entry::getValue).sum();
    }

    /**
     * Empties their own hoard of all that matches before touching the covenant's.
     *
     * @param order which matching kinds of a hoard to take first, or null when it makes no difference
     * @return what was taken, no more than the amount
     */
    public Map<ItemVariant, Long> take(Predicate<ItemVariant> matches, @Nullable Comparator<ItemVariant> order, long amount)
    {
        var taken = Stock.takeInTurn(stocks, matches, order, amount);
        if (covenant != null)
            fromCovenant.forEach((kind, count) -> HoardLogs.item(server, covenant.key(), payer, HoardLedger.Kind.TOOK, kind, count));
        fromCovenant.clear();
        return taken;
    }

    /** How much of that essence the reserves hold. */
    public long essence(EssenceType essence)
    {
        return (own == null ? 0 : own.reserve().amountOf(essence)) + (covenant == null ? 0 : covenant.reserve().amountOf(essence));
    }

    /**
     * @return how much was taken
     */
    public long takeEssence(EssenceType essence, long amount)
    {
        long taken = own == null || amount <= 0 ? 0 : own.extractEssence(essence, amount);
        if (covenant == null || taken >= amount)
            return taken;
        long shared = covenant.extractEssence(essence, amount - taken);
        HoardLogs.essence(server, covenant.key(), payer, HoardLedger.Kind.TOOK, essence, shared);
        return taken + shared;
    }
}
