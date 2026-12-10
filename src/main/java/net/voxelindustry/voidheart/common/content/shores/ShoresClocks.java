package net.voxelindustry.voidheart.common.content.shores;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.ShoresWeeping;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What review has done to the Shores' clocks, which otherwise run from the game time alone: how far the coast's tide is shifted, a Weeping called over a
 * dominion out of turn, and how far each dominion's throne sight is shifted. Every client holds a copy, since they draw the tide, the rain and the light
 * from the same clocks.
 */
public final class ShoresClocks extends SavedData
{
    private static final Codec<ShoresClocks> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("tide_shift", 0L).forGetter(clocks -> clocks.tideShift),
            Codec.LONG.listOf().optionalFieldOf("weep_from", List.of()).forGetter(clocks -> List.copyOf(clocks.weepFrom)),
            Codec.LONG.listOf().optionalFieldOf("weep_until", List.of()).forGetter(clocks -> List.copyOf(clocks.weepUntil)),
            Codec.LONG.listOf().optionalFieldOf("sight_shift", List.of()).forGetter(clocks -> List.copyOf(clocks.sightShift)),
            Codec.LONG.optionalFieldOf("calm_until", 0L).forGetter(clocks -> clocks.calmUntil)
    ).apply(instance, ShoresClocks::new));

    public static final SavedDataType<ShoresClocks> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "shores_clocks"), ShoresClocks::new, CODEC,
            null);

    private long             tideShift;
    private final List<Long> weepFrom   = new ArrayList<>(Collections.nCopies(VoidShores.DOMINIONS, 0L));
    private final List<Long> weepUntil  = new ArrayList<>(Collections.nCopies(VoidShores.DOMINIONS, 0L));
    private final List<Long> sightShift = new ArrayList<>(Collections.nCopies(VoidShores.DOMINIONS, 0L));
    private long             calmUntil;

    public ShoresClocks()
    {
    }

    private ShoresClocks(long tideShift, List<Long> weepFrom, List<Long> weepUntil, List<Long> sightShift, long calmUntil)
    {
        this.tideShift = tideShift;
        this.calmUntil = calmUntil;
        copy(weepFrom, this.weepFrom);
        copy(weepUntil, this.weepUntil);
        copy(sightShift, this.sightShift);
    }

    private static void copy(List<Long> from, List<Long> to)
    {
        for (int i = 0; i < Math.min(from.size(), to.size()); i++)
            to.set(i, from.get(i));
    }

    public static ShoresClocks get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public Times times(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        long key = level == null ? 0 : ShoresWeeping.key(level.getSeed());
        return new Times(tideShift, key, List.copyOf(weepFrom), List.copyOf(weepUntil), List.copyOf(sightShift), calmUntil);
    }

    public long tideShift()
    {
        return tideShift;
    }

    /** Shifts the tide so it stands at the start of a phase now. */
    public void setTide(MinecraftServer server, long now, ShoresTide.Phase phase)
    {
        tideShift = Math.floorMod(tideShift + ShoresTide.shiftTo(now + tideShift, phase), (long) ShoresTide.CYCLE);
        changed(server);
    }

    /** Lets the Weeping fall over a dominion from now for a while, whatever its clock says, or stops one called early. */
    public void setWeep(MinecraftServer server, int dominion, long from, long until)
    {
        weepFrom.set(dominion, from);
        weepUntil.set(dominion, until);
        changed(server);
    }

    /** Holds the Weeping's clock off every dominion until a time, for review; a rain called by review still falls. */
    public void setCalm(MinecraftServer server, long until)
    {
        calmUntil = until;
        changed(server);
    }

    /** Shifts a dominion's throne sight so its light starts a pass now. */
    public void setSight(MinecraftServer server, int dominion, long shift)
    {
        sightShift.set(dominion, shift);
        changed(server);
    }

    private void changed(MinecraftServer server)
    {
        setDirty();
        var payload = new Sync(times(server));
        for (var player : server.getPlayerList().getPlayers())
            ServerPlayNetworking.send(player, payload);
    }

    public static void sendTo(ServerPlayer player)
    {
        var server = player.level().getServer();
        ServerPlayNetworking.send(player, new Sync(get(server).times(server)));
    }

    /**
     * The clocks' shifts as both sides read them.
     *
     * @param weepKey   the key the Weeping's clock runs from, see {@link ShoresWeeping#key}
     * @param weepFrom  per dominion, when a Weeping called by review began
     * @param weepUntil per dominion, when it ends, at or before {@code weepFrom} for none
     * @param calmUntil until when review holds the Weeping's clock off
     */
    public record Times(long tideShift, long weepKey, List<Long> weepFrom, List<Long> weepUntil, List<Long> sightShift, long calmUntil)
    {
        public static final Times NONE = new Times(0, 0, Collections.nCopies(VoidShores.DOMINIONS, 0L), Collections.nCopies(VoidShores.DOMINIONS, 0L),
                Collections.nCopies(VoidShores.DOMINIONS, 0L), 0);

        static final StreamCodec<RegistryFriendlyByteBuf, Times> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Times::tideShift,
                ByteBufCodecs.LONG, Times::weepKey,
                ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), Times::weepFrom,
                ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), Times::weepUntil,
                ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), Times::sightShift,
                ByteBufCodecs.VAR_LONG, Times::calmUntil,
                Times::new);

        /** The time the tide reads, the coast's game time shifted. */
        public double tide(double time)
        {
            return time + tideShift;
        }

        /** How hard the Weeping falls over a dominion, by its clock or by review. */
        public float weeping(int dominion, double time)
        {
            if (dominion < 0 || dominion >= weepFrom.size())
                return 0;
            return ShoresWeeping.strength(weepKey, dominion, time, weepFrom.get(dominion), weepUntil.get(dominion), calmUntil);
        }

        public long sightShift(int dominion)
        {
            return dominion < 0 || dominion >= sightShift.size() ? 0 : sightShift.get(dominion);
        }
    }

    public record Sync(Times times) implements CustomPacketPayload
    {
        public static final Type<Sync> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "shores_clocks"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> STREAM_CODEC = Times.STREAM_CODEC.map(Sync::new, Sync::times);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Sync.TYPE, Sync.STREAM_CODEC);
    }
}
