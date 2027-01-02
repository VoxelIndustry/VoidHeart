package net.voxelindustry.voidheart.common.content.conquest.lens;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableTile;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** Which of somebody's wars a table with a Dominion Lens in it shows, and turning it to another. */
public final class Fronts
{
    private static final int NEAR = 12;

    /** The {@code wars} of a table's owner, then those of mates they have a portal onto, and the one {@code shown}, null while it shows the worlds adrift. */
    public record Seen(UUID owner, DominionTable table, List<Waged> wars, @Nullable Waged shown)
    {
        public boolean hasRoom()
        {
            return table.hasRoom(counting(owner, wars));
        }

        public @Nullable Waged war(long id)
        {
            return shown != null && shown.id() == id ? shown : null;
        }
    }

    private Fronts()
    {
    }

    private static int counting(UUID owner, List<Waged> wars)
    {
        return (int) wars.stream().filter(waged -> waged.counts() && waged.owner().equals(owner)).count();
    }

    public static Seen of(UUID owner, DominionTable table)
    {
        var wars = Stream.concat(Wars.allOf(owner).stream(), Wars.joinedBy(owner).stream()).toList();
        long shows = table.shows(wars.stream().map(Waged::id).toList(), counting(owner, wars));
        return new Seen(owner, table, wars, wars.stream().filter(waged -> waged.id() == shows).findFirst().orElse(null));
    }

    public static boolean fights(UUID owner, DominionTable table)
    {
        var shown = of(owner, table).shown();
        return shown != null && shown.fought();
    }

    /** What a table a player stands near shows them, null where it shows neither wars nor worlds. */
    static @Nullable Seen at(ServerPlayer player, BlockPos table)
    {
        var owner = WarPayloads.ownerOf(player, table);
        var tile = owner == null ? null : OculusTableStructure.getTile(player.level(), table);
        return tile == null ? null : of(owner, tile.getView().fronts());
    }

    public static void turn(ServerLevel level, BlockPos table, long to)
    {
        OculusTableStructure.updateView(level, table, view -> view.withFronts(view.fronts().turnedTo(to)));
    }

    /** The war a player's nearest table shows, or else their first, for review. */
    public static @Nullable Waged nearest(ServerPlayer player)
    {
        for (var pos : BlockPos.withinManhattan(player.blockPosition(), NEAR))
            if (player.level().getBlockEntity(pos) instanceof OculusTableTile tile && tile.getView().dominion() && at(player, pos) instanceof Seen seen && seen.shown() != null)
                return seen.shown();
        return Wars.of(player.getUUID());
    }
}
