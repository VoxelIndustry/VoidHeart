package net.voxelindustry.voidheart.common.content.palatine;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Gisant;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.ArrayDeque;
import java.util.HashSet;

/**
 * A leaf of living metal that is a door: a narrow way's wicket behind a sealed door, or the door it comes out of, which from the hall reads as one
 * more false door. It is the halls' steel to look at and to break, but with someone close on its inner side, the way's, it opens, the whole leaf at
 * once, and shuts again once nobody is near. A wicket also opens from its outer side for whoever carries a warp shard; the far door never does.
 * Opened, it is gone from sight and lets everything through; its block stays, so the halls' knitting never takes it for lost.
 */
public class PalatineLeafBlock extends ModuleBlock
{
    /** Which way its inner side lies, toward the narrow way. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Whether it opens from outside for a warp shard's bearer. */
    public static final BooleanProperty WICKET = BooleanProperty.create("wicket");
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** How near a player must come for it to open, and how near one keeps it open, in blocks past its sides. */
    public static final double REACH = 3.0;
    /** How often the players in the halls look for leaves round them, and how often an open leaf looks for anyone left near it. */
    private static final int LOOK_TICKS = 4;
    private static final int SHUT_TICKS = 10;
    /** The most blocks one leaf holds. */
    private static final int MOST = 16;

    public PalatineLeafBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(WICKET, true).setValue(OPEN, false));
    }

    @Override
    public Module module()
    {
        return PANELS;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, WICKET, OPEN);
    }

    /** A closed leaf facing a way, as the halls are written. */
    public static BlockState closed(Direction facing, boolean wicket, int x, int y, int z)
    {
        var state = PalatineContent.LEAF.defaultBlockState().setValue(FACING, facing).setValue(WICKET, wicket);
        return PANELS.at(state, x, y, z);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return state.getValue(OPEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state)
    {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state)
    {
        return state.getValue(OPEN);
    }

    /** An open leaf shuts once nobody is near any of its blocks. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(OPEN))
            return;
        var leaf = leaf(level, pos);
        for (var at : leaf)
        {
            if (!level.getEntitiesOfClass(Player.class, new AABB(at).inflate(REACH), player -> !player.isSpectator()).isEmpty())
            {
                level.scheduleTick(pos, this, SHUT_TICKS);
                return;
            }
        }
        set(level, leaf, false);
    }

    public static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(PalatineLeafBlock::look);
    }

    /** Opens the leaves near the players in the halls that would open for them. */
    private static void look(ServerLevel level)
    {
        if (level.dimension() != VoidPalatine.WORLD_KEY || level.getGameTime() % LOOK_TICKS != 0)
            return;
        for (var player : level.players())
        {
            if (player.isSpectator())
                continue;
            var box = player.getBoundingBox().inflate(REACH);
            var cursor = new BlockPos.MutableBlockPos();
            for (int x = (int) Math.floor(box.minX); x <= (int) Math.floor(box.maxX); x++)
            {
                for (int y = (int) Math.floor(box.minY); y <= (int) Math.floor(box.maxY); y++)
                {
                    for (int z = (int) Math.floor(box.minZ); z <= (int) Math.floor(box.maxZ); z++)
                    {
                        var state = level.getBlockState(cursor.set(x, y, z));
                        if (!state.is(PalatineContent.LEAF) || state.getValue(OPEN) || !opensFor(state, cursor, player))
                            continue;
                        var leaf = leaf(level, cursor.immutable());
                        set(level, leaf, true);
                        if (state.getValue(WICKET))
                            Gisant.opened(level, cursor.immutable(), player);
                        // Each of its blocks looks, so the leaf still shuts if one of them is taken out of it
                        for (var at : leaf)
                            level.scheduleTick(at, PalatineContent.LEAF, SHUT_TICKS);
                    }
                }
            }
        }
    }

    /** Whether a leaf opens for a player: on its inner side always, on its outer side only a wicket, for whoever carries a warp shard. */
    static boolean opensFor(BlockState state, BlockPos pos, Player player)
    {
        var facing = state.getValue(FACING);
        double side = (player.getX() - (pos.getX() + 0.5)) * facing.getStepX() + (player.getZ() - (pos.getZ() + 0.5)) * facing.getStepZ();
        if (side > 0)
            return true;
        return state.getValue(WICKET) && player.getInventory().contains(stack -> stack.is(VoidHeartItems.WARP_SHARD));
    }

    /** The blocks of the leaf one block belongs to: every leaf block facing the same way joined to it in its plane. */
    private static HashSet<BlockPos> leaf(ServerLevel level, BlockPos start)
    {
        var facing = level.getBlockState(start).getValue(FACING);
        var leaf = new HashSet<BlockPos>();
        var open = new ArrayDeque<BlockPos>();
        leaf.add(start);
        open.add(start);
        while (!open.isEmpty() && leaf.size() < MOST)
        {
            var at = open.poll();
            for (var direction : Direction.values())
            {
                if (direction.getAxis() == facing.getAxis())
                    continue;
                var next = at.relative(direction);
                var state = level.getBlockState(next);
                if (state.is(PalatineContent.LEAF) && state.getValue(FACING) == facing && leaf.add(next))
                    open.add(next);
            }
        }
        return leaf;
    }

    private static void set(ServerLevel level, Iterable<BlockPos> leaf, boolean open)
    {
        BlockPos any = null;
        for (var at : leaf)
        {
            var state = level.getBlockState(at);
            if (state.is(PalatineContent.LEAF) && state.getValue(OPEN) != open)
                level.setBlock(at, state.setValue(OPEN, open), Block.UPDATE_ALL);
            any = at;
        }
        if (any != null)
            level.playSound(null, any, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 0.55F);
    }
}
