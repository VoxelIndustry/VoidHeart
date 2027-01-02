package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.factory.Soldier;
import net.voxelindustry.voidheart.common.content.conquest.lens.Waged;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.conquest.portal.Crosser;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateBalance;
import net.voxelindustry.voidheart.common.content.conquest.portal.Gates;
import net.voxelindustry.voidheart.common.content.conquest.war.Troop;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Takes squads at the end of a road on through the portal near it. */
public final class Crossings
{
    private Crossings()
    {
    }

    /** A squad has come to its road's end: what keeps it there, or nothing with the way through it to go on by. */
    static Wait come(ServerLevel level, MusterState state, MusterSquad squad, Trail trail)
    {
        var gate = Gates.near(level, squad.last);
        if (gate == null || gate.shape() == null)
            return Wait.END;
        if (gate.won())
            return Wait.TAKEN;
        if (!gate.fought())
            return Wait.DARK;
        var shape = gate.shape();
        var body = squad.largest();
        if (shape.tall() < body.height() || shape.wide() < body.width())
            return Wait.LOW;
        if (gate.room() - bound(level, state, squad, gate) < squad.room())
            return Wait.FAR_FULL;
        int lane = freeLane(state, squad, gate);
        if (lane < 0)
            return Wait.AHEAD;
        boolean high = shape.out(trail.head()) < 0;
        squad.crossing = new Crossing(gate.getBlockPos(), lane, shape.at(shape.lane(lane), 0, 0),
                Direction.fromAxisAndDirection(shape.through(), high ? AxisDirection.POSITIVE : AxisDirection.NEGATIVE), List.of());
        squad.led = false;
        squad.looksAgain = level.getGameTime();
        return lead(level, squad, gate, trail);
    }

    /** The room those of other squads take who are going through any portal onto the same landing and haven't come out yet. */
    private static int bound(ServerLevel level, MusterState state, MusterSquad squad, ConquestCoreTile gate)
    {
        return state.squads().stream().filter(other -> other != squad && other.crossing != null && gate.waged().through(GlobalPos.of(level.dimension(), other.crossing.core())))
                .mapToInt(other -> other.room() + Troop.room(other.crossing.across().stream().map(Crosser::troop).toList())).sum();
    }

    /** Has those of every squad partway through a portal as it closes come out on the landing by themselves. Nobody else of theirs can follow through it. */
    public static void cut(ServerLevel level, BlockPos core, Waged waged)
    {
        for (var squad : MusterState.of(level).squads())
        {
            if (squad.crossing == null || !squad.crossing.core().equals(core))
                continue;
            waged.arrive(squad.crossing.across().stream().map(Crosser::troop).toList(), squad.doctrine, squad.name, Optional.ofNullable(squad.by));
            squad.crossing.across().clear();
        }
    }

    private static int freeLane(MusterState state, MusterSquad squad, ConquestCoreTile gate)
    {
        for (int lane = 0; lane < gate.shape().lanes(); lane++)
        {
            int taken = lane;
            if (state.squads().stream().noneMatch(other -> other != squad && other.crossing != null && other.crossing.core().equals(gate.getBlockPos()) && other.crossing.lane() == taken))
                return lane;
        }
        return -1;
    }

    /** Lays the way up to a portal's doorstep and on through it. */
    private static Wait lead(ServerLevel level, MusterSquad squad, ConquestCoreTile gate, Trail trail)
    {
        if (level.getGameTime() < squad.looksAgain)
            return squad.wait == Wait.NOTHING ? Wait.BLOCKED : squad.wait;
        var body = squad.largest();
        var crossing = squad.crossing;
        var points = new ArrayList<MarchWay.Point>();
        var from = trail.head();
        if (crossing.before(from) > Crossing.stepsBefore(body.width()) + MarchWay.STEP)
        {
            var step = crossing.doorstep(body.width());
            double stands = new LevelGround(level, body).stand(step.x, step.z, step.y);
            var found = Musters.look(level, squad, from, new Vec3(step.x, Double.isNaN(stands) ? step.y : stands, step.z));
            if (found.way() == null)
                return found.why();
            points.addAll(found.way().points());
            from = points.removeLast().at();
        }
        points.addAll(crossing.on(from, gate.shape().wide() >= GateBalance.ABREAST));
        trail.lead(points);
        squad.led = true;
        return Wait.NOTHING;
    }

    /** What keeps a squad from going on through, once it has begun to. Whoever comes to the plane goes across. */
    static Wait go(ServerLevel level, MusterState state, MusterSquad squad, Trail trail)
    {
        var crossing = squad.crossing;
        var gate = Gates.at(level, crossing.core());
        if (gate == null && !level.isLoaded(crossing.core()))
            return Wait.UNLOADED;
        if (gate == null || !gate.fought())
        {
            // Whoever is already across is lost with the landing
            squad.gone -= trail.back(Crossing.stepsBefore(squad.largest().width()) - crossing.before(trail.head()));
            squad.crossing = null;
            squad.led = false;
            return come(level, state, squad, trail);
        }
        cross(level, squad, crossing, gate);
        if (squad.members.isEmpty())
        {
            gate.arrive(crossing.across(), squad.doctrine, squad.name, squad.by);
            state.disband(squad);
            return Wait.NOTHING;
        }
        if (!squad.led)
        {
            var wait = lead(level, squad, gate, trail);
            if (wait != Wait.NOTHING)
                return wait;
        }
        return Musters.held(level, state, squad, trail);
    }

    private static void cross(ServerLevel level, MusterSquad squad, Crossing crossing, ConquestCoreTile gate)
    {
        for (var entry : List.copyOf(squad.members.entrySet()))
        {
            var member = entry.getValue();
            var body = member.body != null && level.getEntity(member.body) instanceof Soldier soldier && !soldier.isRemoved() ? soldier : null;
            var at = body != null ? body.position() : squad.spot(entry.getKey()).at();
            if (!crossing.through(at) || !squad.marches(entry.getKey()))
                continue;
            squad.members.remove(entry.getKey());
            var crosser = new Crosser(member.design, member.arms);
            crossing.across().add(crosser);
            gate.pass(level, crosser, at, crossing.way().toYRot());
            if (body != null)
                body.discard();
        }
    }
}
