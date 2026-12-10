package net.voxelindustry.voidheart.common.content.hoard;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * How a hoard block shows whom it serves and whether it is connected. Widened to a covenant, a Coffer, Fold, Aspect Fold or Officiant has two linked
 * diamonds cut into its copper, copper while it is not connected and the Oculus mate green, glowing, while it is; kept for its placer, it keeps its
 * teal glint, dim until it is connected. A Ravenous Storage or Matrix only shows the sigil.
 */
public final class CovenantLook
{
    /** Widened to a covenant, whether or not its placer still belongs to it. */
    public static final BooleanProperty COVENANT = BooleanProperty.create("covenant");
    /** Connected: a coffer adding room, a Fold whose hoard it reaches, an Officiant with a station and nothing keeping it from working. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private CovenantLook()
    {
    }

    /**
     * Shows the look on the block at pos, changing its state only when the look changed.
     */
    public static void show(Level level, BlockPos pos, boolean covenant, boolean lit)
    {
        var state = level.getBlockState(pos);
        if (!state.hasProperty(COVENANT))
            return;
        var shown = state.setValue(COVENANT, covenant);
        if (shown.hasProperty(LIT))
            shown = shown.setValue(LIT, lit);
        if (shown != state)
            level.setBlock(pos, shown, Block.UPDATE_CLIENTS);
    }
}
