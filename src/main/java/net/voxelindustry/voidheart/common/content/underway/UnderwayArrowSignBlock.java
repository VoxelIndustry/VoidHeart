package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwayWayfinding;
import net.voxelindustry.voidheart.common.world.underway.UnderwaySignGuide;

import java.util.Locale;

/**
 * An arrow sign of the Underway, pointing the way to its sector's hub as it was written ({@link UnderwaySignGuide}). One set by hand, or written before
 * signs pointed, leads nowhere and keeps its arrow to the right.
 */
public class UnderwayArrowSignBlock extends UnderwayPropBlock
{
    public enum Point implements StringRepresentable
    {
        RIGHT,
        LEFT;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Leads implements StringRepresentable
    {
        NOWHERE,
        CROSSING,
        SHUT,
        ATELIER;

        public static Leads of(UnderwayWayfinding.Lead lead)
        {
            return switch (lead)
            {
                case NONE -> NOWHERE;
                case CROSSING -> CROSSING;
                case SHUT -> SHUT;
                case ATELIER -> ATELIER;
            };
        }

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Point> POINT = EnumProperty.create("point", Point.class);
    public static final EnumProperty<Leads> LEADS = EnumProperty.create("leads", Leads.class);

    public UnderwayArrowSignBlock(Properties properties, UnderwayProp prop)
    {
        super(properties, prop);
        registerDefaultState(defaultBlockState().setValue(POINT, Point.RIGHT).setValue(LEADS, Leads.NOWHERE));
    }

    /** @return a sign written by the plan as it shows */
    public static BlockState written(BlockState sign, UnderwaySignGuide.Sign shown)
    {
        if (shown.point() == UnderwaySignGuide.POINT_NONE)
            return sign;
        return sign.setValue(POINT, shown.point() == UnderwaySignGuide.POINT_LEFT ? Point.LEFT : Point.RIGHT).setValue(LEADS, Leads.of(shown.lead()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder);
        builder.add(POINT, LEADS);
    }
}
