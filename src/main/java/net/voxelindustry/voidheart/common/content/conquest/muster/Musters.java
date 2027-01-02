package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreDrumTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.Soldier;
import net.voxelindustry.voidheart.common.content.conquest.factory.Soldier.Bearing;
import net.voxelindustry.voidheart.common.content.conquest.muster.MarchWay.Way;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterSquad.Member;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterSquad.Phase;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.MusterDrill;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Runs a level's squads each tick: has their soldiers drill, leave their ranks and march, and stands bodies and skulls up wherever they are missing. */
public final class Musters
{
    /** How high over the ground a skull leads, or over the tallest behind it, and how high it lies on its perch. */
    private static final double LEADS_OVER = 2.5, HEADROOM = 0.5;
    public static final  double PERCHED    = 2;
    /** How near a mark the way on from it is looked for, how far ahead the ground is watched, and how near another squad may stand. */
    private static final double NEARS = 2, WATCHES = 5, APART = 3.2, HIGHER = 3;
    private static final int    WATCH_EVERY = 10, LOOKS_AGAIN = 20, LOOKS_AT_LAST = 160;
    private static final int    ASTRAY = 100, BEAT = 20, PRUNES_EVERY = 100;
    private static final double DRILLS_AT = 0.055, HURRIES = 1.7;
    /** How near their place somebody must be to drill. */
    private static final double DRILLS_WITHIN = 3;
    private static final double CREDITED = 32;
    private static final EntityDimensions SMALLEST = EntityDimensions.fixed(0.6F, 1.3F);

    private Musters()
    {
    }

    public static void tick(ServerLevel level)
    {
        var state = MusterState.of(level);
        for (var squad : state.squads())
        {
            squad.since++;
            switch (squad.phase)
            {
                case GATHERING ->
                {
                    if (level.isLoaded(squad.perch) && !(level.getBlockEntity(squad.perch) instanceof PerchTile))
                        abandon(level, state, squad);
                }
                case LEAVING -> leave(level, squad);
                case MARCHING -> march(level, state, squad);
            }
            if (state.squad(squad.id) != null && squad.members.isEmpty() && squad.phase != Phase.GATHERING)
                disband(level, state, squad);
            if (state.squad(squad.id) == null)
            {
                fall(level, squad);
                continue;
            }
            order(level, squad);
            lead(level, squad);
            state.setDirty();
        }
        if (level.getGameTime() % PRUNES_EVERY == 0)
            prune(level, state);
        state.sights().tick(level, state);
    }

    // Leaving ---------------------------------------------------------------------------------------------------------

    private static void leave(ServerLevel level, MusterSquad squad)
    {
        if (Departure.beats(squad.since))
            drum(level, Vec3.atBottomCenterOf(squad.perch));
        if (squad.since < Departure.MARCH)
            return;
        squad.phase = Phase.MARCHING;
        squad.trail = formed(level, squad);
        squad.gone = 0;
        Milestone.CONQUEST_SQUAD.reachNear(level, Vec3.atBottomCenterOf(squad.perch), CREDITED);
    }

    /** The way through the middle of its ranks, up to where its head forms. */
    static Trail formed(ServerLevel level, MusterSquad squad)
    {
        var ground = new LevelGround(level, SMALLEST);
        double head = MusterRanks.formsAt(squad.size(), squad.outward), back = squad.outward ? -1 : 1;
        int steps = Mth.ceil((MusterRanks.ahead(MusterBalance.GREATER - 1) + MusterRanks.LEADS) / MarchWay.STEP);
        var points = new ArrayList<MarchWay.Point>();
        double y = squad.members.values().stream().findFirst().map(member -> member.post.y).orElse((double) squad.perch.getY());
        for (int step = steps; step >= 0; step--)
        {
            var at = MusterRanks.along(squad.perch, squad.front, head + back * step * MarchWay.STEP);
            double stands = ground.stand(at.x, at.z, y);
            y = Double.isNaN(stands) ? y : stands;
            points.add(new MarchWay.Point(new Vec3(at.x, y, at.z), true));
        }
        return new Trail(points, steps * MarchWay.STEP);
    }

    /** The way from a place to a mark for a squad's largest, and why there is none. */
    record Found(@Nullable Way way, Wait why)
    {
    }

    static Found way(ServerLevel level, EntityDimensions body, Vec3 from, Vec3 end)
    {
        var ground = new LevelGround(level, body);
        var way = MarchWay.find(ground, body.width(), from, end);
        if (way.whole())
            return new Found(way, Wait.NOTHING);
        if (ground.strayed())
            return new Found(null, Wait.UNLOADED);
        boolean fits = body.width() > SMALLEST.width() && MarchWay.find(new LevelGround(level, SMALLEST), SMALLEST.width(), from, end).whole();
        return new Found(null, fits ? Wait.TIGHT : Wait.BLOCKED);
    }

    // Marching --------------------------------------------------------------------------------------------------------

    private static void march(ServerLevel level, MusterState state, MusterSquad squad)
    {
        squad.wait = squad.crossing == null ? halt(level, state, squad, squad.trail) : Crossings.go(level, state, squad, squad.trail);
        if (squad.wait != Wait.NOTHING)
            return;
        squad.gone += squad.trail.step(Trail.PACE);
        if (level.getGameTime() % BEAT == 0)
            drum(level, squad.trail.head());
    }

    private static Wait halt(ServerLevel level, MusterState state, MusterSquad squad, Trail trail)
    {
        if (!level.isPositionEntityTicking(BlockPos.containing(trail.head())))
            return Wait.UNLOADED;
        long now = level.getGameTime();
        var roads = state.roads();
        // The mark it last came by may be gone, but the one it goes to still stands
        var toward = roads.has(squad.last) ? roads.next(squad.last) : squad.toward != null && roads.has(squad.toward) ? squad.toward : null;
        if (!Objects.equals(toward, squad.toward))
        {
            squad.toward = toward;
            squad.led = false;
            squad.looksAgain = now;
        }
        if (squad.led && trail.left() < NEARS)
        {
            var after = roads.next(toward);
            var on = after == null || now < squad.looksAgain ? null : look(level, squad, trail.end(), Vec3.atBottomCenterOf(after));
            if (on != null && on.way() != null)
            {
                trail.append(on.way().points());
                pass(squad, after);
            }
            else if (trail.left() < 1e-3)
            {
                pass(squad, after);
                squad.led = false;
            }
        }
        if (squad.toward == null)
            return Crossings.come(level, state, squad, trail);
        if (squad.led && now % WATCH_EVERY == 0 && !open(level, squad, trail))
        {
            squad.led = false;
            squad.looksAgain = now;
        }
        if (!squad.led)
        {
            if (now < squad.looksAgain)
                return squad.wait;
            var found = look(level, squad, trail.head(), Vec3.atBottomCenterOf(squad.toward));
            if (found.way() == null)
                return found.why();
            trail.lead(found.way().points());
            squad.led = true;
        }
        return held(level, state, squad, trail);
    }

    /** Whether it has to wait for others, before it or its own. */
    static Wait held(ServerLevel level, MusterState state, MusterSquad squad, Trail trail)
    {
        if (level.getGameTime() % WATCH_EVERY == squad.id % WATCH_EVERY)
            squad.behind = ahead(state, squad, trail);
        if (squad.behind >= 0)
            return Wait.AHEAD;
        return squad.members.values().stream().anyMatch(member -> member.astray > 0) ? Wait.STRAGGLERS : Wait.NOTHING;
    }

    private static void pass(MusterSquad squad, @Nullable BlockPos after)
    {
        squad.last = squad.toward;
        squad.toward = after;
    }

    /** Looks for a way, each time later after the last if there was none. */
    static Found look(ServerLevel level, MusterSquad squad, Vec3 from, Vec3 to)
    {
        var found = way(level, squad.largest(), from, to);
        squad.looked = found.way() == null ? squad.looked + 1 : 0;
        squad.looksAgain = level.getGameTime() + (found.way() == null ? Math.min(LOOKS_AT_LAST, LOOKS_AGAIN << Math.min(4, squad.looked)) : 0);
        return found;
    }

    /** Whether the ground just ahead is still as it was when its way was found. */
    private static boolean open(ServerLevel level, MusterSquad squad, Trail trail)
    {
        var ground = new LevelGround(level, squad.largest());
        double y = trail.head().y;
        for (var point : trail.ahead(WATCHES))
        {
            y = ground.stand(point.at().x, point.at().z, y);
            if (Double.isNaN(y))
                return ground.strayed();
        }
        return true;
    }

    /** Which squad stands before it, or -1. Of two in each other's way the one raised first goes on. */
    private static int ahead(MusterState state, MusterSquad squad, Trail trail)
    {
        var head = trail.head();
        var way = trail.way(0);
        for (var other : state.squads())
        {
            if (other == squad || other.behind == squad.id && squad.id < other.id)
                continue;
            for (var at : other.spots().values())
            {
                var off = at.subtract(head);
                if (Math.abs(off.y) < HIGHER && off.horizontalDistance() < APART && off.x * way.x + off.z * way.z > 0)
                    return other.id;
            }
        }
        return -1;
    }

    /** Whether another squad stands in the ranks before a perch or where a column forms up out of them. */
    static boolean crowded(MusterState state, BlockPos perch)
    {
        return state.squads().stream().anyMatch(other -> other.perch.equals(perch) && other.inRanks());
    }

    // Its soldiers ----------------------------------------------------------------------------------------------------

    private static void order(ServerLevel level, MusterSquad squad)
    {
        int drill = squad.phase == Phase.GATHERING ? MusterDrill.age(level.getGameTime(), 0, squad.perch.asLong() & 0xFFFF) : -1;
        if (drill >= 0 && squad.members.size() > 1 && MusterDrill.beat(drill) && level.isPositionEntityTicking(squad.perch))
            drum(level, Vec3.atBottomCenterOf(squad.perch));
        for (var entry : squad.members.entrySet())
        {
            var member = entry.getValue();
            var spot = squad.spot(entry.getKey());
            var body = body(level, squad, entry.getKey(), member, spot);
            if (body == null)
            {
                member.astray = 0;
                continue;
            }
            double off = body.position().subtract(member.post).horizontalDistance();
            if (drill >= 0 && off < DRILLS_WITHIN)
            {
                var step = MusterDrill.at(drill);
                var way = Vec3.directionFromRotation(0, spot.yaw());
                body.order(spot.at().add(way.scale(step.forward())), spot.yaw() + (step.about() ? 180 : 0), DRILLS_AT,
                        step.present() ? Bearing.PRESENTS : step.stamp() ? Bearing.STAMPS : Bearing.AT_EASE);
                continue;
            }
            boolean presents = squad.phase == Phase.LEAVING && Departure.presents(squad.since), stamps = squad.phase == Phase.LEAVING && Departure.stamps(squad.since);
            body.order(spot.at(), spot.yaw(), Trail.PACE * HURRIES, presents ? Bearing.PRESENTS : stamps ? Bearing.STAMPS : Bearing.AT_EASE);
            boolean astray = body.position().subtract(spot.at()).horizontalDistance() > Trail.STRAGGLES || Math.abs(body.getY() - spot.at().y) > HIGHER;
            member.astray = astray ? member.astray + 1 : 0;
            if (member.astray > ASTRAY * (squad.phase == Phase.GATHERING ? 8 : 1))
                body.snapTo(spot.at(), spot.yaw(), 0);
        }
    }

    /** One of its bodies, stood up again if it is missing where it would be seen. */
    private static @Nullable Soldier body(ServerLevel level, MusterSquad squad, int place, Member member, Trail.Spot spot)
    {
        if (member.body != null && level.getEntity(member.body) instanceof Soldier standing && !standing.isRemoved())
            return standing;
        if (!level.isPositionEntityTicking(BlockPos.containing(spot.at())))
            return null;
        var body = FactoryContent.SOLDIER.create(level, EntitySpawnReason.LOAD);
        if (body == null)
            return null;
        body.standUp(member.design, member.arms, spot.at(), spot.yaw());
        body.enlist(squad.id, place);
        level.addFreshEntity(body);
        member.body = body.getUUID();
        return body;
    }

    /** Whether somebody of a squad stands in their place in its ranks. */
    static boolean stands(ServerLevel level, Member member)
    {
        return member.body != null && level.getEntity(member.body) instanceof Soldier soldier && soldier.position().subtract(member.post).horizontalDistance() < DRILLS_WITHIN;
    }

    /** One of a squad has fallen, for good. */
    public static void lost(ServerLevel level, int id, int place)
    {
        var state = MusterState.of(level);
        var squad = state.squad(id);
        if (squad != null && squad.members.remove(place) != null)
            state.setDirty();
    }

    /** Sends one of a squad back before the kiln of some line near, or lets it stand where it is. */
    static void dismiss(ServerLevel level, MusterSquad squad, int place)
    {
        var member = squad.members.remove(place);
        if (member == null || member.body == null || !(level.getEntity(member.body) instanceof Soldier soldier))
            return;
        for (var drum : drums(level, squad.perch))
            for (var kiln : drum.kilns(level))
                if (kiln.takeBack(level, soldier))
                    return;
        soldier.dismiss(squad.perch, soldier.position(), squad.front);
    }

    /** The drums whose line, or whose kiln, stands within reach of a perch. */
    static List<ScoreDrumTile> drums(ServerLevel level, BlockPos perch)
    {
        var drums = new ArrayList<ScoreDrumTile>();
        int far = MusterBalance.REACH * 2 >> 4;
        for (int x = (perch.getX() >> 4) - far; x <= (perch.getX() >> 4) + far; x++)
            for (int z = (perch.getZ() >> 4) - far; z <= (perch.getZ() >> 4) + far; z++)
                if (level.getChunkSource().getChunkNow(x, z) instanceof LevelChunk chunk)
                    chunk.getBlockEntities().values().stream().filter(ScoreDrumTile.class::isInstance).map(ScoreDrumTile.class::cast)
                            .filter(drum -> drum.kilns(level).stream().map(BlockEntity::getBlockPos).anyMatch(kiln -> kiln.distSqr(perch) < MusterBalance.REACH * MusterBalance.REACH))
                            .forEach(drums::add);
        drums.sort(Comparator.comparing(BlockEntity::getBlockPos));
        return drums;
    }

    // Its skull -------------------------------------------------------------------------------------------------------

    private static void lead(ServerLevel level, MusterSquad squad)
    {
        if (squad.pieces == 0)
            return;
        if (squad.crossing != null && squad.trail != null && squad.crossing.through(squad.trail.head()))
        {
            vanish(level, squad);
            return;
        }
        var perched = Vec3.atBottomCenterOf(squad.perch).add(0, PERCHED, 0);
        double over = Math.max(LEADS_OVER, squad.largest().height() + HEADROOM);
        float yaw = squad.front.toYRot();
        var at = perched;
        if (squad.trail != null && squad.phase == Phase.MARCHING)
        {
            at = squad.trail.head().add(0, over, 0);
            var way = squad.trail.way(0);
            yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        }
        else if (squad.phase == Phase.LEAVING)
        {
            var forms = MusterRanks.along(squad.perch, squad.front, MusterRanks.formsAt(squad.size(), squad.outward));
            double out = Departure.out(squad.since), lifted = Departure.risen(squad.since);
            at = new Vec3(Mth.lerp(out, perched.x, forms.x), Mth.lerp(lifted, perched.y, squad.perch.getY() + over), Mth.lerp(out, perched.z, forms.z));
            yaw += squad.outward ? 0 : 180 * Departure.about(squad.since);
        }
        var skull = squad.skull != null && level.getEntity(squad.skull) instanceof CommandingSkull floating && !floating.isRemoved() ? floating : null;
        if (skull == null)
        {
            if (!level.isPositionEntityTicking(BlockPos.containing(at)))
                return;
            skull = MusterContent.COMMANDING_SKULL.create(level, EntitySpawnReason.LOAD);
            if (skull == null)
                return;
            skull.snapTo(at, yaw, 0);
            skull.of(squad.id);
            level.addFreshEntity(skull);
            squad.skull = skull.getUUID();
        }
        skull.show(squad, at, yaw);
    }

    /** A skull is struck down: one still on its perch is cast again, and with one leading a squad all of it falls to ash. */
    static void struckDown(ServerLevel level, int id)
    {
        var state = MusterState.of(level);
        var squad = state.squad(id);
        if (squad == null)
            return;
        state.setDirty();
        if (squad.phase != Phase.GATHERING)
        {
            disband(level, state, squad);
            return;
        }
        squad.pieces = 0;
        squad.poured = 0;
        fall(level, squad);
    }

    /** It has gone through a portal at the head of its squad. */
    private static void vanish(ServerLevel level, MusterSquad squad)
    {
        if (squad.skull != null && level.getEntity(squad.skull) instanceof CommandingSkull skull)
            skull.discard();
        squad.skull = null;
    }

    private static void fall(ServerLevel level, MusterSquad squad)
    {
        if (squad.skull != null && level.getEntity(squad.skull) instanceof CommandingSkull skull)
            skull.crumble(level);
        squad.skull = null;
    }

    /** Ends a squad, everybody left of it falling to ash. */
    public static void disband(ServerLevel level, MusterState state, MusterSquad squad)
    {
        state.disband(squad);
        fall(level, squad);
        for (var member : List.copyOf(squad.members.values()))
            if (member.body != null && level.getEntity(member.body) instanceof Soldier soldier)
                soldier.crumble(level);
    }

    /** Lets go of a squad still at its perch, once that is gone. */
    private static void abandon(ServerLevel level, MusterState state, MusterSquad squad)
    {
        for (int place : List.copyOf(squad.members.keySet()))
            dismiss(level, squad, place);
        fall(level, squad);
        state.disband(squad);
    }

    private static void drum(ServerLevel level, Vec3 at)
    {
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.MUSTER_DRUM, SoundSource.BLOCKS, 0.7F, 1);
    }

    static void spark(ServerLevel level, Vec3 at, int count)
    {
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y, at.z, count, 0.25, 0.2, 0.25, 0);
    }

    // Roads -----------------------------------------------------------------------------------------------------------

    public static Roads.Laid mark(ServerLevel level, BlockPos mark, @Nullable BlockPos from)
    {
        var state = MusterState.of(level);
        var laid = state.roads().add(mark, from);
        turn(level, state);
        return laid;
    }

    public static boolean join(ServerLevel level, BlockPos from, BlockPos to)
    {
        var state = MusterState.of(level);
        boolean joined = state.roads().join(from, to);
        turn(level, state);
        return joined;
    }

    static void perch(ServerLevel level, BlockPos perch)
    {
        var state = MusterState.of(level);
        state.roads().addPerch(perch);
        turn(level, state);
    }

    /** A mark or a perch is gone. A squad that last came by a mark goes on as if from the one before. */
    static void remove(ServerLevel level, BlockPos node)
    {
        var state = MusterState.of(level);
        var before = state.roads().before(node);
        if (before != null)
            state.squads().stream().filter(squad -> squad.last.equals(node)).forEach(squad -> squad.last = before);
        state.roads().remove(node);
        turn(level, state);
        if (state.at(node) instanceof MusterSquad squad)
            abandon(level, state, squad);
    }

    /** Forgets marks and perches that went without a word. */
    private static void prune(ServerLevel level, MusterState state)
    {
        for (var mark : state.roads().marks())
            if (level.isLoaded(mark) && !(level.getBlockState(mark).getBlock() instanceof WaymarkBlock))
                remove(level, mark);
        for (var perch : state.roads().perches())
            if (level.isLoaded(perch) && !(level.getBlockState(perch).getBlock() instanceof PerchBlock))
                remove(level, perch);
    }

    /** Has every plate point the way its road goes, those no squad comes by left dull. */
    private static void turn(ServerLevel level, MusterState state)
    {
        state.setDirty();
        for (var mark : state.roads().marks())
            if (level.isLoaded(mark) && level.getBlockState(mark).getBlock() instanceof WaymarkBlock)
                WaymarkBlock.turn(level, mark, state.roads());
    }

    /** The ground squads from the perches a node's road starts at need, as far as is known. */
    static EntityDimensions walkers(ServerLevel level, Roads roads, BlockPos node)
    {
        var designs = new ArrayList<AbominationDesign>();
        for (var perch : roads.perches())
            for (var at = perch; at != null; at = roads.next(at))
                if (at.equals(node) && level.isLoaded(perch) && level.getBlockEntity(perch) instanceof PerchTile tile)
                    tile.roll().entries().forEach(entry -> designs.add(entry.design()));
        return designs.isEmpty() ? EntityDimensions.fixed(0.9F, 2) : MusterSquad.largest(designs);
    }
}
