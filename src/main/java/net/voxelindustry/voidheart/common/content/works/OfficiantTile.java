package net.voxelindustry.voidheart.common.content.works;

import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageMatrixBlock;
import net.voxelindustry.voidheart.common.content.essence.GreatRavenousStorageBlock;
import lombok.Getter;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.conquest.factory.Supplied;
import net.voxelindustry.voidheart.common.content.hoard.HoardKey;
import net.voxelindustry.voidheart.common.content.hoard.HoardLedger;
import net.voxelindustry.voidheart.common.content.hoard.HoardLogs;
import net.voxelindustry.voidheart.common.content.hoard.HoardReach;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.hoard.Widening;
import net.voxelindustry.voidheart.common.content.recollection.BuildProjectorTile;
import net.voxelindustry.voidheart.common.content.recollection.RecollectionContent;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.recipe.ShatterForgeRecipe;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Serves the station above it for its placer: takes one craft at a time from the placer's orders once the hoard holds its ingredients, lays them out
 * one by one through small folds, the catalyst last, and puts what comes back in the hoard. Widened to its placer's covenant, it also takes the
 * covenant's orders, the older order first, crafting those from and into the covenant's hoard. Each item it lays out or takes back costs void energy from
 * the field around it. What it holds is saved, so an unloaded Officiant picks up where it was, and a broken one gives it back to the hoard.
 */
public class OfficiantTile extends TileBase
{
    static final int TICK_PERIOD = 10;
    /** Ticks between two items laid out. */
    static final int LAY_TICKS = 4;

    /** Officiants loaded on the server, which the catalogue asks what stations an owner has. */
    private static final Set<OfficiantTile> LOADED = Collections.newSetFromMap(new WeakHashMap<>());

    @Getter
    @Nullable
    private UUID owner;
    /**
     * The covenant its placer widened it to, or null while it serves only them. Widened, it serves its placer's own orders and the covenant's, its
     * placer's included; the covenant's orders come with the covenant's works.
     */
    @Getter
    @Nullable
    private UUID widenedTo;
    @Getter
    @Nullable
    private WorksQueue.Claim claim;
    /**
     * The hoard the craft it works or what it holds came from and goes back to, and who ordered it; null while it works for no one, or for its placer
     * alone.
     */
    @Nullable
    private HoardKey serving;
    @Nullable
    private UUID servingFor;
    /** The covenant whose ledger counts the craft it works, having drawn on or crafting into its hoard, or null. */
    private UUID logsTo;
    /** The hoard the craft it lays out borrowed some ingredients from, besides the one it crafts into, and what it borrowed. */
    @Nullable
    private HoardKey borrowedFrom;
    private final java.util.Map<ItemVariant, Long> borrowed = new java.util.HashMap<>();
    /** What each craft of its claim makes, kept so the ledger counts it whatever the hoard holds once it is done. */
    @Nullable
    private Counted madeEach;
    /** What goes back to the hoard: results, remainders, strays, or the ingredients of a craft that never ran. */
    private final List<ItemStack> held = new ArrayList<>();
    private int waited;

    /** The ingredients of the craft being laid out, in the order of the recipe's inputs, and how far it has got. */
    private final List<ItemStack> laying = new ArrayList<>();
    private int step;
    private int steps;
    @Nullable
    private StationKind layingAt;

    /** Marks the craft on its station, so a station put in its place or an item a player set there is never taken for its result. */
    @Nullable
    private UUID ticket;
    /** The station's own block when the craft was claimed, where its result is still found should the Officiant lose sight of the station. */
    @Nullable
    private BlockPos workedAt;
    /** Void energy gathered from the field around it, what laying out and taking back are paid from. */
    @Getter
    private long charge;
    /** Whether a field reached it when it last gathered. */
    private boolean fielded;
    /** Under a projector: the orders it placed for blocks the hoard lacked, by item, so it orders each once until it is made. */
    private final java.util.Map<ItemVariant, Integer> ordered = new java.util.HashMap<>();
    /** When it last looked for what to order, which it does only now and then since planning walks the owner's whole catalogue. */
    private long orderedAt = Long.MIN_VALUE / 2;

    /** What the craft it lays out took from the hoard other than the one it crafts into, and goes back there should the craft never run. */
    /** An item and how many of it, as saved: what a craft borrowed, or what each of its crafts makes. */
    private record Counted(ItemVariant item, long count)
    {
        static final com.mojang.serialization.Codec<Counted> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(instance -> instance.group(
                ItemVariant.CODEC.fieldOf("item").forGetter(Counted::item),
                com.mojang.serialization.Codec.LONG.fieldOf("count").forGetter(Counted::count)
        ).apply(instance, Counted::new));
    }

    /** An order an Officiant under a projector placed for a block the hoard lacked. */
    private record RebuildOrder(ItemVariant item, int job)
    {
        static final com.mojang.serialization.Codec<RebuildOrder> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(instance -> instance.group(
                ItemVariant.CODEC.fieldOf("item").forGetter(RebuildOrder::item),
                com.mojang.serialization.Codec.INT.fieldOf("job").forGetter(RebuildOrder::job)
        ).apply(instance, RebuildOrder::new));
    }

    /** What an Officiant with no work is at, for the roster and Jade. */
    public enum Energy
    {
        /** Charged enough to lay a craft out. */
        READY,
        /** Gathering from a field that reaches it. */
        GATHERING,
        /** No field reaches it, so it can never pay for a craft. */
        NO_FIELD
    }

    public OfficiantTile(BlockPos pos, BlockState state)
    {
        super(WorksContent.OFFICIANT_TILE, pos, state);
    }

    /** How often it looks again at whether it is connected. */
    private static final int LOOK_PERIOD = 20;

    public static void tick(Level level, BlockPos pos, BlockState state, OfficiantTile officiant)
    {
        if (level instanceof ServerLevel serverLevel)
            officiant.gather(serverLevel);
        if (level instanceof ServerLevel serverLevel && level.getGameTime() % LOOK_PERIOD == Math.floorMod(pos.asLong(), LOOK_PERIOD))
            officiant.showLook(serverLevel);
        var period = officiant.isLaying() ? LAY_TICKS : TICK_PERIOD;
        if (level instanceof ServerLevel serverLevel && level.getGameTime() % period == Math.floorMod(pos.asLong(), period))
            officiant.serverTick(serverLevel);
    }

    /**
     * Draws what the field around it can give this tick, up to what it stores.
     */
    private void gather(ServerLevel level)
    {
        if (charge >= WorksBalance.MAX_CHARGE)
        {
            fielded = true;
            return;
        }
        // With no field last time, only looks again now and then
        if (!fielded && level.getGameTime() % TICK_PERIOD != Math.floorMod(worldPosition.asLong(), TICK_PERIOD))
            return;
        var drawn = VoidEnergy.draw(level, worldPosition, WorksBalance.MAX_CHARGE - charge);
        fielded = drawn > 0 || VoidEnergy.available(level, worldPosition) > 0;
        if (drawn <= 0)
            return;
        charge += drawn;
        setChanged();
    }

    /**
     * @return whether it holds enough to lay a craft out, is gathering towards it, or has no field to gather from
     */
    public Energy energy()
    {
        if (charge >= WorksBalance.MAX_CHARGE)
            return Energy.READY;
        return fielded ? Energy.GATHERING : Energy.NO_FIELD;
    }

    /** What keeps an Officiant from working, for Jade. */
    public enum Blocker
    {
        /** Its dimension is one no hoard reaches. */
        FORBIDDEN,
        /** Its owner has no pocket, so no hoard. */
        NO_POCKET,
        /** It holds what came back, but the hoard has no room left for it. */
        HOARD_FULL,
        /** Orders wait for its altar, which lacks some of its eight pillars. */
        ALTAR_PILLARS,
        /** Orders wait for its station, which is in use. */
        STATION_BUSY
    }

    /**
     * @return what keeps it from working now, or null when nothing does or it simply has nothing to do. Server only, read without changing anything but
     * an altar's cached pillars
     */
    public @Nullable Blocker blocker()
    {
        if (owner == null || !(level instanceof ServerLevel serverLevel))
            return null;
        if (HoardReach.forbidden(level))
            return Blocker.FORBIDDEN;
        if (!VoidPocketState.getVoidPocketState(serverLevel).hasPocket(owner))
            return Blocker.NO_POCKET;
        if (!held.isEmpty())
            return PocketHoard.get(serverLevel.getServer()).of(servingKey()).room() <= 0 ? Blocker.HOARD_FULL : null;
        if (claim != null || isLaying() || BuildProjectorTile.above(serverLevel, worldPosition) != null)
            return null;
        var station = Stations.above(level, worldPosition);
        if (station == null || station.isFree())
            return null;
        var kind = station.kind();
        var state = WorksState.get(serverLevel.getServer());
        var queues = new ArrayList<WorksQueue>();
        queues.add(state.of(owner));
        if (servesCovenant())
            queues.add(state.of(HoardKey.covenant(widenedTo)));
        boolean ordered = queues.stream().flatMap(queue -> queue.jobs().stream())
                .anyMatch(job -> job.tasks().stream().anyMatch(task -> task.station() == kind && task.remaining() > 0));
        if (!ordered)
            return null;
        if (level.getBlockEntity(worldPosition.above()) instanceof net.voxelindustry.voidheart.common.content.altar.VoidAltarTile altar && altar.pillarsAround().size() != 8)
            return Blocker.ALTAR_PILLARS;
        return Blocker.STATION_BUSY;
    }

    public void setOwner(UUID owner)
    {
        this.owner = owner;
        setChanged();
        sync();
    }

    /**
     * Flips it between its placer and their covenant, for a player who sneak-clicked it.
     */
    public void toggleWidening(ServerPlayer player)
    {
        var outcome = Widening.toggle(player, owner, widenedTo);
        if (!outcome.changed())
            return;
        widenedTo = outcome.widenedTo();
        if (level instanceof ServerLevel serverLevel)
            showLook(serverLevel);
        setChanged();
        sync();
    }

    /**
     * @return whether it is widened to a covenant its placer still belongs to
     */
    public boolean servesCovenant()
    {
        return widenedTo != null && level instanceof ServerLevel serverLevel
                && Widening.keyOf(serverLevel.getServer(), owner, widenedTo).isPresent();
    }

    /**
     * @return the hoard its present work came from and goes back to: its placer's own, unless it took a covenant's order
     */
    public HoardKey servingKey()
    {
        return serving != null ? serving : HoardKey.personal(owner);
    }

    /**
     * @return who ordered its present work, whose research it is laid out with
     */
    public UUID orderer()
    {
        return servingFor != null ? servingFor : owner;
    }

    /**
     * @return the kind of station above, or null when it stands under nothing it serves
     */
    public @Nullable StationKind stationKind()
    {
        var station = Stations.above(level, worldPosition);
        return station == null ? null : station.kind();
    }

    /** Whether a station of a line or a perch stands above, which it keeps supplied. */
    public boolean servesLine()
    {
        return level != null && Supplied.at(level, worldPosition.above()) != null;
    }

    /** Lays one thing that it lacks in it, out of whatever its owner may draw on. */
    private void supply(ServerLevel level, Supplied station)
    {
        if (charge < WorksBalance.ITEM_COST || !station.asks())
            return;
        var taken = Purse.of(level, owner).map(purse -> purse.take(kind -> station.lacks(kind.toStack()), null, 1)).orElse(java.util.Map.of());
        for (var kind : taken.keySet())
        {
            station.give(kind.toStack(), null);
            charge -= WorksBalance.ITEM_COST;
            fold(level, new OfficiantStation.Fold(worldPosition.above(), 0.5F), kind.toStack(), OfficiantFolds.LAY);
            setChanged();
        }
    }

    /**
     * @return the owner's loaded Officiants, leaving out those where hoards can't be reached, since they never work
     */
    static List<OfficiantTile> loadedOf(UUID owner)
    {
        return LOADED.stream().filter(officiant -> !officiant.isRemoved() && owner.equals(officiant.owner) && !HoardReach.forbidden(officiant.level)).toList();
    }

    /**
     * @return the loaded Officiants serving the covenant, widened to it by a placer still in it, leaving out those where hoards can't be reached
     */
    static List<OfficiantTile> loadedFor(UUID covenant)
    {
        return LOADED.stream().filter(officiant -> !officiant.isRemoved() && covenant.equals(officiant.widenedTo) && officiant.servesCovenant()
                && !HoardReach.forbidden(officiant.level)).toList();
    }

    /**
     * @return what of the owner's hoard the buildings their Officiants rebuild are waiting to lay, which no craft may use. Read from the owner's saved
     * works, so it holds whether or not the rebuilding Officiants are loaded or have worked yet
     */
    static java.util.Map<ItemVariant, Long> buildingHeld(MinecraftServer server, UUID owner)
    {
        return WorksState.get(server).owner(owner).held();
    }

    /** Where this Officiant stands, naming its hold in the owner's works. */
    private String holdKey()
    {
        return level.dimension().identifier() + "@" + worldPosition.asLong();
    }

    /** Sets what this Officiant's building holds of the hoard, saving the works if that changed it. */
    private void holdForBuilding(ServerLevel level, java.util.Map<ItemVariant, Long> items)
    {
        var state = WorksState.get(level.getServer());
        if (state.owner(owner).hold(holdKey(), items))
            state.setDirty();
    }

    /**
     * @return the forge this Officiant serves, or null when it serves none
     */
    net.voxelindustry.voidheart.common.content.shatterforge.@Nullable ShatterForgeTile forge()
    {
        return Stations.forgeAbove(level, worldPosition);
    }

    net.voxelindustry.voidheart.common.content.athanor.@Nullable AthanorTile athanor()
    {
        return Stations.athanorAbove(level, worldPosition);
    }

    /**
     * @return what the forge this Officiant serves can run, nothing when it serves no forge
     */
    List<ShatterForgeRecipe> forgeRecipes()
    {
        var forge = forge();
        return forge == null ? List.of() : forge.runnableRecipes(true);
    }

    /**
     * Shows whom it serves, lit while it has a station and nothing keeps it from working; widened, only while it still serves the covenant.
     */
    private void showLook(ServerLevel level)
    {
        var lit = owner != null && (servesLine() || Stations.above(level, worldPosition) != null) && blocker() == null && (widenedTo == null || servesCovenant());
        net.voxelindustry.voidheart.common.content.hoard.CovenantLook.show(level, worldPosition, widenedTo != null, lit);
    }

    private void serverTick(ServerLevel level)
    {
        LOADED.add(this);
        if (owner == null || HoardReach.forbidden(level) || !VoidPocketState.getVoidPocketState(level).hasPocket(owner))
            return;
        var server = level.getServer();
        var hoards = PocketHoard.get(server);

        if (!held.isEmpty() && !store(level, hoards.of(servingKey())))
            return;
        // Done with what it worked on, it works for no one until it takes another craft
        if (claim == null && !isLaying() && serving != null)
        {
            serving = null;
            servingFor = null;
            setChanged();
        }
        var hoard = hoards.of(servingKey());

        // Its order was cancelled, or its placer left the covenant whose order it took, while it was still laying it out: what it took goes back
        if (isLaying() && claim != null && (serving != null && !servesCovenant()
                || WorksState.get(server).of(servingKey()).jobs().stream().noneMatch(job -> job.id() == claim.job())))
        {
            abortLaying(level, hoard, Stations.above(level, worldPosition));
            return;
        }

        // A projector stands on it: it rebuilds what the projector remembers, once any craft it was working is given back
        var projector = BuildProjectorTile.above(level, worldPosition);
        if (projector != null && !projector.setFor(owner))
            projector = null;
        if (projector == null)
            holdForBuilding(level, java.util.Map.of());
        if (projector != null && !isLaying() && claim == null)
        {
            rebuild(level, hoard, projector);
            return;
        }

        var ofLine = Supplied.at(level, worldPosition.above());
        if (ofLine != null && !isLaying() && claim == null)
        {
            supply(level, ofLine);
            return;
        }

        var station = Stations.above(level, worldPosition);
        var claimedAt = claim == null ? null : claim.station();
        if (station == null || claimedAt != null && station.kind() != claimedAt)
        {
            // The station went away or was replaced: what was not laid out goes back, and a craft it worked counts again
            if (isLaying())
                abortLaying(level, hoard, null);
            else if (claim != null)
                abandonClaim(level, hoard);
            return;
        }

        if (isLaying())
        {
            layStep(level, hoard, station, WorksCatalogues.of(server, servingKey(), orderer(), hoard));
            return;
        }
        if (claim != null)
        {
            waited += TICK_PERIOD;
            var outcome = station.poll(WorksCatalogues.of(server, servingKey(), orderer(), hoard).source(claim.recipe()), waited, ticket);
            if (!outcome.finished())
                return;
            held.addAll(outcome.items());
            if (!outcome.failed() && !outcome.items().isEmpty())
                fold(level, station.resultFold(), outcome.items().getFirst(), OfficiantFolds.TAKE);
            if (outcome.failed())
            {
                WorksState.get(server).edit(servingKey()).giveBack(claim);
                // The craft never ran, so what it borrowed goes back to the hoard it came from
                giveBackCounted(level);
            }
            else
            {
                WorksState.get(server).edit(servingKey()).finish(claim);
                logCraft(server, claim.count());
            }
            release();
            setChanged();
            store(level, hoard);
            return;
        }

        if (!station.isFree())
            return;

        // Its placer's own orders, and the covenant's while it is widened to one its placer still belongs to; the older order's craft goes first
        var offer = offer(level, station, HoardKey.personal(owner));
        if (servesCovenant())
        {
            var covenant = offer(level, station, HoardKey.covenant(widenedTo));
            if (covenant != null && (offer == null || covenant.candidate().before(offer.candidate())))
                offer = covenant;
        }
        if (offer == null)
            return;

        var claimed = WorksState.get(server).edit(offer.scope()).take(offer.candidate());
        var recipe = offer.recipe();
        var from = hoards.of(offer.scope());
        var batched = station.kind().isBatched();
        var drawsOn = Drawing.drawnBy(server, offer.orderer()).flatMap(hoards::findCovenant);
        var drawnBefore = drawsOn.map(PocketHoard.Hoard::version).orElse(0L);
        var ingredients = batched ? Ingredients.takeBatch(recipe, offer.stock(), claimed.count()) : Ingredients.take(recipe, offer.stock());
        // A craft into the covenant's hoard, or one that took anything of it, is counted in its ledger as the craft
        logsTo = offer.scope().isCovenant() ? offer.scope().id()
                : drawsOn.filter(covenant -> covenant.version() != drawnBefore).map(covenant -> covenant.key().id()).orElse(null);
        charge -= Ingredients.items(ingredients) * WorksBalance.ITEM_COST;
        borrowed.clear();
        borrowed.putAll(offer.borrowed());
        madeEach = recipe.outputs().isEmpty() ? null : new Counted(recipe.outputs().getFirst().item(), recipe.outputs().getFirst().count());
        borrowedFrom = borrowed.isEmpty() ? null : Drawing.borrowedFrom(server, offer.scope(), offer.orderer()).orElse(null);
        claim = claimed;
        serving = offer.scope().isCovenant() ? offer.scope() : null;
        servingFor = offer.scope().isCovenant() ? offer.orderer() : null;
        ticket = UUID.randomUUID();
        workedAt = station.pos().immutable();
        waited = 0;
        held.addAll(station.clear());
        laying.clear();
        laying.addAll(ingredients);
        step = 0;
        steps = station.steps(ingredients);
        layingAt = station.kind();
        station.supplyFrom(offer.scope());
        layStep(level, from, station, WorksCatalogues.of(server, offer.scope(), offer.orderer(), from));
    }

    /**
     * Crafts one queue could start on the station now, not yet claimed.
     *
     * @param stock   what its ingredients are taken from
     * @param orderer who ordered them, whose research they were checked against
     */
    private record Offer(HoardKey scope, UUID orderer, Stock<ItemVariant> stock, WorksQueue.Candidate candidate, WorksRecipe<ItemVariant> recipe,
                         java.util.Map<ItemVariant, Long> borrowed)
    {
    }

    /**
     * @return the first crafts of the hoard's queue the station can start now, from what its orderer may draw on and paid from the charge, each order's
     * checked against its orderer's research; null when none can
     */
    private @Nullable Offer offer(ServerLevel level, OfficiantStation station, HoardKey scope)
    {
        var server = level.getServer();
        var hoard = PocketHoard.get(server).of(scope);
        var affordable = charge / WorksBalance.ITEM_COST;
        var batched = station.kind().isBatched();
        @SuppressWarnings("unchecked")
        var picked = (WorksRecipe<ItemVariant>[]) new WorksRecipe[1];
        var by = new UUID[1];
        @SuppressWarnings("unchecked")
        var drawn = (Stock<ItemVariant>[]) new Stock[1];
        var stocks = new java.util.HashMap<UUID, java.util.Optional<Stock<ItemVariant>>>();
        // Only the offer taken takes anything, so one count serves every orderer's stock
        var borrowed = new java.util.HashMap<ItemVariant, Long>();
        var candidate = WorksState.get(server).of(scope).peek(station.kind(), (job, task) ->
        {
            var orderer = WorksContent.ordererOf(scope, job);
            if (orderer == null)
                return 0;
            // A member no longer let draw on the covenant's hoard leaves their orders for it waiting
            var stock = stocks.computeIfAbsent(orderer, who -> java.util.Optional.ofNullable(Drawing.stock(server, scope, who, borrowed))).orElse(null);
            if (stock == null)
                return 0;
            var catalogue = WorksCatalogues.of(server, scope, orderer, hoard);
            var source = catalogue.source(task.recipe());
            if (source == null || !station.canRun(source, scope) || !station.canSupply(source, scope))
                return 0;
            for (var recipe : catalogue.byId(task.recipe()))
            {
                if (batched)
                {
                    // As many of one item as the hoard holds, up to a batch and what the charge pays to lay out
                    var batch = Ingredients.batch(recipe, stock, Math.min(Math.min(WorksBalance.MAX_BATCH, task.remaining()), affordable));
                    if (batch != null)
                    {
                        picked[0] = recipe;
                        by[0] = orderer;
                        drawn[0] = stock;
                        return batch.count();
                    }
                    continue;
                }
                var taken = Ingredients.plan(recipe, stock);
                if (taken != null && Ingredients.count(taken) <= affordable)
                {
                    picked[0] = recipe;
                    by[0] = orderer;
                    drawn[0] = stock;
                    return 1;
                }
            }
            return 0;
        });
        return candidate == null ? null : new Offer(scope, by[0], drawn[0], candidate, picked[0], borrowed);
    }

    public boolean isLaying()
    {
        return step < steps;
    }

    /**
     * Places the projector's missing blocks from the ground up, a few at a pass, each taken from the hoard and paid for as an item laid out. A block the
     * hoard lacks, or one that can't stand yet, such as a torch before its wall, waits for a later pass; a spot another block holds is never touched.
     */
    private void rebuild(ServerLevel level, PocketHoard.Hoard hoard, BuildProjectorTile projector)
    {
        if (!Knowledge.hasCompleted(level.getServer(), owner, RecollectionContent.OFFICIANTS))
            return;
        var missing = new ArrayList<BuildProjectorTile.Cell>();
        projector.survey(level, missing::add, conflict ->
        {
        });
        var needed = new java.util.LinkedHashMap<ItemVariant, Long>();
        for (var cell : missing)
        {
            int items = BuildProjectorTile.itemsFor(cell.state());
            if (items > 0)
                needed.merge(ItemVariant.of(cell.state().getBlock().asItem()), (long) items, Long::sum);
        }
        holdForBuilding(level, needed);
        orderLacking(level, hoard, needed);
        int placed = 0;
        for (var cell : missing)
        {
            if (placed >= WorksBalance.REBUILD_PER_PASS || charge < WorksBalance.ITEM_COST)
                break;
            var state = cell.state();
            if (!state.canSurvive(level, cell.pos()) || !hasRoomFor(level, cell.pos(), state))
                continue;
            int items = BuildProjectorTile.itemsFor(state);
            var item = ItemVariant.of(state.getBlock().asItem());
            if (items > 0 && hoard.count(item) < items)
                continue;
            // Paid for only once it stands, since a spot past the build height takes nothing
            if (!level.setBlock(cell.pos(), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE))
                continue;
            if (items > 0)
                hoard.extract(item, items);
            settle(level, cell.pos(), state, item);
            charge -= WorksBalance.ITEM_COST;
            var sound = state.getSoundType();
            level.playSound(null, cell.pos(), sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
            if (items > 0)
                fold(level, new OfficiantStation.Fold(cell.pos(), 0.5F), item.toStack(), OfficiantFolds.LAY);
            placed++;
        }
        if (placed > 0)
            setChanged();
    }

    /**
     * A storage matrix's core stands only with its six columns' spots free, as when a player places it.
     */
    private static boolean hasRoomFor(ServerLevel level, BlockPos pos, BlockState state)
    {
        if (!(state.getBlock() instanceof RavenousStorageMatrixBlock))
            return true;
        for (var face : RavenousStorageMatrixBlock.FACES)
        {
            var beside = pos.relative(face);
            if (level.isOutsideBuildHeight(beside) || !level.getBlockState(beside).canBeReplaced())
                return false;
        }
        return true;
    }

    /**
     * What a player's placing would do beside setting the block: a matrix's core raises its columns, and a great storage's block joins its cube.
     */
    private static void settle(ServerLevel level, BlockPos pos, BlockState state, ItemVariant item)
    {
        if (state.getBlock() instanceof RavenousStorageMatrixBlock || state.getBlock() instanceof GreatRavenousStorageBlock)
            state.getBlock().setPlacedBy(level, pos, state, null, item.toStack());
    }

    /**
     * Orders crafted what the building still needs and the hoard lacks, where the hoard holds what makes it: what the missing blocks take of the hoard as
     * they are is held back from the crafts, so an order never eats a block meant for the building. Each item is ordered once, and again only once that
     * order is done and some is still lacking.
     */
    private void orderLacking(ServerLevel level, PocketHoard.Hoard hoard, java.util.Map<ItemVariant, Long> needed)
    {
        long now = level.getGameTime();
        if (now - orderedAt < WorksBalance.REBUILD_ORDER_TICKS)
            return;
        orderedAt = now;

        var queued = WorksState.get(level.getServer()).of(owner).jobs().stream().map(WorksQueue.Job::id).collect(java.util.stream.Collectors.toSet());
        boolean changed = ordered.values().removeIf(job -> !queued.contains(job));

        var held = buildingHeld(level.getServer(), owner);
        for (var entry : needed.entrySet())
        {
            var item = entry.getKey();
            long lacking = entry.getValue() - hoard.count(item);
            if (lacking <= 0 || ordered.containsKey(item))
                continue;
            int job = WorksContent.orderIfMakeable(level.getServer(), owner, item, lacking, held);
            if (job > 0)
            {
                ordered.put(item, job);
                changed = true;
            }
        }
        if (changed)
            setChanged();
    }

    /**
     * @return whether the craft with that ticket is laid out and still waited on by this Officiant
     */
    public boolean holds(@Nullable UUID ticket)
    {
        return ticket != null && claim != null && !isLaying() && ticket.equals(this.ticket);
    }

    /**
     * Takes the finished result of its craft from a station being broken, so it reaches the hoard rather than the ground and is not made again.
     *
     * @return whether the Officiant at pos took it
     */
    public static boolean handOver(@Nullable Level level, BlockPos pos, @Nullable UUID ticket, ItemStack result)
    {
        return !result.isEmpty() && handOver(level, pos, ticket, List.of(result), Integer.MAX_VALUE);
    }

    /**
     * Takes what is left of its batch from a station being broken, results and what never smelted alike, so it reaches the hoard rather than the ground.
     *
     * @param done how many of the batch's crafts were made; the rest count again
     * @return whether the Officiant at pos took it
     */
    public static boolean handOver(@Nullable Level level, BlockPos pos, @Nullable UUID ticket, List<ItemStack> items, int done)
    {
        if (!(level instanceof ServerLevel serverLevel) || !(level.getBlockEntity(pos) instanceof OfficiantTile officiant)
                || !officiant.holds(ticket) || officiant.owner == null)
            return false;
        items.stream().filter(stack -> !stack.isEmpty()).forEach(stack -> officiant.held.add(stack.copy()));
        // What never smelted of what it borrowed goes back to the hoard it came from
        officiant.giveBackCounted(serverLevel, officiant.claim.count() - (long) Math.min(done, officiant.claim.count()), officiant.claim.count());
        WorksState.get(serverLevel.getServer()).edit(officiant.servingKey()).finish(officiant.claim, done);
        officiant.logCraft(serverLevel.getServer(), Math.min(done, officiant.claim.count()));
        officiant.release();
        officiant.setChanged();
        return true;
    }

    /**
     * Counts the crafts its claim made in the ledger of the covenant it drew on or crafted into, as what they made, under who ordered them.
     */
    private void logCraft(net.minecraft.server.MinecraftServer server, long crafts)
    {
        if (logsTo == null || claim == null || crafts <= 0 || madeEach == null)
            return;
        HoardLogs.item(server, HoardKey.covenant(logsTo), orderer(), HoardLedger.Kind.CRAFTED, madeEach.item(), madeEach.count() * crafts);
    }

    /**
     * Puts what the craft borrowed back where it came from, out of what it holds, whatever that hoard's room.
     */
    private void giveBackCounted(ServerLevel level)
    {
        giveBackCounted(level, 1, 1);
    }

    /**
     * Puts back the share of what the craft borrowed that its crafts never used, when only some of a batch's crafts ran.
     *
     * @param undone how many of the batch's crafts never ran
     * @param crafts how many crafts the batch held
     */
    private void giveBackCounted(ServerLevel level, long undone, long crafts)
    {
        if (borrowedFrom == null || borrowed.isEmpty() || undone <= 0 || crafts <= 0)
            return;
        var due = new java.util.HashMap<ItemVariant, Long>();
        borrowed.forEach((variant, count) -> due.put(variant, count * Math.min(undone, crafts) / crafts));
        var to = PocketHoard.get(level.getServer()).of(borrowedFrom);
        for (var stack : held)
        {
            var variant = ItemVariant.of(stack);
            var owed = due.getOrDefault(variant, 0L);
            if (owed <= 0 || stack.isEmpty())
                continue;
            var back = (int) Math.min(owed, stack.getCount());
            to.restore(variant, back);
            stack.shrink(back);
            due.put(variant, owed - back);
            borrowed.merge(variant, (long) -back, Long::sum);
        }
        held.removeIf(ItemStack::isEmpty);
    }

    private void release()
    {
        claim = null;
        logsTo = null;
        madeEach = null;
        borrowedFrom = null;
        borrowed.clear();
        ticket = null;
        workedAt = null;
        waited = 0;
    }

    /**
     * @return what it holds for the hoard, for tests
     */
    public List<ItemStack> heldItems()
    {
        return held.stream().map(ItemStack::copy).toList();
    }

    public int layingStep()
    {
        return step;
    }

    public int layingSteps()
    {
        return steps;
    }

    /**
     * Lays the next item out through a fold; the last step starts the craft.
     */
    private void layStep(ServerLevel level, PocketHoard.Hoard hoard, OfficiantStation station, WorksCatalogue catalogue)
    {
        var source = claim == null ? null : catalogue.source(claim.recipe());
        if (source == null || !station.ready(step, steps))
        {
            abortLaying(level, hoard, station);
            return;
        }
        var fold = station.foldOf(step, steps);
        var laid = station.lay(step, orderer(), claim.recipe(), source, laying, ticket);
        held.addAll(laid.back());
        if (!laid.placed())
        {
            abortLaying(level, hoard, station);
            return;
        }
        if (laid.at() != null)
            fold(level, laid.at(), laid.back().isEmpty() ? ItemStack.EMPTY : laid.back().getFirst(), OfficiantFolds.TAKE);
        else if (station.kind().isInstant())
            fold(level, fold, laid.back().isEmpty() ? ItemStack.EMPTY : laid.back().getFirst(), OfficiantFolds.PASS, laid.grid());
        else
            fold(level, fold, ItemStack.EMPTY, OfficiantFolds.LAY);
        step++;
        if (!isLaying())
            finishLaying();
        setChanged();
        store(level, hoard);
    }

    private void finishLaying()
    {
        laying.clear();
        step = 0;
        steps = 0;
        layingAt = null;
        waited = 0;
    }

    /**
     * Stops laying a craft out: what was not laid goes back, and so does what was laid if its station is still there, having been cleared for it.
     * The craft counts again.
     */
    private void abortLaying(ServerLevel level, PocketHoard.Hoard hoard, @Nullable OfficiantStation station)
    {
        if (station != null && station.kind() == layingAt)
            held.addAll(station.clear());
        if (layingAt != null)
            Stations.unlaid(layingAt, step, laying).forEach(stack -> held.add(stack.copy()));
        if (claim != null)
            WorksState.get(level.getServer()).edit(servingKey()).giveBack(claim);
        giveBackCounted(level);
        release();
        finishLaying();
        setChanged();
        store(level, hoard);
    }

    /**
     * Lets go of a craft whose station went away or was replaced once it was laid out. A table's or stonecutter's craft was over when laid, and what still waits where
     * the station's block stands is taken back, such as a forge's result whose source pillar was taken or a furnace's batch, the crafts it made counting
     * as done. Any other is lost with its station and counts again.
     */
    private void abandonClaim(ServerLevel level, PocketHoard.Hoard hoard)
    {
        var works = WorksState.get(level.getServer()).edit(servingKey());
        var left = Stations.leftAt(level, workedAt, ticket);
        held.addAll(left.items());
        if (claim.station().isInstant())
            works.finish(claim);
        else
        {
            works.finish(claim, left.done());
            giveBackCounted(level, claim.count() - Math.min(left.done(), claim.count()), claim.count());
        }
        logCraft(level.getServer(), claim.station().isInstant() ? claim.count() : left.done());
        release();
        setChanged();
        store(level, hoard);
    }

    /**
     * Shows a fold opening over a station to everyone near, with a soft sound.
     */
    private void fold(ServerLevel level, OfficiantStation.Fold fold, ItemStack item, int kind)
    {
        fold(level, fold, item, kind, List.of());
    }

    /**
     * @param grid what a table's nine slots held, for the fold to lay out before its result shows
     */
    private void fold(ServerLevel level, OfficiantStation.Fold fold, ItemStack item, int kind, List<ItemStack> grid)
    {
        var payload = new OfficiantFolds.Payload(fold.pos(), fold.rest(), fold.plane(), item.copy(), kind, grid.stream().map(ItemStack::copy).toList());
        for (var player : net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(level, fold.pos()))
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
        var sound = kind == OfficiantFolds.TAKE ? SoundEvents.BUNDLE_INSERT : SoundEvents.BUNDLE_REMOVE_ONE;
        level.playSound(null, fold.pos(), sound, SoundSource.BLOCKS, 0.4F, 0.85F + level.getRandom().nextFloat() * 0.2F);
    }

    /**
     * Puts what is held into the hoard, paying each item from its charge; what it can't pay for yet waits for more.
     *
     * @return whether everything went in
     */
    private boolean store(ServerLevel level, PocketHoard.Hoard hoard)
    {
        var iterator = held.iterator();
        while (iterator.hasNext())
        {
            var stack = iterator.next();
            var paid = (int) Math.min(stack.getCount(), charge / WorksBalance.ITEM_COST);
            var put = paid <= 0 ? 0 : (int) hoard.insert(ItemVariant.of(stack), paid);
            charge -= put * WorksBalance.ITEM_COST;
            stack.shrink(put);
            if (!stack.isEmpty())
                break;
            iterator.remove();
        }
        setChanged();
        return held.isEmpty();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        LOADED.remove(this);
        if (level instanceof ServerLevel serverLevel && owner != null)
        {
            // Broken, it rebuilds nothing more, so its building holds nothing back
            holdForBuilding(serverLevel, java.util.Map.of());
            var hoard = HoardReach.forbidden(serverLevel) ? null : PocketHoard.get(serverLevel.getServer()).of(servingKey());
            // What was still to be laid out goes back too, and its craft counts again
            if (isLaying() && layingAt != null)
            {
                Stations.unlaid(layingAt, step, laying).forEach(stack -> held.add(stack.copy()));
                if (claim != null)
                    WorksState.get(serverLevel.getServer()).edit(servingKey()).giveBack(claim);
                if (hoard != null)
                    giveBackCounted(serverLevel);
                release();
                finishLaying();
            }
            for (var stack : held)
            {
                if (hoard != null)
                    stack.shrink((int) hoard.insert(ItemVariant.of(stack), stack.getCount()));
                if (!stack.isEmpty())
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
            }
            held.clear();
            // What the station still works on is no longer watched, so its order does not wait on it. A furnace's batch is taken back, what it made
            // counting as done and the rest again, so the furnace is free for the next Officiant
            if (claim != null)
            {
                var left = Stations.leftAt(level, workedAt, ticket);
                held.addAll(left.items());
                // What never smelted of what it borrowed goes back to the hoard it came from
                if (hoard != null && !left.items().isEmpty())
                    giveBackCounted(serverLevel, claim.count() - Math.min(left.done(), claim.count()), claim.count());
                for (var stack : held)
                {
                    if (hoard != null)
                        stack.shrink((int) hoard.insert(ItemVariant.of(stack), stack.getCount()));
                    if (!stack.isEmpty())
                        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, stack);
                }
                held.clear();
                if (left.items().isEmpty())
                    WorksState.get(serverLevel.getServer()).edit(servingKey()).finish(claim);
                else
                    WorksState.get(serverLevel.getServer()).edit(servingKey()).finish(claim, left.done());
                logCraft(serverLevel.getServer(), claim.station().isInstant() ? claim.count() : left.items().isEmpty() ? 0 : left.done());
            }
            release();
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        owner = tag.read("owner", UUIDUtil.CODEC).orElse(null);
        widenedTo = tag.read("widened_to", UUIDUtil.CODEC).orElse(null);
        claim = tag.read("claim", WorksQueue.Claim.CODEC).orElse(null);
        serving = tag.read("serving", HoardKey.CODEC).orElse(null);
        servingFor = serving == null ? null : tag.read("serving_for", UUIDUtil.CODEC).orElse(null);
        logsTo = claim == null ? null : tag.read("logs_to", UUIDUtil.CODEC).orElse(null);
        madeEach = claim == null ? null : tag.read("made_each", Counted.CODEC).orElse(null);
        borrowedFrom = claim == null ? null : tag.read("borrowed_from", HoardKey.CODEC).orElse(null);
        borrowed.clear();
        if (borrowedFrom != null)
            tag.read("borrowed", Counted.CODEC.listOf()).orElse(List.of()).forEach(entry -> borrowed.merge(entry.item(), entry.count(), Long::sum));
        ticket = claim == null ? null : tag.read("ticket", UUIDUtil.CODEC).orElse(null);
        workedAt = claim == null ? null : tag.read("worked_at", BlockPos.CODEC).orElse(null);
        held.clear();
        held.addAll(tag.read("held", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of()).stream().filter(stack -> !stack.isEmpty()).toList());
        waited = tag.getIntOr("waited", 0);
        charge = Math.clamp(tag.getLongOr("charge", 0L), 0, WorksBalance.MAX_CHARGE);
        laying.clear();
        laying.addAll(tag.read("laying", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of()));
        step = tag.getIntOr("step", 0);
        steps = tag.getIntOr("steps", 0);
        ordered.clear();
        tag.read("rebuild_orders", RebuildOrder.CODEC.listOf()).orElse(List.of()).forEach(order -> ordered.put(order.item(), order.job()));
        layingAt = tag.getString("laying_at").map(StationKind::valueOf).orElse(null);
        if (layingAt == null || laying.isEmpty())
            finishLaying();
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        if (owner != null)
            tag.store("owner", UUIDUtil.CODEC, owner);
        if (widenedTo != null)
            tag.store("widened_to", UUIDUtil.CODEC, widenedTo);
        if (claim != null)
            tag.store("claim", WorksQueue.Claim.CODEC, claim);
        if (serving != null)
            tag.store("serving", HoardKey.CODEC, serving);
        if (serving != null && servingFor != null)
            tag.store("serving_for", UUIDUtil.CODEC, servingFor);
        if (claim != null && ticket != null)
            tag.store("ticket", UUIDUtil.CODEC, ticket);
        if (claim != null && logsTo != null)
            tag.store("logs_to", UUIDUtil.CODEC, logsTo);
        if (claim != null && madeEach != null)
            tag.store("made_each", Counted.CODEC, madeEach);
        if (claim != null && borrowedFrom != null && !borrowed.isEmpty())
        {
            tag.store("borrowed_from", HoardKey.CODEC, borrowedFrom);
            tag.store("borrowed", Counted.CODEC.listOf(), borrowed.entrySet().stream().map(entry -> new Counted(entry.getKey(), entry.getValue())).toList());
        }
        if (claim != null && workedAt != null)
            tag.store("worked_at", BlockPos.CODEC, workedAt);
        if (!held.isEmpty())
            tag.store("held", ItemStack.OPTIONAL_CODEC.listOf(), List.copyOf(held));
        tag.putInt("waited", waited);
        tag.putLong("charge", charge);
        if (!ordered.isEmpty())
            tag.store("rebuild_orders", RebuildOrder.CODEC.listOf(), ordered.entrySet().stream().map(entry -> new RebuildOrder(entry.getKey(), entry.getValue())).toList());
        if (isLaying() && layingAt != null)
        {
            tag.store("laying", ItemStack.OPTIONAL_CODEC.listOf(), List.copyOf(laying));
            tag.putInt("step", step);
            tag.putInt("steps", steps);
            tag.putString("laying_at", layingAt.name());
        }
        super.saveAdditional(tag);
    }
}
