package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ItemView;
import snownee.jade.api.view.ViewGroup;

import java.util.List;
import java.util.function.Function;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The items lying on or set in a block, shown as Jade shows an inventory's. For blocks that are neither a container nor an item storage, which Jade
 * would otherwise show nothing for.
 */
public class HeldItemsProvider<T extends BlockEntity> implements IServerExtensionProvider<ItemStack>, IClientExtensionProvider<ItemStack, ItemView>
{
    private final Identifier                   uid;
    private final Class<T>                     type;
    private final Function<T, List<ItemStack>> held;

    public HeldItemsProvider(String name, Class<T> type, Function<T, List<ItemStack>> held)
    {
        this.uid = Identifier.fromNamespaceAndPath(MODID, "held_items/" + name);
        this.type = type;
        this.held = held;
    }

    public static <T extends BlockEntity> HeldItemsProvider<T> single(String name, Class<T> type, Function<T, ItemStack> held)
    {
        return new HeldItemsProvider<>(name, type, tile -> List.of(held.apply(tile)));
    }

    public Class<T> type()
    {
        return type;
    }

    @Override
    public List<ViewGroup<ItemStack>> getGroups(Accessor<?> accessor)
    {
        if (!(accessor instanceof BlockAccessor block) || !type.isInstance(block.getBlockEntity()))
            return List.of();
        var stacks = held.apply(type.cast(block.getBlockEntity())).stream()
                .filter(stack -> !stack.isEmpty())
                .map(ItemStack::copy)
                .toList();
        return stacks.isEmpty() ? List.of() : List.of(new ViewGroup<>(stacks));
    }

    @Override
    public List<ClientViewGroup<ItemView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<ItemStack>> groups)
    {
        return ClientViewGroup.map(groups, ItemView::new, null);
    }

    @Override
    public Identifier getUid()
    {
        return uid;
    }
}
