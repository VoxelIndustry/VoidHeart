package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * What the portals onto one world bring home: a single store however many of them there are, which outlasts that world. What it has no room for yet waits,
 * and whoever's soldiers fought a champion has a share of what that left kept aside.
 */
public final class Hold
{
    public static final Codec<Hold> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStackWithSlot.CODEC.listOf().fieldOf("items").forGetter(Hold::laid),
            ItemStack.CODEC.listOf().fieldOf("waiting").forGetter(hold -> hold.waiting),
            GlobalPos.CODEC.listOf().fieldOf("cores").forGetter(hold -> List.copyOf(hold.cores)),
            UUIDUtil.STRING_CODEC.listOf().optionalFieldOf("shares", List.of()).forGetter(hold -> hold.shares),
            Codec.BOOL.optionalFieldOf("hauled", false).forGetter(Hold::hauled)
    ).apply(instance, Hold::new));

    private final NonNullList<ItemStack> items   = NonNullList.withSize(GateBalance.HOLD, ItemStack.EMPTY);
    private final List<ItemStack>        waiting = new ArrayList<>();
    private final Set<GlobalPos>         cores   = new LinkedHashSet<>();
    private final List<UUID>             shares  = new ArrayList<>();
    private       Runnable               told    = () ->
    {
    };
    private       boolean                hauled;
    private       int                    version;

    Hold()
    {
    }

    private Hold(List<ItemStackWithSlot> items, List<ItemStack> waiting, List<GlobalPos> cores, List<UUID> shares, boolean hauled)
    {
        for (var lying : items)
            if (lying.isValidInContainer(GateBalance.HOLD))
                this.items.set(lying.slot(), lying.stack());
        this.waiting.addAll(waiting);
        this.cores.addAll(cores);
        this.shares.addAll(shares);
        this.hauled = hauled;
    }

    private List<ItemStackWithSlot> laid()
    {
        return IntStream.range(0, items.size()).filter(slot -> !items.get(slot).isEmpty()).mapToObj(slot -> new ItemStackWithSlot(slot, items.get(slot))).toList();
    }

    /** @param told what hears of every change */
    Hold telling(Runnable told)
    {
        this.told = told;
        return this;
    }

    /** Goes up with every change. */
    int version()
    {
        return version;
    }

    void changed()
    {
        version++;
        told.run();
    }

    ItemStack get(int slot)
    {
        return items.get(slot);
    }

    void set(int slot, ItemStack stack)
    {
        items.set(slot, stack);
        changed();
    }

    ItemStack take(int slot, int amount)
    {
        var taken = ContainerHelper.removeItem(items, slot, amount);
        if (!taken.isEmpty())
            changed();
        return taken;
    }

    boolean isEmpty()
    {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    void clear()
    {
        items.replaceAll(stack -> ItemStack.EMPTY);
        changed();
    }

    /** Whether something brought home waits for room. */
    public boolean full()
    {
        return !waiting.isEmpty();
    }

    /** Lays down what was brought home, or has it wait for room. */
    void bring(List<ItemStack> brought)
    {
        brought.stream().filter(stack -> !stack.isEmpty()).forEach(waiting::add);
        settle();
        changed();
    }

    /** Lays down whatever of what waits there is room for by now. */
    void settle()
    {
        if (waiting.isEmpty())
            return;
        int before = waiting.stream().mapToInt(ItemStack::getCount).sum();
        waiting.replaceAll(this::stow);
        waiting.removeIf(ItemStack::isEmpty);
        if (waiting.stream().mapToInt(ItemStack::getCount).sum() != before)
            changed();
    }

    /** Lays a stack down and gives back what found no room. */
    private ItemStack stow(ItemStack stack)
    {
        for (var lying : items)
            if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(lying, stack))
            {
                int moved = Math.clamp(lying.getMaxStackSize() - lying.getCount(), 0, stack.getCount());
                lying.grow(moved);
                stack.shrink(moved);
            }
        for (int slot = 0; slot < items.size() && !stack.isEmpty(); slot++)
            if (items.get(slot).isEmpty())
                items.set(slot, stack.split(stack.getMaxStackSize()));
        return stack;
    }

    /** Everything in it, taken out. */
    List<ItemStack> empty()
    {
        var all = new ArrayList<>(items.stream().filter(stack -> !stack.isEmpty()).toList());
        all.addAll(waiting);
        waiting.clear();
        clear();
        return all;
    }

    void share(UUID player)
    {
        shares.add(player);
        changed();
    }

    public int sharesOf(UUID player)
    {
        return (int) shares.stream().filter(player::equals).count();
    }

    /** @return how many were kept for them */
    int collect(UUID player)
    {
        int kept = sharesOf(player);
        if (kept > 0 && shares.removeIf(player::equals))
            changed();
        return kept;
    }

    List<UUID> shares()
    {
        return List.copyOf(shares);
    }

    /** Whether the world whose portals bring here was hauled in, which a portal not loaded then finds out by. */
    boolean hauled()
    {
        return hauled;
    }

    void setHauled(boolean hauled)
    {
        this.hauled = hauled;
        changed();
    }

    /** Whether no portal but one opens onto it. */
    boolean only(GlobalPos core)
    {
        return cores.stream().allMatch(core::equals);
    }

    void join(GlobalPos core)
    {
        if (cores.add(core))
            changed();
    }

    /** @return whether that was the last portal onto it */
    boolean leave(GlobalPos core)
    {
        cores.remove(core);
        changed();
        return cores.isEmpty();
    }
}
