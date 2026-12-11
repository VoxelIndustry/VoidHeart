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
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The hoard seen from a block that reaches it: its kinds and counts sent in pages whenever it changes, and the player's inventory below. Taking and
 * putting by hand costs nothing, since the player stands there.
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
    private final boolean carried;
    /** The hoard it shows, null on the client. */
    @Nullable
    private final HoardKey key;
    private long sentVersion = -1;
    /** What the viewer knew when the listing was last sent, for a covenant's hoard veils what they have yet to learn. */
    private int sentKnowing;
    @Nullable
    private final WorksSession session;
    private boolean sessionStarted;
    /** The covenant's log, server side. */
    @Nullable
    private final HoardLogSession log;

    // Client only
    private final List<HoardPayloads.Entry> pending = new ArrayList<>();
    @Getter
    private List<HoardPayloads.Entry> entries = List.of();
    @Getter
    private long total;
    @Getter
    private long capacity;
    /** Counts up each time a full listing arrives, so the screen knows to sort and filter again. */
    @Getter
    private int listing;

    // Client only, the works of a Reckoning
    private final List<ItemVariant> pendingMakeable = new ArrayList<>();
    @Getter
    private List<ItemVariant> makeable = List.of();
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
        this(containerId, inventory, opening, null);
    }

    private HoardMenu(int containerId, Inventory inventory, Opening opening, @Nullable HoardKey key)
    {
        super(HoardContent.HOARD_MENU, containerId);
        this.player = inventory.player;
        this.source = opening.source();
        this.works = opening.works();
        this.carried = opening.carried();
        this.key = key;
        // Works are planned on a player's own hoard
        this.session = works && key != null && !key.isCovenant() && inventory.player instanceof ServerPlayer serverPlayer
                ? new WorksSession(serverPlayer, key.id(), containerId) : null;
        this.log = key != null && inventory.player instanceof ServerPlayer serverPlayer ? new HoardLogSession(serverPlayer, containerId, key, works) : null;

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
     * @return whether it opened
     */
    static boolean openCarried(ServerPlayer player)
    {
        return open(player, HoardKey.personal(player.getUUID()), new Opening(player.blockPosition(), false, true));
    }

    private static void open(ServerPlayer player, @Nullable HoardKey key, BlockPos source, boolean works)
    {
        open(player, key, new Opening(source, works, false));
    }

    private static boolean open(ServerPlayer player, @Nullable HoardKey key, Opening opening)
    {
        if (key == null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".hoard.no_pocket"));
            return false;
        }
        if (HoardReach.forbidden(player.level()))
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
                return Component.translatable(MODID + (works ? ".reckoning" : ".hoard"));
            }

            @Override
            public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player)
            {
                return new HoardMenu(containerId, inventory, opening, key);
            }
        });
        return true;
    }

    private PocketHoard.@Nullable Hoard hoard()
    {
        if (key == null || !(player instanceof ServerPlayer serverPlayer) || HoardReach.forbidden(serverPlayer.level()) || !foldStillOpens(serverPlayer))
            return null;
        return PocketHoard.get(serverPlayer.level().getServer()).of(key);
    }

    /**
     * @return whether the Fold it was opened from, if it was, still opens onto the same hoard for the viewer: its placer may have widened or narrowed it,
     * or left the covenant, since
     */
    private boolean foldStillOpens(ServerPlayer viewer)
    {
        if (carried || !(viewer.level().getBlockEntity(source) instanceof FoldTile fold))
            return true;
        return fold.hoardKey().map(key::equals).orElse(false)
                && (fold.getOwner() == null || Widening.reaches(viewer.level().getServer(), viewer.getUUID(), fold.getOwner(), fold.getWidenedTo()));
    }

    public @Nullable WorksSession session()
    {
        return session;
    }

    /**
     * @return the covenant's log for this screen, on the server
     */
    HoardLogSession log()
    {
        return java.util.Objects.requireNonNull(log);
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
            pendingMakeable.clear();
        pendingMakeable.addAll(page.items());
        if (page.page() == page.pages() - 1)
        {
            makeable = List.copyOf(pendingMakeable);
            makeableListing++;
            pendingMakeable.clear();
        }
    }

    public void receive(WorksPayloads.Plan plan)
    {
        this.plan = plan;
    }

    public void receive(WorksPayloads.Roster roster)
    {
        this.roster = List.copyOf(roster.stations());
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
        var hoard = hoard();
        if (hoard == null || !(player instanceof ServerPlayer serverPlayer))
            return;
        var knowing = hoard.key().isCovenant() ? ItemKnowing.revision(serverPlayer.level().getServer(), serverPlayer.getUUID()) : 0;
        if (hoard.version() == sentVersion && knowing == sentKnowing)
            return;

        sentVersion = hoard.version();
        sentKnowing = knowing;
        var all = listing(serverPlayer, hoard);
        var pages = Math.max(1, (all.size() + HoardPayloads.PAGE_SIZE - 1) / HoardPayloads.PAGE_SIZE);
        for (int page = 0; page < pages; page++)
        {
            var from = page * HoardPayloads.PAGE_SIZE;
            var entries = all.subList(from, Math.min(all.size(), from + HoardPayloads.PAGE_SIZE));
            ServerPlayNetworking.send(serverPlayer, new HoardPayloads.Page(containerId, page, pages, hoard.total(), hoard.capacity(), List.copyOf(entries)));
        }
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
     * Client side: gathers the pages of a listing, and shows it once the last one is in.
     */
    public void receive(HoardPayloads.Page page)
    {
        if (page.page() == 0)
            pending.clear();
        pending.addAll(page.entries());
        if (page.page() == page.pages() - 1)
        {
            entries = List.copyOf(pending);
            total = page.total();
            capacity = page.capacity();
            listing++;
            pending.clear();
        }
    }

    void take(ItemVariant variant, boolean toInventory)
    {
        var hoard = hoard();
        if (hoard == null || variant.isBlank() || !knows(hoard, variant))
            return;

        var carried = getCarried();
        if (!toInventory && !carried.isEmpty() && !variant.matches(carried))
            return;

        var room = toInventory ? variant.getItem().getDefaultMaxStackSize() : variant.toStack().getMaxStackSize() - carried.getCount();
        var taken = (int) hoard.extract(variant, Math.max(0, room));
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
        log(HoardLedger.Kind.TOOK, variant, taken);
    }

    /**
     * @return whether the player may see this kind in the hoard: always in their own, and in a covenant's only once a recipe they researched makes it
     */
    private boolean knows(PocketHoard.Hoard hoard, ItemVariant variant)
    {
        return !hoard.key().isCovenant() || !(player instanceof ServerPlayer serverPlayer) || ItemKnowing.knows(serverPlayer.level().getServer(), player.getUUID(), variant.getItem());
    }

    /** Counts what the player moved in the ledger, when the hoard is a covenant's. */
    private void log(HoardLedger.Kind kind, ItemVariant variant, long count)
    {
        if (player instanceof ServerPlayer serverPlayer)
            HoardLogs.item(serverPlayer.level().getServer(), key, player.getUUID(), kind, variant, count);
    }

    void putCarried()
    {
        var hoard = hoard();
        var carried = getCarried();
        if (hoard == null || carried.isEmpty() || swallowsBag(carried))
            return;

        var variant = ItemVariant.of(carried);
        var put = (int) hoard.insert(variant, carried.getCount());
        carried.shrink(put);
        log(HoardLedger.Kind.PUT, variant, put);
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
        var put = (int) hoard.insert(variant, stack.getCount());
        if (put > 0)
        {
            log(HoardLedger.Kind.PUT, variant, put);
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
        if (!player.isAlive() || HoardReach.forbidden(player.level()))
            return false;
        if (carried ? !HoardBagItem.carries(player) : player.distanceToSqr(Vec3.atCenterOf(source)) > REACH_SQR)
            return false;
        if (key != null && player instanceof ServerPlayer serverPlayer && !foldStillOpens(serverPlayer))
            return false;
        // A covenant's hoard closes on a viewer who leaves it
        return key == null || !key.isCovenant() || !(player instanceof ServerPlayer serverPlayer)
                || net.voxelindustry.voidheart.common.content.covenant.Covenants.of(serverPlayer.level().getServer(), player.getUUID())
                .map(covenant -> covenant.id().equals(key.id())).orElse(false);
    }
}
