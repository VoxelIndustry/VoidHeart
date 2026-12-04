package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.essence.MultiEssenceStorage;
import org.jspecify.annotations.Nullable;

/**
 * Holds the essence element glyphs are paid in, one small tank for each of the four, filled by Ravenous Relays like any machine. Nothing is drawn back out.
 */
public class GravingTableTile extends TileBase implements IEssenceReceiver
{
    private static final int ASPECTS = 4;

    private MultiEssenceStorage tanks = new MultiEssenceStorage(RuneBalance.TABLE_TANK, ASPECTS);

    public GravingTableTile(BlockPos pos, BlockState state)
    {
        super(RuneContent.GRAVING_TABLE_TILE, pos, state);
    }

    /**
     * The essence an element glyph is paid in, or null for Void and Offering, which are not essences.
     */
    public static @Nullable EssenceType essenceOf(Glyph element)
    {
        return switch (element)
        {
            case FIERY -> EssenceRegistry.FIERY;
            case STILLNESS -> EssenceRegistry.STILLNESS;
            case SUFFERING -> EssenceRegistry.SUFFERING;
            case CONTRAVOID -> EssenceRegistry.CONTRAVOID;
            default -> null;
        };
    }

    private static boolean taken(EssenceType type)
    {
        return type == EssenceRegistry.FIERY || type == EssenceRegistry.STILLNESS || type == EssenceRegistry.SUFFERING || type == EssenceRegistry.CONTRAVOID;
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        return taken(type) ? tanks.spaceFor(type) : 0;
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        if (amount <= 0 || !taken(type))
            return 0;
        int received = tanks.fill(type, amount);
        if (received > 0)
            setChanged();
        return received;
    }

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

    public int held(EssenceType type)
    {
        return tanks.amountOf(type);
    }

    /**
     * @return whether it held this much and spent it
     */
    public boolean spend(EssenceType type, int amount)
    {
        if (tanks.amountOf(type) < amount)
            return false;
        tanks.drain(type, amount);
        setChanged();
        return true;
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        var fresh = new MultiEssenceStorage(RuneBalance.TABLE_TANK, ASPECTS);
        tag.read("tanks", MultiEssenceStorage.CODEC).ifPresent(read ->
        {
            for (var type : read.types())
                if (type != null && taken(type))
                    fresh.fill(type, read.amountOf(type));
        });
        tanks = fresh;
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        tag.store("tanks", MultiEssenceStorage.CODEC, tanks);
    }
}
