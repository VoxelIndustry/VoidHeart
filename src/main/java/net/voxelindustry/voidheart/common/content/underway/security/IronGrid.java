package net.voxelindustry.voidheart.common.content.underway.security;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;
import net.voxelindustry.voidheart.common.content.underway.RicochetPath;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

/**
 * The blocks of a level as a banked round meets them, each read once: open where nothing collides, iron where the {@code ricochets} tag says so and no
 * door stands open, stone otherwise. Kept a short while, as the fort's iron hardly moves.
 */
final class IronGrid implements RicochetPath.Grid
{
    private static final RicochetPath.Kind[] KINDS = RicochetPath.Kind.values();

    private final ServerLevel level;
    private final Long2ByteOpenHashMap read = new Long2ByteOpenHashMap();
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final long madeAt;

    IronGrid(ServerLevel level)
    {
        this.level = level;
        madeAt = level.getGameTime();
        read.defaultReturnValue((byte) -1);
    }

    /** @return whether it was read more than so many ticks ago */
    boolean isOlderThan(ServerLevel level, int ticks)
    {
        return level != this.level || level.getGameTime() - madeAt > ticks;
    }

    @Override
    public RicochetPath.Kind at(int x, int y, int z)
    {
        long key = BlockPos.asLong(x, y, z);
        byte known = read.get(key);
        if (known >= 0)
            return KINDS[known];
        var kind = kind(x, y, z);
        read.put(key, (byte) kind.ordinal());
        return kind;
    }

    private RicochetPath.Kind kind(int x, int y, int z)
    {
        pos.set(x, y, z);
        if (!level.isLoaded(pos))
            return RicochetPath.Kind.STONE;
        var state = level.getBlockState(pos);
        if (state.getCollisionShape(level, pos).isEmpty())
            return RicochetPath.Kind.OPEN;
        if (!state.is(VoidHeartTags.RICOCHETS))
            return RicochetPath.Kind.STONE;
        // An armoured door stood open lets it through, its leaf against the jamb
        return state.hasProperty(DoorBlock.OPEN) && state.getValue(DoorBlock.OPEN) ? RicochetPath.Kind.OPEN : RicochetPath.Kind.IRON;
    }
}
