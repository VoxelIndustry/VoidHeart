package net.voxelindustry.voidheart.common.invasion.keep;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import org.jspecify.annotations.Nullable;

/**
 * A keep's tear in its top chamber. Relays bound to it by hand pour Contravoid into the suture its keep keeps in {@link KeepHold}, as fast as it takes it
 * while someone holds the chamber; clients get only what its look needs: how much is stitched, whether it is held, and when it started to close. Once its
 * keep has fallen it stays as part of the ruin, its bands lying where they fell.
 */
public class KeepTearTile extends TileBase implements IEssenceReceiver
{
    /** How finely the stitching is sent to clients. */
    private static final float SYNC_STEP = 0.01F;

    // Saved and synced
    private long    node;
    private long    seed;
    private float   sutured;
    private boolean held;
    private long    closingSince = -1;
    private boolean closed;

    public KeepTearTile(BlockPos pos, BlockState state)
    {
        super(InvasionContent.KEEP_TEAR_TILE, pos, state);
    }

    void bind(KeepBreach keep)
    {
        node = keep.node();
        seed = keep.seed();
        closed = false;
        closingSince = -1;
        setChanged();
        sync();
    }

    /** Brings what clients draw up to its keep's hold, sending it only when it changed enough to show. */
    void look(KeepHold hold, boolean held)
    {
        float share = hold.share();
        if (Math.abs(share - sutured) >= SYNC_STEP || (share != sutured && (share == 0 || share == 1)) || held != this.held
                || hold.closingSince() != closingSince)
        {
            sutured = share;
            this.held = held;
            closingSince = hold.closingSince();
            setChanged();
            sync();
        }
    }

    /** Its keep has fallen: it stays as part of the ruin and takes nothing more. */
    void fall(long closingSince)
    {
        closed = true;
        this.closingSince = closingSince;
        sutured = 1;
        held = false;
        setChanged();
        sync();
    }

    public @Nullable KeepBreach keep()
    {
        return closed || !(level instanceof ServerLevel server) ? null : KeepState.get(server).get(node);
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        var keep = keep();
        return type != EssenceRegistry.CONTRAVOID || keep == null || !heldNow(keep) ? 0 : keep.hold().room(level.getGameTime());
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        var keep = keep();
        if (type != EssenceRegistry.CONTRAVOID || keep == null || !heldNow(keep))
            return 0;
        int taken = keep.hold().pay(amount, level.getGameTime());
        if (taken > 0)
            KeepState.get((ServerLevel) level).changed();
        return taken;
    }

    /** Whether someone stands in the chamber this moment, as its hold's last look may be a little old once they left. */
    private boolean heldNow(KeepBreach keep)
    {
        return !KeepHolding.holders((ServerLevel) level, keep).isEmpty();
    }

    /** Nothing paid can be drawn back out. */
    @Override
    public int amountOf(EssenceType type)
    {
        return 0;
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        return 0;
    }

    /**
     * Suturing a keep is a choice: only a relay bound to it by hand pours into it. Fallen, it lets go of its relays, so a keep risen again in its place
     * isn't bound unasked.
     */
    @Override
    public boolean bindsDeliberately()
    {
        return !closed;
    }

    @Override
    public boolean directlyFed()
    {
        return false;
    }

    @Override
    public boolean linkable()
    {
        return !closed;
    }

    public long node()
    {
        return node;
    }

    public long seed()
    {
        return seed;
    }

    /** Share of its suture stitched, from 0 to 1. */
    public float sutured()
    {
        return sutured;
    }

    /** Whether someone holds its chamber, so its suture pours. */
    public boolean held()
    {
        return held;
    }

    /** When it started to close, or -1. */
    public long closingSince()
    {
        return closingSince;
    }

    /** Whether its keep has fallen, leaving it part of the ruin. */
    public boolean isClosed()
    {
        return closed;
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        node = input.getLongOr("node", 0);
        seed = input.getLongOr("seed", 0);
        float share = input.getFloatOr("sutured", 0);
        sutured = Float.isFinite(share) ? Math.clamp(share, 0, 1) : 0;
        held = input.getBooleanOr("held", false);
        closingSince = Math.max(-1, input.getLongOr("closingSince", -1));
        closed = input.getBooleanOr("closed", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putLong("node", node);
        output.putLong("seed", seed);
        output.putFloat("sutured", sutured);
        output.putBoolean("held", held);
        output.putLong("closingSince", closingSince);
        output.putBoolean("closed", closed);
    }
}
