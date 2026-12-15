package net.voxelindustry.voidheart.common.content.rune;

import org.jspecify.annotations.Nullable;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentGetter;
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
 * fill like any machine, Void and Offering included. A Void rune with no Void essence to pour drinks void energy from the network instead. Whether it poured
 * last time is synced, so the script rising to the tool is only drawn while it charges, and each pour is synced so the ring round the tool follows its
 * charge.
 */
public class RunePedestalTile extends TileBase implements IEssenceReceiver
{
    private static final int ASPECTS = 6;

    @Getter
    private ItemStack held = ItemStack.EMPTY;
    private MultiEssenceStorage tanks = new MultiEssenceStorage(RuneBalance.PEDESTAL_TANK, ASPECTS);
    @Getter
    private boolean pouring;
    /** On the client, the charge ring's fill eased toward the held tool's charge, now and a tick ago, so each pour sweeps instead of jumping. */
    private float fill;
    private float lastFill;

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

    /** Fragments of the script climbing to the tool while it pours, large and few enough that each reads alone from a few steps away. */
    private static final float GLYPH_SIZE     = 0.09F;
    private static final int   GLYPH_LIFETIME = 16;
    private static final int   GLYPH_EVERY    = 3;

    /**
     * While it pours, fragments of the script light between the pedestal and the tool and burn out, climbing toward it. Drawn from the block entity's
     * client tick, since a block's animateTick only reaches a random few blocks around the player each tick.
     */
    public static void clientTick(Level level, BlockPos pos, BlockState state, RunePedestalTile pedestal)
    {
        // With no runed tool held the ring starts over, so the next tool laid sweeps up from empty rather than from the last one's charge
        float target = fillOf(pedestal.held);
        if (target < 0)
            pedestal.fill = 0;
        pedestal.lastFill = pedestal.fill;
        pedestal.fill += (Math.max(0, target) - pedestal.fill) * FILL_EASE;

        var random = level.getRandom();
        if (!pedestal.pouring || random.nextInt(GLYPH_EVERY) != 0)
            return;
        var element = RuneHolders.element(pedestal.held);
        if (element == null)
            return;
        double rise = random.nextDouble();
        double spread = 0.34 * (1 - rise * 0.5);
        level.addParticle(new RuneGlyphParticleOptions(random.nextInt(RuneScript.CHARACTERS), RuneCasting.rgb(element), GLYPH_SIZE, GLYPH_LIFETIME,
                        RuneGlyphParticleOptions.FACING_CAMERA),
                pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 2 * spread, pos.getY() + 0.6 + rise * (RunePedestalBlock.FLOAT_HEIGHT - 0.6),
                pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 2 * spread, 0, 0, 0);
    }

    /** How much of the way the ring's fill closes on the charge each tick. */
    private static final float FILL_EASE = 0.2F;

    /**
     * How full the tool's rune is, from 0 to 1, or -1 when it carries no rune to charge.
     */
    public static float fillOf(ItemStack stack)
    {
        int capacity = RuneHolders.capacity(stack);
        if (capacity <= 0 || RuneHolders.element(stack) == null)
            return -1;
        return Math.clamp(RuneHolders.charge(stack) / (float) capacity, 0F, 1F);
    }

    /** The ring's fill between two client ticks. */
    public float fill(float partialTicks)
    {
        return lastFill + (fill - lastFill) * partialTicks;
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
            // A Void rune with no Void essence poured still drinks the void energy around it
            if (poured == 0 && element == Glyph.VOID)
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
        // Each pour is synced, so the ring on the client follows the charge
        if (poured > 0 || pouring)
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

    /** What its tanks hold, read only. */
    public MultiEssenceStorage tanks()
    {
        return tanks;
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

    /** Fresh tanks holding what was read, keeping only the essences this block takes. */
    private static MultiEssenceStorage restored(@Nullable MultiEssenceStorage read)
    {
        var fresh = new MultiEssenceStorage(RuneBalance.PEDESTAL_TANK, ASPECTS);
        if (read != null)
            for (var type : read.types())
                if (type != null && taken(type))
                    fresh.fill(type, read.amountOf(type));
        return fresh;
    }

    /** Placed from an item that was broken full, it takes its essence back. */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components)
    {
        super.applyImplicitComponents(components);
        var read = components.get(VoidHeartDataComponents.MULTI_ESSENCE_STORAGE);
        if (read != null)
            tanks = restored(read);
    }

    /** Its essence goes onto the item it drops, which the loot table copies; empty tanks leave a plain item that stacks. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components)
    {
        super.collectImplicitComponents(components);
        if (!tanks.isEmpty())
            components.set(VoidHeartDataComponents.MULTI_ESSENCE_STORAGE, tanks.copy());
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output)
    {
        super.removeComponentsFromTag(output);
        output.discard("tanks");
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        held = input.read("held", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        pouring = input.getBooleanOr("pouring", false);
        tanks = restored(input.read("tanks", MultiEssenceStorage.CODEC).orElse(null));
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
