package net.voxelindustry.voidheart.common.content.palatine.forge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.world.palatine.ForgeHall;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The door each player came down to the forge by, which its own door leads them back to; whoever came by none goes back onto a threshold. */
public final class ForgeWays extends SavedData
{
    private record Way(Vec3 before, float yaw)
    {
        private static final Codec<Way> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3.CODEC.fieldOf("before").forGetter(Way::before),
                Codec.FLOAT.fieldOf("yaw").forGetter(Way::yaw)
        ).apply(instance, Way::new));
    }

    private static final Codec<ForgeWays> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Way.CODEC).xmap(ForgeWays::new, state -> Map.copyOf(state.ways));
    public static final SavedDataType<ForgeWays> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "palatine_forge_ways"), ForgeWays::new, CODEC, null);

    /** How far before a door whoever comes out of it stands: past its wall. */
    private static final double BEFORE = 3;

    /** Whoever trod into a door this tick. They are taken through once the tick is over, not in the middle of their step. */
    private static final Map<ServerPlayer, BlockPos> TREADING = new LinkedHashMap<>();

    private final Map<UUID, Way> ways = new HashMap<>();

    private ForgeWays()
    {
    }

    private ForgeWays(Map<UUID, Way> ways)
    {
        this.ways.putAll(ways);
    }

    public static ForgeWays get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    static void tread(ServerLevel halls, ServerPlayer player, BlockPos door)
    {
        if (halls.dimension() == VoidPalatine.WORLD_KEY && player.isAlive())
            TREADING.put(player, door.immutable());
    }

    static void clear()
    {
        TREADING.clear();
    }

    static void tick(ServerLevel halls)
    {
        if (TREADING.isEmpty())
            return;
        var treading = Map.copyOf(TREADING);
        TREADING.clear();
        treading.forEach((player, door) ->
        {
            if (player.level() != halls || player.isRemoved())
                return;
            if (ForgeHall.holds(player.getX(), player.getY(), player.getZ()))
                back(halls, player);
            else
            {
                remember(halls, player, door);
                enter(halls, player);
            }
        });
    }

    private static void remember(ServerLevel halls, ServerPlayer player, BlockPos door)
    {
        var foot = door;
        while (halls.getBlockState(foot.below()).is(ForgeContent.PASSAGE))
            foot = foot.below();
        for (var way : Direction.Plane.HORIZONTAL)
        {
            if (!halls.getBlockState(foot.relative(way)).isAir())
                continue;
            var state = get(halls.getServer());
            state.ways.put(player.getUUID(), new Way(Vec3.atBottomCenterOf(foot).add(way.getStepX() * BEFORE, 0, way.getStepZ() * BEFORE), way.toYRot()));
            state.setDirty();
            return;
        }
    }

    /** Stands a player inside the forge's door, facing the anvil. Whoever rides their shoulder stays behind, to come by the door themselves. */
    public static void enter(ServerLevel halls, ServerPlayer player)
    {
        player.unRide();
        TeleportUtil.teleport(player, halls, new Vec3(ForgeHall.middleX() + 0.5, ForgeHall.FLOOR, ForgeHall.middleZ() + ForgeHall.STAND_Z + 0.5), 180, 0);
        player.resetFallDistance();
        player.level().playSound(null, player.blockPosition(), VoidHeartSounds.PALATINE_PASSAGE, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1);
    }

    /** Takes a player back to the door they came by. */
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
        player.resetFallDistance();
        player.level().playSound(null, player.blockPosition(), VoidHeartSounds.PALATINE_PASSAGE, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1);
    }
}
