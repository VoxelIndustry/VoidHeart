package net.voxelindustry.voidheart.common.content.shores;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.world.shores.ShoresFret;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.ShoresWeeping;
import net.voxelindustry.voidheart.common.world.shores.ThroneSight;
import net.voxelindustry.voidheart.common.world.shores.HauledWorld;
import net.voxelindustry.voidheart.common.world.shores.ThroneVision;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What review has done to the Shores' clocks, which otherwise run from the game time alone: how far the coast's tide is shifted, a Weeping or sea-fret
 * called over a dominion out of turn, how far each dominion's throne sight is shifted and how far the world hauled in on the horizon is; and when the
 * vision over the sea last opened. Every client holds a copy, since they draw the tide, the rain, the light and the sky from the same clocks.
 */
public final class ShoresClocks extends SavedData
{
    private static final Codec<ShoresClocks> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("tide_shift", 0L).forGetter(clocks -> clocks.tideShift),
            Codec.LONG.listOf().optionalFieldOf("weep_from", List.of()).forGetter(clocks -> List.copyOf(clocks.weepFrom)),
            Codec.LONG.listOf().optionalFieldOf("weep_until", List.of()).forGetter(clocks -> List.copyOf(clocks.weepUntil)),
            Codec.LONG.listOf().optionalFieldOf("sight_shift", List.of()).forGetter(clocks -> List.copyOf(clocks.sightShift)),
            Codec.LONG.optionalFieldOf("calm_until", 0L).forGetter(clocks -> clocks.calmUntil),
            Codec.LONG.listOf().optionalFieldOf("sight_held", List.of()).forGetter(clocks -> List.copyOf(clocks.sightHeld)),
            Codec.LONG.optionalFieldOf("vision_from", ThroneVision.NONE).forGetter(clocks -> clocks.visionFrom),
            Codec.LONG.listOf().optionalFieldOf("fret_from", List.of()).forGetter(clocks -> List.copyOf(clocks.fretFrom)),
            Codec.LONG.listOf().optionalFieldOf("fret_until", List.of()).forGetter(clocks -> List.copyOf(clocks.fretUntil)),
            Codec.LONG.optionalFieldOf("haul_shift", 0L).forGetter(clocks -> clocks.haulShift)
    ).apply(instance, ShoresClocks::new));

    /** A throne sight that has never halted, and a dominion whose throne has no sight. */
    public static final long NOT_HELD = Long.MIN_VALUE;
    public static final long NO_EYE   = Long.MIN_VALUE;

    public static final SavedDataType<ShoresClocks> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "shores_clocks"), ShoresClocks::new, CODEC,
            null);

    private long             tideShift;
    private final List<Long> weepFrom   = new ArrayList<>(Collections.nCopies(VoidShores.DOMINIONS, 0L));
    private final List<Long> weepUntil  = new ArrayList<>(Collections.nCopies(VoidShores.DOMINIONS, 0L));
    private final List<Long> sightShift = new ArrayList<>(java.util.stream.IntStream.range(0, VoidShores.DOMINIONS).mapToObj(ThroneSight::stagger).toList());
    private long             calmUntil;
    private final List<Long> sightHeld  = new ArrayList<>(Collections.nCopies(VoidShores.DOMINIONS, NOT_HELD));
    private long             visionFrom = ThroneVision.NONE;
    private final List<Long> fretFrom   = new ArrayList<>(Collections.nCopies(VoidShores.DOMINIONS, 0L));
    private final List<Long> fretUntil  = new ArrayList<>(Collections.nCopies(VoidShores.DOMINIONS, 0L));
    private long             haulShift;
    // The Weeping's key, worked out from the seed once, and the sea-fret as it lay at the last tick it was asked of
    private long               key;
    private boolean            keyKnown;
    private ShoresFret.@Nullable Field fretField;
    private long               fretFieldAt = Long.MIN_VALUE;
    // Where each dominion's throne sight looks out from, worked out from the seed once
    private List<Long>       eyes;

    public ShoresClocks()
    {
    }

    private ShoresClocks(long tideShift, List<Long> weepFrom, List<Long> weepUntil, List<Long> sightShift, long calmUntil, List<Long> sightHeld,
                         long visionFrom, List<Long> fretFrom, List<Long> fretUntil, long haulShift)
    {
        this.haulShift = haulShift;
        this.tideShift = tideShift;
        this.calmUntil = calmUntil;
        this.visionFrom = visionFrom;
        copy(sightHeld, this.sightHeld);
        copy(weepFrom, this.weepFrom);
        copy(weepUntil, this.weepUntil);
        copy(sightShift, this.sightShift);
        copy(fretFrom, this.fretFrom);
        copy(fretUntil, this.fretUntil);
    }

    private static void copy(List<Long> from, List<Long> to)
    {
        for (int i = 0; i < Math.min(from.size(), to.size()); i++)
            to.set(i, from.get(i));
    }

    /** The clocks as the client last had them sent, for common code running on the client's side. */
    private static Times seenByClient = Times.NONE;

    /** Keeps the clocks the client was sent. */
    public static void seenByClient(Times times)
    {
        seenByClient = times;
    }

    /** The time the coast's tide reads in a level, on either side. */
    public static double tideTime(Level level)
    {
        if (level instanceof ServerLevel server)
            return level.getGameTime() + get(server.getServer()).tideShift();
        return seenByClient.tide(level.getGameTime());
    }

    /** The sea-fret over the coast at a level's time, on either side, read once a tick on the server. */
    public static ShoresFret.Field fret(Level level)
    {
        if (level instanceof ServerLevel server)
            return get(server.getServer()).fretField(server);
        return seenByClient.fret(level.getGameTime());
    }

    /** How hard the Weeping falls over a dominion at a level's time, on either side. */
    public static float weeping(Level level, int dominion)
    {
        if (level instanceof ServerLevel server)
            return get(server.getServer()).times(server.getServer()).weeping(dominion, level.getGameTime());
        return seenByClient.weeping(dominion, level.getGameTime());
    }

    /** Whether the sea-fret lies thick enough round someone's eyes on the Shores to hide them from the thrones' light and the army's eyes. */
    public static boolean inFret(Level level, double x, double eyeY, double z)
    {
        return level.dimension() == VoidShores.WORLD_KEY && fret(level).hides(x, eyeY, z);
    }

    private ShoresFret.Field fretField(ServerLevel level)
    {
        long now = level.getGameTime();
        if (fretField == null || fretFieldAt != now)
        {
            fretField = fretOf(key(level), now, fretFrom, fretUntil, calmUntil);
            fretFieldAt = now;
        }
        return fretField;
    }

    private long key(ServerLevel level)
    {
        if (!keyKnown)
        {
            var shores = VoidShores.level(level.getServer());
            key = shores == null ? 0 : ShoresWeeping.key(shores.getSeed());
            keyKnown = true;
        }
        return key;
    }

    private static ShoresFret.Field fretOf(long key, double time, List<Long> fretFrom, List<Long> fretUntil, long calmUntil)
    {
        var banks = new ShoresFret.Bank[VoidShores.DOMINIONS];
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
        {
            long from = dominion < fretFrom.size() ? fretFrom.get(dominion) : 0;
            long until = dominion < fretUntil.size() ? fretUntil.get(dominion) : 0;
            banks[dominion] = ShoresFret.bank(key, dominion, time, from, until, calmUntil);
        }
        return new ShoresFret.Field(banks);
    }

    public static ShoresClocks get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public Times times(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        long key = level == null ? 0 : ShoresWeeping.key(level.getSeed());
        return new Times(tideShift, key, List.copyOf(weepFrom), List.copyOf(weepUntil), List.copyOf(sightShift), calmUntil, List.copyOf(sightHeld),
                eyes(level), PilgrimState.get(server).fallenMask(), visionFrom, List.copyOf(fretFrom), List.copyOf(fretUntil), haulShift);
    }

    private List<Long> eyes(@Nullable ServerLevel level)
    {
        if (level == null)
            return Collections.nCopies(VoidShores.DOMINIONS, NO_EYE);
        if (eyes == null)
        {
            var plan = ShoresPlan.of(level.getSeed());
            var found = new ArrayList<Long>();
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            {
                var eye = plan.citadel(dominion).eye();
                found.add(dominion == ShoresLanding.SEALED ? NO_EYE : BlockPos.asLong(eye[0], eye[1], eye[2]));
            }
            eyes = List.copyOf(found);
        }
        return eyes;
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

    /** Holds the Weeping's and the sea-fret's clocks off every dominion until a time, for review; a rain or fret called by review still comes. */
    public void setCalm(MinecraftServer server, long until)
    {
        calmUntil = until;
        changed(server);
    }

    /** Lays a sea-fret over a dominion from a time, whatever its clock says, or stops one; see {@link ShoresFret#bank}. */
    public void setFret(MinecraftServer server, int dominion, long from, long until)
    {
        fretFrom.set(dominion, from);
        fretUntil.set(dominion, until);
        changed(server);
    }

    /** Shifts a dominion's throne sight to a new offset, letting go of any halt. */
    public void setSight(MinecraftServer server, int dominion, long shift)
    {
        sightShift.set(dominion, shift);
        sightHeld.set(dominion, NOT_HELD);
        changed(server);
    }

    /** Halts a dominion's throne sight where it stands now for {@link ThroneSight#HALT}, the pass carrying on from there after. */
    public void holdSight(MinecraftServer server, int dominion, long now)
    {
        long shift = sightShift.get(dominion);
        sightHeld.set(dominion, (long) Math.floor(ThroneSight.at(now, shift, sightHeld.get(dominion))));
        sightShift.set(dominion, shift - ThroneSight.HALT);
        changed(server);
    }

    /** Opens the vision over the sea from a game time, for everyone on the coast, or ends one with {@link ThroneVision#NONE}. */
    public void showVision(MinecraftServer server, long from)
    {
        visionFrom = from;
        changed(server);
    }

    /** Shifts the clock of the world hauled in on the horizon, see {@link HauledWorld#shiftTo}. */
    public void setHaul(MinecraftServer server, long shift)
    {
        haulShift = shift;
        changed(server);
    }

    /** Sends every player the clocks again, after something they read from changed, such as a pilgrim falling or re-forming. */
    public void sync(MinecraftServer server)
    {
        changed(server);
    }

    private void changed(MinecraftServer server)
    {
        setDirty();
        fretField = null;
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
     * @param calmUntil until when review holds the Weeping's and the sea-fret's clocks off
     * @param sightHeld per dominion, the sight time its throne sight last halted at, see {@link ThroneSight#at}
     * @param eyes      per dominion, where its throne sight looks out from as a packed block position, or {@link #NO_EYE} for none
     * @param fallen     a bit for each dominion whose pilgrim has fallen and not yet re-formed
     * @param visionFrom when the vision over the sea last opened, see {@link ThroneVision}
     * @param fretFrom   per dominion, when a sea-fret called by review began, see {@link ShoresFret#bank}
     * @param fretUntil  per dominion, when it ends, at or before {@code fretFrom} for none
     * @param haulShift  how far review has shifted the clock of the world hauled in on the horizon, see {@link HauledWorld}
     */
    public record Times(long tideShift, long weepKey, List<Long> weepFrom, List<Long> weepUntil, List<Long> sightShift, long calmUntil,
                        List<Long> sightHeld, List<Long> eyes, int fallen, long visionFrom, List<Long> fretFrom, List<Long> fretUntil, long haulShift)
    {
        public static final Times NONE = new Times(0, 0, Collections.nCopies(VoidShores.DOMINIONS, 0L), Collections.nCopies(VoidShores.DOMINIONS, 0L),
                Collections.nCopies(VoidShores.DOMINIONS, 0L), 0, Collections.nCopies(VoidShores.DOMINIONS, NOT_HELD),
                Collections.nCopies(VoidShores.DOMINIONS, NO_EYE), 0, ThroneVision.NONE, Collections.nCopies(VoidShores.DOMINIONS, 0L),
                Collections.nCopies(VoidShores.DOMINIONS, 0L), 0);

        static final StreamCodec<RegistryFriendlyByteBuf, Times> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Times::tideShift,
                ByteBufCodecs.LONG, Times::weepKey,
                ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), Times::weepFrom,
                ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), Times::weepUntil,
                ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), Times::sightShift,
                ByteBufCodecs.VAR_LONG, Times::calmUntil,
                ByteBufCodecs.LONG.apply(ByteBufCodecs.list()), Times::sightHeld,
                ByteBufCodecs.LONG.apply(ByteBufCodecs.list()), Times::eyes,
                ByteBufCodecs.VAR_INT, Times::fallen,
                ByteBufCodecs.LONG, Times::visionFrom,
                ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), Times::fretFrom,
                ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), Times::fretUntil,
                ByteBufCodecs.VAR_LONG, Times::haulShift,
                Times::new);

        /** The time the tide reads, the coast's game time shifted. */
        public double tide(double time)
        {
            return time + tideShift;
        }

        /** The world hauled in on the horizon at a game time, or null while none is seen. */
        public HauledWorld.@Nullable Pose hauled(double time)
        {
            return HauledWorld.at(time, haulShift);
        }

        /** How hard the Weeping falls over a dominion, by its clock or by review. */
        public float weeping(int dominion, double time)
        {
            if (dominion < 0 || dominion >= weepFrom.size())
                return 0;
            return ShoresWeeping.strength(weepKey, dominion, time, weepFrom.get(dominion), weepUntil.get(dominion), calmUntil);
        }

        /** The sea-fret over the coast at a game time, by its clock or by review. */
        public ShoresFret.Field fret(double time)
        {
            return fretOf(weepKey, time, fretFrom, fretUntil, calmUntil);
        }

        public long sightShift(int dominion)
        {
            return dominion < 0 || dominion >= sightShift.size() ? 0 : sightShift.get(dominion);
        }

        /** A dominion's throne sight's own time at a game time, see {@link ThroneSight#at}. */
        public double sight(int dominion, double time)
        {
            long held = dominion < 0 || dominion >= sightHeld.size() ? NOT_HELD : sightHeld.get(dominion);
            return ThroneSight.at(time, sightShift(dominion), held);
        }

        /** Whether a dominion's throne sight is halted at a game time. */
        public boolean sightHalted(int dominion, double time)
        {
            long held = dominion < 0 || dominion >= sightHeld.size() ? NOT_HELD : sightHeld.get(dominion);
            return held != NOT_HELD && time + sightShift(dominion) < held;
        }

        /** Whether a dominion's pilgrim stands, so its throne keeps watch. */
        public boolean stands(int dominion)
        {
            return (fallen & 1 << dominion) == 0;
        }

        /** Where a dominion's throne sight looks out from, or null where none does. */
        public @Nullable BlockPos eye(int dominion)
        {
            if (dominion < 0 || dominion >= eyes.size() || eyes.get(dominion) == NO_EYE)
                return null;
            return BlockPos.of(eyes.get(dominion));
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
