package net.voxelindustry.voidheart.common.content.trawler;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public final class TrawlPayloads
{
    private TrawlPayloads()
    {
    }

    /**
     * Cells of a hauled bubble starting to come loose, for those inside to see their blocks seam and wind away.
     *
     * @param origin the bubble's corner
     * @param jitter how many ticks apart the blocks of one cell go, see {@link HaulTear#jitter}
     * @param cells  each cell's position in cells from the corner, packed x | y << 8 | z << 16
     * @param delays ticks from now until each cell goes, before its blocks' jitter
     */
    public record Loosen(BlockPos origin, int jitter, List<Integer> cells, List<Integer> delays) implements CustomPacketPayload
    {
        public static final Type<Loosen> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "haul_loosen"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Loosen> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Loosen::origin,
                ByteBufCodecs.VAR_INT, Loosen::jitter,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Loosen::cells,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Loosen::delays,
                Loosen::new);

        public static int pack(int cx, int cy, int cz)
        {
            return cx | cy << 8 | cz << 16;
        }

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Loosen.TYPE, Loosen.STREAM_CODEC);
    }
}
