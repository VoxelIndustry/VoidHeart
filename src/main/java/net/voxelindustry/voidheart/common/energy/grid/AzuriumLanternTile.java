package net.voxelindustry.voidheart.common.energy.grid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * An azurium lantern in its level's {@link VoidGrid}: a pylon whose bundle is its own glass, holding no field, whose arcs leave from the light inside it.
 */
public class AzuriumLanternTile extends AzuriumPylonTile
{
    // The middle of the lantern's body in pixels, standing and hanging, matching vanilla's lantern templates
    private static final double STANDING_LIGHT = 3.5;
    private static final double HANGING_LIGHT  = 4.5;

    public AzuriumLanternTile(BlockPos pos, BlockState state)
    {
        super(VoidGridContent.AZURIUM_LANTERN_TILE, pos, state);
    }

    @Override
    public boolean hanging()
    {
        return getBlockState().hasProperty(LanternBlock.HANGING) && getBlockState().getValue(LanternBlock.HANGING);
    }

    @Override
    public BlockPos bundlePos()
    {
        return getBlockPos();
    }

    @Override
    public Vec3 tip()
    {
        return bundleCenter();
    }

    @Override
    public Vec3 bundleCenter()
    {
        var pos = getBlockPos();
        return new Vec3(pos.getX() + 0.5, pos.getY() + (hanging() ? HANGING_LIGHT : STANDING_LIGHT) / 16D, pos.getZ() + 0.5);
    }
}
