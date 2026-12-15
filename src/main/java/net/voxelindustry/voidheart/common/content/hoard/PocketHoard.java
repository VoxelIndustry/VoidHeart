package net.voxelindustry.voidheart.common.content.hoard;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every pocket's hoard, by the UUID of the pocket's owner, and every covenant's, by the covenant's id. Kept with the overworld's data rather than in
 * blocks, so a Fold anywhere reaches it while the pockets lending it room stay unloaded. The two kinds are kept in separate maps, never mixed.
 */
public class PocketHoard extends SavedData
{
    private record Item(ItemVariant variant, long count)
    {
        static final Codec<Item> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemVariant.CODEC.fieldOf("variant").forGetter(Item::variant),
                Codec.LONG.fieldOf("count").forGetter(Item::count)
        ).apply(instance, Item::new));
    }

    private record Coffer(BlockPos pos, long capacity)
    {
        static final Codec<Coffer> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Coffer::pos),
                Codec.LONG.fieldOf("capacity").forGetter(Coffer::capacity)
        ).apply(instance, Coffer::new));
    }

    private record Vessel(long pos, int index, Optional<EssenceType> aspect, long capacity, boolean emptying)
    {
        static final Codec<Vessel> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("pos").forGetter(Vessel::pos),
                Codec.INT.optionalFieldOf("index", 0).forGetter(Vessel::index),
                EssenceRegistry.ASPECT_CODEC.optionalFieldOf("aspect").forGetter(Vessel::aspect),
                Codec.LONG.fieldOf("capacity").forGetter(Vessel::capacity),
                Codec.BOOL.optionalFieldOf("emptying", false).forGetter(Vessel::emptying)
        ).apply(instance, Vessel::new));
    }

    private record Essence(EssenceType aspect, long amount)
    {
        static final Codec<Essence> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                EssenceRegistry.ASPECT_CODEC.fieldOf("aspect").forGetter(Essence::aspect),
                Codec.LONG.fieldOf("amount").forGetter(Essence::amount)
        ).apply(instance, Essence::new));
    }

    private record Saved(List<Item> items, List<Coffer> coffers, List<Vessel> vessels, List<Essence> essence)
    {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Item.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(Saved::items),
                Coffer.CODEC.listOf().optionalFieldOf("coffers", List.of()).forGetter(Saved::coffers),
                Vessel.CODEC.listOf().optionalFieldOf("vessels", List.of()).forGetter(Saved::vessels),
                Essence.CODEC.listOf().optionalFieldOf("essence", List.of()).forGetter(Saved::essence)
        ).apply(instance, Saved::new));
    }

    /** What a vessel's slot held as it was taken out of a covenant's reserve while its storage was away, waiting for the storage to take it back. */
    private record Stranded(long pos, int index, EssenceType aspect, long amount)
    {
        static final Codec<Stranded> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("pos").forGetter(Stranded::pos),
                Codec.INT.optionalFieldOf("index", 0).forGetter(Stranded::index),
                EssenceRegistry.ASPECT_CODEC.fieldOf("aspect").forGetter(Stranded::aspect),
                Codec.LONG.fieldOf("amount").forGetter(Stranded::amount)
        ).apply(instance, Stranded::new));
    }

    private record Root(Map<UUID, Saved> hoards, Map<UUID, Saved> covenants, Map<UUID, UUID> heirs, List<Stranded> stranded)
    {
        static final Codec<Map<UUID, Saved>> BY_ID = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Saved.CODEC);
        static final Codec<Root> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BY_ID.fieldOf("hoards").forGetter(Root::hoards),
                BY_ID.optionalFieldOf("covenants", Map.of()).forGetter(Root::covenants),
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.CODEC).optionalFieldOf("heirs", Map.of()).forGetter(Root::heirs),
                Stranded.CODEC.listOf().optionalFieldOf("stranded", List.of()).forGetter(Root::stranded)
        ).apply(instance, Root::new));
    }

    public static final Codec<PocketHoard> CODEC = Root.CODEC.xmap(PocketHoard::new, PocketHoard::save);

    public static final SavedDataType<PocketHoard> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "pocket_hoard"),
            PocketHoard::new,
            CODEC,
            null);

    /** Players' own hoards, by pocket owner. */
    private final Map<UUID, Hoard> hoards = new HashMap<>();
    /** Covenants' hoards, by covenant id. */
    private final Map<UUID, Hoard> covenants = new HashMap<>();
    /** The former owner of each dissolved covenant, whose own hoard takes whatever still comes back to the covenant's, such as a craft finishing. */
    private final Map<UUID, UUID> heirs = new HashMap<>();
    /** Shares of a covenant's reserve owed to storages that left it while away, by their slot. */
    private final Map<PocketReserve.SlotId, PocketReserve.Share<EssenceType>> stranded = new HashMap<>();

    public PocketHoard()
    {
    }

    private PocketHoard(Root saved)
    {
        saved.hoards().forEach((owner, data) -> load(of(owner), data));
        saved.covenants().forEach((covenant, data) -> load(ofCovenant(covenant), data));
        heirs.putAll(saved.heirs());
        saved.stranded().forEach(share -> stranded.put(new PocketReserve.SlotId(share.pos(), share.index()),
                new PocketReserve.Share<>(share.aspect(), share.amount())));
    }

    private static void load(Hoard hoard, Saved data)
    {
        data.coffers().forEach(coffer -> hoard.coffers.put(coffer.pos(), coffer.capacity()));
        var items = new LinkedHashMap<ItemVariant, Long>();
        data.items().forEach(item -> items.merge(item.variant(), item.count(), Long::sum));
        hoard.counts.load(items, hoard.cofferCapacity());

        var vessels = new LinkedHashMap<PocketReserve.SlotId, PocketReserve.Slot<EssenceType>>();
        data.vessels().forEach(vessel -> vessels.put(new PocketReserve.SlotId(vessel.pos(), vessel.index()),
                new PocketReserve.Slot<>(vessel.aspect().orElse(null), vessel.capacity(), vessel.emptying())));
        var essence = new LinkedHashMap<EssenceType, Long>();
        data.essence().forEach(held -> essence.merge(held.aspect(), held.amount(), Long::sum));
        hoard.reserve.load(vessels, essence);
    }

    private Root save()
    {
        var saved = new HashMap<UUID, Saved>();
        hoards.forEach((owner, hoard) -> saved.put(owner, saved(hoard)));
        var savedCovenants = new HashMap<UUID, Saved>();
        covenants.forEach((covenant, hoard) -> savedCovenants.put(covenant, saved(hoard)));
        var savedStranded = stranded.entrySet().stream().filter(entry -> entry.getValue().aspect() != null && entry.getValue().amount() > 0)
                .map(entry -> new Stranded(entry.getKey().pos(), entry.getKey().index(), entry.getValue().aspect(), entry.getValue().amount())).toList();
        return new Root(saved, savedCovenants, heirs, savedStranded);
    }

    private static Saved saved(Hoard hoard)
    {
        var items = hoard.counts.view().entrySet().stream().map(entry -> new Item(entry.getKey(), entry.getValue())).toList();
        var coffers = hoard.coffers.entrySet().stream().map(entry -> new Coffer(entry.getKey(), entry.getValue())).toList();
        var vessels = hoard.reserve.slots().entrySet().stream().map(entry -> new Vessel(entry.getKey().pos(), entry.getKey().index(),
                Optional.ofNullable(entry.getValue().aspect()), entry.getValue().capacity(), entry.getValue().emptying())).toList();
        var essence = hoard.reserve.amounts().entrySet().stream().map(entry -> new Essence(entry.getKey(), entry.getValue())).toList();
        return new Saved(items, coffers, vessels, essence);
    }

    public static PocketHoard get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /**
     * @return the player's own hoard, made empty if they have none yet
     */
    public Hoard of(UUID owner)
    {
        return hoards.computeIfAbsent(owner, id -> new Hoard(HoardKey.personal(id)));
    }

    /**
     * @return the covenant's hoard, made empty if it has none yet
     */
    public Hoard ofCovenant(UUID covenant)
    {
        // What comes back to a dissolved covenant's hoard goes to its former owner
        var heir = heirs.get(covenant);
        if (heir != null)
            return of(heir);
        return covenants.computeIfAbsent(covenant, id -> new Hoard(HoardKey.covenant(id)));
    }

    /**
     * Takes out of a covenant's hoard the room every coffer and storage not kept lends it, as their placer leaves. A storage's share of the reserve
     * waits for it to take it back.
     *
     * @param kept whether a coffer or storage at a position still lends its room
     */
    public void withdrawRoom(UUID covenant, java.util.function.Predicate<BlockPos> kept)
    {
        var hoard = covenants.get(covenant);
        if (hoard == null)
            return;
        for (var pos : List.copyOf(hoard.coffers.keySet()))
        {
            if (!kept.test(pos))
                hoard.setCoffer(pos, 0);
        }
        for (var id : List.copyOf(hoard.reserve.slots().keySet()))
        {
            if (kept.test(BlockPos.of(id.pos())))
                continue;
            var share = hoard.removeVessel(id);
            if (share.aspect() != null && share.amount() > 0)
                stranded.merge(id, share, (held, more) -> new PocketReserve.Share<>(held.aspect(), held.amount() + more.amount()));
        }
        setDirty();
    }

    /**
     * Passes a dissolved covenant's hoard, items and essence, to its former owner's own, whatever its room, and sends there whatever comes back to
     * it later. The storages that lent it room take back nothing.
     */
    public void bequeath(UUID covenant, UUID heir)
    {
        var hoard = covenants.remove(covenant);
        heirs.put(covenant, heir);
        setDirty();
        if (hoard == null)
            return;
        var to = of(heir);
        hoard.counts.view().forEach(to::restore);
        hoard.reserve.amounts().forEach(to::restoreEssence);
    }

    public Hoard of(HoardKey key)
    {
        return key.isCovenant() ? ofCovenant(key.id()) : of(key.id());
    }

    /**
     * Every hoard kept, players' and covenants', for what must look over them all, such as strands coming undone.
     */
    public void forEachHoard(java.util.function.Consumer<Hoard> action)
    {
        hoards.values().forEach(action);
        covenants.values().forEach(action);
    }

    /**
     * @return the covenant's hoard if it has one, without making one
     */
    public Optional<Hoard> findCovenant(UUID covenant)
    {
        return Optional.ofNullable(covenants.get(covenant));
    }

    /**
     * @param inPocket whether a position lies in the pocket
     * @param except   a coffer not to count, the one asking
     * @return how many coffers stand in a pocket giving room to any hoard, its owner's own or a covenant's they widened them to
     */
    public int cofferCountIn(java.util.function.Predicate<BlockPos> inPocket, BlockPos except)
    {
        var count = 0;
        for (var hoard : java.util.stream.Stream.concat(hoards.values().stream(), covenants.values().stream()).toList())
        {
            for (var pos : hoard.coffers.keySet())
            {
                if (!pos.equals(except) && inPocket.test(pos))
                    count++;
            }
        }
        return count;
    }

    /**
     * A store lending its items to a hoard, see {@link Hoard#lend}.
     */
    public interface LentStore
    {
        Map<ItemVariant, Long> lent();

        /**
         * @return how many it gave up, which it no longer holds
         */
        long take(ItemVariant variant, long amount);
    }

    /**
     * One hoard and its essence reserve, a player's own or a covenant's. Each change counts up its version, so a screen showing it knows when to send
     * it again.
     */
    public class Hoard
    {
        private final HoardKey key;
        private final HoardCounts<ItemVariant> counts = new HoardCounts<>();
        private final Map<BlockPos, Long> coffers = new HashMap<>();
        private final PocketReserve<EssenceType> reserve = new PocketReserve<>();
        /** Stores lending what they hold to the hoard while they are loaded, such as Stasis Fields. Never saved: each lends itself again once loaded. */
        private final Map<Object, LentStore> lent = new java.util.LinkedHashMap<>();
        private long version;

        private Hoard(HoardKey key)
        {
            this.key = key;
        }

        public HoardKey key()
        {
            return key;
        }

        private long cofferCapacity()
        {
            return coffers.values().stream().mapToLong(Long::longValue).sum();
        }

        private void changed()
        {
            version++;
            setDirty();
        }

        public long version()
        {
            return version;
        }

        public long count(ItemVariant variant)
        {
            long count = counts.count(variant);
            for (var store : lent.values())
                count += store.lent().getOrDefault(variant, 0L);
            return count;
        }

        public long total()
        {
            return counts.total();
        }

        public long capacity()
        {
            return counts.capacity();
        }

        public long room()
        {
            return counts.room();
        }

        /**
         * What the hoard holds, with what the stores lent to it hold, so a screen or the works see them as one.
         */
        public Map<ItemVariant, Long> view()
        {
            if (lent.isEmpty())
                return counts.view();
            var merged = new java.util.LinkedHashMap<>(counts.view());
            for (var store : lent.values())
                store.lent().forEach((variant, amount) -> merged.merge(variant, amount, Long::sum));
            return java.util.Collections.unmodifiableMap(merged);
        }

        /**
         * What the hoard itself keeps, leaving out the stores lent to it.
         */
        public Map<ItemVariant, Long> kept()
        {
            return counts.view();
        }

        public long insert(ItemVariant variant, long amount)
        {
            if (variant.isBlank())
                return 0;
            var taken = counts.insert(variant, amount);
            if (taken > 0)
                changed();
            return taken;
        }

        /**
         * Takes from what the hoard keeps first, then from the stores lent to it.
         */
        public long extract(ItemVariant variant, long amount)
        {
            var taken = counts.extract(variant, amount);
            if (taken > 0)
                changed();
            for (var store : List.copyOf(lent.values()))
            {
                if (taken >= amount)
                    break;
                long part = store.take(variant, amount - taken);
                if (part > 0)
                {
                    taken += part;
                    version++;
                }
            }
            return taken;
        }

        /**
         * Takes only from what the hoard keeps itself, never from the stores lent to it.
         */
        public long extractKept(ItemVariant variant, long amount)
        {
            var taken = counts.extract(variant, amount);
            if (taken > 0)
                changed();
            return taken;
        }

        /**
         * Lends a store's items to the hoard while it stays loaded: they show among the hoard's and can be taken through it, though they take none of
         * its room. Lending again under the same id replaces the store.
         */
        public void lend(Object id, LentStore store)
        {
            lent.put(id, store);
            version++;
        }

        public void unlend(Object id)
        {
            if (lent.remove(id) != null)
                version++;
        }

        /**
         * Tells screens showing the hoard that a lent store's items changed.
         */
        public void lentChanged()
        {
            version++;
        }

        /**
         * Puts back what an aborted move had taken out, even past the capacity.
         */
        public void restore(ItemVariant variant, long amount)
        {
            counts.restore(variant, amount);
            changed();
        }

        public int cofferCount()
        {
            return coffers.size();
        }

        /**
         * @return the room the coffer at a position adds, 0 if it adds none
         */
        public long cofferAt(BlockPos pos)
        {
            return coffers.getOrDefault(pos, 0L);
        }

        /**
         * @param capacity what the coffer adds, or 0 to forget it
         */
        public void setCoffer(BlockPos pos, long capacity)
        {
            if (capacity <= 0)
                coffers.remove(pos.immutable());
            else
                coffers.put(pos.immutable(), capacity);
            counts.setCapacity(cofferCapacity());
            changed();
        }

        /**
         * The essence reserve, read only: change it through the methods below so it is saved.
         */
        public PocketReserve<EssenceType> reserve()
        {
            return reserve;
        }

        public long insertEssence(EssenceType aspect, long amount)
        {
            var taken = reserve.insert(aspect, amount);
            if (taken > 0)
                changed();
            return taken;
        }

        /**
         * Puts essence in whatever the room, so what a broken altar owed is never lost.
         */
        public void restoreEssence(EssenceType aspect, long amount)
        {
            reserve.restore(aspect, amount);
            changed();
        }

        public long extractEssence(EssenceType aspect, long amount)
        {
            var taken = reserve.extract(aspect, amount);
            if (taken > 0)
                changed();
            return taken;
        }

        public void addVessel(PocketReserve.SlotId id, EssenceType aspect, long capacity, long amount)
        {
            // A storage that left a covenant while away, and joins again before it was ever loaded, brings back the share it left with, its slot
            // attuned to it though the storage still thinks itself empty
            var owed = stranded.remove(id);
            if (owed != null && owed.aspect() != null)
            {
                reserve.addSlot(id, owed.aspect(), capacity, owed.amount());
                if (aspect != EssenceRegistry.EMPTY)
                    reserve.restore(aspect, amount);
            }
            else
                reserve.addSlot(id, aspect == EssenceRegistry.EMPTY ? null : aspect, capacity, amount);
            changed();
        }

        /**
         * @return what the slot takes with it, or for a storage that left a covenant while away, the share it left with
         */
        public PocketReserve.Share<EssenceType> removeVessel(PocketReserve.SlotId id)
        {
            if (!reserve.slots().containsKey(id))
            {
                var owed = stranded.remove(id);
                if (owed != null)
                {
                    setDirty();
                    return owed;
                }
            }
            var share = reserve.removeSlot(id);
            changed();
            return share;
        }

        /**
         * Sets a storage's slot emptying into the others, or giving room again.
         */
        public void setVesselEmptying(PocketReserve.SlotId id, boolean emptying)
        {
            var slot = reserve.slots().get(id);
            if (slot == null || slot.emptying() == emptying)
                return;
            reserve.setEmptying(id, emptying);
            changed();
        }

        /**
         * Empties the hoard, for review commands.
         */
        public void clear()
        {
            counts.load(Map.of(), counts.capacity());
            changed();
        }
    }
}
