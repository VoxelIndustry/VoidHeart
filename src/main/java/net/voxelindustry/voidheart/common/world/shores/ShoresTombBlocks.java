package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumBundleTile;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumContent;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.tomb.PaleSarcophagusBlock;
import net.voxelindustry.voidheart.common.content.shores.tomb.PaleSarcophagusTile;
import net.voxelindustry.voidheart.common.content.shores.tomb.TombRunes;

/**
 * Turns a cliff tomb's sarcophagi into blocks: each half facing its niche, its lid shut, and its head given the rune its husk casts, the boxes it keeps to
 * and the tomb's table to roll its gear from. Its allicium gets the block entity that files its dark once the chunk loads.
 */
public final class ShoresTombBlocks
{
    private ShoresTombBlocks()
    {
    }

    public static void writeAllicium(ChunkAccess chunk, ShoresTombs tombs, int x, int y, int z)
    {
        var tomb = tombs.holding(x + 0.5, y + 0.5, z + 0.5);
        if (tomb == null)
            return;
        for (var bundle : tomb.allicium())
        {
            if (bundle.x() != x || bundle.y() != y || bundle.z() != z)
                continue;
            var pos = new BlockPos(x, y, z);
            var state = AlliciumContent.bundle(bundle.size()).defaultBlockState()
                    .setValue(AmethystClusterBlock.FACING, Direction.from3DDataValue(bundle.facing()));
            chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x & 15, y & 15, z & 15, state, false);
            chunk.setBlockEntity(new AlliciumBundleTile(pos, state));
        }
    }

    public static void write(ChunkAccess chunk, ShoresTombs tombs, int x, int y, int z, long seed)
    {
        var tomb = tombs.holding(x + 0.5, y + 0.5, z + 0.5);
        var chamber = tomb == null ? null : tomb.chamberOf(x, y, z);
        if (chamber == null)
            return;
        boolean head = x == chamber.head()[0] && z == chamber.head()[2];
        var facing = Direction.getNearest(chamber.slot().headX, 0, chamber.slot().headZ, Direction.NORTH);
        var state = ShoresContent.PALE_SARCOPHAGUS.defaultBlockState()
                .setValue(PaleSarcophagusBlock.FACING, facing)
                .setValue(PaleSarcophagusBlock.PART, head ? PaleSarcophagusBlock.Part.HEAD : PaleSarcophagusBlock.Part.FOOT)
                .setValue(PaleSarcophagusBlock.OPEN, false);
        var pos = new BlockPos(x, y, z);
        chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x & 15, y & 15, z & 15, state, false);
        if (!head)
            return;
        var tile = new PaleSarcophagusTile(pos, state);
        int[] low = chamber.low(), high = chamber.high();
        tile.lay(TombRunes.of(chamber.runeSeed()), new int[] { low[0], low[1], low[2], high[0], high[1], high[2] }, tomb.bounds(), seed ^ pos.asLong());
        chunk.setBlockEntity(tile);
    }
}
