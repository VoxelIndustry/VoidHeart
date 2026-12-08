package net.voxelindustry.voidheart.common.content.geode;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundleBlock;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;

/**
 * A cluster lining a geode's rind, lighting the room from inside the stone. It mines for a single shard of its crystal, carrying its habit, and never
 * comes away whole, so a geode is worth a few bundles and placed clusters can never multiply crystal.
 */
public class GeodeClusterBlock extends AmethystClusterBlock
{
    public static final EnumProperty<GeodeCrystal> CRYSTAL = EnumProperty.create("crystal", GeodeCrystal.class);
    public static final EnumProperty<CrystalHabit> HABIT = CrystalBundleBlock.HABIT;

    private static final int HEIGHT = 7;
    private static final int WIDTH_OFFSET = 3;

    public GeodeClusterBlock(Properties properties)
    {
        super(HEIGHT, WIDTH_OFFSET, properties);
        registerDefaultState(defaultBlockState().setValue(CRYSTAL, GeodeCrystal.AZURIUM).setValue(HABIT, CrystalHabit.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder);
        builder.add(CRYSTAL, HABIT);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        GeodeEffects.sparkle(level, pos, state.getValue(CRYSTAL), random);
    }
}
