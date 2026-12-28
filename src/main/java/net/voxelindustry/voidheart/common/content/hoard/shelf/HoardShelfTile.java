package net.voxelindustry.voidheart.common.content.hoard.shelf;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Getter;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import net.voxelindustry.voidheart.common.content.hoard.HoardBalance;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.HoardKey;
import net.voxelindustry.voidheart.common.content.hoard.HoardLedger;
import net.voxelindustry.voidheart.common.content.hoard.HoardLogs;
import net.voxelindustry.voidheart.common.content.hoard.HoardPayloads;
import net.voxelindustry.voidheart.common.content.hoard.HoardReach;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.hoard.Widening;
import net.voxelindustry.voidheart.common.content.works.ItemKnowing;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A shelf showing four items of its placer's hoard, or of their covenant's once widened. It holds nothing itself: what stands on it is in the hoard, so
 * taking one takes it from there and setting one down puts it there, each for a Fold's toll from the field around it. Those of one hoard standing near
 * one another share it out, never showing between them more of a kind than it holds.
 */
public class HoardShelfTile extends TileBase
{
    /** How often it looks at its hoard, which it reads again only once that changed. */
    private static final int LOOK_PERIOD = 10;
    /** How long it goes without reading an unchanged hoard again, as what its placer knows of a covenant's may have changed. */
    private static final int READ_PERIOD = 200;
    /** How far along each axis shelves share out their hoard. No more than a chunk, as those around a ticking one are always loaded. */
    private static final int SHARE_REACH = 16;

    /** A kind and the place it is kept for or shown at, as saved. */
    private record Placed(int place, ItemVariant kind)
    {
        static final Codec<List<Placed>> LIST = RecordCodecBuilder.<Placed>create(instance -> instance.group(
                Codec.INT.fieldOf("place").forGetter(Placed::place),
                ItemVariant.CODEC.fieldOf("kind").forGetter(Placed::kind)
        ).apply(instance, Placed::new)).listOf();
    }

    @Getter
    private @Nullable UUID owner;
    /** The covenant its placer widened it to, or null while it shows their own hoard. */
    @Getter
    private @Nullable UUID widenedTo;
    @Getter
    private ShelfCategory category = ShelfCategory.BY_HAND;
    private List<@Nullable ItemVariant> kept  = empty();
    private List<@Nullable ItemVariant> shown = empty();

    // What it last read, server side
    private @Nullable HoardKey readKey;
    private long readVersion = -1;
    private long readAt;

    public HoardShelfTile(BlockPos pos, BlockState state)
    {
        super(HoardContent.HOARD_SHELF_TILE, pos, state);
    }

    private static List<@Nullable ItemVariant> empty()
    {
        return new ArrayList<>(Collections.nCopies(ShelfLayout.PLACES, null));
    }

    public static void tick(Level level, BlockPos pos, BlockState state, HoardShelfTile shelf)
    {
        if (level.getGameTime() % LOOK_PERIOD == Math.floorMod(pos.asLong(), LOOK_PERIOD))
            shelf.look();
    }

    public void setOwner(UUID owner)
    {
        this.owner = owner;
        changed();
    }

    /** @return the kind a place is kept for, or null when it follows the category */
    public @Nullable ItemVariant kept(int place)
    {
        return kept.get(place);
    }

    /** @return the kind standing at a place, or null */
    public @Nullable ItemVariant shown(int place)
    {
        return shown.get(place);
    }

    /**
     * @return the hoard it shows, or null on the client, once its covenant is left, for a placer without a pocket or where no hoard is reached
     */
    public PocketHoard.@Nullable Hoard hoard()
    {
        if (!(level instanceof ServerLevel server) || HoardReach.forbidden(server))
            return null;
        var key = Widening.keyOf(server.getServer(), owner, widenedTo);
        if (key.isEmpty() || !key.get().isCovenant() && !VoidPocketState.getVoidPocketState(server).hasPocket(owner))
            return null;
        return PocketHoard.get(server.getServer()).of(key.get());
    }

    /** Whether the player may take from it, set things on it and say what it shows. */
    public boolean serves(ServerPlayer player)
    {
        return owner != null && Widening.reaches(player.level().getServer(), player.getUUID(), owner, widenedTo);
    }

    private static boolean knows(ServerLevel level, PocketHoard.Hoard hoard, UUID player, ItemVariant kind)
    {
        return !hoard.key().isCovenant() || ItemKnowing.knows(level.getServer(), player, kind.getItem());
    }

    private void look()
    {
        if (!(level instanceof ServerLevel server))
            return;
        var hoard = hoard();
        CovenantLook.show(level, worldPosition, widenedTo != null, hoard != null && VoidEnergy.available(server, worldPosition) > 0);
        if (hoard == null)
        {
            readKey = null;
            show(empty());
            return;
        }
        long now = level.getGameTime();
        if (!hoard.key().equals(readKey) || hoard.version() != readVersion || now - readAt >= READ_PERIOD)
            read(server, hoard);
    }

    /** Works out anew what stands on it. */
    private void read(ServerLevel server, PocketHoard.Hoard hoard)
    {
        readKey = hoard.key();
        readVersion = hoard.version();
        readAt = server.getGameTime();
        var counts = hoard.view();
        var held = new HashMap<ItemVariant, Long>();
        // It stands in the open, so it shows of a covenant's hoard only what its placer knows of
        counts.forEach((kind, count) ->
        {
            if (count > 0 && ShelfCategory.holds(kind) && knows(server, hoard, owner, kind))
                held.put(kind, count);
        });
        var follows = held.keySet().stream().filter(category::takes)
                .sorted(Comparator.<ItemVariant>comparingLong(kind -> -counts.get(kind))
                        .thenComparing(kind -> BuiltInRegistries.ITEM.getKey(kind.getItem())).thenComparingInt(ItemVariant::hashCode)).toList();
        show(ShelfPicks.pick(kept, shown, held, follows, sharing(server, hoard)));
    }

    /** @return the other shelves within reach, whatever hoard they show */
    private List<HoardShelfTile> near(ServerLevel server)
    {
        var near = new ArrayList<HoardShelfTile>();
        int minX = SectionPos.blockToSectionCoord(worldPosition.getX() - SHARE_REACH);
        int maxX = SectionPos.blockToSectionCoord(worldPosition.getX() + SHARE_REACH);
        int minZ = SectionPos.blockToSectionCoord(worldPosition.getZ() - SHARE_REACH);
        int maxZ = SectionPos.blockToSectionCoord(worldPosition.getZ() + SHARE_REACH);
        for (int chunkX = minX; chunkX <= maxX; chunkX++)
            for (int chunkZ = minZ; chunkZ <= maxZ; chunkZ++)
            {
                var chunk = server.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null)
                    continue;
                for (var tile : chunk.getBlockEntities().values())
                    if (tile instanceof HoardShelfTile shelf && shelf != this && !shelf.isRemoved()
                            && worldPosition.distChessboard(shelf.worldPosition) <= SHARE_REACH)
                        near.add(shelf);
            }
        return near;
    }

    /** @return what the other shelves of the same hoard near it keep and show, less what is kept on one whose placer doesn't know of it, as it can't show it */
    private List<ShelfPicks.Near<ItemVariant>> sharing(ServerLevel server, PocketHoard.Hoard hoard)
    {
        var sharing = new ArrayList<ShelfPicks.Near<ItemVariant>>();
        for (var shelf : near(server))
        {
            var other = shelf.hoard();
            if (other == null || !other.key().equals(hoard.key()))
                continue;
            var standing = new ArrayList<ItemVariant>();
            var waiting = new ArrayList<ItemVariant>();
            var filled = new ArrayList<ItemVariant>();
            for (int place = 0; place < ShelfLayout.PLACES; place++)
            {
                var kind = shelf.kept.get(place);
                if (kind != null && knows(server, hoard, shelf.owner, kind))
                    (kind.equals(shelf.shown.get(place)) ? standing : waiting).add(kind);
                else if (kind == null && shelf.shown.get(place) != null)
                    filled.add(shelf.shown.get(place));
            }
            sharing.add(new ShelfPicks.Near<>(standing, waiting, filled, shelf.worldPosition.compareTo(worldPosition) < 0));
        }
        return sharing;
    }

    /** @return at how many places a kind stands, here and on the shelves of the same hoard near it */
    private long standing(ServerLevel server, PocketHoard.Hoard hoard, ItemVariant kind)
    {
        long standing = Collections.frequency(shown, kind);
        for (var shelf : near(server))
        {
            var other = shelf.hoard();
            if (other != null && other.key().equals(hoard.key()))
                standing += Collections.frequency(shelf.shown, kind);
        }
        return standing;
    }

    /** Has the shelves near it work out anew what they show, as it took or left a kind. */
    private void stirNear()
    {
        if (level instanceof ServerLevel server)
            near(server).forEach(shelf -> shelf.readKey = null);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        super.preRemoveSideEffects(pos, state);
        stirNear();
    }

    private void show(List<@Nullable ItemVariant> now)
    {
        if (now.equals(shown))
            return;
        shown = now;
        changed();
    }

    private void changed()
    {
        setChanged();
        sync();
        stirNear();
    }

    /** Looks at the hoard at once, after a change of its own. */
    private void refresh()
    {
        readKey = null;
        look();
    }

    /**
     * Takes one of what stands at a place out of the hoard, into the player's inventory.
     */
    public void take(ServerPlayer player, int place)
    {
        var kind = shown.get(place);
        var hoard = hoard();
        if (kind == null || refuses(player) || unreached(player, hoard) || unpaid(player))
            return;
        int slot = slotFor(player, kind);
        if (!knows(player.level(), hoard, player.getUUID(), kind))
            tell(player, "unknown");
        else if (slot < 0)
            tell(player, "bag_full");
        else if (hoard.extract(kind, 1) == 1)
        {
            var inventory = player.getInventory();
            inventory.setItem(slot, kind.toStack(inventory.getItem(slot).getCount() + 1));
            if (standing(player.level(), hoard, kind) > hoard.count(kind))
            {
                // The one taken goes, rather than another of its kind standing elsewhere
                shown.set(place, null);
                changed();
            }
            moved(player, hoard, HoardLedger.Kind.TOOK, kind, SoundEvents.GLASS_HIT);
        }
        refresh();
    }

    /**
     * Sets one of the held stack down at a place, putting it in the hoard. A place kept for nothing and showing nothing is kept for it from then on,
     * unless the category takes it, or another place of the shelf is kept for it and stands empty, where it goes instead. One set at an empty place
     * already kept for it stands there.
     */
    public void put(ServerPlayer player, ItemStack stack, int place)
    {
        var hoard = hoard();
        if (refuses(player) || unreached(player, hoard))
            return;
        var kind = ItemVariant.of(stack);
        boolean stands = kept.contains(kind) || shown.contains(kind);
        boolean free = kept.get(place) == null && shown.get(place) == null;
        if (!stands && !free && !category.takes(kind))
        {
            tell(player, "taken");
            return;
        }
        if (unpaid(player))
            return;
        if (hoard.insert(kind, 1) != 1)
        {
            tell(player, "no_room");
            return;
        }
        stack.consume(1, player);
        boolean waiting = kind.equals(kept.get(place)) && shown.get(place) == null;
        if (waiting || free && !awaited(kind))
        {
            if (free && !category.takes(kind))
                kept.set(place, kind);
            // Where it was set down, rather than at the first free place or on a shelf nearby waiting for one
            shown.set(place, kind);
            changed();
        }
        moved(player, hoard, HoardLedger.Kind.PUT, kind, SoundEvents.GLASS_PLACE);
        refresh();
    }

    /** Whether a place kept for a kind stands empty. */
    private boolean awaited(ItemVariant kind)
    {
        for (int place = 0; place < ShelfLayout.PLACES; place++)
            if (kind.equals(kept.get(place)) && shown.get(place) == null)
                return true;
        return false;
    }

    private void moved(ServerPlayer player, PocketHoard.Hoard hoard, HoardLedger.Kind how, ItemVariant kind, SoundEvent sound)
    {
        var server = player.level();
        VoidEnergy.draw(server, worldPosition, HoardBalance.FOLD_COST_PER_ITEM, player);
        HoardLogs.item(server.getServer(), hoard.key(), player.getUUID(), how, kind, 1);
        server.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.8F, 1.3F);
    }

    private boolean refuses(ServerPlayer player)
    {
        if (serves(player))
            return false;
        tell(player, "not_yours");
        return true;
    }

    private boolean unreached(ServerPlayer player, PocketHoard.@Nullable Hoard hoard)
    {
        if (hoard != null)
            return false;
        if (widenedTo != null && Widening.keyOf(player.level().getServer(), owner, widenedTo).isEmpty())
            player.sendOverlayMessage(Component.translatable(MODID + ".widening.lapsed"));
        else
            tell(player, "unreached");
        return true;
    }

    private boolean unpaid(ServerPlayer player)
    {
        if (VoidEnergy.available(player.level(), worldPosition, player) >= HoardBalance.FOLD_COST_PER_ITEM)
            return false;
        tell(player, "unpowered");
        return true;
    }

    private static void tell(ServerPlayer player, String what)
    {
        player.sendOverlayMessage(Component.translatable(MODID + ".hoard_shelf." + what));
    }

    /**
     * @return the slot one more of a kind goes to, or -1 with no room for it
     */
    private static int slotFor(ServerPlayer player, ItemVariant kind)
    {
        var inventory = player.getInventory();
        var items = inventory.getNonEquipmentItems();
        int max = kind.toStack().getMaxStackSize();
        for (int slot = 0; slot < items.size(); slot++)
            if (kind.matches(items.get(slot)) && items.get(slot).getCount() < max)
                return slot;
        // The hand is filled last: with the flask in it, the next click would set it back rather than take another
        int hand = inventory.getSelectedSlot();
        for (int slot = 0; slot < items.size(); slot++)
            if (slot != hand && items.get(slot).isEmpty())
                return slot;
        return items.get(hand).isEmpty() ? hand : -1;
    }

    /**
     * Keeps a place for a kind, or for none again when it is blank. Several may be kept for one kind, each showing one of it.
     */
    public void keep(ServerPlayer player, int place, ItemVariant kind)
    {
        var hoard = hoard();
        // Freeing a place needs no hoard, so one can be freed even where none is reached
        if (!kind.isBlank() && (hoard == null || !ShelfCategory.holds(kind) || !knows(player.level(), hoard, player.getUUID(), kind)))
            return;
        kept.set(place, kind.isBlank() ? null : kind);
        changed();
        refresh();
    }

    public void follow(ShelfCategory category)
    {
        this.category = category;
        changed();
        refresh();
    }

    public void toggleWidening(ServerPlayer player)
    {
        var outcome = Widening.toggle(player, owner, widenedTo);
        if (!outcome.changed())
            return;
        widenedTo = outcome.widenedTo();
        changed();
        refresh();
    }

    /**
     * Tells the player what it could show, for its screen.
     *
     * @param opens whether this opens the screen, rather than bringing the one open up to date
     */
    public void tell(ServerPlayer player, boolean opens)
    {
        if (opens && refuses(player))
            return;
        var hoard = hoard();
        var kinds = new ArrayList<HoardPayloads.Entry>();
        if (hoard != null)
            hoard.view().forEach((kind, count) ->
            {
                if (ShelfCategory.holds(kind) && knows(player.level(), hoard, player.getUUID(), kind))
                    kinds.add(new HoardPayloads.Entry(kind, count));
            });
        boolean mayWiden = player.getUUID().equals(owner)
                && (widenedTo != null || Covenants.of(player.level().getServer(), owner).filter(covenant -> covenant.members().size() >= 2).isPresent());
        ServerPlayNetworking.send(player, new ShelfPayloads.Told(worldPosition, opens, hoard != null, mayWiden, List.copyOf(kinds)));
    }

    private static List<Placed> placed(List<@Nullable ItemVariant> kinds)
    {
        var placed = new ArrayList<Placed>();
        for (int place = 0; place < kinds.size(); place++)
            if (kinds.get(place) != null)
                placed.add(new Placed(place, kinds.get(place)));
        return placed;
    }

    private static List<@Nullable ItemVariant> read(ValueInput tag, String name)
    {
        var kinds = empty();
        for (var placed : tag.read(name, Placed.LIST).orElse(List.of()))
            // Saved data may name a place it hasn't
            if (placed.place() >= 0 && placed.place() < ShelfLayout.PLACES && !placed.kind().isBlank())
                kinds.set(placed.place(), placed.kind());
        return kinds;
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        owner = tag.read("owner", UUIDUtil.CODEC).orElse(null);
        widenedTo = tag.read("widened_to", UUIDUtil.CODEC).orElse(null);
        category = tag.read("category", ShelfCategory.CODEC).orElse(ShelfCategory.BY_HAND);
        kept = read(tag, "kept");
        shown = read(tag, "shown");
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        if (owner != null)
            tag.store("owner", UUIDUtil.CODEC, owner);
        if (widenedTo != null)
            tag.store("widened_to", UUIDUtil.CODEC, widenedTo);
        tag.store("category", ShelfCategory.CODEC, category);
        tag.store("kept", Placed.LIST, placed(kept));
        tag.store("shown", Placed.LIST, placed(shown));
        super.saveAdditional(tag);
    }
}
