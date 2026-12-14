package net.voxelindustry.voidheart.common.energy.distil;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import org.jspecify.annotations.Nullable;

/**
 * A tap set into a band's wall: relays and collectors bring the band the rung above as its input through it, and it gives out what the band made, as
 * a collector gives what it gathered. It holds nothing itself, only opens onto its band in the Pit Head, which tells it where it stands at every scan.
 */
public class PitTapTile extends TileBase implements IEssenceReceiver
{
    /** The Head of the pit it stands in, told at the Head's last scan and not saved, so a reload waits for the next scan. */
    @Nullable
    private BlockPos head;

    public PitTapTile(BlockPos pos, BlockState state)
    {
        super(DistilContent.PIT_TAP_TILE, pos, state);
    }

    void attach(BlockPos head)
    {
        this.head = head;
    }

    private record Opening(PitHeadTile head, int band)
    {
        DistillRung rung()
        {
            return head.rung(band);
        }
    }

    /**
     * @return the band it opens onto, or null while no formed pit counts it in its walls
     */
    private @Nullable Opening opening()
    {
        if (head == null || level == null || !level.isLoaded(head) || !(level.getBlockEntity(head) instanceof PitHeadTile pitHead))
            return null;
        var band = pitHead.bandOfTap(worldPosition);
        return band < 0 ? null : new Opening(pitHead, band);
    }

    /**
     * @return the band it opens onto, from 0, or -1
     */
    public int band()
    {
        var opening = opening();
        return opening == null ? -1 : opening.band();
    }

    private static boolean takes(Opening opening, EssenceType type)
    {
        var above = opening.rung().above();
        return above != null && DistilKinds.essence(above) == type;
    }

    private static boolean gives(Opening opening, EssenceType type)
    {
        return DistilKinds.essence(opening.rung()) == type;
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        var opening = opening();
        if (opening == null || !takes(opening, type))
            return 0;
        return DistillBalance.BAND_TANK - opening.head().input(opening.band());
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        var opening = opening();
        if (opening == null || !takes(opening, type))
            return 0;
        return opening.head().addInput(opening.band(), amount);
    }

    /**
     * Only what it gives out: the band's input is never handed back, so machines counting their suppliers must not count it.
     */
    @Override
    public int amountOf(EssenceType type)
    {
        return yields(type);
    }

    /**
     * @return how much of the rung above the band holds as its input, for Jade
     */
    public int inputHeld()
    {
        var opening = opening();
        return opening == null ? 0 : opening.head().input(opening.band());
    }

    /**
     * Every tap of one band opens onto the same tanks, so suppliers count them once.
     */
    @Override
    public Object essencePool()
    {
        var opening = opening();
        return opening == null ? this : opening;
    }

    /**
     * Never drawn from as a store: what it gives goes out through {@link #drainYield}.
     */
    @Override
    public int extract(EssenceType type, int amount)
    {
        return 0;
    }

    @Override
    public int yields(EssenceType type)
    {
        var opening = opening();
        return opening != null && gives(opening, type) ? opening.head().output(opening.band()) : 0;
    }

    @Override
    public float yieldFill(EssenceType type)
    {
        return Math.min(1, yields(type) / (float) DistillBalance.BAND_TANK);
    }

    @Override
    public int drainYield(EssenceType type, int amount)
    {
        var opening = opening();
        return opening != null && gives(opening, type) ? opening.head().takeOutput(opening.band(), amount) : 0;
    }

    @Override
    public void restore(EssenceType type, int amount)
    {
        var opening = opening();
        if (opening == null)
            return;
        if (gives(opening, type))
            opening.head().restoreOutput(opening.band(), amount);
        else
            receive(type, amount);
    }
}
