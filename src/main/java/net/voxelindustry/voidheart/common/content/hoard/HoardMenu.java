package net.voxelindustry.voidheart.common.content.hoard;

import lombok.Getter;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.works.ItemKnowing;
import net.voxelindustry.voidheart.common.content.works.WorksPayloads;
import net.voxelindustry.voidheart.common.content.works.WorksSession;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The hoards seen from a block that reaches one: the viewer's own and their covenant's, each a section whose kinds and counts are sent in pages whenever
 * it changes, and the player's inventory below. The block opens onto one of them, which takes what is shift-clicked in. Taking and putting by hand draws
 * the same toll per item from the field around the block as a hopper's moves through a Fold.
 */
public class HoardMenu extends AbstractContainerMenu
{
    public static final int INVENTORY_X = 9;
    public static final int INVENTORY_Y = 141;
    public static final int SLOT        = 18;
    public static final int HOTBAR_GAP  = 4;

    private static final double REACH_SQR = 8 * 8;

    /**
     * What the client is told on opening: where the hoard is seen from, whether it is a Reckoning table that also plans works, and whether it is carried in a
     * Hoard Bag, when the source is only where it was opened.
     */
    public record Opening(BlockPos source, boolean works, boolean carried)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Opening> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Opening::source,
                ByteBufCodecs.BOOL, Opening::works,
                ByteBufCodecs.BOOL, Opening::carried,
                Opening::new);
    }

    private final Player player;
    private final BlockPos source;
    @Getter
    private final boolean works;
    /** Whether it is carried in a Hoard Bag, which opens the player's own hoard alone and pays no toll. */
    private final boolean carried;
    /** The hoard the block opens onto, or the bag's own, null on the client. */
    @Nullable
    private final HoardKey key;
    /** Whether an admin is looking into another player's hoard, which shows that hoard alone, in any dimension. */
    private final boolean admin;
    /** Per section, what was last sent of it: whether it showed, which hoard, its version and what the viewer knew, as a covenant's veils the rest. */
    private final Sent[] sent = { new Sent(), new Sent() };
    @Nullable
    private final WorksSession session;
    private boolean sessionStarted;
    /** The covenant's log, server side. */
    @Nullable
    private final HoardLogSession log;

    // Client only
    private final Section[] sections = { new Section(), new Section() };
    /** Counts up each time a full listing of any section arrives, so the screen knows to sort and filter again. */
    @Getter
    private int listing;

    // Client only, the works of a Reckoning
    private final List<WorksPayloads.Offer> pendingOffers = new ArrayList<>();
    /** What the stations can make. */
    @Getter
    private List<ItemVariant> makeable = List.of();
    /** What the viewer knows how to make but no station can now, with the station and recipe it waits on. */
    @Getter
    private java.util.Map<ItemVariant, WorksPayloads.Offer> blocked = java.util.Map.of();
    /** Counts up each time what can be made or what can't changes. */
    @Getter
    private int makeableListing;
    @Getter
    @Nullable
    private WorksPayloads.Plan plan;
    @Getter
    private List<WorksPayloads.Job> jobs = List.of();
    @Getter
    private List<WorksPayloads.Kept> keeps = List.of();
    @Getter
    private List<WorksPayloads.Station> roster = List.of();
    /** What a station served lacks to run a recipe, by recipe id: of the forge nearest to running it, or of the athanors. */
    @Getter
    private java.util.Map<String, List<net.minecraft.network.chat.Component>> stationLacks = java.util.Map.of();
    /** Whether the viewer may turn the works to their covenant's, being in one of two or more. */
    @Getter
    private boolean worksScopeAvailable;
    /** Whether the viewer may not turn to the covenant's works, not being let draw on its hoard. */
    @Getter
    private boolean worksScopeLocked;
    /** The covenant whose works are shown, empty when they are the viewer's own. */
    @Getter
    private java.util.Optional<UUID> worksCovenant = java.util.Optional.empty();

    // Client only, the covenant's log
    /** Whether the viewer has a covenant's log to read here. */
    @Getter
    private boolean logAvailable;
    @Getter
    private List<HoardLogPayloads.Event> logEvents = List.of();
    /** Whether older events are left to ask for. */
    @Getter
    private boolean logMore;
    /** Whether events were asked for and have not arrived yet. */
    @Getter
    private boolean logAsked;
    /** Counts up each time the events change. */
    @Getter
    private int logListing;
    /** Whether the newest events came since the server last said whether there is a log, which starts it over. */
    @Getter
    private boolean logFetched;

    public HoardMenu(int containerId, Inventory inventory, Opening opening)
    {
        this(containerId, inventory, opening, null, false);
    }

    private HoardMenu(int containerId, Inventory inventory, Opening opening, @Nullable HoardKey key, boolean admin)
    {
        super(HoardContent.HOARD_MENU, containerId);
        this.player = inventory.player;
        this.source = opening.source();
        this.works = opening.works();
        this.carried = opening.carried();
        this.key = key;
        this.admin = admin;
        // Works are planned on a player's own hoard
        this.session = works && key != null && !key.isCovenant() && inventory.player instanceof ServerPlayer serverPlayer
                ? new WorksSession(serverPlayer, key.id(), containerId) : null;
        this.log = key != null && !carried && inventory.player instanceof ServerPlayer serverPlayer ? new HoardLogSession(serverPlayer, containerId, key) : null;

        for (int row = 0; row < 3; row++)
            for (int column = 0; column < 9; column++)
                addSlot(new Slot(inventory, column + row * 9 + 9, INVENTORY_X + column * SLOT, INVENTORY_Y + row * SLOT));
        for (int column = 0; column < 9; column++)
            addSlot(new Slot(inventory, column, INVENTORY_X + column * SLOT, INVENTORY_Y + 3 * SLOT + HOTBAR_GAP));
    }

    /**
     * Opens the hoard of a pocket owner, seen from the block at source.
     */
    public static void open(ServerPlayer player, @Nullable UUID owner, BlockPos source)
    {
        open(player, owner, source, false);
    }

    /**
     * @param works whether it is seen from a Reckoning table, which also plans works
     */
    public static void open(ServerPlayer player, @Nullable UUID owner, BlockPos source, boolean works)
    {
        open(player, owner == null ? null : HoardKey.personal(owner), source, works);
    }

    /**
     * Opens a hoard, a player's own or a covenant's, seen from the block at source.
     */
    public static void open(ServerPlayer player, @Nullable HoardKey key, BlockPos source)
    {
        open(player, key, source, false);
    }

    /**
     * Opens the player's own hoard from a Hoard Bag they carry.
     *
     * @param works whether it is a Reckoning Bag, which also plans works
     * @return whether it opened
     */
    static boolean openCarried(ServerPlayer player, boolean works)
    {
        return open(player, HoardKey.personal(player.getUUID()), new Opening(player.blockPosition(), works, true));
    }

    private static void open(ServerPlayer player, @Nullable HoardKey key, BlockPos source, boolean works)
    {
        open(player, key, new Opening(source, works, false));
    }

    /**
     * Opens another player's hoard for an admin, in any dimension, whether that player is online or not. It shows that hoard alone, and what the admin
     * moves is not logged.
     */
    public static void openOf(ServerPlayer admin, UUID owner, Component name)
    {
        open(admin, HoardKey.personal(owner), new Opening(admin.blockPosition(), false, false), true, name);
    }

    private static boolean open(ServerPlayer player, @Nullable HoardKey key, Opening opening)
    {
        return open(player, key, opening, false, null);
    }

    private static boolean open(ServerPlayer player, @Nullable HoardKey key, Opening opening, boolean admin, @Nullable Component title)
    {
        if (key == null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".hoard.no_pocket"));
            return false;
        }
        if (!admin && HoardReach.forbidden(player.level()))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".hoard.forbidden"));
            return false;
        }
        boolean works = opening.works();
        player.openMenu(new ExtendedMenuProvider<Opening>()
        {
            @Override
            public Opening getScreenOpeningData(ServerPlayer player)
            {
                return opening;
            }

            @Override
            public Component getDisplayName()
            {
                return title != null ? title : Component.translatable(MODID + (works ? ".reckoning" : ".hoard"));
            }

            @Override
            public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player)
            {
                return new HoardMenu(containerId, inventory, opening, key, admin);
            }
        });
        return true;
    }

    private PocketHoard.@Nullable Hoard hoard()
    {
        return key == null ? null : hoard(key);
    }

    /**
     * @return the hoard of a section, while the block still reaches the hoards: null when the viewer has no such hoard
     */
    private PocketHoard.@Nullable Hoard hoard(int section)
    {
        var sectionKey = sectionKey(section);
        return sectionKey == null ? null : hoard(sectionKey);
    }

    private PocketHoard.@Nullable Hoard hoard(HoardKey of)
    {
        if (key == null || !(player instanceof ServerPlayer serverPlayer) || (!admin && HoardReach.forbidden(serverPlayer.level())) || !foldStillOpens(serverPlayer))
            return null;
        return PocketHoard.get(serverPlayer.level().getServer()).of(of);
    }

    /**
     * @return which hoard a section is for this viewer: their own, or their covenant's while they belong to one. The hoard the block opens onto is always
     * one of them, as a covenant's hoard closes on a viewer who leaves it. A Hoard Bag never opens a covenant's hoard.
     */
    private @Nullable HoardKey sectionKey(int section)
    {
        if (key == null || !(player instanceof ServerPlayer serverPlayer))
            return null;
        if (admin)
            return section == HoardPayloads.PERSONAL ? key : null;
        if (carried && section != HoardPayloads.PERSONAL)
            return null;
        if (section == HoardPayloads.PERSONAL)
            return HoardKey.personal(player.getUUID());
        if (section != HoardPayloads.COVENANT)
            return null;
        return net.voxelindustry.voidheart.common.content.covenant.Covenants.of(serverPlayer.level().getServer(), player.getUUID())
                .map(covenant -> HoardKey.covenant(covenant.id())).orElse(null);
    }

    /**
     * @return whether the Fold it was opened from, if it was, still opens onto the same hoard for the viewer: its placer may have widened or narrowed it,
     * or left the covenant, since
     */
    private boolean foldStillOpens(ServerPlayer viewer)
    {
        if (carried || admin || !(viewer.level().getBlockEntity(source) instanceof FoldTile fold))
            return true;
        return fold.hoardKey().map(key::equals).orElse(false)
                && (fold.getOwner() == null || Widening.reaches(viewer.level().getServer(), viewer.getUUID(), fold.getOwner(), fold.getWidenedTo()));
    }

    public @Nullable WorksSession session()
    {
        return session;
    }

    /**
     * @return the covenant's log for this screen, on the server; null for a hoard carried in a bag, which has none
     */
    @Nullable
    HoardLogSession log()
    {
        return log;
    }

    /**
     * Client side: the ask for the log's newest events, or for older ones past those held, to send; null while an ask is on its way or nothing older
     * is left.
     */
    public HoardLogPayloads.@Nullable Ask askLog(boolean older)
    {
        if (logAsked || older && (!logMore || logEvents.isEmpty()))
            return null;
        logAsked = true;
        return older ? HoardLogPayloads.Ask.after(containerId, logEvents.getLast().cursor()) : HoardLogPayloads.Ask.newest(containerId);
    }

    public void receive(HoardLogPayloads.Entries entries)
    {
        logAvailable = entries.available();
        // Saying only whether there is a log, the server starts over and forgets what it sent: asked again, it sends the newest
        boolean announced = entries.fresh() && entries.events().isEmpty() && !logAsked && !entries.more();
        if (entries.fresh())
            logEvents = List.copyOf(entries.events());
        else
        {
            var all = new ArrayList<>(logEvents);
            all.addAll(entries.events());
            logEvents = List.copyOf(all);
        }
        logFetched = !announced;
        logAsked = false;
        logMore = entries.more();
        logListing++;
    }

    public void receive(WorksPayloads.Makeable page)
    {
        if (page.page() == 0)
            pendingOffers.clear();
        pendingOffers.addAll(page.offers());
        if (page.page() == page.pages() - 1)
        {
            makeable = pendingOffers.stream().filter(offer -> !offer.isBlocked()).map(WorksPayloads.Offer::item).toList();
            var waiting = new java.util.LinkedHashMap<ItemVariant, WorksPayloads.Offer>();
            pendingOffers.stream().filter(WorksPayloads.Offer::isBlocked).forEach(offer -> waiting.put(offer.item(), offer));
            blocked = java.util.Collections.unmodifiableMap(waiting);
            makeableListing++;
            pendingOffers.clear();
        }
    }

    public void receive(WorksPayloads.Plan plan)
    {
        this.plan = plan;
    }

    public void receive(WorksPayloads.Roster roster)
    {
        this.roster = List.copyOf(roster.stations());
        stationLacks = java.util.Map.copyOf(roster.stationLacks());
    }

    /**
     * @return whether the works shown are the covenant's rather than the viewer's own
     */
    public boolean isWorksForCovenant()
    {
        return worksCovenant.isPresent();
    }

    public void receive(WorksPayloads.Scope scope)
    {
        // A plan drawn for the other works no longer stands
        if (!scope.shown().equals(worksCovenant))
            plan = null;
        worksScopeAvailable = scope.available();
        worksScopeLocked = scope.locked();
        worksCovenant = scope.shown();
    }

    public void receive(WorksPayloads.Jobs jobs)
    {
        this.jobs = List.copyOf(jobs.jobs());
        this.keeps = List.copyOf(jobs.keeps());
    }

    /**
     * Forgets the plan shown, client side, going back to choosing what to make.
     */
    public void clearPlan()
    {
        plan = null;
    }

    @Override
    public void broadcastChanges()
    {
        super.broadcastChanges();
        if (session != null)
        {
            session.broadcast(!sessionStarted);
            sessionStarted = true;
        }
        if (log != null)
            log.broadcast();
        if (!(player instanceof ServerPlayer serverPlayer) || hoard() == null)
            return;
        for (int section = 0; section < HoardPayloads.SECTIONS; section++)
            broadcast(serverPlayer, section);
    }

    private void broadcast(ServerPlayer viewer, int section)
    {
        var sectionKey = sectionKey(section);
        var hoard = sectionKey == null ? null : hoard(sectionKey);
        var last = sent[section];
        if (hoard == null)
        {
            // A section the viewer no longer has, as they left their covenant, is cleared once
            if (last.key != null)
            {
                last.key = null;
                ServerPlayNetworking.send(viewer, new HoardPayloads.Page(containerId, section, new HoardPayloads.Heading(false, false, ""), 0, 1, 0, 0, List.of(),
                        List.of(), 0));
            }
            return;
        }
        var server = viewer.level().getServer();
        var knowing = hoard.key().isCovenant() ? ItemKnowing.revision(server, viewer.getUUID()) : 0;
        var name = hoard.key().isCovenant()
                ? net.voxelindustry.voidheart.common.content.covenant.Covenants.of(server, viewer.getUUID()).flatMap(covenant -> covenant.name()).orElse("")
                : "";
        if (hoard.key().equals(last.key) && hoard.version() == last.version && knowing == last.knowing && name.equals(last.name))
            return;

        last.key = hoard.key();
        last.version = hoard.version();
        last.knowing = knowing;
        last.name = name;
        var heading = new HoardPayloads.Heading(true, hoard.key().equals(key), name);
        var all = listing(viewer, hoard);
        var reserve = reserveOf(hoard);
        long freeRoom = hoard.reserve().freeCapacity();
        var pages = Math.max(1, (all.size() + HoardPayloads.PAGE_SIZE - 1) / HoardPayloads.PAGE_SIZE);
        for (int page = 0; page < pages; page++)
        {
            var from = page * HoardPayloads.PAGE_SIZE;
            var entries = all.subList(from, Math.min(all.size(), from + HoardPayloads.PAGE_SIZE));
            ServerPlayNetworking.send(viewer, new HoardPayloads.Page(containerId, section, heading, page, pages, hoard.total(), hoard.capacity(), List.copyOf(entries),
                    reserve, freeRoom));
        }
    }

    /**
     * @return each essence the reserve holds or has vessels attuned to, in the order of the essences' registry
     */
    private static List<HoardPayloads.Essence> reserveOf(PocketHoard.Hoard hoard)
    {
        var reserve = hoard.reserve();
        var essences = new ArrayList<HoardPayloads.Essence>();
        for (var aspect : net.voxelindustry.voidheart.common.content.essence.EssenceRegistry.ESSENCE_REGISTRY)
        {
            long amount = reserve.amountOf(aspect);
            long capacity = reserve.capacityOf(aspect);
            if (amount > 0 || capacity > 0)
                essences.add(new HoardPayloads.Essence(aspect.identifier(), amount, capacity));
        }
        return List.copyOf(essences);
    }

    /** What was last sent of one section, server side. */
    private static final class Sent
    {
        @Nullable
        private HoardKey key;
        private long version = -1;
        private int knowing;
        private String name = "";
    }

    /**
     * What the client holds of one section: whether the viewer has it, whether the block opens onto it, the covenant's name, and its kinds and counts.
     */
    public static final class Section
    {
        private final List<HoardPayloads.Entry> pending = new ArrayList<>();
        @Getter
        private boolean shown;
        @Getter
        private boolean opened;
        @Getter
        private String name = "";
        @Getter
        private List<HoardPayloads.Entry> entries = List.of();
        @Getter
        private long total;
        @Getter
        private long capacity;
        /** Each essence its reserve holds, and the room of its vessels still attuned to none. */
        @Getter
        private List<HoardPayloads.Essence> reserve = List.of();
        @Getter
        private long freeRoom;
    }

    /**
     * @return what the hoard holds as the viewer may see it. In a covenant's hoard, every kind no recipe they researched makes is gathered into one
     * blank entry counting them all, so the server never names it to them.
     */
    private static List<HoardPayloads.Entry> listing(ServerPlayer viewer, PocketHoard.Hoard hoard)
    {
        var entries = new ArrayList<HoardPayloads.Entry>();
        long veiled = 0;
        var server = viewer.level().getServer();
        for (var entry : hoard.view().entrySet())
        {
            if (hoard.key().isCovenant() && !ItemKnowing.knows(server, viewer.getUUID(), entry.getKey().getItem()))
                veiled += entry.getValue();
            else
                entries.add(new HoardPayloads.Entry(entry.getKey(), entry.getValue()));
        }
        if (veiled > 0)
            entries.add(new HoardPayloads.Entry(ItemVariant.blank(), veiled));
        return entries;
    }

    /**
     * Client side: gathers the pages of a section's listing, and shows it once the last one is in.
     */
    public void receive(HoardPayloads.Page page)
    {
        if (page.section() < 0 || page.section() >= HoardPayloads.SECTIONS)
            return;
        var section = sections[page.section()];
        if (page.page() == 0)
            section.pending.clear();
        section.pending.addAll(page.entries());
        if (page.page() == page.pages() - 1)
        {
            section.entries = List.copyOf(section.pending);
            section.total = page.total();
            section.capacity = page.capacity();
            section.reserve = List.copyOf(page.reserve());
            section.freeRoom = page.freeRoom();
            section.shown = page.heading().shown();
            section.opened = page.heading().opened();
            section.name = page.heading().name();
            listing++;
            section.pending.clear();
        }
    }

    /**
     * @return what the client holds of a section, {@link HoardPayloads#PERSONAL} or {@link HoardPayloads#COVENANT}
     */
    public Section section(int section)
    {
        return sections[section];
    }

    /**
     * @return the section the block opens onto, which takes what is shift-clicked in: the first shown until the server says
     */
    public int openedSection()
    {
        for (int section = 0; section < HoardPayloads.SECTIONS; section++)
            if (sections[section].shown && sections[section].opened)
                return section;
        return HoardPayloads.PERSONAL;
    }

    /**
     * @return the kinds of the hoard the block opens onto, client side
     */
    public List<HoardPayloads.Entry> getEntries()
    {
        return sections[openedSection()].entries;
    }

    public long getTotal()
    {
        return sections[openedSection()].total;
    }

    public long getCapacity()
    {
        return sections[openedSection()].capacity;
    }

    void take(int section, ItemVariant variant, HoardPayloads.Grab grab)
    {
        var hoard = hoard(section);
        if (hoard == null || variant.isBlank() || !knows(hoard, variant))
            return;

        var carried = getCarried();
        boolean toInventory = grab.toInventory();
        if (!toInventory && !carried.isEmpty() && !variant.matches(carried))
            return;

        int stackSize = variant.toStack().getMaxStackSize();
        int wanted = switch (grab)
        {
            case STACK -> stackSize - carried.getCount();
            // Half of the stack the plate holds, rounded up as a slot halves
            case HALF -> Math.min(stackSize - carried.getCount(), (int) ((Math.min(hoard.count(variant), stackSize) + 1) / 2));
            case ONE -> Math.min(1, stackSize - carried.getCount());
            case BAG -> variant.getItem().getDefaultMaxStackSize();
            case FILL -> roomInInventory(variant, stackSize);
        };
        var taken = (int) hoard.extract(variant, affordable(Math.max(0, wanted)));
        if (taken <= 0)
            return;

        if (toInventory)
        {
            var stack = variant.toStack(taken);
            player.getInventory().add(stack);
            if (!stack.isEmpty())
                hoard.restore(variant, stack.getCount());
            taken -= stack.getCount();
        }
        else if (carried.isEmpty())
            setCarried(variant.toStack(taken));
        else
            carried.grow(taken);
        pay(taken);
        log(hoard.key(), HoardLedger.Kind.TOOK, variant, taken);
    }

    /**
     * Draws the toll of opening onto the hoard from a Fold or a Reckoning, if the field around it can pay all of it this tick. Neither is a free door
     * onto the hoard. Worn frames walking as pylons pay only for their wearer's covenant.
     *
     * @return whether it was paid
     */
    public static boolean payOpening(ServerLevel level, BlockPos at, Player opener)
    {
        if (VoidEnergy.available(level, at, opener) < HoardBalance.OPEN_COST)
            return false;
        VoidEnergy.draw(level, at, HoardBalance.OPEN_COST, opener);
        return true;
    }

    /**
     * @return how many of wanted items the field around the block it was opened from pays the way for this tick; a bag's moves are free
     */
    private int affordable(int wanted)
    {
        if (carried || admin || !(player.level() instanceof ServerLevel level))
            return wanted;
        long energy = VoidEnergy.available(level, source, player);
        return energy >= wanted * HoardBalance.FOLD_COST_PER_ITEM ? wanted : (int) (energy / HoardBalance.FOLD_COST_PER_ITEM);
    }

    /** Draws the toll of what moved by hand, as a hopper's moves through a Fold pay it. */
    private void pay(int moved)
    {
        if (moved > 0 && !carried && !admin && player.level() instanceof ServerLevel level)
            VoidEnergy.draw(level, source, moved * HoardBalance.FOLD_COST_PER_ITEM, player);
    }

    /**
     * @return how many of a kind the player's inventory and hotbar still have room for
     */
    private int roomInInventory(ItemVariant variant, int stackSize)
    {
        int room = 0;
        for (var stack : player.getInventory().getNonEquipmentItems())
        {
            if (stack.isEmpty())
                room += stackSize;
            else if (variant.matches(stack))
                room += Math.max(0, Math.min(stackSize, stack.getMaxStackSize()) - stack.getCount());
        }
        return room;
    }

    /**
     * @return whether the player may see this kind in the hoard: always in their own, and in a covenant's only once a recipe they researched makes it
     */
    private boolean knows(PocketHoard.Hoard hoard, ItemVariant variant)
    {
        return !hoard.key().isCovenant() || !(player instanceof ServerPlayer serverPlayer) || ItemKnowing.knows(serverPlayer.level().getServer(), player.getUUID(), variant.getItem());
    }

    /** Counts what the player moved in the ledger, when the hoard is a covenant's. */
    private void log(HoardKey of, HoardLedger.Kind kind, ItemVariant variant, long count)
    {
        if (!admin && player instanceof ServerPlayer serverPlayer)
            HoardLogs.item(serverPlayer.level().getServer(), of, player.getUUID(), kind, variant, count);
    }

    void putCarried(int section)
    {
        var hoard = hoard(section);
        var carried = getCarried();
        if (hoard == null || carried.isEmpty() || swallowsBag(carried))
            return;

        var variant = ItemVariant.of(carried);
        var put = (int) hoard.insert(variant, affordable(carried.getCount()));
        carried.shrink(put);
        pay(put);
        log(hoard.key(), HoardLedger.Kind.PUT, variant, put);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        var hoard = hoard();
        var slot = slots.get(index);
        if (hoard == null || !slot.hasItem())
            return ItemStack.EMPTY;

        var stack = slot.getItem();
        if (swallowsBag(stack))
            return ItemStack.EMPTY;
        var variant = ItemVariant.of(stack);
        var put = (int) hoard.insert(variant, affordable(stack.getCount()));
        if (put > 0)
        {
            pay(put);
            log(hoard.key(), HoardLedger.Kind.PUT, variant, put);
            stack.shrink(put);
            slot.setChanged();
        }
        return ItemStack.EMPTY;
    }

    /** A hoard carried in a bag never takes the bag in, which would shut it with no Fold to reach it by. */
    private boolean swallowsBag(ItemStack stack)
    {
        return this.carried && stack.getItem() instanceof HoardBagItem;
    }

    @Override
    public boolean stillValid(Player player)
    {
        if (!player.isAlive() || (!admin && HoardReach.forbidden(player.level())))
            return false;
        if (!admin && (carried ? !HoardBagItem.carries(player, works) : player.distanceToSqr(Vec3.atCenterOf(source)) > REACH_SQR))
            return false;
        if (key != null && player instanceof ServerPlayer serverPlayer && !foldStillOpens(serverPlayer))
            return false;
        // A covenant's hoard closes on a viewer who leaves it
        return key == null || !key.isCovenant() || !(player instanceof ServerPlayer serverPlayer)
                || net.voxelindustry.voidheart.common.content.covenant.Covenants.of(serverPlayer.level().getServer(), player.getUUID())
                .map(covenant -> covenant.id().equals(key.id())).orElse(false);
    }
}
