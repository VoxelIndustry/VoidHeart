package net.voxelindustry.voidheart.client.glebe;

import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.HedgeCrossBlock;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.StrainSketch;
import net.voxelindustry.voidheart.common.content.glebe.TrellisBlock;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * A glebe cell's colours. Its leaves are painted in their feed's own ({@link GlebeSheets}); what is drawn pale, its stems, its litter and its bulb, takes
 * the feed's plain green here, and its glints and ripe seeds take its yield's, so two strains growing side by side read apart.
 */
public final class GlebeTints
{
    /** What a wilted potted plant's leaves and yield brown to. */
    private static final int WILTED       = 0xFFA8925E;
    private static final int WILTED_YIELD = 0xFF7A5A40;
    /** What its painted leaves and its marks do, over their own colours. */
    private static final int WILTED_PAINT = 0xFFE0A070;

    /** What a wilted potted plant's tinted faces brown to: its body the first layer, its painted leaves, its yield any other. */
    public static int wilted(int layer)
    {
        return layer == 0 ? WILTED : layer == GlebeSheets.PAINTED ? WILTED_PAINT : WILTED_YIELD;
    }

    /** A plant drawn out of the world by its block, browned if it has wilted, in its temper's marks. It is itself the level both are asked of. */
    static final class Wilting extends MovingBlockRenderState
    {
        boolean          wilted;
        @Nullable Allele temper;
    }

    private GlebeTints()
    {
    }

    /** A feed's green, over what is drawn in middling greys. */
    public static int feed(Allele feed)
    {
        return switch (feed.kind())
        {
            case LIGHT -> 0xFF95EE59;
            case WATER -> 0xFF56B36A;
            case DARK -> 0xFF4E9851;
            case LEY -> 0xFF64E45A;
            case VOID -> 0xFF315944;
            case SEEP -> 0xFF899D41;
            case CARRION -> 0xFFC5CA72;
            case BLOOD -> 0xFF438951;
            default -> 0xFF80C080;
        };
    }

    public static int yield(Allele yield)
    {
        return switch (yield.kind())
        {
            case GLOW -> 0xFFFFF6C0;
            case FRUIT -> 0xFFEFA650;
            case SAP -> 0xFFD8AE40;
            case ESSENCE -> 0xFF78DCEA;
            case SHADE -> 0xFF2A1A34;
            case SPORES -> 0xFFDCD2AE;
            case ARMED -> 0xFFC8485A;
            case null, default -> 0xFFC99AD0;
        };
    }

    /** The vines on a bower's Trellis, a quiet green beside any flower. */
    private static final int BOWER_VINES = 0xFF7FA884;

    /** The flowers on a bower's Trellis, in its canopy's temper. */
    private enum Blossom implements BlockTintSource
    {
        INSTANCE;

        @Override
        public int color(BlockState state)
        {
            var temper = state.getValue(TrellisBlock.BLOOM).temper;
            return temper == null ? 0xFFFFFFFF : StrainSketch.temperColour(temper);
        }

        @Override
        public Set<Property<?>> relevantProperties()
        {
            return Set.of(TrellisBlock.BLOOM);
        }
    }

    /** One half of a hedge cross, in the hue of the strain it takes after. */
    private record Half(Property<Integer> feed) implements BlockTintSource
    {
        @Override
        public int color(BlockState state)
        {
            return GlebeTints.feed(Allele.of(Locus.FEED).get(state.getValue(feed)));
        }

        @Override
        public Set<Property<?>> relevantProperties()
        {
            return Set.of(feed);
        }
    }

    private record Layer(Property<Integer> property, boolean body) implements BlockTintSource
    {
        @Override
        public int color(BlockState state)
        {
            return body ? feed(Allele.of(Locus.FEED).get(state.getValue(property))) : GlebeTints.yield(GlebeCellBlock.yieldOf(state));
        }

        @Override
        public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos)
        {
            return level instanceof Wilting plant && plant.wilted ? wilted(body ? 0 : 1) : color(state);
        }

        @Override
        public Set<Property<?>> relevantProperties()
        {
            return Set.of(property);
        }
    }

    /**
     * Undergrowth takes the feed of the carpet growing beside it, a side first and then a corner, since its block's state names only its own strain. Held
     * or out of the world, it takes the plain feed's.
     */
    private static final class Undergrowth implements BlockTintSource
    {
        private static final int[][] AROUND = { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 }, { -1, -1 }, { 1, -1 }, { 1, 1 }, { -1, 1 } };

        @Override
        public int color(BlockState state)
        {
            return feed(Allele.LIGHT);
        }

        @Override
        public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos)
        {
            return feed(Allele.of(Locus.FEED).get(feedBeside(level, pos)));
        }
    }

    /** The feed of the carpet growing beside a place, a side first and then a corner, as its place among the feeds; the plain one's beside none. */
    static int feedBeside(BlockAndTintGetter level, BlockPos pos)
    {
        var near = new BlockPos.MutableBlockPos();
        for (var offset : Undergrowth.AROUND)
        {
            var carpet = level.getBlockState(near.setWithOffset(pos, offset[0], 0, offset[1]));
            if (carpet.is(GlebeContent.GLEBE_CARPET))
                return carpet.getValue(GlebeCellBlock.FEED);
        }
        return Allele.of(Locus.FEED).indexOf(Allele.LIGHT);
    }

    /** A painted leaf's, which has colours of its own: none, but for the brown of a wilted plant. */
    private enum Painted implements BlockTintSource
    {
        INSTANCE;

        @Override
        public int color(BlockState state)
        {
            return 0xFFFFFFFF;
        }

        @Override
        public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos)
        {
            return level instanceof Wilting plant && plant.wilted ? WILTED_PAINT : 0xFFFFFFFF;
        }
    }

    public static void register()
    {
        var feed = new Layer(GlebeCellBlock.FEED, true);
        var yield = new Layer(GlebeCellBlock.YIELD, false);
        var under = new Undergrowth();
        var plain = BlockTintSources.constant(0xFFFFFFFF);
        // The fourth is every painted leaf's, whatever its block
        BlockColorRegistry.register(List.of(feed, yield, under, Painted.INSTANCE), GlebeContent.GLEBE_CARPET, GlebeContent.GLEBE_CANOPY, GlebeContent.GLEBE_ROOT,
                GlebeContent.GLEBE_STALK, GlebeContent.GLEBE_CREEPER);
        BlockColorRegistry.register(List.of(new Half(HedgeCrossBlock.MOTHER), new Half(HedgeCrossBlock.FATHER), plain, Painted.INSTANCE), GlebeContent.HEDGE_CROSS);
        BlockColorRegistry.register(List.of(BlockTintSources.constant(BOWER_VINES), Blossom.INSTANCE), GlebeContent.TRELLIS);
        // A trunk yields nothing, so its second layer is left plain
        BlockColorRegistry.register(List.of(feed, plain, under, Painted.INSTANCE), GlebeContent.GLEBE_TRUNK);
    }
}
