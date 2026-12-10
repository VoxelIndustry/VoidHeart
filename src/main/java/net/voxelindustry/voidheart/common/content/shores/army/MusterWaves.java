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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.ThroneWatch;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.shores.ShoresArmy;
import net.voxelindustry.voidheart.common.world.shores.ShoresMarch;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/**
 * Each muster's answer to its throne seeing someone outside its camp: a wave of Taken made in its kilns from captives out of its pens, as many as its
 * standing kilns and its pens allow ({@link ShoresArmy#waveSize}). The wave forms in two files on the drill yard, marches down the road and out of the
 * gatehouse as one column by {@link ShoresMarch}, breaks up round where they were seen and hunts there; once it has found nobody for a while, each of its
 * Taken walks back in at the gate on its own. A herald's call sends one sooner, and to someone inside the camp too. The chunks it marches through are
 * kept loaded while it goes. A muster sends one wave at a time, and rests between them. Waves are not saved: one cut short by the server stopping walks
 * back in, or gives its captives back if still forming.
 */
public final class MusterWaves
{
    /** How long a muster rests after sending a wave before it answers another sighting. */
    public static final int WAVE_EVERY   = 3 * 60 * 20;
    /** How long a muster rests after a wave before a herald's call sends another. */
    public static final int CALLED_REST  = 60 * 20;
    /** How long a wave waits for the drill yard's chunks to load before it is given up. */
    static final int        FORM_WAIT    = 30 * 20;
    static final int        MARCH_WAIT   = 30 * 20;
    /** The longest a wave takes to spread round a sighting before it hunts wherever it stands. */
    static final int        SPREAD_TIME  = 40 * 20;
    /** How long a wave hunts after it last had anyone to fight. */
    public static final int HUNT_TIME    = 90 * 20;
    static final int        HUNT_RADIUS  = 16;
    /** How far inside the gatehouse its Taken go back in. */
    static final int        GATE_IN      = 6;
    // So the chunks round each of its Taken tick their entities too, and one stepping over a chunk's edge walks on
    static final int        TICKET_RADIUS = 3;
    static final double     MARCH_SPEED  = 1.0;
    static final double     SPREAD_SPEED = 1.1;
    /** How near its place round the sighting a Taken counts as there. */
    static final double     SPREAD_THERE = 3;
    /** How big a wave must be to march behind a standard bearer. */
    public static final int STANDARD_FROM = 6;
    /** How big a wave must be to bring a novice at its tail. */
    public static final int NOVICE_FROM = 9;

    public enum Phase
    {
        FORMING,
        MARCHING,
        SPREADING,
        HUNTING
    }

    /** A wave out of a muster, its Taken by their place in the column, a place left empty once its Taken is gone. */
    public static final class Wave
    {
        final int          dominion;
        final Vec3         sighting;
        final int          size;
        final UUID[]       members;
        final long         sent;
        final List<Integer> reserved;
        final long         restedSince;
        double             head;
        double             stop;
        Phase              phase = Phase.FORMING;
        long               since;
        long               closedUp;
        long               lastFight;
        @Nullable Vec3     huntAt;
        /** Whether it was called to someone inside its own camp, so it spreads over the camp's floor rather than the land's. */
        boolean            inCamp;

        Wave(int dominion, Vec3 sighting, int size, long sent, List<Integer> reserved, long restedSince)
        {
            this.dominion = dominion;
            this.sighting = sighting;
            this.size = size;
            this.members = new UUID[size];
            this.sent = sent;
            this.reserved = new ArrayList<>(reserved);
            this.restedSince = restedSince;
            this.since = sent;
        }

        public Phase phase()
        {
            return phase;
        }

        public int size()
        {
            return size;
        }

        public List<UUID> members()
        {
            return Arrays.stream(members).filter(java.util.Objects::nonNull).toList();
        }

        public double head()
        {
            return head;
        }

        /** Where the column's head stops, a depth inland. */
        public double stop()
        {
            return stop;
        }
    }

    private static final Wave[] WAVES    = new Wave[VoidShores.DOMINIONS];
    /** The last sighting each muster has answered, or let pass. */
    private static final long[] ANSWERED = new long[VoidShores.DOMINIONS];

    static
    {
        Arrays.fill(ANSWERED, Long.MIN_VALUE);
    }

    private MusterWaves()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(MusterWaves::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(MusterWaves::giveBackForming);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> reset());
    }

    /** Puts the captives of every wave still forming back in their pens before the world is saved, as a wave that never forms gives them back. */
    private static void giveBackForming(MinecraftServer server)
    {
        var state = MusterState.get(server);
        for (var wave : WAVES)
        {
            if (wave != null && wave.phase == Phase.FORMING)
                state.giveBack(wave.dominion, wave.reserved, wave.restedSince);
        }
    }

    public static void reset()
    {
        Arrays.fill(WAVES, null);
        Arrays.fill(ANSWERED, Long.MIN_VALUE);
    }

    public static @Nullable Wave wave(int dominion)
    {
        return WAVES[dominion];
    }

    public static boolean reserves(int dominion, int captive)
    {
        var wave = WAVES[dominion];
        return wave != null && wave.phase == Phase.FORMING && wave.reserved.contains(captive);
    }

    public static void unreserve(int dominion, int captive)
    {
        var wave = WAVES[dominion];
        if (wave != null && wave.phase == Phase.FORMING)
            wave.reserved.remove(Integer.valueOf(captive));
    }

    private static void tick(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null)
            return;
        long now = level.getGameTime();
        if (now % 20 == 0)
        {
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
                answer(level, dominion, now);
        }
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
        {
            var wave = WAVES[dominion];
            if (wave == null)
                continue;
            if (!drive(level, wave, now))
                WAVES[dominion] = null;
            else if (now % 20 == 0)
                holdLoaded(level, wave);
        }
    }

    /** Sends a wave to a dominion's newest sighting, if it is one its muster answers and the muster is rested. */
    private static void answer(ServerLevel level, int dominion, long now)
    {
        var sighting = ThroneWatch.lastSighting(dominion);
        if (sighting == null || sighting.time() <= ANSWERED[dominion] || WAVES[dominion] != null)
            return;
        ANSWERED[dominion] = sighting.time();
        if (level.getDifficulty() == Difficulty.PEACEFUL || !ThroneWatch.stands(level.getServer(), dominion) || now - MusterState.get(level.getServer()).lastWave(dominion) < WAVE_EVERY)
            return;
        var muster = ShoresPlan.of(level.getSeed()).muster(dominion);
        if (muster == null || !ShoresMarch.answers(muster, sighting.at().getX() + 0.5, -sighting.at().getZ() - 0.5))
            return;
        send(level, dominion, Vec3.atBottomCenterOf(sighting.at()), now);
    }

    /**
     * Sends a dominion's muster's wave toward a place now, whether or not it is rested, unless one is out already. Its captives are taken to the kilns
     * at once.
     *
     * @return how many Taken it sends, 0 if its kilns are broken or its pens empty, -1 if it has no muster or a wave is already out
     */
    public static int send(ServerLevel level, int dominion, Vec3 toward, long now)
    {
        var plan = ShoresPlan.of(level.getSeed());
        var muster = plan.muster(dominion);
        var army = plan.army(dominion);
        if (muster == null || army == null || WAVES[dominion] != null)
            return -1;
        var state = MusterState.get(level.getServer());
        int captives = army.captives().size();
        int size = ShoresArmy.waveSize(state.kilnsStanding(dominion), state.captivesLeft(dominion, captives));
        if (size <= 0)
            return 0;
        long restedSince = state.lastWave(dominion);
        var reserved = state.take(dominion, size, captives);
        state.waveSent(dominion, now);

        var wave = new Wave(dominion, toward, size, now, reserved, restedSince);
        wave.head = ShoresMarch.formingHead(muster);
        wave.stop = ShoresMarch.headStop(muster, toward.x, -toward.z, tideLine(level, now));
        wave.inCamp = ShoresMarch.inCamp(muster, toward.x, -toward.z);
        WAVES[dominion] = wave;
        var kilns = muster.kilns();
        for (int kiln = 0; kiln < kilns.size(); kiln++)
        {
            var pos = new BlockPos(kilns.get(kiln)[0], kilns.get(kiln)[1], kilns.get(kiln)[2]);
            if (state.kilnStands(dominion, kiln) && level.isLoaded(pos))
                KilnCrucibleBlock.fire(level, pos);
        }
        holdLoaded(level, wave);
        return size;
    }

    /**
     * A herald's call to its muster: sends the wave toward someone it saw, wherever seaward of the camp's north end, inside the camp or out, once the muster
     * has rested {@link #CALLED_REST} since its last wave.
     *
     * @return how many Taken it sends, 0 if its kilns are broken or its pens empty, -1 if the muster does not heed the call
     */
    public static int call(ServerLevel level, int dominion, Vec3 toward, long now)
    {
        if (level.getDifficulty() == Difficulty.PEACEFUL || !ThroneWatch.stands(level.getServer(), dominion) || !ShoresMarch.heeds(-toward.z)
                || now - MusterState.get(level.getServer()).lastWave(dominion) < CALLED_REST)
            return -1;
        return send(level, dominion, toward, now);
    }

    /** Calls a dominion's wave back, for review: its Taken make for its gate at once. */
    public static void recall(ServerLevel level, int dominion)
    {
        var wave = WAVES[dominion];
        if (wave == null)
            return;
        for (var taken : members(level, wave))
            taken.returnIn();
        WAVES[dominion] = null;
    }

    private static double tideLine(ServerLevel level, long now)
    {
        return ShoresTide.line(now + ShoresClocks.get(level.getServer()).tideShift());
    }

    /** Moves a wave on a tick; false once it is over. */
    private static boolean drive(ServerLevel level, Wave wave, long now)
    {
        var muster = ShoresPlan.of(level.getSeed()).muster(wave.dominion);
        if (muster == null)
            return false;
        if (wave.phase == Phase.FORMING)
            return form(level, muster, wave, now);

        var members = members(level, wave);
        if (members.isEmpty())
            return false;
        double line = tideLine(level, now);
        switch (wave.phase)
        {
            case MARCHING -> march(muster, wave, members, line, now);
            case SPREADING -> spread(level, muster, wave, members, line, now);
            case HUNTING ->
            {
                boolean fighting = false;
                for (var taken : members)
                {
                    taken.order(null, MARCH_SPEED);
                    fighting |= taken.getTarget() != null;
                }
                if (fighting)
                    wave.lastFight = now;
                if (now - wave.lastFight > HUNT_TIME)
                {
                    for (var taken : members)
                        taken.returnIn();
                    return false;
                }
            }
            default ->
            {
            }
        }
        return true;
    }

    /** Stands the wave up in the drill yard once its chunks are loaded, or gives it up and its captives back to the pens if they never are. */
    private static boolean form(ServerLevel level, ShoresMuster muster, Wave wave, long now)
    {
        if (now - wave.sent > FORM_WAIT)
        {
            MusterState.get(level.getServer()).giveBack(wave.dominion, wave.reserved, wave.restedSince);
            return false;
        }
        for (int member = 0; member < wave.size; member++)
        {
            var place = ShoresMarch.place(muster, member, wave.head);
            if (!level.isPositionEntityTicking(BlockPos.containing(place[0], place[1], place[2])))
                return true;
        }
        var gate = gate(muster);
        for (int member = 0; member < wave.size; member++)
        {
            var place = ShoresMarch.place(muster, member, wave.head);
            // A wave big enough marches behind a standard bearer at its head, and a bigger one with a novice at its tail
            ArmyMob taken = member == 0 && wave.size >= STANDARD_FROM ? VoidHeartEntities.STANDARD.create(level, EntitySpawnReason.MOB_SUMMONED)
                    : member == wave.size - 1 && wave.size >= NOVICE_FROM ? VoidHeartEntities.NOVICE.create(level, EntitySpawnReason.MOB_SUMMONED)
                    : VoidHeartEntities.TAKEN.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (taken == null)
                continue;
            var pos = BlockPos.containing(place[0], place[1], place[2]);
            taken.snapTo(place[0], place[1], place[2], ShoresArmy.FACING_SEAWARD, 0);
            taken.setYHeadRot(ShoresArmy.FACING_SEAWARD);
            taken.setYBodyRot(ShoresArmy.FACING_SEAWARD);
            taken.setPersistenceRequired();
            taken.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.MOB_SUMMONED, null);
            taken.sendOut(gate);
            taken.order(new Vec3(place[0], place[1], place[2]), MARCH_SPEED);
            level.addFreshEntity(taken);
            wave.members[member] = taken.getUUID();
        }
        wave.phase = Phase.MARCHING;
        wave.since = now;
        wave.closedUp = now;
        return true;
    }

    /** Steps the column's head on while its ranks keep up, and breaks it up once it is as near the sighting as the road goes or a straggler stalls it. */
    private static void march(ShoresMuster muster, Wave wave, List<ArmyMob> members, double line, long now)
    {
        wave.stop = Math.max(wave.stop, ShoresMarch.clearOfTide(wave.stop, line));
        double lag = 0;
        for (var taken : members)
        {
            if (taken.getTarget() != null)
                continue;
            int member = indexOf(wave, taken);
            var place = ShoresMarch.place(muster, member, wave.head);
            lag = Math.max(lag, Math.hypot(taken.getX() - place[0], taken.getZ() - place[2]));
        }
        wave.head = ShoresMarch.advance(wave.head, wave.stop, lag);
        for (var taken : members)
        {
            var place = ShoresMarch.place(muster, indexOf(wave, taken), wave.head);
            taken.order(new Vec3(place[0], place[1], place[2]), MARCH_SPEED);
        }
        if (lag <= ShoresMarch.STRAGGLE)
            wave.closedUp = now;
        if ((Math.abs(wave.head - wave.stop) < 1e-6 && lag <= ShoresMarch.STRAGGLE) || now - wave.closedUp > MARCH_WAIT)
        {
            wave.phase = Phase.SPREADING;
            wave.since = now;
        }
    }

    /** Sends each Taken to its place round the sighting, then sets them hunting once they are there. */
    private static void spread(ServerLevel level, ShoresMuster muster, Wave wave, List<ArmyMob> members, double line, long now)
    {
        boolean there = true;
        for (var taken : members)
        {
            var spot = ShoresMarch.spread(indexOf(wave, taken), wave.size, wave.sighting.x, -wave.sighting.z, line);
            int x = Mth.floor(spot[0]);
            int z = Mth.floor(-spot[1]);
            var to = new Vec3(spot[0], floor(level, muster, wave, x, z), -spot[1]);
            taken.order(to, SPREAD_SPEED);
            there &= taken.getTarget() != null || Math.hypot(taken.getX() - to.x, taken.getZ() - to.z) < SPREAD_THERE;
        }
        if (!there && now - wave.since < SPREAD_TIME)
            return;
        int x = Mth.floor(wave.sighting.x);
        int z = Mth.floor(-ShoresMarch.clearOfTide(-wave.sighting.z, line));
        var centre = new BlockPos(x, floor(level, muster, wave, x, z), z);
        wave.huntAt = Vec3.atBottomCenterOf(centre);
        for (var taken : members)
        {
            taken.order(null, MARCH_SPEED);
            taken.setHomeTo(centre, HUNT_RADIUS);
        }
        wave.phase = Phase.HUNTING;
        wave.since = now;
        wave.lastFight = now;
    }

    /** The height feet stand at for a wave's place: the land's top, or inside the camp the floor of its terrace, under the barracks' and kilns' roofs. */
    private static int floor(ServerLevel level, ShoresMuster muster, Wave wave, int x, int z)
    {
        if (wave.inCamp && ShoresMarch.inCamp(muster, x + 0.5, -z - 0.5))
            return muster.levelAt(-z);
        return level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
    }

    /** Where a muster's wave goes back in: on the road just inside its gatehouse. */
    public static BlockPos gate(ShoresMuster muster)
    {
        int inland = ShoresMuster.CAMP_START + GATE_IN;
        return new BlockPos(muster.axis(), muster.floorAt(inland), -inland);
    }

    private static int indexOf(Wave wave, ArmyMob taken)
    {
        var id = taken.getUUID();
        for (int member = 0; member < wave.members.length; member++)
        {
            if (id.equals(wave.members[member]))
                return member;
        }
        return 0;
    }

    /** The wave's Taken still about, forgetting the places of those gone. */
    private static List<ArmyMob> members(ServerLevel level, Wave wave)
    {
        var found = new ArrayList<ArmyMob>();
        for (int member = 0; member < wave.members.length; member++)
        {
            var id = wave.members[member];
            if (id == null)
                continue;
            if (level.getEntity(id) instanceof ArmyMob taken && taken.isAlive())
                found.add(taken);
            else
                wave.members[member] = null;
        }
        return found;
    }

    /** Keeps the chunks the wave stands in loaded and ticking a while longer: the drill yard while it forms, then each of its Taken's. */
    private static void holdLoaded(ServerLevel level, Wave wave)
    {
        var chunks = new HashSet<ChunkPos>();
        if (wave.phase == Phase.FORMING)
        {
            var muster = ShoresPlan.of(level.getSeed()).muster(wave.dominion);
            if (muster == null)
                return;
            for (int member = 0; member < wave.size; member++)
            {
                var place = ShoresMarch.place(muster, member, wave.head);
                chunks.add(new ChunkPos(Mth.floor(place[0]) >> 4, Mth.floor(place[2]) >> 4));
            }
        }
        else
        {
            for (var taken : members(level, wave))
                chunks.add(taken.chunkPosition());
        }
        for (var chunk : chunks)
            level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, chunk, TICKET_RADIUS);
    }
}
