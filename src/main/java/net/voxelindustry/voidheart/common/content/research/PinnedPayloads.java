package net.voxelindustry.voidheart.common.content.research;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the card of a pinned page asks of the screen it stands beside: to take what a craft lacks from the open container, or to lay a craft out on a
 * crafting table. Neither moves anything the player could not move by hand.
 */
public final class PinnedPayloads
{
    /** More than any page asks for, so a forged request cannot empty a whole container in one go. */
    private static final int MOST_WANTED = 64 * 9;

    /**
     * Takes from the open container what the player carries too little of, up to what each part wants.
     *
     * @param containerId the menu the card stood beside, so a request that arrives after it closed does nothing
     */
    public record Gather(int containerId, List<RecipeSheet.Part> wanted) implements CustomPacketPayload
    {
        public static final Type<Gather> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "pinned_gather"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Gather> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Gather::containerId,
                RecipeSheet.Part.STREAM_CODEC.apply(ByteBufCodecs.list(27)), Gather::wanted,
                Gather::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        static void handle(Gather gather, ServerPlayNetworking.Context context)
        {
            gather(context.player(), gather.containerId(), gather.wanted());
        }
    }

    /**
     * Lays a crafting recipe making the item out on the open crafting table, from the player's inventory.
     */
    public record Place(int containerId, Identifier output) implements CustomPacketPayload
    {
        public static final Type<Place> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "pinned_place"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Place> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Place::containerId,
                Identifier.STREAM_CODEC, Place::output,
                Place::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        static void handle(Place place, ServerPlayNetworking.Context context)
        {
            place(context.player(), place.containerId(), place.output());
        }
    }

    private PinnedPayloads()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.serverboundPlay().register(Gather.TYPE, Gather.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Place.TYPE, Place.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Gather.TYPE, Gather::handle);
        ServerPlayNetworking.registerGlobalReceiver(Place.TYPE, Place::handle);
    }

    /**
     * Whether a slot of the menu belongs to a container the player opened rather than to the player: not their inventory, nor what a crafting grid holds or
     * makes, which the table only holds while it is open.
     */
    public static boolean fromContainer(net.minecraft.world.inventory.AbstractContainerMenu menu, Slot slot, net.minecraft.world.entity.player.Inventory inventory)
    {
        return !(menu instanceof InventoryMenu) && !(menu instanceof AbstractCraftingMenu) && slot.container != inventory && !(slot instanceof ResultSlot);
    }

    static void gather(ServerPlayer player, int containerId, List<RecipeSheet.Part> wanted)
    {
        var menu = player.containerMenu;
        if (menu.containerId != containerId || !menu.stillValid(player))
            return;
        var inventory = player.getInventory();
        for (var part : wanted)
        {
            var item = BuiltInRegistries.ITEM.getOptional(part.item()).orElse(null);
            if (item == null)
                continue;
            int lacking = Math.min(part.count(), MOST_WANTED) - carried(player, item);
            for (var slot : menu.slots)
            {
                if (lacking <= 0)
                    break;
                if (!fromContainer(menu, slot, inventory) || !slot.hasItem() || !slot.getItem().is(item) || !slot.mayPickup(player))
                    continue;
                var taken = slot.safeTake(Math.min(lacking, slot.getItem().getCount()), lacking, player);
                if (taken.isEmpty())
                    continue;
                int count = taken.getCount();
                inventory.add(taken);
                lacking -= count - taken.getCount();
                // What found no room goes back where it was, and only falls at the player's feet if that is gone too
                if (!taken.isEmpty())
                {
                    taken = slot.safeInsert(taken);
                    if (!taken.isEmpty())
                        inventory.placeItemBackInInventory(taken, Prediction.SERVER_ONLY);
                    break;
                }
            }
        }
        menu.broadcastChanges();
    }

    private static int carried(ServerPlayer player, Item item)
    {
        var inventory = player.getInventory();
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            if (inventory.getItem(slot).is(item))
                count += inventory.getItem(slot).getCount();
        }
        return count;
    }

    static void place(ServerPlayer player, int containerId, Identifier output)
    {
        if (!(player.containerMenu instanceof CraftingMenu menu) || menu.containerId != containerId || !menu.stillValid(player))
            return;
        var item = BuiltInRegistries.ITEM.getOptional(output).orElse(null);
        if (item == null)
            return;
        var level = player.level();
        var context = SlotDisplayContext.fromLevel(level);
        for (RecipeHolder<?> holder : level.getServer().getRecipeManager().getRecipes())
        {
            if (!(holder.value() instanceof CraftingRecipe recipe) || recipe.display().isEmpty() || !recipe.display().getFirst().result().resolveForFirstStack(context).is(item))
                continue;
            // A recipe the inventory cannot fill leaves a ghost behind, so the next one making the same thing is tried
            if (menu.handlePlacement(false, player.isCreative(), holder, level, player.getInventory()) == RecipeBookMenu.PostPlaceAction.NOTHING)
                break;
        }
        menu.broadcastChanges();
    }
}
