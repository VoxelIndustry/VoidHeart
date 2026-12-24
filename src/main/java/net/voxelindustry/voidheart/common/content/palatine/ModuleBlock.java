package net.voxelindustry.voidheart.common.content.palatine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.jspecify.annotations.Nullable;

/**
 * Stone whose pattern spans several blocks: ashlar laid in courses, banded malachite, metal in panels. Each block draws its part of the pattern from where it stands, so a wall reads as one piece whoever laid it and the joints of every face line up across the halls.
 */
public abstract class ModuleBlock extends Block
{
    /** How far a pattern runs along each axis before it repeats, and the properties that say where in it a block lies. */
    public record Module(int sizeX, int sizeY, int sizeZ, IntegerProperty x, IntegerProperty y, IntegerProperty z)
    {
        static Module of(String name, int sizeX, int sizeY, int sizeZ)
        {
            return new Module(sizeX, sizeY, sizeZ, IntegerProperty.create(name + "_x", 0, sizeX - 1), IntegerProperty.create(name + "_y", 0, sizeY - 1), IntegerProperty.create(name + "_z", 0, sizeZ - 1));
        }

        /** The state for a block laid at a place. */
        public BlockState at(BlockState state, int x, int y, int z)
        {
            return state.setValue(this.x, Math.floorMod(x, sizeX)).setValue(this.y, Math.floorMod(y, sizeY)).setValue(this.z, Math.floorMod(z, sizeZ));
        }

        public BlockState at(BlockState state, BlockPos pos)
        {
            return at(state, pos.getX(), pos.getY(), pos.getZ());
        }
    }

    /** Ashlar in courses two blocks high, its stones five and three blocks long, then four and four, so the joints break. */
    public static final Module ASHLAR = Module.of("course", 8, 4, 8);
    public static final Module VEINS = Module.of("vein", 4, 4, 4);
    public static final Module PANELS = Module.of("panel", 2, 2, 2);
    /** Riveted hull plate in sheets, their seams staggered from course to course. */
    public static final Module HULL = Module.of("hull", 8, 4, 8);

    protected ModuleBlock(Properties properties)
    {
        super(properties);
        var module = module();
        registerDefaultState(getStateDefinition().any().setValue(module.x(), 0).setValue(module.y(), 0).setValue(module.z(), 0));
    }

    public abstract Module module();

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var state = super.getStateForPlacement(context);
        return state == null ? null : module().at(state, context.getClickedPos());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        var module = module();
        builder.add(module.x(), module.y(), module.z());
    }

    public static final class Ashlar extends ModuleBlock
    {
        public Ashlar(Properties properties)
        {
            super(properties);
        }

        @Override
        public Module module()
        {
            return ASHLAR;
        }
    }

    public static final class Veined extends ModuleBlock
    {
        public Veined(Properties properties)
        {
            super(properties);
        }

        @Override
        public Module module()
        {
            return VEINS;
        }
    }

    public static final class Paneled extends ModuleBlock
    {
        public Paneled(Properties properties)
        {
            super(properties);
        }

        @Override
        public Module module()
        {
            return PANELS;
        }
    }

    public static final class Plated extends ModuleBlock
    {
        public Plated(Properties properties)
        {
            super(properties);
        }

        @Override
        public Module module()
        {
            return HULL;
        }
    }
}
