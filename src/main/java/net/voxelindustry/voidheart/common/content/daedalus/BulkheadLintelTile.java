package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.content.palace.PortcullisHousingBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.world.daedalus.BulkheadClock;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusBulkheads;

import java.util.ArrayList;
import java.util.List;

/**
 * One column of a bulkhead: the doorway's clock, set when the district was written, and how many rows of plate this column takes. Every tick it lets
 * one more row down, shoving whoever stands there aside, or takes the lowest back up, until the column matches its clock, so a reload or a column
 * knocked out by a boulder settles back on its own. Only the middle column of a doorway makes its sounds.
 */
public class BulkheadLintelTile extends BlockEntity
{
    private static final int RECOUNT_INTERVAL = 20;

    private long seed;
    private int clockRows = 1;
    private int rows;
    private boolean voice;
    private long burstUntil;
    /** How far its clock was moved on for review. */
    private long shift;

    private BulkheadClock clock;
    // A row something solid stopped, which waits for the plate to rise before it tries again
    private boolean jammed;
    private int known = -1;

    public BulkheadLintelTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.BULKHEAD_LINTEL, pos, state);
    }

    /**
     * @param clockRows how many rows the doorway's tallest column takes, which times its clock
     * @param rows      how many this column takes
     * @param voice     whether this column makes the doorway's sounds
     */
    public void setup(long seed, int clockRows, int rows, boolean voice)
    {
        this.seed = seed;
        this.clockRows = Math.max(1, clockRows);
        this.rows = Math.min(rows, DaedalusBulkheads.MOST_ROWS);
        this.voice = voice;
        clock = null;
        known = -1;
        setChanged();
    }

    private BulkheadClock clock()
    {
        if (clock == null)
            clock = new BulkheadClock(seed, clockRows);
        return clock;
    }

    void tick(ServerLevel level, BlockState state)
    {
        if (rows <= 0)
            return;
        long time = level.getGameTime();
        boolean burst = time < burstUntil;
        long clockTime = time + shift;
        var clock = clock();
        int wanted = burst ? 0 : Math.min(rows, clock.rowsDown(clockTime));
        // Fresh from the generator or a long unload, the plate settles at once and in silence, as if it had kept time all along
        boolean settling = known < 0;
        if (settling || wanted != known || time % RECOUNT_INTERVAL == 0)
            known = countRows(level);

        if (settling)
        {
            while (known < wanted && lower(level, state, false))
                ;
            while (known > wanted)
                raise(level, false);
        }
        else if (known < wanted && !jammed)
        {
            // Something solid in its way holds the plate there until it rises, and the next drop comes after the next warning
            if (!lower(level, state, true))
                jammed = true;
            else if (known == rows)
                seated(level);
        }
        else if (known > wanted)
            raise(level, true);
        var clockPhase = clock.phase(clockTime);
        if (clockPhase != BulkheadClock.Phase.CLOSING && clockPhase != BulkheadClock.Phase.SHUT)
            jammed = false;

        var phase = burst ? (known > 0 ? BulkheadLintelBlock.Phase.MOVING : BulkheadLintelBlock.Phase.OPEN) : shown(clockPhase);
        var previous = state.getValue(BulkheadLintelBlock.PHASE);
        if (phase != previous)
        {
            level.setBlock(worldPosition, state.setValue(BulkheadLintelBlock.PHASE, phase), Block.UPDATE_CLIENTS);
            if (settling)
                return;
            if (phase == BulkheadLintelBlock.Phase.WARNING)
                sound(level, VoidHeartSounds.BULKHEAD_GRIND, 0.9F);
            else if (phase == BulkheadLintelBlock.Phase.MOVING && previous == BulkheadLintelBlock.Phase.SHUT)
                sound(level, VoidHeartSounds.BULKHEAD_RAISE, 0.9F);
        }
    }

    /** The plate's last row has come down: only a plate seated in full slams, which a jammed one never is. */
    private void seated(ServerLevel level)
    {
        sound(level, VoidHeartSounds.BULKHEAD_SLAM, 1);
        // Loud enough for a warren's horns to carry
        if (voice)
            level.gameEvent(null, GameEvent.BLOCK_CLOSE, worldPosition.below());
    }

    private static BulkheadLintelBlock.Phase shown(BulkheadClock.Phase phase)
    {
        return switch (phase)
        {
            case OPEN -> BulkheadLintelBlock.Phase.OPEN;
            case WARNING -> BulkheadLintelBlock.Phase.WARNING;
            case CLOSING, OPENING -> BulkheadLintelBlock.Phase.MOVING;
            case SHUT -> BulkheadLintelBlock.Phase.SHUT;
        };
    }

    private int countRows(ServerLevel level)
    {
        var cursor = worldPosition.below().mutable();
        int count = 0;
        while (count < rows && level.getBlockState(cursor).getBlock() instanceof BulkheadPlateBlock)
        {
            cursor.move(Direction.DOWN);
            count++;
        }
        return count;
    }

    /** Lets the next row down, unless something solid stands in its way, which holds the plate there until it rises. */
    private boolean lower(ServerLevel level, BlockState state, boolean audible)
    {
        var row = worldPosition.below(known + 1);
        if (!PortcullisHousingBlock.canDropInto(level.getBlockState(row)))
            return false;
        var facing = state.getValue(BulkheadLintelBlock.FACING);
        PortcullisHousingBlock.shoveOut(level, row, facing);
        level.setBlock(row, VoidHeartBlocks.BULKHEAD_PLATE.defaultBlockState().setValue(BulkheadPlateBlock.AXIS, facing.getAxis()), Block.UPDATE_ALL);
        known++;
        if (audible)
            sound(level, VoidHeartSounds.BULKHEAD_CLANK, 0.6F);
        return true;
    }

    private void raise(ServerLevel level, boolean audible)
    {
        level.setBlock(worldPosition.below(known), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        known--;
        if (audible)
            sound(level, VoidHeartSounds.BULKHEAD_CLANK, 0.45F);
    }

    private void sound(ServerLevel level, SoundEvent sound, float volume)
    {
        if (voice)
            level.playSound(null, worldPosition.below(), sound, SoundSource.BLOCKS, volume, 0.9F + level.getRandom().nextFloat() * 0.15F);
    }

    /**
     * Knocks a bulkhead's plate open until it would next rise anyway: called when a boulder bursts through it. Every lintel of the doorway, found along
     * the lintel's row, lets go.
     *
     * @param plate a row of the plate
     */
    public static void burst(ServerLevel level, BlockPos plate)
    {
        var cursor = plate.mutable();
        for (int up = 0; up <= DaedalusBulkheads.MOST_ROWS && level.getBlockState(cursor).getBlock() instanceof BulkheadPlateBlock; up++)
            cursor.move(Direction.UP);
        if (!(level.getBlockEntity(cursor) instanceof BulkheadLintelTile hit))
            return;
        long time = level.getGameTime();
        long until = hit.clock().burstEnd(time + hit.shift) - hit.shift;
        for (var lintel : hit.doorway(level))
        {
            lintel.burstUntil = until;
            lintel.setChanged();
        }
    }

    /**
     * Moves the doorway's clock on so the phase starts now, and ends any burst: for review.
     */
    public void skipTo(ServerLevel level, BulkheadClock.Phase phase)
    {
        long shift = clock().shiftTo(level.getGameTime() + this.shift, phase) + this.shift;
        for (var lintel : doorway(level))
        {
            lintel.shift = shift;
            lintel.burstUntil = 0;
            lintel.setChanged();
        }
    }

    /** Every lintel of this one's doorway, this one first: the ones beside it along its row that keep the same clock. */
    public List<BulkheadLintelTile> doorway(ServerLevel level)
    {
        var found = new ArrayList<BulkheadLintelTile>();
        found.add(this);
        var lateral = getBlockState().getValue(BulkheadLintelBlock.FACING).getClockWise();
        for (var side : new Direction[] { lateral, lateral.getOpposite() })
        {
            // Columns of a doorway may hang their lintels at different heights, under a frame's trim or not
            var next = worldPosition.relative(side);
            for (int step = 0; step < DaedalusBulkheads.MOST_ROWS + 1; step++)
            {
                BulkheadLintelTile other = null;
                for (int dy = -1; dy <= 1 && other == null; dy++)
                    if (level.getBlockEntity(next.above(dy)) instanceof BulkheadLintelTile candidate && candidate.seed == seed)
                        other = candidate;
                if (other == null)
                    break;
                found.add(other);
                next = other.worldPosition.relative(side);
            }
        }
        return found;
    }

    /** The lintel over a doorway's column, found up from its floor, or null when it isn't loaded or there is none. */
    public static BulkheadLintelTile over(ServerLevel level, int x, int floorY, int z)
    {
        for (int y = floorY + 1; y <= floorY + DaedalusBulkheads.MOST_ROWS + 1; y++)
        {
            var pos = new BlockPos(x, y, z);
            if (!level.isLoaded(pos))
                return null;
            if (level.getBlockEntity(pos) instanceof BulkheadLintelTile lintel)
                return lintel;
        }
        return null;
    }

    public int rows()
    {
        return rows;
    }

    /** Whether a boulder burst its plate open, which holds until it would next rise anyway. */
    public boolean isBurst(long gameTime)
    {
        return gameTime < burstUntil;
    }

    public boolean isVoice()
    {
        return voice;
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putLong("seed", seed);
        output.putInt("clock_rows", clockRows);
        output.putInt("rows", rows);
        output.putBoolean("voice", voice);
        output.putLong("burst_until", burstUntil);
        output.putLong("shift", shift);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        seed = input.getLongOr("seed", 0);
        clockRows = Math.max(1, input.getIntOr("clock_rows", 1));
        rows = Math.clamp(input.getIntOr("rows", 0), 0, DaedalusBulkheads.MOST_ROWS);
        voice = input.getBooleanOr("voice", false);
        burstUntil = input.getLongOr("burst_until", 0);
        shift = input.getLongOr("shift", 0);
        clock = null;
        known = -1;
    }
}
