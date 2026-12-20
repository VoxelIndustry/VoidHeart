package net.voxelindustry.voidheart.client.shores;

import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamBlock;

import java.util.List;
import java.util.Set;

/**
 * Dyes a dungeon's sack of flotsam by the theme it washed from, its cloth's only tint: soaked muted shades of each theme's own colour, so the sacks along
 * a strand tell their worlds apart at a glance. A crate or a case has no tinted face.
 */
public final class FlotsamCloth implements BlockTintSource
{
    /** Each dungeon theme's cloth, in the order of its {@code DungeonTheme}. */
    private static final int[] DYES = {
            0x7A5A9A, // cathedral
            0xA0603A, // foundry
            0xA04050, // palace
            0xB09050, // temple
            0x5A8050, // forest
            0xA07088, // mycosis
            0x40808A, // depths
            0x8AA8C0, // rime
            0xC0A070, // glassed
            0xC8C0B0, // salt pits
            0x9070B0, // geode
            0x8A3040, // theatre
            0x806048  // monastery
    };

    private FlotsamCloth()
    {
    }

    public static void register()
    {
        BlockColorRegistry.register(List.of(new FlotsamCloth()), ShoresContent.FLOTSAM);
    }

    @Override
    public int color(BlockState state)
    {
        return 0xFF000000 | DYES[Math.min(state.getValue(FlotsamBlock.CLOTH), DYES.length - 1)];
    }

    @Override
    public Set<Property<?>> relevantProperties()
    {
        return Set.of(FlotsamBlock.CLOTH);
    }
}
