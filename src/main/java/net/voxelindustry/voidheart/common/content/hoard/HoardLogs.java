package net.voxelindustry.voidheart.common.content.hoard;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every covenant's {@link HoardLedger}, by covenant id: what its members put into its hoard and took out, the crafts that drew on it and the orders for
 * it they cancelled. Moves through a widened block count as its placer's. A player's own hoard keeps no ledger.
 */
public class HoardLogs extends SavedData
{
    /** An item or an aspect of essence. */
    public static final Codec<Either<ItemVariant, EssenceType>> MOVED = Codec.mapEither(
            ItemVariant.CODEC.fieldOf("item"), EssenceRegistry.ASPECT_CODEC.fieldOf("essence")).codec();

    public static final Codec<HoardLogs> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, HoardLedger.codec(MOVED))
            .xmap(HoardLogs::new, logs -> logs.ledgers);

    public static final SavedDataType<HoardLogs> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "hoard_logs"),
            HoardLogs::new,
            CODEC,
            null);

    /** The time ledgers count by, real time rather than game time, since a covenant reads them as days and hours. */
    public static LongSupplier clock = System::currentTimeMillis;

    private final Map<UUID, HoardLedger<Either<ItemVariant, EssenceType>>> ledgers = new HashMap<>();
    /** Counts up each time a covenant's ledger changes, so a log shown knows to send it again. Not saved. */
    private final Map<UUID, Long> versions = new HashMap<>();

    public HoardLogs()
    {
    }

    private HoardLogs(Map<UUID, HoardLedger<Either<ItemVariant, EssenceType>>> saved)
    {
        ledgers.putAll(saved);
    }

    public static HoardLogs get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /**
     * @return the covenant's ledger, its oldest periods merged into days, if anything was ever counted in it
     */
    public Optional<HoardLedger<Either<ItemVariant, EssenceType>>> of(UUID covenant)
    {
        var ledger = ledgers.get(covenant);
        if (ledger != null && ledger.compact(clock.getAsLong()))
        {
            versions.merge(covenant, 1L, Long::sum);
            setDirty();
        }
        return Optional.ofNullable(ledger);
    }

    /**
     * @return a count that changes whenever the covenant's ledger does
     */
    public long version(UUID covenant)
    {
        return versions.getOrDefault(covenant, 0L);
    }

    /**
     * Forgets the covenant's ledger, once there is no covenant left to read it.
     */
    public void forget(UUID covenant)
    {
        if (ledgers.remove(covenant) != null)
        {
            versions.merge(covenant, 1L, Long::sum);
            setDirty();
        }
    }

    /**
     * Counts a move a member made in the hoard, when it is a covenant's; a negative count takes back what was just counted.
     */
    public static void record(MinecraftServer server, @Nullable HoardKey hoard, @Nullable UUID member, HoardLedger.Kind kind,
                              Either<ItemVariant, EssenceType> moved, long count)
    {
        if (hoard == null || !hoard.isCovenant() || member == null || count == 0)
            return;
        var logs = get(server);
        logs.ledgers.computeIfAbsent(hoard.id(), id -> new HoardLedger<>()).record(clock.getAsLong(), member, kind, moved, count);
        logs.versions.merge(hoard.id(), 1L, Long::sum);
        logs.setDirty();
    }

    public static void item(MinecraftServer server, @Nullable HoardKey hoard, @Nullable UUID member, HoardLedger.Kind kind, ItemVariant item, long count)
    {
        record(server, hoard, member, kind, Either.left(item), count);
    }

    public static void essence(MinecraftServer server, @Nullable HoardKey hoard, @Nullable UUID member, HoardLedger.Kind kind, EssenceType aspect, long count)
    {
        record(server, hoard, member, kind, Either.right(aspect), count);
    }
}
