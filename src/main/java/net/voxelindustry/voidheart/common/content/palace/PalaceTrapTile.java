package net.voxelindustry.voidheart.common.content.palace;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;

import java.util.ArrayList;
import java.util.List;

/**
 * Knows the portcullis housings over its room's doorways, handed to it as the palace is written, and drops them all when its tile is sprung. Once sprung it
 * stays quiet until the gates have been down, wound back up and {@link #REARM_TICKS} more have passed. A Seneschal's keys disarm it for good.
 */
public class PalaceTrapTile extends TileBase
{
    public static final int REARM_TICKS = 200;
    /** Long enough for every gate to drop, stay down and wind back up before the tile arms again. */
    public static final int QUIET_TICKS = PortcullisHousingBlock.WARNING_TICKS + PortcullisHousingBlock.MOST_ROWS * PortcullisHousingBlock.ROW_TICKS * 2
            + PortcullisHousingBlock.DOWN_TICKS + REARM_TICKS;
    /** Housings further than this belong to some other room, so a link this long can only come from damaged data. */
    public static final int MOST_REACH = 48;
    public static final int MOST_HOUSINGS = 96;

    private final List<BlockPos> housings = new ArrayList<>();
    private long armedAt;
    private boolean disarmed;

    public PalaceTrapTile(BlockPos pos, BlockState state)
    {
        super(PalaceContent.TRAP_TILE_TILE, pos, state);
    }

    public List<BlockPos> housings()
    {
        return housings;
    }

    /**
     * Set as the dungeon is written, before anyone can see it.
     */
    public void link(List<BlockPos> housings)
    {
        this.housings.clear();
        for (var housing : housings)
            keep(housing);
        setChanged();
    }

    private void keep(BlockPos housing)
    {
        if (housings.size() < MOST_HOUSINGS && Math.abs(housing.getX() - getBlockPos().getX()) <= MOST_REACH
                && Math.abs(housing.getZ() - getBlockPos().getZ()) <= MOST_REACH && Math.abs(housing.getY() - getBlockPos().getY()) <= MOST_REACH)
            housings.add(housing.immutable());
    }

    public boolean isArmed(long gameTime)
    {
        return !disarmed && gameTime >= armedAt;
    }

    public boolean isDisarmed()
    {
        return disarmed;
    }

    /** Never springs again, as a coffer opened with the Seneschal's keys. */
    public void disarm()
    {
        disarmed = true;
        setChanged();
    }

    /**
     * Clicks, and drops every gate of its room that is wound up.
     *
     * @return whether it was armed
     */
    public boolean spring(ServerLevel level)
    {
        long time = level.getGameTime();
        if (!isArmed(time))
            return false;
        armedAt = time + QUIET_TICKS;
        setChanged();
        level.playSound(null, getBlockPos(), PalaceSounds.TRAP_CLICK, SoundSource.BLOCKS, 0.9F, 0.8F + level.getRandom().nextFloat() * 0.2F);
        for (var housing : housings)
        {
            if (level.isLoaded(housing))
                PortcullisHousingBlock.spring(level, housing);
        }
        return true;
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        housings.clear();
        input.read("housings", BlockPos.CODEC.listOf()).orElse(List.of()).forEach(this::keep);
        armedAt = input.getLongOr("armed_at", 0);
        disarmed = input.getBooleanOr("disarmed", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        if (!housings.isEmpty())
            output.store("housings", BlockPos.CODEC.listOf(), housings);
        if (armedAt != 0)
            output.putLong("armed_at", armedAt);
        if (disarmed)
            output.putBoolean("disarmed", true);
    }
}
