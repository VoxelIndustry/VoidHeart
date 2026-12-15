package net.voxelindustry.voidheart.client.glebe;

import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.Locus;

import java.util.List;
import java.util.Set;

/**
 * A glebe cell's colours: its body, drawn pale, takes its feed's hue, as the Grafting Bench's sketches colour a strain, and its glints and ripe seeds take
 * its yield's, so two strains growing side by side read apart.
 */
public final class GlebeTints
{
    private GlebeTints()
    {
    }

    public static int feed(Allele feed)
    {
        return switch (feed)
        {
            case LIGHT -> 0xFFC6A6DC;
            case WATER -> 0xFF86AADA;
            case DARK -> 0xFF7E5496;
            case LEY -> 0xFF5ED8C2;
            case VOID -> 0xFFA868F6;
            case SEEP -> 0xFFA83A44;
            case CARRION -> 0xFFC8AA90;
            default -> 0xFF9C6EA2;
        };
    }

    public static int yield(Allele yield)
    {
        return switch (yield)
        {
            case GLOW -> 0xFFFFF6C0;
            case FRUIT -> 0xFFEFA650;
            case SAP -> 0xFFD8AE40;
            case ESSENCE -> 0xFF78DCEA;
            case SHADE -> 0xFF2A1A34;
            case SPORES -> 0xFFDCD2AE;
            default -> 0xFFC99AD0;
        };
    }

    private record Layer(Property<Integer> property, Locus locus, boolean body) implements BlockTintSource
    {
        @Override
        public int color(BlockState state)
        {
            var allele = Allele.of(locus).get(state.getValue(property));
            return body ? feed(allele) : GlebeTints.yield(allele);
        }

        @Override
        public Set<Property<?>> relevantProperties()
        {
            return Set.of(property);
        }
    }

    public static void register()
    {
        BlockColorRegistry.register(List.of(new Layer(GlebeCellBlock.FEED, Locus.FEED, true), new Layer(GlebeCellBlock.YIELD, Locus.YIELD, false)),
                GlebeContent.GLEBE_CARPET, GlebeContent.GLEBE_STALK, GlebeContent.GLEBE_CREEPER, GlebeContent.GLEBE_CANOPY, GlebeContent.GLEBE_ROOT);
        BlockColorRegistry.register(List.of(new Layer(GlebeCellBlock.FEED, Locus.FEED, true)), GlebeContent.GLEBE_TRUNK);
    }
}
