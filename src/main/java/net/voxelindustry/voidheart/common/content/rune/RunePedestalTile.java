package net.voxelindustry.voidheart.common.content.rune;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.essence.MultiEssenceStorage;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;

/**
 * Holds a staff, weapon or armor piece floating over it and pours charge into its rune: essence of the rune's element from its tanks, which Ravenous Relays
 * fill like any machine, or void energy drawn from the network for a Void rune. Whether it poured last time is synced, so the script rising to the tool is
 * only drawn while it charges.
 */
public class RunePedestalTile extends TileBase implements IEssenceReceiver
{
    private static final int ASPECTS = 4;

    @Getter
    private ItemStack held = ItemStack.EMPTY;
    private MultiEssenceStorage tanks = new MultiEssenceStorage(RuneBalance.PEDESTAL_TANK, ASPECTS);
    @Getter
    private boolean pouring;

    public RunePedestalTile(BlockPos pos, BlockState state)
    {
        super(RuneContent.RUNE_PEDESTAL_TILE, pos, state);
    }

    public void hold(ItemStack stack)
    {
        held = stack;
        pouring = false;
        setChanged();
        sync();
    }

    public ItemStack take()
    {
        var taken = held;
        held = ItemStack.EMPTY;
        pouring = false;
        setChanged();
        sync();
        return taken;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, RunePedestalTile pedestal)
    {
        if (level.getGameTime() % RuneBalance.PEDESTAL_POUR_TICKS == 0 && level instanceof ServerLevel serverLevel)
            pedestal.pour(serverLevel);
    }

    private void pour(ServerLevel level)
    {
        int poured = 0;
        var element = RuneHolders.element(held);
        if (element != null)
        {
            int charge = RuneHolders.charge(held);
            int capacity = RuneHolders.capacity(held);
            var essence = GravingTableTile.essenceOf(element);
            if (essence != null)
            {
                poured = PedestalPour.fromEssence(charge, capacity, tanks.amountOf(essence));
                if (poured > 0)
                    tanks.drain(essence, poured);
            }
            else if (element == Glyph.VOID)
            {
                poured = PedestalPour.fromVoid(charge, capacity, VoidEnergy.available(level, worldPosition));
                if (poured > 0)
                {
                    long cost = poured * RuneBalance.PEDESTAL_VOID_PER_CHARGE;
                    long drawn = VoidEnergy.draw(level, worldPosition, cost);
                    poured = (int) (drawn / RuneBalance.PEDESTAL_VOID_PER_CHARGE);
                }
            }
            if (poured > 0)
            {
                RuneHolders.setCharge(held, element, charge + poured);
                setChanged();
            }
        }
        if (pouring != poured > 0)
        {
            pouring = poured > 0;
            sync();
        }
    }

    private static boolean taken(EssenceType type)
    {
        return Glyph.of(GlyphRole.ELEMENT).stream().anyMatch(element -> GravingTableTile.essenceOf(element) == type);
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

    public int stored(EssenceType type)
    {
        return tanks.amountOf(type);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level != null && !held.isEmpty())
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, held);
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    public void setLevel(Level level)
    {
        super.setLevel(level);
        sync();
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        held = input.read("held", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        pouring = input.getBooleanOr("pouring", false);
        var fresh = new MultiEssenceStorage(RuneBalance.PEDESTAL_TANK, ASPECTS);
        input.read("tanks", MultiEssenceStorage.CODEC).ifPresent(read ->
        {
            for (var type : read.types())
                if (type != null && taken(type))
                    fresh.fill(type, read.amountOf(type));
        });
        tanks = fresh;
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        output.store("held", ItemStack.OPTIONAL_CODEC, held);
        output.putBoolean("pouring", pouring);
        output.store("tanks", MultiEssenceStorage.CODEC, tanks);
        super.saveAdditional(output);
    }
}
