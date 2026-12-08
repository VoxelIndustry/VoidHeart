package net.voxelindustry.voidheart.common.content.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.forest.SnareRootBlock.Stage;

import java.util.Comparator;

/**
 * Runs a snare root on the server: it waits for something living to walk under it, twitches a moment as a warning, then lashes a tangle round whatever is
 * still within reach under it, holds, and draws back up for a while before it can catch again. Players in creative or spectator never set it off.
 */
public class SnareRootTile extends TileBase
{
    /** How far under the root it feels and reaches: the air between it and the ground. */
    public static final int DROP = 3;
    public static final int TWITCH_TICKS = 6;
    /** How long a tangle holds before it lets go by itself. */
    public static final int HOLD_TICKS = 160;
    public static final int REARM_TICKS = 600;
    /** How far to the side of its column a lash still finds what set it off. */
    public static final double LASH_REACH = 1.5;
    private static final double FEEL_REACH = 0.4;
    private static final int MOST_CAUGHT = 2;

    private int timer;

    public SnareRootTile(BlockPos pos, BlockState state)
    {
        super(ForestContent.SNARE_ROOT_TILE, pos, state);
    }

    void tick(Level level, BlockState state)
    {
        var stage = state.getValue(SnareRootBlock.STAGE);
        if (stage == Stage.ARMED)
        {
            if (level.getGameTime() % 2 == 0 && !level.getEntitiesOfClass(LivingEntity.class, column(FEEL_REACH), SnareRootTile::catchable).isEmpty())
            {
                set(level, state, Stage.TWITCH, TWITCH_TICKS);
                level.playSound(null, getBlockPos(), ForestSounds.SNARE_RUSTLE, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
            }
            return;
        }
        if (--timer > 0)
            return;
        switch (stage)
        {
            case TWITCH ->
            {
                boolean caught = lash(level);
                set(level, state, caught ? Stage.LASHED : Stage.DRAWN, caught ? HOLD_TICKS : REARM_TICKS / 4);
            }
            case LASHED -> set(level, state, Stage.DRAWN, REARM_TICKS);
            case DRAWN -> set(level, state, Stage.ARMED, 0);
            default -> { }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        timer = input.getIntOr("timer", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        if (timer > 0)
            output.putInt("timer", timer);
    }

    private void set(Level level, BlockState state, Stage stage, int ticks)
    {
        timer = ticks;
        setChanged();
        level.setBlock(getBlockPos(), state.setValue(SnareRootBlock.STAGE, stage), Block.UPDATE_CLIENTS);
    }

    /**
     * Tangles the nearest living things under the root at their feet and chest, and reports whether it caught any.
     */
    private boolean lash(Level level)
    {
        var pos = getBlockPos();
        var targets = level.getEntitiesOfClass(LivingEntity.class, column(LASH_REACH), SnareRootTile::catchable);
        targets.sort(Comparator.comparingDouble(entity -> entity.distanceToSqr(pos.getX() + 0.5, entity.getY(), pos.getZ() + 0.5)));
        int caught = 0;
        for (var target : targets)
        {
            if (caught >= MOST_CAUGHT)
                break;
            var feet = target.blockPosition();
            boolean tied = tangle(level, feet);
            tied |= tangle(level, feet.above());
            if (tied)
                caught++;
        }
        level.playSound(null, pos, ForestSounds.SNARE_LASH, SoundSource.BLOCKS, 1.0F, 0.8F + level.getRandom().nextFloat() * 0.2F);
        return caught > 0;
    }

    private static boolean tangle(Level level, BlockPos at)
    {
        var state = level.getBlockState(at);
        if (!state.isAir() && !state.is(ForestContent.TOXIC_FLOOD))
            return state.is(ForestContent.SNARE_TANGLE);
        level.setBlock(at, ForestContent.SNARE_TANGLE.defaultBlockState(), Block.UPDATE_ALL);
        level.scheduleTick(at, ForestContent.SNARE_TANGLE, HOLD_TICKS);
        return true;
    }

    private AABB column(double reach)
    {
        var pos = getBlockPos();
        return new AABB(pos.getX() + 0.5 - reach, pos.getY() - DROP, pos.getZ() + 0.5 - reach, pos.getX() + 0.5 + reach, pos.getY(), pos.getZ() + 0.5 + reach);
    }

    private static boolean catchable(LivingEntity entity)
    {
        if (!entity.isAlive() || entity.isSpectator())
            return false;
        return !(entity instanceof Player player) || !player.isCreative();
    }
}
