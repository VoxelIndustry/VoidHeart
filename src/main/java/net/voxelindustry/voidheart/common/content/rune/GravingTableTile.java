package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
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
 * <p>
 * It also keeps the slate or staff laid on it, saved and synced so it is drawn above the table for anyone to see, and dropped only when the table breaks.
 */
public class GravingTableTile extends TileBase implements IEssenceReceiver
{
    private static final int ASPECTS = 4;

    private MultiEssenceStorage tanks = new MultiEssenceStorage(RuneBalance.TABLE_TANK, ASPECTS);
    private final SimpleContainer work = new SimpleContainer(1)
    {
        @Override
        public void setChanged()
        {
            super.setChanged();
            laidChanged();
        }
    };

    public GravingTableTile(BlockPos pos, BlockState state)
    {
        super(RuneContent.GRAVING_TABLE_TILE, pos, state);
    }

    private void laidChanged()
    {
        setChanged();
        if (level != null && !level.isClientSide())
            sync();
    }

    /**
     * What lies on the table, the slot its grid edits.
     */
    public SimpleContainer work()
    {
        return work;
    }

    public ItemStack laid()
    {
        return work.getItem(0);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level != null)
            Containers.dropContents(level, pos, work);
        super.preRemoveSideEffects(pos, state);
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
        // Set straight into the list, so reading it doesn't sync it back
        work.getItems().set(0, tag.read("work", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        tag.store("tanks", MultiEssenceStorage.CODEC, tanks);
        tag.store("work", ItemStack.OPTIONAL_CODEC, laid());
    }
}
