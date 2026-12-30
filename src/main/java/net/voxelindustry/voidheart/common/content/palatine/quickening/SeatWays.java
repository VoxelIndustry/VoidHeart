package net.voxelindustry.voidheart.common.content.palatine.quickening;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abysswell.WellWays;
import net.voxelindustry.voidheart.common.content.secondheart.SecondHeart;
import net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchors;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatineSeat;
import net.voxelindustry.voidheart.common.world.palatine.SeatFoot;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The sealed door each player came to the Seat's foot by, which they are taken back before, and whether something grows there: from the opening of a door
 * until it falls or is whole.
 */
public final class SeatWays extends SavedData
{
    private record Way(Vec3 before, float yaw)
    {
        private static final Codec<Way> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3.CODEC.fieldOf("before").forGetter(Way::before),
                Codec.FLOAT.fieldOf("yaw").forGetter(Way::yaw)
        ).apply(instance, Way::new));
    }

    private static final Codec<SeatWays> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Way.CODEC).optionalFieldOf("ways", Map.of()).forGetter(state -> Map.copyOf(state.ways)),
            Codec.BOOL.optionalFieldOf("growing", false).forGetter(SeatWays::isGrowing)
    ).apply(instance, SeatWays::new));
    public static final SavedDataType<SeatWays> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "palatine_seat_ways"), SeatWays::new, CODEC, null);

    /** Whoever trod into the way back this tick. They are taken through once the tick is over, not in the middle of their step. */
    private static final Set<ServerPlayer> TREADING = new LinkedHashSet<>();

    private final Map<UUID, Way> ways = new HashMap<>();
    private boolean growing;

    private SeatWays()
    {
    }

    private SeatWays(Map<UUID, Way> ways, boolean growing)
    {
        this.ways.putAll(ways);
        this.growing = growing;
    }

    public static SeatWays get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean isGrowing()
    {
        return growing;
    }

    void setGrowing(boolean growing)
    {
        this.growing = growing;
        setDirty();
    }

    /** A player walked into the way back at the Seat's foot. */
    public static void tread(ServerPlayer player)
    {
        if (player.isAlive())
            TREADING.add(player);
    }

    static void clear()
    {
        TREADING.clear();
    }

    static void tick(ServerLevel halls)
    {
        if (TREADING.isEmpty())
            return;
        var treading = Set.copyOf(TREADING);
        TREADING.clear();
        for (var player : treading)
        {
            if (player.level() == halls && !player.isRemoved())
                back(halls, player);
        }
    }

    /** Takes a player through an open door, to be brought back before it. */
    static void through(ServerLevel halls, ServerPlayer player, Vec3 before, float yaw)
    {
        var state = get(halls.getServer());
        state.ways.put(player.getUUID(), new Way(before, yaw));
        state.setDirty();
        enter(halls, player);
    }

    /** Stands a player at the Seat's foot, facing it. Whoever rides their shoulder stays behind, to come by the door themselves. */
    public static void enter(ServerLevel halls, ServerPlayer player)
    {
        int quarter = PalatineSeat.quarter(Palatine.key(halls.getSeed()));
        player.unRide();
        TeleportUtil.teleport(player, halls, new Vec3(SeatFoot.middleX() + SeatFoot.x(quarter, 0, SeatFoot.STAND) + 0.5, SeatFoot.FLOOR,
                SeatFoot.middleZ() + SeatFoot.z(quarter, 0, SeatFoot.STAND) + 0.5), quarter * 90 + 180, 0);
        passed(player);
    }

    /** Takes a player back before the door they came by, or onto a threshold if they came by none. */
    public static void back(ServerLevel halls, ServerPlayer player)
    {
        var state = get(halls.getServer());
        var way = state.ways.remove(player.getUUID());
        state.setDirty();
        player.unRide();
        if (way == null)
            VoidPalatine.enter(player);
        else
            TeleportUtil.teleport(player, halls, way.before(), way.yaw(), 0);
        passed(player);
    }

    /** Takes a player out of the halls altogether: before the well they came through, its portal shut, or else where they last stood outside. */
    static void out(ServerPlayer player)
    {
        var server = player.level().getServer();
        var state = get(server);
        if (state.ways.remove(player.getUUID()) != null)
            state.setDirty();
        if (!WellWays.castOut(player) && player.isAlive())
        {
            var hold = TravelAnchors.hold(player);
            var outside = hold == null ? null : server.getLevel(hold.dimension());
            player.stopRiding();
            if (outside == null)
                VoidPalatine.leave(player);
            else
                TeleportUtil.teleport(player, outside, SecondHeart.standingSpot(player, outside, hold.at()), player.getYRot(), 0);
        }
        passed(player);
    }

    private static void passed(ServerPlayer player)
    {
        player.resetFallDistance();
        player.level().playSound(null, player.blockPosition(), VoidHeartSounds.PALATINE_PASSAGE, SoundSource.BLOCKS, 0.8F, 1);
    }
}
