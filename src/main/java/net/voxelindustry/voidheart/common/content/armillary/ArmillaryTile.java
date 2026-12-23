package net.voxelindustry.voidheart.common.content.armillary;

import net.voxelindustry.voidheart.common.content.essence.VoidHarvest;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import lombok.Getter;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.works.Drawing;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.content.carving.CarvingKind;
import net.voxelindustry.voidheart.common.content.carving.CarvingReading;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.machine.DrawCredit;
import net.voxelindustry.voidheart.common.energy.machine.MachineEnergy;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.common.energy.machine.PowerMeter;
import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTeleportLock;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.energy.machine.MachineEnergyBalance.*;

/**
 * The instrument itself: it checks its own structure, keeps the chart turning, and follows the connection it opened, which outlives it if it must.
 */
public class ArmillaryTile extends TileBase
{
    private static final int STRUCTURE_INTERVAL = 10;
    private static final int DIAL_INTERVAL = 100;
    private static final int VIEW_INTERVAL      = 20;
    private static final int PREVIEW_TICKS      = 20 * 30;
    private static final int TICKS_PER_MINUTE   = 20 * 60;
    private static final int RESHAPE_PARTICLES  = 40;

    public static final int RINGS = ArmillaryMotion.RINGS;

    /** How fast the rings still turn with nothing to draw on. */
    private static final float   UNPOWERED_SPIN    = 0.1F;
    /** How fast the rings turn on part of what they draw. */
    private static final float   WEAK_SPIN         = 0.5F;
    /** How much of its light the inner ring keeps on part of what it draws. */
    private static final float   WEAK_WARMTH       = 0.5F;
    /** How long the siphon counts as flowing after it last delivered. */
    private static final int     SIPHON_FLOW_TICKS = 20;
    private static final float   PORTOLAN_VOLUME     = 0.8F;
    private static final float   PORTOLAN_SET_PITCH  = 0.6F;
    private static final float   PORTOLAN_TAKE_PITCH = 0.9F;

    /** What a player must have studied to see the Shores under the strata, and read its mosaic. */
    public static final Identifier SHORES_RESEARCH = Identifier.fromNamespaceAndPath(MODID, "the_shores");
    /** What a player must have studied to make out the strata, and reach for it. */
    public static final Identifier DAEDALUS_RESEARCH = Identifier.fromNamespaceAndPath(MODID, "daedalus");
    /** The clue the Daedalus research waits on: an armillary of the player's covenant feeling down to its deepest bubbles. */
    public static final Identifier DAEDALUS_SIGN     = Identifier.fromNamespaceAndPath(MODID, "daedalus_strata");

    private ArmillaryChart chart = new ArmillaryChart();

    // The rings' hum: its share of full volume while only scanning, and its pitch at the start and end of a search
    public static final  float SCANNING_HUM   = 0.5F;
    private static final float HUM_LOW_PITCH  = 0.9F;
    private static final float HUM_HIGH_PITCH = 1.2F;

    @Getter
    private boolean                  formed;
    private @Nullable DungeonAddress connection;
    /** The way held open under every bubble, into the Daedalus or onto the Shores, if that is what the rings hold rather than a dungeon. */
    private           int            deep      = ArmillaryRiftTile.NONE;
    /** Which place {@link #deep} leads to. */
    private           DeepWays.Place deepPlace = DeepWays.Place.DAEDALUS;
    /** The Portolan set in the core, without which the rings can't reach for the Shores. */
    @Getter
    private           ItemStack      portolan  = ItemStack.EMPTY;
    /** Whether this chart's legacy reach went to its owner, see {@link #carryLegacyReach}. */
    private           boolean        depthsCarried;
    /** Who has already watched the strata come into focus on this chart since studying it. */
    private final     Set<UUID>      sawStrata = new HashSet<>();
    @Getter
    private ConnectionTimeline.Stage stage = ConnectionTimeline.Stage.STABLE;
    private long                     previewUntil;
    /** How much of the connection is left, from 1 down to 0. */
    private float                    connectionLeft;

    private final DrawCredit   searchCredit = new DrawCredit();
    private final PowerMeter   meter        = new PowerMeter();
    /** How well what the rings draw is met, synced so they slow down without it. */
    @Getter
    private       MachinePower power        = MachinePower.IDLE;
    /** Void energy gathered toward an opening. Kept when a path is abandoned, for the next one. */
    @Getter
    private       long         charge;
    /** How far the hold of the Daedalus has fallen behind its draw. It is severed once that reaches HOLD_STARVED_TICKS of draw. */
    @Getter
    private       long         holdDebt;
    /** What the deep siphon put aside here for the hold. */
    private       long         siphonStore;
    private       long         siphonUntil;
    /** Whether the deep siphon delivered here in the last second, synced for its look at the armillary. */
    @Getter
    private       boolean      siphonFlowing;
    // Whether this armillary's chunk hold is placed, unknown until its first tick after loading
    private @Nullable Boolean      chunksHeld;

    private final float[] ringAngles        = new float[RINGS];
    private final float[] previousRingAngles = new float[RINGS];
    private       float   spin               = 1;
    /** Client only: how lit the inner ring is, from cold lead at 0 to its full glow at 1. */
    private       float   warmth             = 1;
    private       float   previousWarmth     = 1;
    private       boolean warmthKnown;
    private       float   formation;
    private       float   previousFormation;
    /** Client only, when the portal started to tear open. */
    @Getter
    private       long    portalOpenedAt     = Long.MIN_VALUE / 2;
    /** Client only. */
    @Getter
    private final ArmillaryDisplay display   = new ArmillaryDisplay();

    /**
     * The client's sounds, installed by the client registrar so the server never loads them.
     */
    public static java.util.function.Consumer<ArmillaryTile> clientSounds = tile ->
    {
    };

    public ArmillaryTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.ARMILLARY, pos, state);
    }

    public static ArmillaryChart.Rules rules()
    {
        var config = VoidHeartConfig.get();
        return new ArmillaryChart.Rules(TICKS_PER_MINUTE, config.armillaryScanMinutes * TICKS_PER_MINUTE, config.armillaryMaxBubbles, config.armillaryBubbleFadeMinutes * TICKS_PER_MINUTE,
                config.armillarySearchMinMinutes * TICKS_PER_MINUTE, Math.max(config.armillarySearchMinMinutes, config.armillarySearchMaxMinutes) * TICKS_PER_MINUTE,
                config.armillaryDaedalusSearchMinutes * TICKS_PER_MINUTE, config.armillaryShoresSearchMinutes * TICKS_PER_MINUTE);
    }

    public static int daedalusCost()
    {
        return VoidHeartConfig.get().armillaryDaedalusPearls;
    }

    public static int shoresCost()
    {
        return VoidHeartConfig.get().armillaryShoresPearls;
    }

    /** Bubbles opened at the deepest depth a chart reaches that let it feel the next one. */
    public static int openingsPerDepth()
    {
        return VoidHeartConfig.get().armillaryOpeningsPerDepth;
    }

    /**
     * How many depths down the chart can feel, which its owner earns by opening bubbles. An armillary nobody owns yet only feels the shallows.
     */
    public int reach(MinecraftServer server)
    {
        return owner == null ? 1 : ArmillaryDepths.get(server).reachOf(owner, openingsPerDepth());
    }

    /**
     * A chart that went deep from its finds alone, before depth was earned by openings, hands that reach to its owner once.
     */
    private void carryLegacyReach(MinecraftServer server)
    {
        if (depthsCarried || owner == null)
            return;
        depthsCarried = true;
        if (chart.legacyReach() > 1)
            ArmillaryDepths.get(server).grantReach(owner, chart.legacyReach(), openingsPerDepth());
        setChanged();
    }

    /** Whether the player has studied the Daedalus, which teaches them to read its carving. */
    public static boolean studiedDaedalus(ServerPlayer player)
    {
        return KnowledgeState.get(player.level().getServer()).of(player.getUUID()).getCompleted().contains(DAEDALUS_RESEARCH);
    }

    /** Whether the player can make out the strata and reach for it: studied, and a carving of it read whole. */
    public static boolean knowsDaedalus(ServerPlayer player)
    {
        return studiedDaedalus(player) && CarvingReading.hasRead(player, CarvingKind.DAEDALUS);
    }

    /** Whether the player has studied the Shores, which shows them light under the strata and teaches them to read its mosaic. */
    public static boolean studiedShores(ServerPlayer player)
    {
        return KnowledgeState.get(player.level().getServer()).of(player.getUUID()).getCompleted().contains(SHORES_RESEARCH);
    }

    /** Whether the player can see the Shores under the strata and reach for it: studied, and its mosaic read whole. */
    public static boolean knowsShores(ServerPlayer player)
    {
        return studiedShores(player) && CarvingReading.hasRead(player, CarvingKind.SHORES);
    }

    public static void tick(Level world, BlockPos pos, BlockState state, ArmillaryTile armillary)
    {
        if (world instanceof ServerLevel level)
            armillary.tickServer(level);
        else
            armillary.tickClient();
    }

    private void tickServer(ServerLevel level)
    {
        long time = level.getGameTime();
        boolean changed = false;

        if ((time + worldPosition.hashCode()) % STRUCTURE_INTERVAL == 0)
        {
            answerReset(level);
            checkStructure(level);
            changed = followConnection(level);
        }

        carryLegacyReach(level.getServer());
        if (holdsConnection() && VoidHarvest.pours(time, worldPosition))
            VoidHarvest.emit(level, worldPosition, voidPoured());
        if (drawPower(level) && formed)
        {
            var event = chart.tick(rules(), level.getRandom(), reach(level.getServer()));
            switch (event)
            {
                case FOUND ->
                {
                    play(VoidHeartSounds.ARMILLARY_FOUND);
                    feelStrata(level.getServer());
                }
                case REACHED -> play(VoidHeartSounds.ARMILLARY_REACHED);
                default ->
                {
                }
            }
            if (event != ArmillaryChart.Event.NONE)
            {
                changed = true;
                sync();
            }
            else if (time % DIAL_INTERVAL == 0 && dialIsMoving())
                sync();
        }

        if (changed || time % VIEW_INTERVAL == 0)
        {
            setChanged();
            sendViews(level);
        }
        holdChunks(level);
    }

    /**
     * Starts the chart over when its owner was reset for review: back to the shallows with no bubbles, so its finds draw new themes, sizes and seeds.
     * A connection it held is severed and left to fail on its own, as it would at the chart, for the sake of anyone still inside.
     */
    private void answerReset(ServerLevel level)
    {
        if (owner == null)
            return;
        int wanted = ArmillaryResets.get(level.getServer()).of(owner);
        if (wanted == resets)
            return;
        resets = wanted;

        var server = level.getServer();
        if (deep != ArmillaryRiftTile.NONE)
            deepPlace.ways(server).sever(deep, ArmillaryConnections.now(server));
        else if (connection != null)
            ArmillaryConnections.get(server).sever(connection, ArmillaryConnections.now(server));
        connection = null;
        deep = ArmillaryRiftTile.NONE;
        holdDebt = 0;
        siphonStore = 0;
        connectionLeft = 0;
        stage = ConnectionTimeline.Stage.STABLE;
        chart = new ArmillaryChart();
        sawStrata.clear();
        placeHub(level);
        setChanged();
        sync();
        sendViews(level);
    }

    /**
     * Keeps the base around it ticking while it holds the Daedalus or the Shores, and lets it go once the way closes. The first tick after loading also lets go of a
     * ticket left from a way that closed while the world was off.
     */
    private void holdChunks(ServerLevel level)
    {
        boolean wanted = deep != ArmillaryRiftTile.NONE;
        if (chunksHeld != null && chunksHeld == wanted)
            return;
        if (wanted)
            ArmillaryChunkHold.hold(level, worldPosition);
        else
            ArmillaryChunkHold.release(level, worldPosition);
        chunksHeld = wanted;
    }

    private boolean dialIsMoving()
    {
        return chart.getPhase() == ArmillaryChart.Phase.SEARCHING || chart.getPhase() == ArmillaryChart.Phase.CONNECTED;
    }

    /**
     * Draws what the rings need this tick: a trickle while searching, a charge once a path holds, and a steady rate while the Daedalus is held open.
     *
     * @return whether the chart may move on, which a search only does while it is paid for
     */
    private boolean drawPower(ServerLevel level)
    {
        long want = 0;
        long got = 0;
        boolean chartRuns = true;

        if (heldDeep(level) != null)
        {
            want = DAEDALUS_HOLD;
            got = hold(level);
        }
        else if (formed && chart.getPhase() == ArmillaryChart.Phase.SEARCHING)
        {
            want = chart.targetsDeep() ? DAEDALUS_SEARCH : ARMILLARY_SEARCH;
            chartRuns = searchCredit.pay(want, amount -> VoidEnergy.draw(level, worldPosition, amount));
            got = searchCredit.lastDrawn();
        }
        else if (formed && chart.getPhase() == ArmillaryChart.Phase.REACHED && charge < openingCost())
        {
            want = Math.min(ARMILLARY_INTAKE, openingCost() - charge);
            got = VoidEnergy.draw(level, worldPosition, want);
            charge += got;
            if (got > 0)
                setChanged();
        }

        if (siphonFlowing && level.getGameTime() >= siphonUntil)
        {
            siphonFlowing = false;
            sync();
        }
        if (meter.record(want, got))
        {
            power = meter.state();
            setChanged();
            sync();
        }
        return chartRuns;
    }

    /** The way under every bubble the rings hold open and unsevered, which they pay to hold. */
    private DeepWays.@Nullable Way heldDeep(ServerLevel level)
    {
        if (deep == ArmillaryRiftTile.NONE)
            return null;
        var open = deepPlace.ways(level.getServer()).way(deep);
        return open == null || open.isSevered() ? null : open;
    }

    /** The way into the Daedalus the rings hold open and unsevered, which a deep siphon there may feed. */
    private DeepWays.@Nullable Way heldDaedalus(ServerLevel level)
    {
        return deepPlace == DeepWays.Place.DAEDALUS ? heldDeep(level) : null;
    }

    /**
     * Pays the hold, from what the siphon put aside first. A shortfall is caught up later at up to twice the rate, and severs the way once it has run for
     * HOLD_STARVED_TICKS of draw.
     *
     * @return what was paid this tick
     */
    private long hold(ServerLevel level)
    {
        long ask = DAEDALUS_HOLD + Math.min(holdDebt, DAEDALUS_HOLD);
        long fromSiphon = Math.min(siphonStore, ask);
        siphonStore -= fromSiphon;
        long got = fromSiphon + VoidEnergy.draw(level, worldPosition, ask - fromSiphon);

        long before = holdDebt;
        holdDebt = Math.max(0, holdDebt + DAEDALUS_HOLD - got);
        if (holdDebt != before)
            setChanged();
        if (holdDebt >= DAEDALUS_HOLD * HOLD_STARVED_TICKS)
        {
            holdDebt = 0;
            if (sever())
            {
                play(VoidHeartSounds.ARMILLARY_BREAK);
                setChanged();
                sync();
                sendViews(level);
            }
        }
        return got;
    }

    /**
     * Void energy an opening of the current path needs gathered first. Nothing without a path.
     */
    public long openingCost()
    {
        if (chart.targetsDeep())
            return DAEDALUS_OPEN;
        var target = chart.target();
        return target == null ? 0 : MachineEnergy.dungeonOpening(target.size());
    }

    /**
     * Whether a starved hold is on its way to being severed, and how many seconds are left if nothing comes, or -1 when the hold is paid.
     */
    public int secondsBeforeSevered()
    {
        if (holdDebt <= 0)
            return -1;
        return (int) Math.max(0, (DAEDALUS_HOLD * HOLD_STARVED_TICKS - holdDebt) / DAEDALUS_HOLD / 20);
    }

    /**
     * The deep siphon's way out of the Daedalus: energy it draws there arrives at the armillary holding the way open. It pays the hold first, and the rest
     * goes into the network around the armillary.
     *
     * @return how much was taken, which is nothing unless this armillary holds the Daedalus open
     */
    public long receiveFromDaedalus(long amount)
    {
        if (amount <= 0 || !(level instanceof ServerLevel serverLevel) || heldDaedalus(serverLevel) == null)
            return 0;

        long kept = Math.max(0, Math.min(amount, SIPHON_HOLD_STORE - siphonStore));
        siphonStore += kept;
        long taken = kept + VoidEnergy.offer(serverLevel, worldPosition, amount - kept);
        if (taken > 0)
        {
            siphonUntil = serverLevel.getGameTime() + SIPHON_FLOW_TICKS;
            if (!siphonFlowing)
            {
                siphonFlowing = true;
                sync();
            }
            setChanged();
        }
        return taken;
    }

    /**
     * The armillary holding a way into the Daedalus, for a deep siphon on that way's bridge. Only an armillary already loaded and ticking is found.
     */
    public static @Nullable ArmillaryTile holding(MinecraftServer server, int daedalusId)
    {
        var open = DaedalusConnections.get(server).get(daedalusId);
        if (open == null)
            return null;
        var level = server.getLevel(open.dimension());
        if (level == null || !level.shouldTickBlocksAt(open.armillary()))
            return null;
        return level.getBlockEntity(open.armillary()) instanceof ArmillaryTile armillary && armillary.deepPlace == DeepWays.Place.DAEDALUS && armillary.deep == daedalusId
               ? armillary : null;
    }

    private void checkStructure(ServerLevel level)
    {
        boolean complete = ArmillaryLayout.isComplete(level, worldPosition);
        if (complete != formed)
        {
            formed = complete;
            play(complete ? VoidHeartSounds.ARMILLARY_FORM : VoidHeartSounds.ARMILLARY_BREAK);
            if (complete)
            {
                previewUntil = 0;
                Milestone.ARMILLARY_ASSEMBLED.reach(level.getServer(), owner);
                Milestone.ARMILLARY_ASSEMBLED.reachNear(level, Vec3.atCenterOf(worldPosition), 16);
            }
            sync();
        }
        placeHub(level);
        shapeBase(level);
    }

    /**
     * Kept in line with the state of the armillary too, which also brings a world saved before the base had a model up to date.
     */
    private void shapeBase(ServerLevel level)
    {
        boolean reshaped = ArmillaryLayout.shapeBase(level, worldPosition, formed);
        if (getBlockState().getValue(ArmillaryCoreBlock.FORMED) != formed)
        {
            var state = getBlockState().setValue(ArmillaryCoreBlock.FORMED, formed);
            level.setBlockAndUpdate(worldPosition, state);
            setBlockState(state);
            reshaped = true;
        }
        if (reshaped)
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5, RESHAPE_PARTICLES, 0.9, 0.2, 0.9, 0.02);
    }

    /**
     * Always kept in line with the state of the armillary, so that a hub removed by a stray command comes back.
     */
    private void placeHub(ServerLevel level)
    {
        var hub = ArmillaryLayout.hub(worldPosition);
        var current = level.getBlockState(hub);
        if (formed)
        {
            var wanted = VoidHeartBlocks.ARMILLARY_HUB.defaultBlockState().setValue(ArmillaryHubBlock.OPEN, holdsConnection());
            if (current != wanted)
                level.setBlockAndUpdate(hub, wanted);
        }
        else if (current.is(VoidHeartBlocks.ARMILLARY_HUB))
            level.setBlockAndUpdate(hub, Blocks.AIR.defaultBlockState());
    }

    private boolean holdsConnection()
    {
        return connection != null || deep != ArmillaryRiftTile.NONE;
    }

    /**
     * Void essence a second the way it holds open pours into collectors nearby, more the deeper it goes.
     */
    private int voidPoured()
    {
        if (deep != ArmillaryRiftTile.NONE)
            return VoidHarvest.ARMILLARY_DAEDALUS;
        return connection == null ? 0 : VoidHarvest.fromBubble(connection.difficulty());
    }

    private boolean followConnection(ServerLevel level)
    {
        if (deep != ArmillaryRiftTile.NONE)
            return followDeep(level);
        if (connection == null)
            return false;

        var server = level.getServer();
        var open = ArmillaryConnections.get(server).get(connection);
        if (open == null)
        {
            connection = null;
            connectionLeft = 0;
            stage = ConnectionTimeline.Stage.STABLE;
            chart.connectionClosed();
            play(VoidHeartSounds.ARMILLARY_CLOSE);
            placeHub(level);
            sync();
            return true;
        }

        long left = open.decayAt() - ArmillaryConnections.now(server);
        connectionLeft = open.duration() <= 0 ? 0 : (float) left / open.duration();
        return moveToStage(ConnectionTimeline.stage(left));
    }

    private boolean moveToStage(ConnectionTimeline.Stage current)
    {
        if (current == stage)
            return false;

        stage = current;
        sync();
        return true;
    }

    /**
     * Holds without wearing until it is severed, and from then on fails like any other connection's last minutes.
     */
    private boolean followDeep(ServerLevel level)
    {
        var server = level.getServer();
        var ways = deepPlace.ways(server);
        var open = ways.way(deep);
        if (open == null)
        {
            deep = ArmillaryRiftTile.NONE;
            holdDebt = 0;
            siphonStore = 0;
            connectionLeft = 0;
            stage = ConnectionTimeline.Stage.STABLE;
            chart.connectionClosed();
            play(VoidHeartSounds.ARMILLARY_CLOSE);
            placeHub(level);
            sync();
            return true;
        }

        if (!open.isSevered())
        {
            connectionLeft = 1;
            return moveToStage(ConnectionTimeline.Stage.STABLE);
        }

        long left = open.decayAt() - ArmillaryConnections.now(server);
        connectionLeft = Mth.clamp((float) left / ways.severTicks(), 0, 1);
        return moveToStage(ConnectionTimeline.stage(left));
    }

    private void sendViews(ServerLevel level)
    {
        for (var player : level.players())
        {
            if (player.containerMenu instanceof ArmillaryMenu menu && menu.getPos().equals(worldPosition))
                sendView(player);
        }
    }

    /**
     * Once its owner has opened enough of the deepest bubbles, they and their covenant notice the strata under them, which brings the Daedalus research
     * into reach. Checked at every find and opening, and open to tests.
     */
    public void feelStrata(MinecraftServer server)
    {
        if (owner == null || reach(server) < ArmillaryDepths.STRATA_REACH)
            return;
        var where = Component.translatable(MODID + ".armillary.strata.sign");
        Knowledge.noticeSign(server, owner, DAEDALUS_SIGN, where);
        for (var mate : Covenants.matesOf(server, owner))
            Knowledge.noticeSign(server, mate, DAEDALUS_SIGN, where);
    }

    private void sendView(ServerPlayer player)
    {
        var server = player.level().getServer();
        int left = 0;
        int total = 0;
        var open = connection == null ? null : ArmillaryConnections.get(server).get(connection);
        if (open != null)
        {
            left = (int) Math.max(0, open.decayAt() - ArmillaryConnections.now(server));
            total = (int) open.duration();
        }
        var ways = deepPlace.ways(server);
        var deepOpen = deep == ArmillaryRiftTile.NONE ? null : ways.way(deep);
        if (deepOpen != null)
        {
            left = deepOpen.isSevered() ? (int) Math.max(0, deepOpen.decayAt() - ArmillaryConnections.now(server)) : 0;
            total = deepOpen.isSevered() ? ways.severTicks() : ArmillaryPayloads.View.STABLE;
        }
        int pearls = player.isCreative() ? ArmillaryPayloads.View.FREE : pearlsPayable(player);
        // A mate who joined after the chart went deep notices the strata the first time they look
        boolean feelsStrata = reach(server) >= ArmillaryDepths.STRATA_REACH;
        if (feelsStrata && mayCommand(player))
            Knowledge.noticeSign(server, player.getUUID(), DAEDALUS_SIGN, Component.translatable(MODID + ".armillary.strata.sign"));
        boolean known = knowsDaedalus(player);
        boolean reveal = known && sawStrata.add(player.getUUID());
        if (reveal)
            setChanged();
        var strata = ArmillaryPayloads.StrataView.of(chart, rules(), known, studiedDaedalus(player), reveal, feelsStrata, daedalusCost(), server.overworld().getSeed());
        var shores = ArmillaryPayloads.ShoresView.of(chart, rules(), knowsShores(player), studiedShores(player), !portolan.isEmpty(), shoresCost());
        int charged = chart.getPhase() == ArmillaryChart.Phase.REACHED ? MachineEnergy.percent(charge, openingCost()) : ArmillaryPayloads.View.NO_CHARGE;
        ServerPlayNetworking.send(player, ArmillaryPayloads.View.of(chart, rules(), stage, pearls, left, total, strata, shores, charged, power, mayCommand(player)));
    }

    /** The pearls the player carries, and those of their hoard and of the covenant's they may draw on. */
    private static int pearlsPayable(ServerPlayer player)
    {
        long payable = (long) pearlsHeld(player) + Drawing.payable(player, ArmillaryTile::isPearl);
        return (int) Math.min(Integer.MAX_VALUE, payable);
    }

    private static boolean isPearl(ItemVariant item)
    {
        return item.isOf(VoidHeartItems.VOID_PEARL);
    }

    private static int pearlsHeld(ServerPlayer player)
    {
        return player.getInventory().clearOrCountMatchingItems(stack -> stack.is(VoidHeartItems.VOID_PEARL), true, Integer.MAX_VALUE, player.inventoryMenu.getCraftSlots());
    }

    private void play(SoundEvent sound)
    {
        level.playSound(null, worldPosition.getX() + 0.5, worldPosition.getY() + 2.5, worldPosition.getZ() + 0.5, sound, SoundSource.BLOCKS, 1, 1);
    }

    /**
     * A right click on the core or the empty middle of the rings. The middle takes players through once a portal stands in it.
     */
    /**
     * Who set the core down, whose covenant alone may sever a way it holds. Anyone may still search and go through. An armillary built before it had an
     * owner is claimed by the first player to use it.
     */
    private @Nullable UUID owner;
    /** The count of its owner's resets ({@link ArmillaryResets}) this chart has answered. */
    private int resets;

    public void setOwner(UUID owner)
    {
        this.owner = owner;
        if (level instanceof ServerLevel serverLevel)
            resets = ArmillaryResets.get(serverLevel.getServer()).of(owner);
        setChanged();
    }

    public @Nullable UUID getOwner()
    {
        return owner;
    }

    /** Whether a player may work the armillary, searching, abandoning, opening or severing: its owner and their covenant. Anyone may travel. */
    public boolean mayCommand(ServerPlayer player)
    {
        return owner == null || net.voxelindustry.voidheart.common.content.covenant.Covenants.allied(player.level().getServer(), owner, player.getUUID());
    }

    public void use(ServerPlayer player, boolean onHub)
    {
        if (owner == null)
            setOwner(player.getUUID());
        // Built inside a dungeon it would be one more way of teleporting out of there
        if (DungeonTeleportLock.isLocked(player))
        {
            DungeonTeleportLock.refuse(player);
            return;
        }

        if (!formed)
        {
            previewUntil = level.getGameTime() + PREVIEW_TICKS;
            sync();
            boolean hasBase = ArmillaryLayout.isBaseComplete(level, worldPosition);
            player.sendOverlayMessage(Component.translatable(hasBase ? "voidheart.armillary.blocked" : "voidheart.armillary.incomplete"));
            return;
        }

        if (onHub && holdsConnection())
        {
            enter(player);
            return;
        }

        player.openMenu(new ExtendedMenuProvider<BlockPos>()
        {
            @Override
            public BlockPos getScreenOpeningData(ServerPlayer player)
            {
                return worldPosition;
            }

            @Override
            public Component getDisplayName()
            {
                return Component.translatable("block.voidheart.armillary_core");
            }

            @Override
            public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player)
            {
                return new ArmillaryMenu(containerId, inventory, worldPosition);
            }
        });
        sendView(player);
    }

    private void enter(ServerPlayer player)
    {
        var server = player.level().getServer();
        if (deep != ArmillaryRiftTile.NONE)
        {
            var ways = deepPlace.ways(server);
            if (ways.way(deep) == null || !ways.enterBy(player, deep))
                return;
            play(VoidHeartSounds.CONNECTION_TRAVEL);
        }
        else
        {
            var connections = ArmillaryConnections.get(server);
            if (connections.get(connection) == null)
                return;
            if (connections.isHauled(connection))
            {
                // A bubble being torn loose takes no one more
                player.sendOverlayMessage(Component.translatable("voidheart.haul.closed"));
                return;
            }
            play(VoidHeartSounds.CONNECTION_TRAVEL);
            VoidDungeons.enter(player, connection);
        }
        var arrival = player.position();
        player.level().playSound(null, arrival.x, arrival.y, arrival.z, VoidHeartSounds.CONNECTION_TRAVEL, SoundSource.PLAYERS, 1, 1);
    }

    void act(ServerPlayer player, ArmillaryPayloads.Action action)
    {
        if (!mayCommand(player))
        {
            player.sendOverlayMessage(Component.translatable(action.kind() == ArmillaryPayloads.ActionKind.SEVER ? "voidheart.armillary.strata.sever_refused"
                                                                                                                  : "voidheart.armillary.screen.covenant_only"));
            return;
        }
        boolean changed = switch (action.kind())
        {
            case TARGET -> mayTarget(player, action.bubble()) && chart.target(action.bubble(), rules(), level.getRandom());
            case ABANDON -> chart.abandon(rules());
            case OPEN -> open(player);
            case SEVER -> sever();
        };
        if (!changed)
            return;

        setChanged();
        sync();
        if (action.kind() == ArmillaryPayloads.ActionKind.OPEN)
        {
            // Whoever opens a way means to go through it, so the chart gets out of theirs
            player.closeContainer();
            ServerPlayNetworking.send(player, opened(player.level().getServer()));
        }
        sendViews((ServerLevel) level);
    }

    /** What the way just opened leads to. */
    private ArmillaryPayloads.Opened opened(MinecraftServer server)
    {
        if (chart.targetsShores())
            return ArmillaryPayloads.Opened.shores();
        if (chart.targetsStrata())
        {
            var district = new DistrictPos(chart.getStrata().districtX(), chart.getStrata().districtZ());
            return ArmillaryPayloads.Opened.daedalus(DaedalusTheme.at(district), VoidDaedalus.nameOf(server.overworld().getSeed(), district));
        }
        return ArmillaryPayloads.Opened.bubble(connection.theme(), connection.difficulty());
    }

    /** The strata is only for those who made it out, and the Shores only for those who read its mosaic, with the Portolan in the core. */
    private boolean mayTarget(ServerPlayer player, int target)
    {
        if (target == ArmillaryChart.STRATA)
            return knowsDaedalus(player);
        if (target == ArmillaryChart.SHORES)
        {
            if (!knowsShores(player))
                return false;
            if (portolan.isEmpty())
            {
                player.sendOverlayMessage(Component.translatable(MODID + ".armillary.shores.no_portolan"));
                return false;
            }
        }
        return true;
    }

    private boolean open(ServerPlayer player)
    {
        if (chart.getPhase() != ArmillaryChart.Phase.REACHED || !formed)
            return false;
        if (chart.targetsStrata())
            return openDaedalus(player);
        if (chart.targetsShores())
            return openShores(player);

        var target = chart.target();
        if (target == null || !charged(player) || !pay(player, target.openCost()))
            return false;
        spendCharge();

        var server = player.level().getServer();
        var address = VoidDungeons.open(server, target.size(), target.theme(), target.difficulty());
        var config = VoidHeartConfig.get();
        long duration = ConnectionSpan.ticks((long) config.armillaryConnectionMinMinutes * TICKS_PER_MINUTE, (long) config.armillaryConnectionMaxMinutes * TICKS_PER_MINUTE,
                target.size(), target.difficulty(), level.getRandom().nextFloat());
        ArmillaryConnections.get(server).open(address, level.dimension(), worldPosition, ArmillaryConnections.now(server), duration);

        connection = address;
        connectionLeft = 1;
        chart.connect();
        placeHub((ServerLevel) level);
        play(VoidHeartSounds.ARMILLARY_OPEN);
        countOpening(player, target.difficulty());
        return true;
    }

    /**
     * Opening bubbles is what lets the owner's charts feel deeper, wherever they stand. Whoever opened it hears the rings feel further down.
     */
    private void countOpening(ServerPlayer player, int difficulty)
    {
        if (owner == null)
            return;
        var server = player.level().getServer();
        int before = reach(server);
        ArmillaryDepths.get(server).opened(owner, difficulty);
        int after = reach(server);
        if (after == before)
            return;
        if (after < ArmillaryDepths.STRATA_REACH)
            player.sendOverlayMessage(Component.translatable("voidheart.armillary.deeper"));
        feelStrata(server);
    }

    /**
     * An opening first gathers its void energy, which the action bar reports while it isn't there yet.
     */
    private boolean charged(ServerPlayer player)
    {
        long cost = openingCost();
        if (charge >= cost)
            return true;
        player.sendOverlayMessage(Component.translatable("voidheart.armillary.charging", MachineEnergy.percent(charge, cost)));
        return false;
    }

    private void spendCharge()
    {
        charge = Math.max(0, charge - openingCost());
    }

    private static boolean pay(ServerPlayer player, int cost)
    {
        if (player.isCreative())
            return true;
        if (pearlsPayable(player) < cost)
            return false;
        int carried = Math.min(cost, pearlsHeld(player));
        // Clearing none would only count them
        if (carried > 0)
            player.getInventory().clearOrCountMatchingItems(stack -> stack.is(VoidHeartItems.VOID_PEARL), false, carried, player.inventoryMenu.getCraftSlots());
        if (carried < cost)
            Drawing.pay(player, ArmillaryTile::isPearl, cost - carried);
        return true;
    }

    private boolean openDaedalus(ServerPlayer player)
    {
        var point = chart.getStrata();
        if (point == null || !knowsDaedalus(player) || !charged(player) || !pay(player, daedalusCost()))
            return false;
        spendCharge();
        holdDebt = 0;

        deep = DaedalusConnections.get(player.level().getServer()).open(level.dimension(), worldPosition, point).id();
        deepPlace = DeepWays.Place.DAEDALUS;
        connectionLeft = 1;
        stage = ConnectionTimeline.Stage.STABLE;
        chart.connect();
        placeHub((ServerLevel) level);
        play(VoidHeartSounds.ARMILLARY_OPEN);
        return true;
    }

    private boolean openShores(ServerPlayer player)
    {
        var point = chart.getShores();
        if (point == null || !knowsShores(player) || portolan.isEmpty() || !charged(player) || !pay(player, shoresCost()))
            return false;
        spendCharge();
        holdDebt = 0;

        deep = ShoresConnections.get(player.level().getServer()).open(level.dimension(), worldPosition, point).id();
        deepPlace = DeepWays.Place.SHORES;
        connectionLeft = 1;
        stage = ConnectionTimeline.Stage.STABLE;
        chart.connect();
        placeHub((ServerLevel) level);
        play(VoidHeartSounds.ARMILLARY_OPEN);
        return true;
    }

    /**
     * Its owner's covenant may let go of the Daedalus or the Shores at the chart. It is not let go of at once, for the sake of those still inside.
     */
    private boolean sever()
    {
        var server = level.getServer();
        if (deep == ArmillaryRiftTile.NONE)
        {
            if (connection == null || !ArmillaryConnections.get(server).sever(connection, ArmillaryConnections.now(server)))
                return false;
            followConnection((ServerLevel) level);
            return true;
        }

        if (!deepPlace.ways(server).sever(deep, ArmillaryConnections.now(server)))
            return false;
        followDeep((ServerLevel) level);
        return true;
    }

    /**
     * The Daedalus and the Shores are only held by the armillary that opened the way, so it goes once the core does, and the Portolan falls out of it. A
     * dungeon's connection outlives it, as it wears out on its own.
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel serverLevel)
        {
            if (deep != ArmillaryRiftTile.NONE)
                deepPlace.ways(serverLevel.getServer()).sever(deep, ArmillaryConnections.now(serverLevel.getServer()));
            ArmillaryChunkHold.release(serverLevel, pos);
            if (!portolan.isEmpty())
                Containers.dropItemStack(serverLevel, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, portolan);
            portolan = ItemStack.EMPTY;
        }
    }

    /**
     * Used with an empty hand on the core or any part of its base: sneaking takes the Portolan back out, and otherwise the chart opens.
     */
    public void useEmptyHanded(ServerPlayer player)
    {
        if (player.isSecondaryUseActive() && !portolan.isEmpty())
            takePortolan(player);
        else
            use(player, false);
    }

    /**
     * Whether an item used on the core or any part of its base is a Portolan it would take.
     */
    public boolean takesPortolan(ItemStack held)
    {
        return held.is(VoidHeartItems.PORTOLAN) && portolan.isEmpty();
    }

    /**
     * Sets the Portolan in the core, taken from the stack used on it.
     *
     * @return whether it was set, which it isn't while another lies there
     */
    public boolean setPortolan(ServerPlayer player, ItemStack held)
    {
        if (!portolan.isEmpty() || !held.is(VoidHeartItems.PORTOLAN))
            return false;
        // Only those who may take it back out may set it in
        if (!mayCommand(player))
        {
            player.sendOverlayMessage(Component.translatable("voidheart.armillary.screen.covenant_only"));
            return false;
        }
        if (owner == null)
            setOwner(player.getUUID());
        portolan = held.copyWithCount(1);
        held.consume(1, player);
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, PORTOLAN_VOLUME, PORTOLAN_SET_PITCH);
        changedByCommand();
        return true;
    }

    /**
     * Its owner's covenant may take the Portolan back out, which lets go of a search for the Shores, but not while the way onto it is held.
     */
    public void takePortolan(ServerPlayer player)
    {
        if (portolan.isEmpty())
            return;
        if (!mayCommand(player))
        {
            player.sendOverlayMessage(Component.translatable("voidheart.armillary.screen.covenant_only"));
            return;
        }
        if (deep != ArmillaryRiftTile.NONE && deepPlace == DeepWays.Place.SHORES)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".armillary.shores.portolan_held"));
            return;
        }
        if (chart.targetsShores())
            chart.abandon(rules());
        player.getInventory().placeItemBackInInventory(portolan, Prediction.SERVER_ONLY);
        portolan = ItemStack.EMPTY;
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, PORTOLAN_VOLUME, PORTOLAN_TAKE_PITCH);
        changedByCommand();
    }

    /**
     * Commands to review a chart without waiting for it.
     */
    public void revealBubble()
    {
        chart.find(rules(), level.getRandom(), reach(level.getServer()));
        changedByCommand();
    }

    public boolean advanceSearch(float progress)
    {
        if (!chart.advanceSearch(progress))
            return false;

        if (chart.getPhase() == ArmillaryChart.Phase.REACHED)
            play(VoidHeartSounds.ARMILLARY_REACHED);
        changedByCommand();
        return true;
    }

    public boolean decayIn(int seconds)
    {
        var server = level.getServer();
        if (deep != ArmillaryRiftTile.NONE)
            return deepPlace.ways(server).decayAt(deep, ArmillaryConnections.now(server) + seconds * 20L);
        if (connection == null)
            return false;

        return ArmillaryConnections.get(server).decayIn(connection, ArmillaryConnections.now(server) + seconds * 20L);
    }

    private void changedByCommand()
    {
        setChanged();
        sync();
        sendViews((ServerLevel) level);
    }

    public ArmillaryChart getChart()
    {
        return chart;
    }

    public @Nullable DungeonAddress getConnection()
    {
        return connection;
    }

    public boolean isPreviewActive()
    {
        return !formed && level != null && level.getGameTime() < previewUntil;
    }

    public boolean isConnected()
    {
        return chart.getPhase() == ArmillaryChart.Phase.CONNECTED;
    }

    /**
     * The colour the portal takes. Null until a bubble has been reached, since its theme isn't known before.
     */
    public @Nullable DungeonTheme portalTheme()
    {
        var target = chart.target();
        return target != null && chart.getPhase().ordinal() >= ArmillaryChart.Phase.REACHED.ordinal() ? target.theme() : null;
    }

    /**
     * The colour of the district the portal opens into, once a root has reached the strata. Null otherwise.
     */
    public @Nullable Integer portalDaedalusRgb()
    {
        var point = chart.getStrata();
        if (point == null || chart.getPhase().ordinal() < ArmillaryChart.Phase.REACHED.ordinal())
            return null;
        return DaedalusTheme.at(new DistrictPos(point.districtX(), point.districtZ())).color();
    }

    /** The way into the Daedalus the rings hold, or {@link ArmillaryRiftTile#NONE}. */
    public int getDaedalusConnection()
    {
        return deepPlace == DeepWays.Place.DAEDALUS ? deep : ArmillaryRiftTile.NONE;
    }

    /** The way onto the Shores the rings hold, or {@link ArmillaryRiftTile#NONE}. */
    public int getShoresConnection()
    {
        return deepPlace == DeepWays.Place.SHORES ? deep : ArmillaryRiftTile.NONE;
    }

    private void tickClient()
    {
        previousFormation = formation;
        formation = ArmillaryMotion.form(formation, formed);

        float wantedSpin = spinOf(chart.getPhase(), stage) * switch (power)
        {
            case UNPOWERED -> UNPOWERED_SPIN;
            case WEAK -> WEAK_SPIN;
            default -> 1;
        };
        spin = ArmillaryMotion.easeSpin(spin, wantedSpin);

        float wantedWarmth = warmthOf(power);
        // An armillary loaded cold starts cold, rather than fading out as it comes into view
        if (!warmthKnown)
        {
            warmth = wantedWarmth;
            warmthKnown = true;
        }
        previousWarmth = warmth;
        warmth = ArmillaryMotion.warm(warmth, wantedWarmth);

        for (int ring = 0; ring < RINGS; ring++)
        {
            previousRingAngles[ring] = ringAngles[ring];
            ringAngles[ring] += ArmillaryMotion.ringSpeed(ring) * spin * formation;
        }

        display.tick(ArmillaryDisplay.isShown(formed, chart.liveBubbles(), chart.getPhase()),
                ArmillaryDisplay.arcOf(chart.getPhase(), chart.getSearchTicks(), chart.getSearchDuration(), connectionLeft));
        clientSounds.accept(this);
    }

    /**
     * How fast the rings want to turn, in their world and on the chart alike.
     */
    public static float spinOf(ArmillaryChart.Phase phase, ConnectionTimeline.Stage stage)
    {
        float spin = switch (phase)
        {
            case SCANNING, CONNECTED -> ArmillaryMotion.STEADY_SPIN;
            case SEARCHING -> ArmillaryMotion.SEARCHING_SPIN;
            case REACHED -> ArmillaryMotion.REACHED_SPIN;
        };
        return ArmillaryMotion.faltering(spin, falterOf(stage));
    }

    /**
     * How loud the rings hum, from 0 to 1: faintly while they scan, fully while they search a path, never once it is reached, and fading with their
     * light as the supply fails.
     */
    public float humStrength()
    {
        if (!formed)
            return 0;
        float phase = switch (chart.getPhase())
        {
            case SCANNING -> SCANNING_HUM;
            case SEARCHING -> 1;
            case REACHED, CONNECTED -> 0;
        };
        return phase * warmth(0) * formation(0);
    }

    /**
     * The hum's pitch, which climbs as a search nears its bubble.
     */
    public float humPitch()
    {
        if (chart.getPhase() != ArmillaryChart.Phase.SEARCHING || chart.getSearchDuration() <= 0)
            return HUM_LOW_PITCH;
        return HUM_LOW_PITCH + (HUM_HIGH_PITCH - HUM_LOW_PITCH) * Math.min(1F, chart.getSearchTicks() / (float) chart.getSearchDuration());
    }

    public static float ringSpeed(int ring)
    {
        return ArmillaryMotion.ringSpeed(ring);
    }

    /**
     * How badly the rings stutter as a connection fails, from 0 to 1.
     */
    public static float falterOf(ConnectionTimeline.Stage stage)
    {
        return stage.ordinal() / (float) ConnectionTimeline.Stage.COLLAPSING.ordinal();
    }

    public float falter()
    {
        return falterOf(stage);
    }

    /**
     * How much of its light the inner ring wants for this power: all of it while paid or idle, half on a weak supply, none without.
     */
    public static float warmthOf(MachinePower power)
    {
        return switch (power)
        {
            case UNPOWERED -> 0;
            case WEAK -> WEAK_WARMTH;
            default -> 1;
        };
    }

    /**
     * How lit the inner ring is, eased between ticks.
     */
    public float warmth(float partialTicks)
    {
        return Mth.lerp(partialTicks, previousWarmth, warmth);
    }

    public float ringAngle(int ring, float partialTicks)
    {
        return Mth.lerp(partialTicks, previousRingAngles[ring], ringAngles[ring]);
    }

    public float formation(float partialTicks)
    {
        return Mth.lerp(partialTicks, previousFormation, formation);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        owner = tag.read("owner", UUIDUtil.CODEC).orElse(null);

        boolean wasConnected = isConnected();
        chart = tag.read("chart", ArmillaryChart.CODEC).orElseGet(ArmillaryChart::new);
        sawStrata.clear();
        tag.read("saw_strata", UUIDUtil.CODEC.listOf()).ifPresent(sawStrata::addAll);
        resets = tag.getIntOr("resets", 0);
        depthsCarried = tag.getBooleanOr("depths_carried", false);
        formed = tag.getBooleanOr("formed", false);
        connection = tag.read("connection", DungeonAddress.CODEC).orElse(null);
        deep = tag.getIntOr("daedalus", ArmillaryRiftTile.NONE);
        deepPlace = tag.getBooleanOr("deep_shores", false) ? DeepWays.Place.SHORES : DeepWays.Place.DAEDALUS;
        portolan = tag.read("portolan", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        stage = ConnectionTimeline.Stage.values()[Mth.clamp(tag.getIntOr("stage", 0), 0, ConnectionTimeline.Stage.values().length - 1)];
        previewUntil = tag.getLongOr("previewUntil", 0);
        connectionLeft = tag.getFloatOr("connectionLeft", 0);
        power = MachinePower.byOrdinal(tag.getIntOr("power", 0));
        meter.restore(power);
        charge = tag.getLongOr("charge", 0);
        holdDebt = tag.getLongOr("holdDebt", 0);
        siphonStore = tag.getLongOr("siphonStore", 0);
        siphonFlowing = tag.getBooleanOr("siphonFlowing", false);

        if (level != null && level.isClientSide() && !wasConnected && isConnected())
            portalOpenedAt = level.getGameTime();
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        if (owner != null)
            tag.store("owner", UUIDUtil.CODEC, owner);
        tag.store("chart", ArmillaryChart.CODEC, chart);
        tag.store("saw_strata", UUIDUtil.CODEC.listOf(), List.copyOf(sawStrata));
        tag.putInt("resets", resets);
        tag.putBoolean("depths_carried", depthsCarried);
        tag.putBoolean("formed", formed);
        if (connection != null)
            tag.store("connection", DungeonAddress.CODEC, connection);
        // Saved under the name it had before the Shores, so ways into the Daedalus held then still hold
        if (deep != ArmillaryRiftTile.NONE)
            tag.putInt("daedalus", deep);
        if (deepPlace == DeepWays.Place.SHORES)
            tag.putBoolean("deep_shores", true);
        if (!portolan.isEmpty())
            tag.store("portolan", ItemStack.OPTIONAL_CODEC, portolan);
        tag.putInt("stage", stage.ordinal());
        tag.putLong("previewUntil", previewUntil);
        tag.putFloat("connectionLeft", connectionLeft);
        tag.putInt("power", power.ordinal());
        tag.putLong("charge", charge);
        tag.putLong("holdDebt", holdDebt);
        tag.putLong("siphonStore", siphonStore);
        tag.putBoolean("siphonFlowing", siphonFlowing);

        super.saveAdditional(tag);
    }
}
