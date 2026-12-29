package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;

/** What relays bound to it by hand pour Contravoid into to shut the wound over a Barren graft. It keeps nothing itself: {@link Grafts} does. */
public class StemCutTile extends TileBase implements IEssenceReceiver
{
    public StemCutTile(BlockPos pos, BlockState state)
    {
        super(InvasionContent.STEM_CUT_TILE, pos, state);
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        if (type != EssenceRegistry.CONTRAVOID || !(level instanceof ServerLevel server))
            return 0;
        var overgrowth = Grafts.cutAt(server, worldPosition);
        return overgrowth == null ? 0 : Grafts.room(server, overgrowth);
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        int taken = Math.min(amount, spaceFor(type));
        if (taken > 0)
            Grafts.pay((ServerLevel) level, Grafts.cutAt((ServerLevel) level, worldPosition), taken);
        return Math.max(0, taken);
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

    /** Shutting it is a choice, so a relay carrying its breath away never pours that back in unasked. */
    @Override
    public boolean bindsDeliberately()
    {
        return true;
    }

    @Override
    public boolean directlyFed()
    {
        return false;
    }
}
