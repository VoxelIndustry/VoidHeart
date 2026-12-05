package net.voxelindustry.voidheart.common.content.covenant;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.content.covenant.CovenantBook.Covenant;
import net.voxelindustry.voidheart.common.content.covenant.CovenantBook.Outcome;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The covenants of a world, kept in the overworld's saved data so they hold while their members are away. What other systems ask: whose covenant a
 * player is in and who their mates are.
 */
public final class Covenants extends SavedData
{
    public static final SavedDataType<Covenants> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "covenants"),
            Covenants::new,
            CovenantBook.CODEC.xmap(Covenants::new, covenants -> covenants.book),
            null);

    private final CovenantBook book;

    public Covenants()
    {
        this(new CovenantBook());
    }

    private Covenants(CovenantBook book)
    {
        this.book = book;
    }

    public static Covenants get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static Optional<Covenant> of(MinecraftServer server, UUID player)
    {
        return get(server).book.of(player);
    }

    /** A player is allied with themselves and with every member of their covenant. */
    public static boolean allied(MinecraftServer server, UUID player, UUID other)
    {
        return player.equals(other) || get(server).book.allied(player, other);
    }

    public static Set<UUID> matesOf(MinecraftServer server, UUID player)
    {
        return get(server).book.matesOf(player);
    }

    /** Reads the book without changing it. */
    public <T> T read(Function<CovenantBook, T> reader)
    {
        return reader.apply(book);
    }

    /** Changes the book, and saves it whatever came of the change. */
    public Outcome change(Function<CovenantBook, Outcome> change)
    {
        var outcome = change.apply(book);
        // Even a refusal can change the book: an acceptance refused still spends its invitation
        setDirty();
        return outcome;
    }
}
