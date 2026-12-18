package net.voxelindustry.voidheart.common.content.armor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.NonNullList;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;
import net.voxelindustry.voidheart.common.content.rune.FrameRunes;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The worn frame's own hotbar. Stepping in sets the frame's racks in the first four hotbar slots, as real items, so every weapon works from them as it
 * would from the hand, and puts the wearer's own hotbar and off hand aside until they step out. The five slots after the racks stay empty: their keys switch
 * the frame's sights, arc, pylon and Cast runes instead, and the selection never rests there.
 * <p>
 * While worn, nothing goes into or out of the hotbar or off hand but through the racks' own use: pickups go to the inventory, and drop, swap, pick block
 * and menu clicks on those slots do nothing. A thrown weapon comes back to the rack it left.
 */
public final class ArmorHotbar
{
    public static final int RACKS   = ArmorBalance.RACKS;
    public static final int OFFHAND = Inventory.SLOT_OFFHAND;

    /** The wearer's own hotbar, then their off hand, while the frame's racks take their place. */
    public static final AttachmentType<List<ItemStack>> STASH = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "void_armor_stash"),
            builder -> builder.persistent(ItemStack.OPTIONAL_CODEC.listOf()));

    /** The hotbar slot the wearer had selected when they stepped in, given back once they are out. */
    public static final AttachmentType<Integer> SELECTED = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "void_armor_selected"),
            builder -> builder.persistent(Codec.INT));

    /** The rack a thrown weapon left, so it comes back there. */
    public static final AttachmentType<Thrown> THROWN_FROM = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "void_armor_thrown_from"),
            builder -> builder.persistent(Thrown.CODEC));

    /**
     * @param rack  the rack a weapon was thrown from
     * @param worn  when the frame it was thrown from was stepped into, so it goes back to that frame's rack and no other
     */
    public record Thrown(int rack, long worn)
    {
        public static final Codec<Thrown> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("rack").forGetter(Thrown::rack),
                Codec.LONG.fieldOf("worn").forGetter(Thrown::worn)
        ).apply(instance, Thrown::new));
    }

    private ArmorHotbar()
    {
    }

    /**
     * Whether a slot of the player's inventory is the frame's while they wear it: the hotbar and the off hand.
     */
    public static boolean locked(Player player, int slot)
    {
        return (Inventory.isHotbarSlot(slot) || slot == OFFHAND) && ArmorWear.wearing(player);
    }

    /**
     * What a wearer reaches into their pack for, since their hands hold only the racks: the first stack past the hotbar that is wanted, or an empty one
     * when they don't wear the frame or carry none. Using up the stack given uses it up in the pack.
     */
    public static ItemStack fromPack(Player player, Predicate<ItemStack> wanted)
    {
        if (!ArmorWear.wearing(player))
            return ItemStack.EMPTY;
        var items = player.getInventory().getNonEquipmentItems();
        for (int i = Inventory.getSelectionSize(); i < items.size(); i++)
            if (!items.get(i).isEmpty() && wanted.test(items.get(i)))
                return items.get(i);
        return ItemStack.EMPTY;
    }

    /**
     * The frame's sights, its arc, its pylon and then its Cast runes in the order of their keys, after the racks'.
     */
    public static List<ArmorKeys.Capability> capabilities(ItemStack frame)
    {
        var grids = frame.getOrDefault(VoidArmorContent.ARMOR_GRIDS, ArmorGrids.EMPTY);
        return ArmorKeys.capabilities(grids.stats(), grids.mounts(), frame.getOrDefault(VoidArmorContent.ARMOR_KEYS, ArmorKeyOrder.EMPTY));
    }

    /**
     * Every capability of the frame in the order of its keys, those past the last key included.
     */
    public static List<ArmorKeys.Capability> arranged(ItemStack frame)
    {
        var grids = frame.getOrDefault(VoidArmorContent.ARMOR_GRIDS, ArmorGrids.EMPTY);
        return frame.getOrDefault(VoidArmorContent.ARMOR_KEYS, ArmorKeyOrder.EMPTY).arrange(ArmorKeys.all(grids.stats(), grids.mounts()));
    }

    /**
     * The frame with two of its capabilities trading keys, counted as {@link #arranged} counts them, or null when either is off its list.
     */
    public static @Nullable ItemStack withKeysSwapped(ItemStack frame, int from, int to)
    {
        var arranged = arranged(frame);
        if (from < 0 || to < 0 || from >= arranged.size() || to >= arranged.size() || from == to)
            return null;
        var order = frame.getOrDefault(VoidArmorContent.ARMOR_KEYS, ArmorKeyOrder.EMPTY).swapped(arranged, from, to);
        var swapped = frame.copy();
        swapped.set(VoidArmorContent.ARMOR_KEYS, order);
        return swapped;
    }

    /**
     * A wearer sets one of the frame's keys in another's place: two racks trade what they hold, the selection following the weapon it was on, or two
     * capabilities trade keys.
     */
    public static void arrange(ServerPlayer player, boolean racks, int from, int to)
    {
        var worn = ArmorWear.worn(player);
        if (worn == null || from == to)
            return;
        if (!racks)
        {
            var swapped = withKeysSwapped(worn.frame(), from, to);
            if (swapped != null)
                player.setAttached(ArmorWear.WORN, worn.withFrame(swapped));
            return;
        }
        if (from < 0 || to < 0 || from >= RACKS || to >= RACKS)
            return;
        var inventory = player.getInventory();
        var moved = inventory.getItem(from);
        inventory.setItem(from, inventory.getItem(to));
        inventory.setItem(to, moved);
        int selected = inventory.getSelectedSlot();
        int follows = selected == from ? to : selected == to ? from : selected;
        if (follows != selected)
        {
            inventory.setSelectedSlot(follows);
            player.connection.send(new ClientboundSetHeldSlotPacket(follows));
        }
        player.containerMenu.broadcastChanges();
    }

    /**
     * Puts the wearer's hotbar and off hand aside and sets the frame's racks in the first slots, selecting the first.
     *
     * @return the frame with its racks emptied, since they are in the hotbar now
     */
    public static ItemStack take(ServerPlayer player, ItemStack frame)
    {
        var inventory = player.getInventory();
        var stash = new ArrayList<ItemStack>();
        for (int i = 0; i < Inventory.getSelectionSize(); i++)
            stash.add(inventory.removeItemNoUpdate(i));
        stash.add(inventory.removeItemNoUpdate(OFFHAND));
        player.setAttached(STASH, stash);
        player.setAttached(SELECTED, inventory.getSelectedSlot());

        var slots = slots(frame);
        for (int i = 0; i < RACKS; i++)
        {
            inventory.setItem(i, slots.get(i));
            slots.set(i, ItemStack.EMPTY);
        }
        inventory.setSelectedSlot(0);
        player.connection.send(new ClientboundSetHeldSlotPacket(0));

        var emptied = frame.copy();
        emptied.set(VoidArmorContent.ARMOR_SLOTS, ItemContainerContents.fromItems(slots));
        return emptied;
    }

    /**
     * Puts what the racks hold back on the frame and gives the wearer their own hotbar and off hand back. Anything else that found its way into those slots
     * goes to the inventory. Does nothing once done, so stepping out and dying can both call it.
     *
     * @return the frame with its racks filled again
     */
    public static ItemStack give(ServerPlayer player, ItemStack frame)
    {
        var stash = player.getAttached(STASH);
        if (stash == null)
            return frame;
        player.removeAttached(STASH);

        var inventory = player.getInventory();
        var slots = slots(frame);
        for (int i = 0; i < RACKS; i++)
            slots.set(i, inventory.removeItemNoUpdate(i));

        var strays = new ArrayList<ItemStack>();
        for (int i = RACKS; i < Inventory.getSelectionSize(); i++)
            strays.add(inventory.removeItemNoUpdate(i));
        strays.add(inventory.removeItemNoUpdate(OFFHAND));

        for (int i = 0; i < Inventory.getSelectionSize(); i++)
            inventory.setItem(i, i < stash.size() ? stash.get(i) : ItemStack.EMPTY);
        if (stash.size() > Inventory.getSelectionSize())
            inventory.setItem(OFFHAND, stash.get(Inventory.getSelectionSize()));
        for (var stray : strays)
            if (!stray.isEmpty())
                inventory.placeItemBackInInventory(stray, Prediction.SERVER_ONLY);

        var filled = frame.copy();
        filled.set(VoidArmorContent.ARMOR_SLOTS, ItemContainerContents.fromItems(slots));
        return filled;
    }

    /**
     * Selects the hotbar slot the player had before stepping in. Called once the frame is off them, since while it is on only its racks can be selected.
     */
    public static void restoreSelection(ServerPlayer player)
    {
        var selected = player.getAttached(SELECTED);
        if (selected == null || ArmorWear.wearing(player))
            return;
        player.removeAttached(SELECTED);
        player.getInventory().setSelectedSlot(selected);
        player.connection.send(new ClientboundSetHeldSlotPacket(selected));
    }

    private static NonNullList<ItemStack> slots(ItemStack frame)
    {
        var slots = NonNullList.withSize(ArmorBalance.FRAME_SLOTS, ItemStack.EMPTY);
        frame.getOrDefault(VoidArmorContent.ARMOR_SLOTS, ItemContainerContents.EMPTY).copyInto(slots);
        return slots;
    }

    /**
     * Switches the sight or pylon under one of the keys after the racks', throws the arc or lets a mount's rune go.
     */
    public static void useCapability(ServerPlayer player, int index)
    {
        var worn = ArmorWear.worn(player);
        if (worn == null)
            return;
        var capabilities = capabilities(worn.frame());
        if (index < 0 || index >= capabilities.size())
            return;
        var capability = capabilities.get(index);
        if (capability.module() == ArmorModule.ASSAULT_STAFF)
            AssaultStaff.arm(player);
        else if (capability.mount() != null)
            FrameRunes.cast(player, capability.mount());
        else if (capability.module() == ArmorModule.ARC_CONDUCTOR)
            ArcConductor.fire(player);
        else
            ArmorWear.toggle(player, capability.module());
    }

    // Thrown weapons

    /**
     * Marks a weapon a wearer just threw with the rack it left.
     */
    public static void thrown(Entity projectile, Player thrower)
    {
        var worn = ArmorWear.worn(thrower);
        if (worn != null)
            projectile.setAttached(THROWN_FROM, new Thrown(thrower.getInventory().getSelectedSlot(), worn.since()));
    }

    /**
     * Puts a thrown weapon a wearer picks back up in the rack it left, or the first empty one, as long as they still wear the frame it was thrown from.
     *
     * @return whether it went in a rack; when not, it goes where it would have
     */
    public static boolean pickUp(Entity projectile, Player player, ItemStack stack)
    {
        var thrown = projectile.getAttached(THROWN_FROM);
        var worn = ArmorWear.worn(player);
        if (thrown == null || stack.isEmpty() || worn == null || worn.since() != thrown.worn())
            return false;
        int rack = thrown.rack();
        var inventory = player.getInventory();
        int slot = rack >= 0 && rack < RACKS && inventory.getItem(rack).isEmpty() ? rack : -1;
        for (int i = 0; slot < 0 && i < RACKS; i++)
            if (inventory.getItem(i).isEmpty())
                slot = i;
        if (slot < 0)
            return false;
        inventory.setItem(slot, stack.copyAndClear());
        return true;
    }
}
