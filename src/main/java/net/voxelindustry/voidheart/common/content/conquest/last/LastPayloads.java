package net.voxelindustry.voidheart.common.content.conquest.last;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;

import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a client is told of its player's hauls, and what it says once the last scene has been heard out. */
public final class LastPayloads
{
    private static final StreamCodec<ByteBuf, Land> LAND = ByteBufCodecs.VAR_INT.map(index -> Land.values()[index], Land::ordinal);

    private LastPayloads()
    {
    }

    /** @param last the land of the world hauled last */
    public record Standing(List<Land> seat, int nearness, Optional<Land> last) implements CustomPacketPayload
    {
        public static final Type<Standing> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_standing"));
        public static final Standing       NONE = of(Hauls.NONE);

        public static final StreamCodec<ByteBuf, Standing> CODEC = StreamCodec.composite(
                LAND.apply(ByteBufCodecs.list()), Standing::seat,
                ByteBufCodecs.VAR_INT, Standing::nearness,
                ByteBufCodecs.optional(LAND), Standing::last,
                Standing::new);

        static Standing of(Hauls hauls)
        {
            return new Standing(hauls.waits() ? hauls.seat() : List.of(), hauls.nearness(), hauls.lands().isEmpty() ? Optional.empty() : Optional.of(hauls.lands().getLast()));
        }

        public boolean waits()
        {
            return !seat.isEmpty();
        }

        @Override
        public Type<Standing> type()
        {
            return TYPE;
        }
    }

    public record Heard(BlockPos table) implements CustomPacketPayload
    {
        public static final Type<Heard> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "conquest_heard"));

        public static final StreamCodec<ByteBuf, Heard> CODEC = BlockPos.STREAM_CODEC.map(Heard::new, Heard::table);

        @Override
        public Type<Heard> type()
        {
            return TYPE;
        }
    }
}
