package net.voxelindustry.voidheart.common.content.shores.army;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.ThroneWatch;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.shores.ShoresCoffle;
import net.voxelindustry.voidheart.common.world.shores.ShoresDroves;
import net.voxelindustry.voidheart.common.world.shores.ShoresMarch;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.SplittableRandom;
import java.util.UUID;

/**
 * Each muster's coffles: every few minutes while somebody is in its dominion and its pens have room, a line of a moored world's people roped wrist to wrist
 * comes out of a mooring's tower door, driven by Taken behind a herald down the drove road to the muster's and up it through the gatehouse, where its
 * captives are let into the pens' empty places. A world has only so many people to send ({@link MusterState#peopleLeft}), so a coffle cut short dries
 * its muster out. Its escort halts to fight, and with none left it walks on only once nobody is near; a captive freed or killed on the road never fills
 * its place. Coffles are not saved: one cut short by the server stopping is gone, its living captives given back to its world.
 */
public final class Coffles
{
    /** How often each muster asks whether to send one. */
    static final int    CHECK_EVERY   = 20;
    /** How long a coffle waits for its road's chunks to load before it is given up. */
    static final int    FORM_WAIT     = 30 * 20;
    /** How near a road's start a player keeps a coffle from forming there, so none is seen coming out of nowhere. */
    static final double FORM_UNSEEN   = 48;
    /** How long a straggler holds its coffle up before it is set in its place, once nobody is near to see. */
    static final int    STALL         = 60 * 20;
    static final double SNAP_UNSEEN   = 32;
    /** How long a blow on one of its escort halts it. */
    static final int    HALT_HURT     = 5 * 20;
    /** How near a player keeps a coffle with no escort left standing where it is. */
    static final double ALONE_HALT    = 16;
    /** How near a captive with no place left in the pens may be seen, before it goes on into the camp out of sight. */
    static final double GONE_UNSEEN   = 20;
    static final int    TICKET_RADIUS = 3;
    static final double DRIVE_SPEED   = 1.0;
    static final double LEAD_SPEED    = 1.0;
    /** How far round a pen's middle a captive whose place a newcomer takes is looked for. */
    private static final double PEN_SEARCH = 6;

    public enum Phase
    {
        FORMING,
        WALKING,
        /** At the gate with captives the pens had no room for, who go on into the camp once nobody is near. */
        ENTERING
    }

    /** A coffle on its way: its captives by their place in the line, its herald first among its drivers. */
    public static final class Coffle
    {
        final int                 dominion;
        final int                 mooring;
        final ShoresCoffle.Route  route;
        final int                 size;
        final UUID[]              captives;
        final UUID[]              drivers;
        final long                sent;
        // Where its road starts, and whether review sent it, so it forms whether or not anybody watches there
        final int[]               start;
        final boolean             review;
        double                    head;
        Phase                     phase = Phase.FORMING;
        long                      closedUp;
        final List<UUID>          entering = new ArrayList<>();

        Coffle(int dominion, int mooring, ShoresCoffle.Route route, int size, long sent, int[] start, boolean review)
        {
            this.start = start;
            this.review = review;
            this.dominion = dominion;
            this.mooring = mooring;
            this.route = route;
            this.size = size;
            this.captives = new UUID[size];
            this.drivers = new UUID[1 + ShoresCoffle.escort(size)];
            this.sent = sent;
            this.head = ShoresCoffle.length(size);
        }

        public Phase phase()
        {
            return phase;
        }

        public int mooring()
        {
            return mooring;
        }

        public int size()
        {
            return size;
        }

        public double head()
        {
            return head;
        }

        public ShoresCoffle.Route route()
        {
            return route;
        }

        public List<UUID> captives()
        {
            return Arrays.stream(captives).filter(java.util.Objects::nonNull).toList();
        }

        public List<UUID> drivers()
        {
            return Arrays.stream(drivers).filter(java.util.Objects::nonNull).toList();
        }
    }

    private static final Coffle[] COFFLES = new Coffle[VoidShores.DOMINIONS];
    /** When each muster may next send one, or {@link #UNSET} before anybody has come into its dominion. */
    private static final long[]   NEXT    = new long[VoidShores.DOMINIONS];
    private static final long     UNSET   = Long.MIN_VALUE;
    private static final SplittableRandom RANDOM = new SplittableRandom();

    static
    {
        Arrays.fill(NEXT, UNSET);
    }

    private Coffles()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(Coffles::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(Coffles::giveBackAll);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> reset());
    }

    public static void reset()
    {
        Arrays.fill(COFFLES, null);
        Arrays.fill(NEXT, UNSET);
    }

    public static @Nullable Coffle coffle(int dominion)
    {
        return COFFLES[dominion];
    }

    /** Whether a captive walks in a coffle on its way. */
    public static boolean leads(Captive captive)
    {
        var id = captive.getUUID();
        for (var coffle : COFFLES)
        {
            if (coffle == null)
                continue;
            for (var each : coffle.captives)
            {
                if (id.equals(each))
                    return true;
            }
            if (coffle.entering.contains(id))
                return true;
        }
        return false;
    }

    private static void tick(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null)
            return;
        long now = level.getGameTime();
        if (now % CHECK_EVERY == 0)
        {
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
                consider(level, dominion, now);
        }
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
        {
            var coffle = COFFLES[dominion];
            if (coffle == null)
                continue;
            if (!drive(level, coffle, now))
                COFFLES[dominion] = null;
            else if (now % 20 == 0)
                holdLoaded(level, coffle);
        }
    }

    /** Sends a dominion's coffle once it is due, while somebody in survival is in the dominion and its throne's pilgrim stands. */
    private static void consider(ServerLevel level, int dominion, long now)
    {
        if (COFFLES[dominion] != null || !anybodyIn(level, dominion))
            return;
        if (NEXT[dominion] == UNSET)
        {
            // The first comes some while after somebody first walks in, not as they arrive
            NEXT[dominion] = now + ShoresCoffle.rest(RANDOM) / 2;
            return;
        }
        if (now < NEXT[dominion] || level.getDifficulty() == Difficulty.PEACEFUL || !ThroneWatch.stands(level.getServer(), dominion))
            return;
        int sent = send(level, dominion, -1, now, false);
        // With every road's start watched it tries again shortly; otherwise it rests, sent or not
        if (sent != -2)
            NEXT[dominion] = now + ShoresCoffle.rest(RANDOM);
    }

    private static boolean anybodyIn(ServerLevel level, int dominion)
    {
        for (var player : level.players())
        {
            if (!player.isSpectator() && !player.isCreative() && VoidShores.dominionAt(player.getBlockX()) == dominion)
                return true;
        }
        return false;
    }

    /**
     * Sends a dominion's coffle from one of its moorings, or the one asked for, whose world has people left. Sent for review, it forms whether or not
     * anybody watches its road's start or the pens have room.
     *
     * @return how many captives it leads, 0 if no world has people left or the pens have no room, -1 if the dominion has no muster or a coffle is out
     *         already, -2 if somebody watches every road's start
     */
    public static int send(ServerLevel level, int dominion, int mooring, long now, boolean review)
    {
        var plan = ShoresPlan.of(level.getSeed());
        var muster = plan.muster(dominion);
        var army = plan.army(dominion);
        if (muster == null || army == null || COFFLES[dominion] != null)
            return -1;
        var state = MusterState.get(level.getServer());
        int room = state.penRoom(dominion, army.captives().size(), captive -> MusterWaves.reserves(dominion, captive));
        if (room <= 0 && !review)
            return 0;
        var open = new ArrayList<ShoresDroves.Drove>();
        boolean watched = false;
        for (var drove : plan.droves(dominion).droves())
        {
            if ((mooring >= 0 && drove.mooring() != mooring) || state.peopleLeft(dominion, drove.mooring(), drove.people()) <= 0)
                continue;
            int[] start = drove.walk().getFirst();
            if (!review && level.getNearestPlayer(start[0] + 0.5, start[1], start[2] + 0.5, FORM_UNSEEN, false) != null)
            {
                watched = true;
                continue;
            }
            open.add(drove);
        }
        if (open.isEmpty())
            return watched ? -2 : 0;
        var drove = open.get(RANDOM.nextInt(open.size()));
        int size = ShoresCoffle.captives(RANDOM, state.peopleLeft(dominion, drove.mooring(), drove.people()), review ? ShoresCoffle.CAPTIVES_MOST : room);
        if (size <= 0)
            return 0;
        state.send(dominion, drove.mooring(), size);
        var coffle = new Coffle(dominion, drove.mooring(), ShoresCoffle.route(muster, drove), size, now, drove.walk().getFirst(), review);
        COFFLES[dominion] = coffle;
        holdLoaded(level, coffle);
        return size;
    }

    /** Takes a dominion's coffle off its road at once, for review, giving its living captives back to its world. */
    public static boolean stop(ServerLevel level, int dominion)
    {
        var coffle = COFFLES[dominion];
        if (coffle == null)
            return false;
        giveBack(level, coffle);
        COFFLES[dominion] = null;
        return true;
    }

    /** Takes every coffle off its road before the world is saved, as coffles are not, giving their living captives back to their worlds. */
    private static void giveBackAll(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null)
            return;
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
        {
            if (COFFLES[dominion] != null)
                giveBack(level, COFFLES[dominion]);
            COFFLES[dominion] = null;
        }
    }

    private static void giveBack(ServerLevel level, Coffle coffle)
    {
        int living = coffle.phase == Phase.FORMING ? coffle.size : 0;
        for (var captive : captives(level, coffle))
        {
            living++;
            captive.discard();
        }
        // Those the pens had no room for were given back as they reached the gate
        for (var id : coffle.entering)
        {
            if (level.getEntity(id) instanceof Captive captive)
                captive.discard();
        }
        for (var driver : drivers(level, coffle))
            driver.discard();
        if (living > 0)
            MusterState.get(level.getServer()).send(coffle.dominion, coffle.mooring, -living);
    }

    /** Moves a coffle on a tick; false once it is over. */
    private static boolean drive(ServerLevel level, Coffle coffle, long now)
    {
        var plan = ShoresPlan.of(level.getSeed());
        var muster = plan.muster(coffle.dominion);
        if (muster == null)
            return false;
        switch (coffle.phase)
        {
            case FORMING ->
            {
                return form(level, plan, coffle, now);
            }
            case ENTERING ->
            {
                return enter(level, coffle);
            }
            default ->
            {
            }
        }
        var captives = captives(level, coffle);
        var drivers = drivers(level, coffle);
        if (captives.isEmpty())
        {
            for (var driver : drivers)
                driver.returnIn();
            return false;
        }

        boolean halted;
        if (drivers.isEmpty())
            halted = anybodyNear(level, captives, ALONE_HALT);
        else
        {
            halted = false;
            for (var driver : drivers)
            {
                halted |= driver.getTarget() != null || driver.getLastHurtByMob() != null && driver.tickCount - driver.getLastHurtByMobTimestamp() < HALT_HURT;
                halted |= driver instanceof Herald herald && herald.winding() > 0;
            }
        }

        double lag = 0;
        for (int index = 0; index < coffle.captives.length; index++)
        {
            if (entity(level, coffle.captives[index]) instanceof Captive captive)
                lag = Math.max(lag, flat(captive, place(plan, coffle, ShoresCoffle.captiveBehind(index), 0)));
        }
        for (int index = 0; index < coffle.drivers.length; index++)
        {
            if (entity(level, coffle.drivers[index]) instanceof ArmyMob driver && driver.getTarget() == null)
                lag = Math.max(lag, flat(driver, driverPlace(plan, coffle, index)));
        }
        if (!halted)
            coffle.head = ShoresCoffle.advance(coffle.head, coffle.route.length(), lag);
        if (halted || lag <= ShoresMarch.STRAGGLE)
            coffle.closedUp = now;
        boolean stalled = now - coffle.closedUp > STALL;

        for (int index = 0; index < coffle.captives.length; index++)
        {
            if (!(entity(level, coffle.captives[index]) instanceof Captive captive))
                continue;
            var place = place(plan, coffle, ShoresCoffle.captiveBehind(index), 0);
            if (stalled)
                snapIfUnseen(level, captive, place);
            captive.lead(place, LEAD_SPEED);
        }
        for (int index = 0; index < coffle.drivers.length; index++)
        {
            if (!(entity(level, coffle.drivers[index]) instanceof ArmyMob driver))
                continue;
            var place = driverPlace(plan, coffle, index);
            if (stalled && driver.getTarget() == null)
                snapIfUnseen(level, driver, place);
            driver.order(place, DRIVE_SPEED);
        }
        if (stalled)
            coffle.closedUp = now;

        if (coffle.head >= coffle.route.length() - 1e-6 && lag <= ShoresMarch.STRAGGLE && !halted)
            return arrive(level, plan, coffle, captives, drivers);
        return true;
    }

    /** Stands the coffle up at its road's start once its chunks are loaded, or gives it up and its people back to its world if they never are. */
    private static boolean form(ServerLevel level, ShoresPlan plan, Coffle coffle, long now)
    {
        if (now - coffle.sent > FORM_WAIT)
        {
            MusterState.get(level.getServer()).send(coffle.dominion, coffle.mooring, -coffle.size);
            return false;
        }
        for (int index = 0; index < coffle.size; index++)
        {
            if (!level.isPositionEntityTicking(BlockPos.containing(place(plan, coffle, ShoresCoffle.captiveBehind(index), 0))))
                return true;
        }
        for (int index = 0; index < coffle.drivers.length; index++)
        {
            if (!level.isPositionEntityTicking(BlockPos.containing(driverPlace(plan, coffle, index))))
                return true;
        }
        // Somebody come near its road's start while its chunks loaded: it waits for them to go, as long as it would for the chunks
        if (!coffle.review && level.getNearestPlayer(coffle.start[0] + 0.5, coffle.start[1], coffle.start[2] + 0.5, FORM_UNSEEN, false) != null)
            return true;
        var muster = plan.muster(coffle.dominion);
        var moored = plan.moorings(coffle.dominion).moorings().get(coffle.mooring).world();
        var origin = moored == null ? TakenOrigin.OVERWORLD : TakenOrigin.ofWreck(moored);
        var gate = MusterWaves.gate(muster);
        float yaw = heading(coffle);

        Captive ahead = null;
        for (int index = 0; index < coffle.size; index++)
        {
            var captive = VoidHeartEntities.CAPTIVE.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (captive == null)
                continue;
            var place = place(plan, coffle, ShoresCoffle.captiveBehind(index), 0);
            stand(captive, place, yaw);
            captive.setOrigin(origin);
            captive.coffle();
            captive.ropeTo(ahead);
            captive.lead(place, LEAD_SPEED);
            coffle.captives[index] = captive.getUUID();
            level.addFreshEntity(captive);
            ahead = captive;
        }
        for (int index = 0; index < coffle.drivers.length; index++)
        {
            ArmyMob driver = index == 0 ? VoidHeartEntities.HERALD.create(level, EntitySpawnReason.MOB_SUMMONED)
                    : VoidHeartEntities.TAKEN.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (driver == null)
                continue;
            var place = driverPlace(plan, coffle, index);
            stand(driver, place, yaw);
            driver.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(place)), EntitySpawnReason.MOB_SUMMONED, null);
            if (driver instanceof Herald herald)
                herald.serve(coffle.dominion);
            driver.sendOut(gate);
            driver.order(place, DRIVE_SPEED);
            coffle.drivers[index] = driver.getUUID();
            level.addFreshEntity(driver);
        }
        coffle.phase = Phase.WALKING;
        coffle.closedUp = now;
        return true;
    }

    private static void stand(Mob mob, Vec3 place, float yaw)
    {
        mob.snapTo(place.x, place.y, place.z, yaw, 0);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setPersistenceRequired();
    }

    /**
     * Lets its captives into the pens' empty places at the gate, the lowest numbered first, each walking to its place, and sends its escort back in. Any
     * the pens have no room for go on into the camp once nobody is near.
     */
    private static boolean arrive(ServerLevel level, ShoresPlan plan, Coffle coffle, List<Captive> captives, List<ArmyMob> drivers)
    {
        var muster = plan.muster(coffle.dominion);
        var army = plan.army(coffle.dominion);
        var state = MusterState.get(level.getServer());
        var places = state.refill(coffle.dominion, captives.size(), army.captives().size(), captive -> MusterWaves.reserves(coffle.dominion, captive));
        for (int index = 0; index < captives.size(); index++)
        {
            var captive = captives.get(index);
            if (index >= places.size())
            {
                captive.ropeTo(null);
                coffle.entering.add(captive.getUUID());
                continue;
            }
            int number = places.get(index);
            var held = army.captives().get(number);
            int[] pit = muster.pits().get(held.pit());
            var pen = new BlockPos(pit[0], pit[1], pit[2]);
            // One the kilns took from this place may wait in the pen to go unseen: the newcomer takes its place
            for (var old : level.getEntitiesOfClass(Captive.class, new AABB(pen).inflate(PEN_SEARCH),
                    each -> each != captive && each.dominion() == coffle.dominion && each.captive() == number))
                old.discard();
            captive.settle(coffle.dominion, number, pen, new Vec3(held.x() + 0.5, held.y(), held.z() + 0.5));
        }
        for (var driver : drivers)
            driver.returnIn();
        Arrays.fill(coffle.captives, null);
        if (coffle.entering.isEmpty())
            return false;
        state.send(coffle.dominion, coffle.mooring, -coffle.entering.size());
        coffle.phase = Phase.ENTERING;
        return true;
    }

    /** Lets the captives the pens had no room for go on into the camp, each once nobody is near to see it. */
    private static boolean enter(ServerLevel level, Coffle coffle)
    {
        coffle.entering.removeIf(id ->
        {
            if (!(level.getEntity(id) instanceof Captive captive) || !captive.isAlive())
                return true;
            captive.lead(null, LEAD_SPEED);
            if (level.getNearestPlayer(captive, GONE_UNSEEN) != null)
                return false;
            captive.discard();
            return true;
        });
        return !coffle.entering.isEmpty();
    }

    private static Vec3 place(ShoresPlan plan, Coffle coffle, double behind, double side)
    {
        var at = ShoresCoffle.place(plan, coffle.route, coffle.head, behind, side);
        return new Vec3(at[0], at[1], at[2]);
    }

    /** Where a driver walks: the herald at the head, the Taken flanking and behind. */
    private static Vec3 driverPlace(ShoresPlan plan, Coffle coffle, int index)
    {
        if (index == 0)
            return place(plan, coffle, 0, 0);
        var driver = ShoresCoffle.driver(index - 1, coffle.drivers.length - 1, coffle.size);
        return place(plan, coffle, driver[0], driver[1]);
    }

    /** Which way its head faces, along its road. */
    private static float heading(Coffle coffle)
    {
        var at = coffle.route.at(coffle.head);
        var back = coffle.route.at(coffle.head - 1);
        return (float) (Mth.atan2(at[2] - back[2], at[0] - back[0]) * Mth.RAD_TO_DEG) - 90;
    }

    private static double flat(Mob mob, Vec3 place)
    {
        return Math.hypot(mob.getX() - place.x, mob.getZ() - place.z);
    }

    private static void snapIfUnseen(ServerLevel level, Mob mob, Vec3 place)
    {
        if (flat(mob, place) > ShoresMarch.STRAGGLE && level.getNearestPlayer(mob, SNAP_UNSEEN) == null)
        {
            mob.snapTo(place.x, place.y, place.z, mob.getYRot(), 0);
            mob.getNavigation().stop();
        }
    }

    private static boolean anybodyNear(ServerLevel level, List<Captive> captives, double within)
    {
        for (var captive : captives)
        {
            var player = level.getNearestPlayer(captive, within);
            if (player != null && !player.isSpectator())
                return true;
        }
        return false;
    }

    /** Its captives still about, forgetting the places of those gone. */
    private static List<Captive> captives(ServerLevel level, Coffle coffle)
    {
        var found = new ArrayList<Captive>();
        for (int index = 0; index < coffle.captives.length; index++)
        {
            var id = coffle.captives[index];
            if (id == null)
                continue;
            if (level.getEntity(id) instanceof Captive captive && captive.isAlive())
                found.add(captive);
            else
                coffle.captives[index] = null;
        }
        return found;
    }

    private static List<ArmyMob> drivers(ServerLevel level, Coffle coffle)
    {
        var found = new ArrayList<ArmyMob>();
        for (int index = 0; index < coffle.drivers.length; index++)
        {
            var id = coffle.drivers[index];
            if (id == null)
                continue;
            if (level.getEntity(id) instanceof ArmyMob driver && driver.isAlive())
                found.add(driver);
            else
                coffle.drivers[index] = null;
        }
        return found;
    }

    /** Keeps the chunks the coffle stands in loaded and ticking a while longer: its road's start while it forms, then each of its own. */
    private static void holdLoaded(ServerLevel level, Coffle coffle)
    {
        var plan = ShoresPlan.of(level.getSeed());
        var chunks = new HashSet<ChunkPos>();
        if (coffle.phase == Phase.FORMING)
        {
            for (int index = 0; index < coffle.size; index++)
                chunks.add(chunkOf(place(plan, coffle, ShoresCoffle.captiveBehind(index), 0)));
            for (int index = 0; index < coffle.drivers.length; index++)
                chunks.add(chunkOf(driverPlace(plan, coffle, index)));
        }
        else
        {
            for (var captive : captives(level, coffle))
                chunks.add(captive.chunkPosition());
            for (var driver : drivers(level, coffle))
                chunks.add(driver.chunkPosition());
            chunks.add(chunkOf(place(plan, coffle, 0, 0)));
        }
        for (var chunk : chunks)
            level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, chunk, TICKET_RADIUS);
    }

    private static ChunkPos chunkOf(Vec3 place)
    {
        return new ChunkPos(Mth.floor(place.x) >> 4, Mth.floor(place.z) >> 4);
    }

    /** How many people of a dominion's mooring's world are on the road in its coffle now. */
    public static int onTheRoad(ServerLevel level, int dominion)
    {
        var coffle = COFFLES[dominion];
        return coffle == null ? 0 : coffle.phase == Phase.FORMING ? coffle.size : captives(level, coffle).size();
    }

    private static @Nullable Entity entity(ServerLevel level, @Nullable UUID id)
    {
        return id == null ? null : level.getEntity(id);
    }
}
