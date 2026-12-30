package net.voxelindustry.voidheart.common.invasion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One broken node and all it has grown, kept in {@link BreachState}. The tear's core block only stands for it in the world, so everything the breach
 * does reads and writes here, and nothing is lost if the core's chunk saves out of step.
 */
public final class Breach
{
    public static final int  UNFORMED  = Integer.MIN_VALUE;
    // A breach's instance tells it from another of the same node broken again after a reset, even in the same tick; this, from none
    public static final long ANY_BREAK = Long.MIN_VALUE;

    // A breach saved before breaches knew of water has no wet share: it is refitted once, in place ({@link BreachRefit})
    public static final float UNFITTED = -1;

    public static final Codec<Breach> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("node").forGetter(Breach::node),
            Codec.INT.fieldOf("x").forGetter(Breach::x),
            Codec.INT.optionalFieldOf("y", UNFORMED).forGetter(Breach::y),
            Codec.INT.fieldOf("z").forGetter(Breach::z),
            Codec.LONG.fieldOf("broke_at").forGetter(Breach::brokeAt),
            Codec.DOUBLE.optionalFieldOf("mass", 0D).forGetter(Breach::mass),
            Codec.INT.optionalFieldOf("ribs", 0).forGetter(Breach::ribs),
            Codec.INT.optionalFieldOf("rib_blocks", 0).forGetter(Breach::ribBlocks),
            Codec.INT.optionalFieldOf("front", 0).forGetter(Breach::front),
            Tentacle.CODEC.listOf().optionalFieldOf("tentacles", List.of()).forGetter(Breach::tentacles),
            Regrow.CODEC.listOf().optionalFieldOf("regrow", List.of()).forGetter(Breach::regrowList),
            Codec.LONG.optionalFieldOf("instance", ANY_BREAK).forGetter(Breach::instance),
            BreachSiege.CODEC.optionalFieldOf("siege").forGetter(breach -> java.util.Optional.of(breach.siege)),
            Codec.FLOAT.optionalFieldOf("wet_share", UNFITTED).forGetter(Breach::wetShare),
            Codec.INT.optionalFieldOf("spire", 0).forGetter(Breach::spire),
            Descent.CODEC.optionalFieldOf("descent", Descent.NONE).forGetter(breach -> breach.descent)
    ).apply(instance, Breach::new));

    /**
     * Its tentacle's descent: when it began, or {@link #NOT_BEGUN}, and whether its tip docked in the spire; and how far its harvest's front has eaten
     * out, the ring it is on and how far round it, 0 before the harvest; and whether the spire still holds its docked tip.
     */
    record Descent(long from, boolean docked, int harvestRadius, int harvestIndex, int valvesBurst, long severedAt, int tearBeam, TentacleGrip grip)
    {
        static final long    NOT_BEGUN = Long.MIN_VALUE;
        static final Descent NONE      = new Descent(NOT_BEGUN, false, 0, 0, 0, NOT_BEGUN, 0, TentacleGrip.HELD);

        static final Codec<Descent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.optionalFieldOf("from", NOT_BEGUN).forGetter(Descent::from),
                Codec.BOOL.optionalFieldOf("docked", false).forGetter(Descent::docked),
                Codec.INT.optionalFieldOf("harvest_radius", 0).forGetter(Descent::harvestRadius),
                Codec.INT.optionalFieldOf("harvest_index", 0).forGetter(Descent::harvestIndex),
                Codec.INT.optionalFieldOf("valves_burst", 0).forGetter(Descent::valvesBurst),
                Codec.LONG.optionalFieldOf("severed_at", NOT_BEGUN).forGetter(Descent::severedAt),
                Codec.INT.optionalFieldOf("tear_beam", 0).forGetter(Descent::tearBeam),
                TentacleGrip.CODEC.optionalFieldOf("grip", TentacleGrip.HELD).forGetter(Descent::grip)
        ).apply(instance, Descent::new));

        Descent with(long from, boolean docked)
        {
            return new Descent(from, docked, harvestRadius, harvestIndex, valvesBurst, severedAt, tearBeam, TentacleGrip.HELD);
        }
    }


    /**
     * When a pool, by its tentacle's index, may grow a bile tentacle again after one was cut down.
     */
    private record Regrow(int pool, long at)
    {
        static final Codec<Regrow> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("pool").forGetter(Regrow::pool),
                Codec.LONG.fieldOf("at").forGetter(Regrow::at)
        ).apply(instance, Regrow::new));
    }

    private final long node;
    private final int  x;
    private       int  y;
    private final int  z;
    private final long brokeAt;
    private final long instance;
    private double mass;
    private int    ribs;
    private int    ribBlocks;
    private int    front;
    private final List<Tentacle> tentacles = new ArrayList<>();
    private final Int2LongOpenHashMap regrowAt = new Int2LongOpenHashMap();
    private final BreachSiege siege;
    private float wetShare;
    private int   spire;
    private Descent descent;

    private Breach(long node, int x, int y, int z, long brokeAt, double mass, int ribs, int ribBlocks, int front, List<Tentacle> tentacles,
            List<Regrow> regrow, long instance, java.util.Optional<BreachSiege> siege, float wetShare, int spire, Descent descent)
    {
        this.descent = descent;
        this.spire = Math.max(0, spire);
        this.node = node;
        this.x = x;
        this.y = y;
        this.z = z;
        this.brokeAt = brokeAt;
        // Saved before breaches had instances, one goes by when it broke, as the creatures bound to it then did
        this.instance = instance == ANY_BREAK ? brokeAt : instance;
        // Saved values may be stale or hand-edited
        this.mass = Double.isFinite(mass) ? Math.max(0, mass) : 0;
        this.ribs = Math.clamp(ribs, 0, InvasionBalance.RIBS);
        this.ribBlocks = Math.max(0, ribBlocks);
        this.front = Math.max(0, front);
        // At most one a rib, for a rib that stands
        for (var tentacle : tentacles)
            if (tentacle.rib() >= 0 && tentacle.rib() < this.ribs && tentacle(tentacle.rib()) == null)
                this.tentacles.add(tentacle);
        regrow.forEach(wait -> regrowAt.put(wait.pool(), wait.at()));
        this.siege = siege.orElseGet(BreachSiege::new);
        this.wetShare = Float.isFinite(wetShare) && wetShare >= 0 ? Math.min(1, wetShare) : UNFITTED;
    }

    public static Breach broken(long node, int x, int z, long now, long instance)
    {
        return new Breach(node, x, UNFORMED, z, now, 0, 0, 0, 0, List.of(), List.of(), instance == ANY_BREAK ? instance + 1 : instance,
                java.util.Optional.empty(), UNFITTED, 0, Descent.NONE);
    }

    /**
     * What players have done toward closing it.
     */
    public BreachSiege siege()
    {
        return siege;
    }

    /**
     * How many blocks of its spire stand, in the order {@link SpirePlan} gives them.
     */
    public int spire()
    {
        return spire;
    }

    void setSpire(int spire)
    {
        this.spire = Math.max(0, spire);
    }

    /**
     * How far it has come toward the harvest, which waits for its tentacle to dock however much mass it has.
     */
    public HarvestStage stage()
    {
        var stage = HarvestStage.of(ribs, siege.maxRibs(), mass);
        return stage == HarvestStage.HARVEST && (!descent.docked() || isSevered()) ? HarvestStage.DESCENT : stage;
    }

    /**
     * Whether its harvest runs: it halts while its docked tentacle has fallen loose, until a spire stands whole to hold it again.
     */
    public boolean isHarvesting()
    {
        return stage() == HarvestStage.HARVEST && !grip().loose();
    }

    /**
     * When its tentacle began to descend, or {@link Long#MIN_VALUE} before it has.
     */
    public long descentFrom()
    {
        return descent.from();
    }

    /**
     * Whether its tentacle's tip is docked in its spire.
     */
    public boolean isDocked()
    {
        return descent.docked();
    }

    /**
     * Whether the spire holds its docked tip, or it swings loose, its ribs broken.
     */
    public TentacleGrip grip()
    {
        return descent.grip();
    }

    void setGrip(TentacleGrip grip)
    {
        descent = new Descent(descent.from(), descent.docked(), descent.harvestRadius(), descent.harvestIndex(), descent.valvesBurst(), descent.severedAt(),
                descent.tearBeam(), grip);
    }

    /**
     * Whether a tentacle hangs from its sky tear, lowering or docked, which no cannon can beam shut until it is torn loose.
     */
    public boolean hangsTentacle()
    {
        return descent.docked() || descent.from() != Descent.NOT_BEGUN;
    }

    void beginDescent(long now)
    {
        descent = new Descent(now, false, descent.harvestRadius(), descent.harvestIndex(), 0, Descent.NOT_BEGUN, descent.tearBeam(),
                TentacleGrip.HELD);
    }

    void dock()
    {
        descent = descent.with(descent.from(), true);
    }

    /**
     * Which of its tentacle's valves are burst, a bit for each.
     */
    public int valvesBurst()
    {
        return descent.valvesBurst();
    }

    void burstValve(int valve)
    {
        descent = new Descent(descent.from(), descent.docked(), descent.harvestRadius(), descent.harvestIndex(), descent.valvesBurst() | 1 << valve,
                descent.severedAt(), descent.tearBeam(), descent.grip());
    }

    /**
     * When its tentacle was torn loose, or {@link Long#MIN_VALUE} while it holds or has grown again.
     */
    public long severedAt()
    {
        return descent.severedAt();
    }

    public boolean isSevered()
    {
        return descent.severedAt() != Descent.NOT_BEGUN;
    }

    /**
     * Its tentacle torn loose: it is no longer descending or docked until a new one lowers.
     */
    void sever(long now)
    {
        descent = new Descent(Descent.NOT_BEGUN, false, descent.harvestRadius(), descent.harvestIndex(), descent.valvesBurst(), now, descent.tearBeam(),
                TentacleGrip.HELD);
    }

    /**
     * The ring its harvest's front is on, 0 before the harvest, and how far round it.
     */
    public int harvestRadius()
    {
        return descent.harvestRadius();
    }

    public int harvestIndex()
    {
        return descent.harvestIndex();
    }

    void setHarvest(int radius, int index)
    {
        descent = new Descent(descent.from(), descent.docked(), Math.max(0, radius), Math.max(0, index), descent.valvesBurst(),
                descent.severedAt(), descent.tearBeam(), descent.grip());
    }

    /**
     * How many ticks of a Contravoid Cannon's beam its sky tear has taken.
     */
    public int tearBeam()
    {
        return descent.tearBeam();
    }

    /**
     * Whether its sky tear is closed for good, so no tentacle lowers from it again and no spores fall from it.
     */
    public boolean isTearClosed()
    {
        return descent.tearBeam() >= InvasionBalance.TEAR_CLOSE_TICKS;
    }

    /**
     * Whether a sky tear hangs open over it, which holds its ground tear open too: no suture draws it shut until a cannon has beamed the sky's.
     */
    public boolean holdsSkyTearOpen()
    {
        return stage().atLeast(HarvestStage.CALL) && !isTearClosed();
    }

    void beamTear(int ticks)
    {
        descent = new Descent(descent.from(), descent.docked(), descent.harvestRadius(), descent.harvestIndex(), descent.valvesBurst(), descent.severedAt(),
                Math.min(InvasionBalance.TEAR_CLOSE_TICKS, descent.tearBeam() + ticks), descent.grip());
    }

    void setSeveredAt(long at)
    {
        descent = new Descent(descent.from(), descent.docked(), descent.harvestRadius(), descent.harvestIndex(), descent.valvesBurst(), at, descent.tearBeam(),
                descent.grip());
    }

    /**
     * Ribs grown and not broken.
     */
    public int ribsUnbroken()
    {
        return ribs - BreachClosing.broken(ribs, siege.brokenMask());
    }

    /**
     * Contravoid it takes to suture.
     */
    public int sutureCost()
    {
        return BreachClosing.sutureCost(ribs);
    }

    public long node()
    {
        return node;
    }

    public int x()
    {
        return x;
    }

    public int y()
    {
        return y;
    }

    public int z()
    {
        return z;
    }

    public boolean isFormed()
    {
        return y != UNFORMED;
    }

    /**
     * Where its core block stands, once formed. Before that, the column at the node at height 0.
     */
    public BlockPos core()
    {
        return new BlockPos(x, isFormed() ? y : 0, z);
    }

    public long brokeAt()
    {
        return brokeAt;
    }

    /**
     * What tells this breach from any other its node had or will have: random when it broke.
     */
    public long instance()
    {
        return instance;
    }

    /**
     * Whether what was bound to a node's breach of an instance still has it: none left, or one broken again since a reset, leaves it orphaned.
     * {@link #ANY_BREAK} stands for one bound before breaches were told apart, which any breach of its node keeps: such creatures only exist in saves
     * from before this was released.
     */
    public static boolean holds(@Nullable Breach breach, long instance)
    {
        return breach != null && (instance == ANY_BREAK || breach.instance() == instance);
    }

    public double mass()
    {
        return mass;
    }

    public int ribs()
    {
        return ribs;
    }

    /**
     * Blocks laid of the rib now rising, the one after {@link #ribs()}.
     */
    public int ribBlocks()
    {
        return ribBlocks;
    }

    /**
     * How many columns the flesh has taken, in the order {@link FleshFront} gives them.
     */
    public int front()
    {
        return front;
    }

    /**
     * Turned to face a way of its own, from its node, so it never changes and differs between breaches.
     */
    public float yaw()
    {
        return yawOf(node);
    }

    public long seed()
    {
        return seedOf(node);
    }

    public static float yawOf(long node)
    {
        long mixed = node * 0x9E3779B97F4A7C15L;
        mixed ^= mixed >>> 29;
        return (float) ((mixed & 0xFFFF) / 65536D * 180);
    }

    public static long seedOf(long node)
    {
        return node * 0xC2B2AE3D27D4EB4FL + 0x165667B19E3779F9L;
    }

    public List<Tentacle> tentacles()
    {
        return Collections.unmodifiableList(tentacles);
    }

    public @Nullable Tentacle tentacle(int rib)
    {
        for (var tentacle : tentacles)
            if (tentacle.rib() == rib)
                return tentacle;
        return null;
    }

    /**
     * The share of the land within its raid range that lies under water, from 0 to 1, or {@link #UNFITTED} for a breach saved before breaches knew of
     * water and not yet refitted.
     */
    public float wetShare()
    {
        return wetShare;
    }

    /**
     * Whether it was formed knowing of water, or has been refitted since.
     */
    public boolean isFitted()
    {
        return wetShare >= 0;
    }

    void fit(float wetShare)
    {
        this.wetShare = Math.clamp(wetShare, 0, 1);
    }

    /**
     * Forgets its fitting, so it is refitted again, for review.
     */
    void forgetFitting()
    {
        wetShare = UNFITTED;
    }

    /**
     * Puts a tentacle planned anew in place of the one of its index, which keeps its pool's index for the bile tentacles in it.
     */
    void replaceTentacle(int index, Tentacle tentacle)
    {
        tentacles.set(index, tentacle);
    }

    void addTentacle(Tentacle tentacle)
    {
        if (tentacle(tentacle.rib()) == null)
            tentacles.add(tentacle);
    }

    /**
     * Whether every rib stands and every tentacle has filled its pool: the end of this stage.
     */
    public boolean isStageDone()
    {
        return ribs >= InvasionBalance.RIBS && tentacles.size() >= InvasionBalance.RIBS
                && tentacles.stream().allMatch(tentacle -> tentacle.stage() == Tentacle.Stage.DONE);
    }

    /**
     * When each pool, by its tentacle's index, may grow a bile tentacle again after one was cut down, kept here so the wait outlasts its core unloading.
     */
    Int2LongOpenHashMap regrowAt()
    {
        return regrowAt;
    }

    /**
     * A pool's bile tentacle was cut down: it waits before growing another.
     */
    void tentacleCut(int pool, long now)
    {
        regrowAt.put(pool, now + InvasionBalance.BILE_TENTACLE_REGROW);
    }

    private List<Regrow> regrowList()
    {
        var list = new ArrayList<Regrow>();
        regrowAt.int2LongEntrySet().forEach(entry -> list.add(new Regrow(entry.getIntKey(), entry.getLongValue())));
        return list;
    }

    void form(int y)
    {
        this.y = y;
    }

    void addMass(double amount)
    {
        if (Double.isFinite(amount))
            mass = Math.max(0, mass + amount);
    }

    void setMass(double mass)
    {
        if (Double.isFinite(mass))
            this.mass = Math.max(0, mass);
    }

    void setRibBlocks(int ribBlocks)
    {
        this.ribBlocks = Math.max(0, ribBlocks);
    }

    void finishRib()
    {
        ribs = Math.min(InvasionBalance.RIBS, ribs + 1);
        ribBlocks = 0;
    }

    void setFront(int front)
    {
        this.front = Math.max(0, front);
    }

    /**
     * Ribs standing, the one rising counted by how much of it stands.
     */
    public float ribsStanding(int blocksInRisingRib)
    {
        int standing = ribsUnbroken();
        if (ribs >= InvasionBalance.RIBS || blocksInRisingRib <= 0)
            return standing;
        return standing + Math.min(1, ribBlocks / (float) blocksInRisingRib);
    }
}
