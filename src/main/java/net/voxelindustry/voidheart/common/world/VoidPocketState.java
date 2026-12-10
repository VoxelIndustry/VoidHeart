package net.voxelindustry.voidheart.common.world;

import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.heart.VoidHeartTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.pocket.PocketBlueprint;
import net.voxelindustry.voidheart.common.world.pocket.PocketBuilder;
import net.voxelindustry.voidheart.common.world.pocket.PocketVariant;
import net.voxelindustry.voidheart.common.world.pocket.VoidHeartData;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class VoidPocketState extends SavedData
{
    public static final Codec<VoidPocketState> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, VoidHeartData.CODEC)
            .fieldOf("hearts")
            .codec()
            .xmap(VoidPocketState::new, state -> state.heartDataByUUID);

    public static final SavedDataType<VoidPocketState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "pocket_storage"),
            VoidPocketState::new,
            CODEC,
            null);

    private final Map<UUID, VoidHeartData> heartDataByUUID;

    public VoidPocketState()
    {
        heartDataByUUID = new HashMap<>();
    }

    private VoidPocketState(Map<UUID, VoidHeartData> heartDataByUUID)
    {
        this.heartDataByUUID = new HashMap<>(heartDataByUUID);
    }

    @Override
    public boolean isDirty()
    {
        if (super.isDirty())
            return true;

        for (var heartData : heartDataByUUID.values())
        {
            if (heartData.isDirty())
                return true;
        }
        return false;
    }

    public BlockPos getNextAvailable()
    {
        Direction startDir = Direction.EAST;
        int segmentLength = 1;
        int segmentIndex = 0;
        int currentIndex = 0;

        MutableBlockPos currentPos = new MutableBlockPos(0, 64, 0);

        var pocketPositions = heartDataByUUID.values().stream().map(VoidHeartData::pocketPos).toList();
        while (pocketPositions.contains(currentPos))
        {
            if (currentIndex == segmentLength)
            {
                startDir = startDir.getCounterClockWise();
                segmentIndex++;

                if (segmentIndex % 2 == 0)
                    segmentLength++;

                currentIndex = 0;
            }
            currentPos.move(startDir, 256);
            currentIndex++;
        }

        setDirty();
        return currentPos.immutable();
    }

    public BlockPos getPosForPlayer(UUID uuid)
    {
        return heartDataByUUID.computeIfAbsent(uuid, id -> VoidHeartData.create(getNextAvailable())).pocketPos();
    }

    public VoidHeartData getHeartData(UUID uuid)
    {
        return heartDataByUUID.get(uuid);
    }

    public static VoidPocketState getVoidPocketState(Level world)
    {
        ServerLevel serverWorld;

        if (!world.dimension().equals(VoidHeart.VOID_WORLD_KEY))
            serverWorld = world.getServer().getLevel(VoidHeart.VOID_WORLD_KEY);
        else if (world instanceof ServerLevel s)
            serverWorld = s;
        else
            throw new UnsupportedOperationException("Cannot access VoidPocketState from a ClientWorld");

        return serverWorld.getDataStorage().computeIfAbsent(TYPE);
    }

    public void createPocket(ServerLevel voidWorld, UUID player)
    {
        createPocket(voidWorld, player, null);
    }

    /**
     * @param variant the variant to build, or null for the next one in the world's order
     */
    public void createPocket(ServerLevel voidWorld, UUID player, @Nullable PocketVariant variant)
    {
        BlockPos pos = getPosForPlayer(player);
        setDirty();

        placeHeart(voidWorld, pos, player);

        var blueprint = PocketBlueprint.forPocket(voidWorld.getSeed(), heartDataByUUID.size() - 1, pos);
        if (variant != null)
            blueprint = new PocketBlueprint(variant, blueprint.seed());
        var heartData = heartDataByUUID.get(player);
        heartData.heartRise(blueprint.variant().profile().heartRise());
        heartData.variant(blueprint.variant());
        PocketBuilder.build(voidWorld, pos, blueprint);
        // A pocket made for a player already online is held from now, not only from their next login
        net.voxelindustry.voidheart.common.world.pocket.PocketChunkHold.hold(voidWorld.getServer(), player);
    }

    public static void placeHeart(ServerLevel voidWorld, BlockPos pos, UUID owner)
    {
        voidWorld.setBlockAndUpdate(pos, VoidHeartBlocks.VOID_HEART.defaultBlockState());
        VoidHeartTile voidHeart = (VoidHeartTile) voidWorld.getBlockEntity(pos);
        voidHeart.setPlayerID(owner);
        voidHeart.setChanged();
    }

    /**
     * Forgets a pocket, freeing its place for the next one. Its blocks are left as they are.
     */
    public void removePocket(UUID player)
    {
        if (heartDataByUUID.remove(player) != null)
            setDirty();
    }

    public Map<UUID, VoidHeartData> pockets()
    {
        return Collections.unmodifiableMap(heartDataByUUID);
    }

    public boolean hasPocket(UUID player)
    {
        return heartDataByUUID.containsKey(player);
    }

    /**
     * @param pos a position in the void dimension
     * @return the owner of the pocket holding it, if any
     */
    public Optional<UUID> ownerAt(BlockPos pos)
    {
        return heartDataByUUID.entrySet().stream()
                .filter(entry -> entry.getValue().contains(pos))
                .map(Map.Entry::getKey)
                .findFirst();
    }
}
