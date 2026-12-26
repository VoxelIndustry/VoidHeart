package net.voxelindustry.voidheart.common.content.abysswell;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.abysswell.WellSearch.Phase;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchors;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.machine.DrawCredit;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The heart of an Abyss Well. Every few ticks it looks for the well round it, setting its blocks to their pieces when all stand and loose again when one
 * goes. Set searching, it feeds its {@link WellSearch} void energy from the grid and the essences its throat takes in, finds a way into the palatine
 * halls while its mirror falls in, somewhere new each time, and holds its portal there until it is starved or shut. Clients run the search on by
 * themselves between syncs, so its mirror moves smoothly, see {@link WellMaze}.
 */
public class WellHeartTile extends TileBase
{
    /** Why the well stands unformed, if it does. */
    public enum Problem
    {
        NONE,
        INCOMPLETE,
        /** Built in a depth already, where there is no abyss to look down into. */
        IN_DEPTHS;

        public String key()
        {
            return MODID + ".abyss_well.problem." + name().toLowerCase(Locale.ROOT);
        }

        public static Problem byOrdinal(int ordinal)
        {
            var values = values();
            return ordinal >= 0 && ordinal < values.length ? values[ordinal] : INCOMPLETE;
        }
    }

    /** What a well lacks, the first that stops it. */
    public enum Lack
    {
        NOTHING,
        ENERGY,
        VOID,
        CONTRAVOID;

        public static Lack byOrdinal(int ordinal)
        {
            var values = values();
            return ordinal >= 0 && ordinal < values.length ? values[ordinal] : NOTHING;
        }
    }

    /** How often clients are told how far a search has got, in ticks, and how far off their own count they may be before it is set right. */
    private static final int SYNC_TICKS  = 40;
    private static final int SYNC_SLACK  = 6;
    /** How often the far side is kept loaded while someone stands near the portal, and how near. */
    private static final int WARM_TICKS  = 200;
    private static final int WARM_REACH  = 16;
    private static final int WARM_CHUNKS = 3;
    /** How far before the mirror whoever comes back out stands, from the heart's middle. */
    private static final double OUTSIDE  = 2.4;

    private static final int    HUM_TICKS = 80;

    private final DrawCredit credit = new DrawCredit();
    private WellSearch search = new WellSearch();
    private @Nullable UUID owner;
    private boolean formed;
    private Problem problem = Problem.INCOMPLETE;
    private long    previewUntil;
    /** What this search's maze is drawn from. */
    private long    seed;
    private int     voidKept;
    private int     contravoidKept;
    private Lack    lack = Lack.NOTHING;
    /** Where the portal opens onto, once found and until it is shut. */
    private VoidPalatine.@Nullable Arrival arrival;

    // Server only
    private boolean checkRequested = true;
    private @Nullable CompletableFuture<VoidPalatine.@Nullable Arrival> finding;
    /** For review: it costs nothing until it is next loaded. */
    private boolean free;

    private @Nullable WellMaze maze;
    private long               mazeOf;

    public WellHeartTile(BlockPos pos, BlockState state)
    {
        super(WellContent.WELL_HEART_TILE, pos, state);
    }

    /** The heart of the formed well a block of a kind stands in, or null. */
    public static @Nullable WellHeartTile heartOf(Level level, BlockPos part, WellLayout.Kind kind)
    {
        for (var pos : WellLayout.heartsAround(part, kind))
        {
            if (level.getBlockEntity(pos) instanceof WellHeartTile heart && heart.formed && heart.holds(part, kind))
                return heart;
        }
        return null;
    }

    private boolean holds(BlockPos pos, WellLayout.Kind kind)
    {
        for (var part : WellLayout.parts())
        {
            if (part.kind() == kind && worldPosition.offset(part.offset(facing())).equals(pos))
                return true;
        }
        return false;
    }

    /** The way its mirror looks. */
    public Direction facing()
    {
        return getBlockState().getValue(WellHeartBlock.FACING);
    }

    public boolean isFormed()
    {
        return formed;
    }

    public Problem problem()
    {
        return problem;
    }

    public WellSearch search()
    {
        return search;
    }

    public long seed()
    {
        return seed;
    }

    public Lack lack()
    {
        return lack;
    }

    public VoidPalatine.@Nullable Arrival arrival()
    {
        return arrival;
    }

    public boolean isPreviewActive()
    {
        return !formed && level != null && level.getGameTime() < previewUntil;
    }

    /** The maze this search draws, worked out once. */
    public WellMaze maze()
    {
        if (maze == null || mazeOf != seed)
        {
            maze = WellMaze.of(seed);
            mazeOf = seed;
        }
        return maze;
    }

    public void setOwner(UUID owner)
    {
        this.owner = owner;
        setChanged();
    }

    private boolean answersTo(ServerPlayer player)
    {
        return owner == null || Covenants.allied(player.level().getServer(), owner, player.getUUID());
    }

    public void requestCheck()
    {
        checkRequested = true;
    }

    // Use

    /**
     * Sets a still well searching. Sneaking gives up a search or shuts a portal; else it says how it fares. An unfinished well shows what is missing.
     */
    public InteractionResult use(Player player)
    {
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel))
            return InteractionResult.SUCCESS;
        checkStructure();
        if (!formed)
        {
            previewUntil = level.getGameTime() + WellBalance.PREVIEW_TICKS;
            sync();
            say(serverPlayer, problem.key());
            return InteractionResult.SUCCESS;
        }
        if (!answersTo(serverPlayer))
        {
            say(serverPlayer, MODID + ".abyss_well.not_yours");
            return InteractionResult.SUCCESS;
        }
        if (search.phase() == Phase.STILL)
        {
            startSearch(serverLevel);
            say(serverPlayer, MODID + ".abyss_well.searching");
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && (search.phase() == Phase.SEARCHING || search.phase() == Phase.OPEN))
        {
            boolean portal = search.phase() == Phase.OPEN;
            stopSearch();
            say(serverPlayer, MODID + (portal ? ".abyss_well.shut" : ".abyss_well.given_up"));
            return InteractionResult.SUCCESS;
        }
        say(serverPlayer, statusKey(search.phase(), lack));
        return InteractionResult.SUCCESS;
    }

    private static void say(ServerPlayer player, String key)
    {
        player.sendOverlayMessage(Component.translatable(key));
    }

    /** How a formed well fares, in words. */
    public static String statusKey(Phase phase, Lack lack)
    {
        var status = switch (phase)
        {
            case STILL -> "still";
            case SEARCHING, OPEN -> lack == Lack.NOTHING ? phase == Phase.OPEN ? "open" : "searching" : "lacks_" + lack.name().toLowerCase(Locale.ROOT);
            case FOUND, COLLAPSING, DARK -> "found";
            case CLOSING -> "shut";
        };
        return MODID + ".abyss_well." + status;
    }

    /** Sets the well searching for somewhere new. */
    public boolean startSearch(ServerLevel level)
    {
        if (!formed || !search.start())
            return false;
        seed = level.getRandom().nextLong();
        arrival = null;
        finding = null;
        lack = Lack.NOTHING;
        play(VoidHeartSounds.ABYSS_WELL_STIR, 1);
        changed();
        return true;
    }

    /** Gives up the search, or shuts the portal. */
    public boolean stopSearch()
    {
        boolean portal = search.phase() == Phase.OPEN;
        if (!search.stop())
            return false;
        play(portal ? VoidHeartSounds.ABYSS_WELL_SHUT : VoidHeartSounds.ABYSS_WELL_FAIL, 1);
        setParts(true);
        changed();
        return true;
    }

    /** Moves the search on to a share of itself, for review. */
    public void skipTo(ServerLevel level, float share)
    {
        startSearch(level);
        search.skipTo(share);
        changed();
    }

    private void changed()
    {
        setChanged();
        sync();
    }

    private void play(SoundEvent sound, float volume)
    {
        if (level != null)
            level.playSound(null, worldPosition.relative(facing()), sound, SoundSource.BLOCKS, volume, 1);
    }

    // Ticking

    public void tickServer()
    {
        if (!(level instanceof ServerLevel serverLevel))
            return;
        if (checkRequested || serverLevel.getGameTime() % WellBalance.STRUCTURE_INTERVAL == 0)
            checkStructure();
        if (!formed || search.phase() == Phase.STILL)
            return;

        var was = search.phase();
        boolean wasPassable = search.passable();
        int lit = was == Phase.SEARCHING ? maze().lit(search.share()) : 0;
        var lacked = lack;
        lack = feed(serverLevel);
        if (was == Phase.DARK || was == Phase.COLLAPSING || was == Phase.FOUND)
            find(serverLevel);

        boolean turned = search.tick(lack == Lack.NOTHING, arrival != null);
        setChanged();
        if (was == Phase.SEARCHING && !turned)
        {
            int now = maze().lit(search.share());
            if (now > lit)
                play(VoidHeartSounds.ABYSS_WELL_ASTRA, 1);
            else if (now < lit)
                play(VoidHeartSounds.ABYSS_WELL_FAIL, 0.6F);
        }
        if (turned)
            turned(was);
        if ((search.seeks() || search.holds()) && lack == Lack.NOTHING && search.age() % HUM_TICKS == HUM_TICKS / 2)
            play(VoidHeartSounds.ABYSS_WELL_HUM, 1);
        if (search.passable() != wasPassable)
            setParts(true);
        if (turned || lacked != lack || serverLevel.getGameTime() % SYNC_TICKS == 0)
            sync();
        if (search.passable())
            carry(serverLevel);
    }

    private void turned(Phase was)
    {
        switch (search.phase())
        {
            case FOUND -> play(VoidHeartSounds.ABYSS_WELL_FOUND, 1);
            case COLLAPSING -> play(VoidHeartSounds.ABYSS_WELL_CRACK, 1);
            case OPEN ->
            {
                play(VoidHeartSounds.ABYSS_WELL_OPEN, 1);
                if (level instanceof ServerLevel server)
                {
                    Milestone.ABYSS_WELL.reach(server.getServer(), owner);
                    Milestone.ABYSS_WELL.reachNear(server, Vec3.atCenterOf(worldPosition), 16);
                }
            }
            case CLOSING -> play(VoidHeartSounds.ABYSS_WELL_SHUT, 1);
            case STILL ->
            {
                if (was == Phase.SEARCHING)
                    play(VoidHeartSounds.ABYSS_WELL_FAIL, 1);
                arrival = null;
            }
            default ->
            {
            }
        }
    }

    /** Takes what a tick of searching or standing open costs. @return what it lacks for it */
    private Lack feed(ServerLevel level)
    {
        if (free)
            return Lack.NOTHING;
        if (search.seeks())
        {
            if (voidKept < WellBalance.SEARCH_VOID)
                return Lack.VOID;
            if (contravoidKept < WellBalance.SEARCH_CONTRAVOID)
                return Lack.CONTRAVOID;
            if (!credit.pay(WellBalance.SEARCH_ENERGY, amount -> VoidEnergy.draw(level, worldPosition, amount)))
                return Lack.ENERGY;
            voidKept -= WellBalance.SEARCH_VOID;
            contravoidKept -= WellBalance.SEARCH_CONTRAVOID;
            return Lack.NOTHING;
        }
        if (search.holds() && !credit.pay(WellBalance.HOLD_ENERGY, amount -> VoidEnergy.draw(level, worldPosition, amount)))
            return Lack.ENERGY;
        return Lack.NOTHING;
    }

    /** Looks for somewhere to open onto off the server's thread, since the halls round it have to be planned, again until there is one. */
    private void find(ServerLevel level)
    {
        if (arrival != null)
            return;
        if (finding == null)
        {
            var server = level.getServer();
            long roll = level.getRandom().nextLong();
            finding = CompletableFuture.supplyAsync(() -> VoidPalatine.find(server, roll), Util.backgroundExecutor());
            return;
        }
        if (!finding.isDone())
            return;
        arrival = finding.exceptionally(failure ->
        {
            VoidHeart.LOGGER.log(java.util.logging.Level.WARNING, "An abyss well at " + worldPosition.toShortString() + " found no way", failure);
            return null;
        }).join();
        finding = null;
    }

    /** Takes whoever walks into the portal through, and has the far side ready for whoever stands near. */
    private void carry(ServerLevel level)
    {
        if (arrival == null)
            return;
        if (level.getGameTime() % WARM_TICKS == 0 && level.hasNearbyAlivePlayer(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), WARM_REACH))
        {
            var far = VoidPalatine.level(level.getServer());
            if (far != null)
                far.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(arrival.stand()), WARM_CHUNKS);
        }
        for (var player : level.getEntitiesOfClass(ServerPlayer.class, mouth(), EntitySelector.NO_SPECTATORS))
        {
            player.stopRiding();
            if (WellWays.enter(player, this))
            {
                play(VoidHeartSounds.ABYSS_WELL_PASS, 1);
                // Its owner may have been away as it opened
                Milestone.ABYSS_WELL.reach(player);
            }
        }
    }

    /** The mirror's own room, which one walks into. */
    public AABB mouth()
    {
        double reach = (WellGeometry.SIDE / 2.0 - WellGeometry.RIM) / 16;
        double front = (WellGeometry.SIDE / 2.0 - WellGeometry.MIRROR) / 16;
        var middle = Vec3.atCenterOf(worldPosition);
        var facing = facing();
        boolean alongX = facing.getAxis() == Direction.Axis.X;
        double x = middle.x + facing.getStepX() * front, z = middle.z + facing.getStepZ() * front;
        return new AABB(x - (alongX ? 0 : reach), middle.y - reach, z - (alongX ? reach : 0), x + (alongX ? 0 : reach), middle.y + reach, z + (alongX ? reach : 0))
                .expandTowards(-facing.getStepX() * 0.4, 0, -facing.getStepZ() * 0.4);
    }

    /** Where whoever comes back out of it stands, before its mirror and looking away from it. */
    public Vec3 outside()
    {
        var facing = facing();
        return Vec3.atCenterOf(worldPosition).add(facing.getStepX() * OUTSIDE, -1.5, facing.getStepZ() * OUTSIDE);
    }

    public void tickClient()
    {
        // The server says when a search is over, so the client's own count waits just short of it
        if (search.phase() == Phase.SEARCHING && search.done() >= WellBalance.SEARCH_TICKS - 1)
            return;
        search.tick(lack == Lack.NOTHING, false);
    }

    // Structure

    private void checkStructure()
    {
        checkRequested = false;
        var found = findProblem();
        if (found != problem)
        {
            problem = found;
            setChanged();
        }
        boolean complete = found == Problem.NONE;
        if (complete == formed)
        {
            if (formed)
                setParts(true);
            return;
        }
        formed = complete;
        previewUntil = 0;
        if (!formed)
        {
            search.clear();
            arrival = null;
        }
        setParts(formed);
        play(formed ? VoidHeartSounds.ABYSS_WELL_FORM : VoidHeartSounds.ABYSS_WELL_FAIL, 1);
        changed();
    }

    private Problem findProblem()
    {
        var dimension = level.dimension();
        if (TravelAnchors.inDepths(dimension))
            return Problem.IN_DEPTHS;
        for (var part : WellLayout.parts())
        {
            var pos = worldPosition.offset(part.offset(facing()));
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof WellPartBlock block) || block.kind() != part.kind() || block.isHeldByAnother(level, pos, state, worldPosition))
                return Problem.INCOMPLETE;
        }
        return Problem.NONE;
    }

    /** Shows each block as its piece while formed, or sets them loose again. Only blocks whose state changes are touched. */
    private void setParts(boolean formed)
    {
        for (var part : WellLayout.parts())
        {
            var pos = worldPosition.offset(part.offset(facing()));
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof WellPartBlock block) || block.kind() != part.kind())
                continue;
            var shown = formed ? block.formed(part.spot(), facing(), search.passable()) : block.loose();
            if (state != shown)
                level.setBlock(pos, shown, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level instanceof ServerLevel && formed)
        {
            formed = false;
            setParts(false);
        }
        super.preRemoveSideEffects(pos, state);
    }

    // What the throat takes in

    int spaceFor(EssenceType type)
    {
        if (!formed)
            return 0;
        return type == EssenceRegistry.VOID ? WellBalance.VOID_KEPT - voidKept : type == EssenceRegistry.CONTRAVOID ? WellBalance.CONTRAVOID_KEPT - contravoidKept : 0;
    }

    int receive(EssenceType type, int amount)
    {
        int taken = Math.min(amount, spaceFor(type));
        if (taken <= 0)
            return 0;
        if (type == EssenceRegistry.VOID)
            voidKept += taken;
        else
            contravoidKept += taken;
        setChanged();
        return taken;
    }

    int amountOf(EssenceType type)
    {
        return type == EssenceRegistry.VOID ? voidKept : type == EssenceRegistry.CONTRAVOID ? contravoidKept : 0;
    }

    /** Has it run on nothing until it is next loaded, for review. */
    public void setFree(boolean free)
    {
        this.free = free;
    }

    /** Fills it with essence, for review. */
    public void fill()
    {
        voidKept = WellBalance.VOID_KEPT;
        contravoidKept = WellBalance.CONTRAVOID_KEPT;
        setChanged();
    }

    // Saving

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        owner = tag.read("owner", UUIDUtil.CODEC).orElse(null);
        formed = tag.getBooleanOr("formed", false);
        problem = Problem.byOrdinal(tag.getIntOr("problem", Problem.INCOMPLETE.ordinal()));
        previewUntil = tag.getLongOr("preview_until", 0);
        seed = tag.getLongOr("seed", 0);
        voidKept = Math.clamp(tag.getIntOr("void", 0), 0, WellBalance.VOID_KEPT);
        contravoidKept = Math.clamp(tag.getIntOr("contravoid", 0), 0, WellBalance.CONTRAVOID_KEPT);
        lack = Lack.byOrdinal(tag.getIntOr("lack", 0));
        arrival = tag.read("arrival", VoidPalatine.Arrival.CODEC).orElse(null);
        var told = new WellSearch(tag.read("phase", Phase.CODEC).orElse(Phase.STILL), tag.getIntOr("age", 0), tag.getIntOr("done", 0), tag.getIntOr("unfed", 0));
        // A client keeps its own count while it is near enough, so its mirror doesn't stutter at each sync
        boolean near = level != null && level.isClientSide() && told.phase() == search.phase() && Math.abs(told.age() - search.age()) <= SYNC_SLACK
                       && Math.abs(told.done() - search.done()) <= SYNC_SLACK;
        if (!near)
            search = told;
        // An open portal with nowhere to lead, from a save cut short, starts over
        if ((level == null || !level.isClientSide()) && search.phase() == Phase.OPEN && arrival == null)
            search.clear();
        checkRequested = true;
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        tag.storeNullable("owner", UUIDUtil.CODEC, owner);
        tag.putBoolean("formed", formed);
        tag.putInt("problem", problem.ordinal());
        tag.putLong("preview_until", previewUntil);
        tag.putLong("seed", seed);
        tag.putInt("void", voidKept);
        tag.putInt("contravoid", contravoidKept);
        tag.putInt("lack", lack.ordinal());
        tag.storeNullable("arrival", VoidPalatine.Arrival.CODEC, arrival);
        tag.store("phase", Phase.CODEC, search.phase());
        tag.putInt("age", search.age());
        tag.putInt("done", search.done());
        tag.putInt("unfed", search.unfed());
    }
}
