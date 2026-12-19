package net.voxelindustry.voidheart.common.content.anvil;

import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.ThreadLocalRandom;

/**
 * An anvil of a sin metal: a vanilla anvil in every way but wear, which {@link AnvilWear} lets it shrug off now and then. Each stage names the block it
 * wears into, the last none, so it breaks as a damaged vanilla anvil does.
 */
public class SinAnvilBlock extends AnvilBlock
{
    private final float        resilience;
    private final @Nullable Block worn;

    public SinAnvilBlock(Properties properties, float resilience, @Nullable Block worn)
    {
        super(properties);
        this.resilience = resilience;
        this.worn = worn;
    }

    /** What a wearing blow leaves of this anvil: itself if it shrugs it off, its next stage, or nothing once it breaks. */
    public @Nullable BlockState wear(BlockState state)
    {
        if (!AnvilWear.wears(resilience, ThreadLocalRandom.current().nextFloat()))
            return state;
        return worn == null ? null : worn.defaultBlockState().setValue(FACING, state.getValue(FACING));
    }
}
