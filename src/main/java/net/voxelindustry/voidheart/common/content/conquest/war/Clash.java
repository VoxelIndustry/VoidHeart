package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.world.Ground;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.conquest.war.Trait.*;

/**
 * One second of a fight between everyone on a territory. Each side strikes with as many bodies as the ground has room for, whoever shoots or flies also
 * from behind that line, and both sides' blows land at once.
 */
final class Clash
{
    /** Bodies of one rank taking part, exposed ones being those that can be struck back. */
    private record Line(Squad squad, Rank rank, double bodies, boolean exposed)
    {
    }

    private static final Comparator<Line> FRONT_FIRST = Comparator.<Line>comparingInt(line -> line.rank.troop.has(DRAWS_BLOWS) ? 0 : 1)
            .thenComparingInt(line -> line.rank.troop.shoots() || line.rank.troop.has(HEALS) ? 1 : 0)
            .thenComparingDouble(line -> -line.rank.troop.armour());

    private final WorldSpec spec;
    private final Lessons   lessons;
    private final Front     front;
    private final boolean   ambush;
    private final boolean   warded;

    private Clash(WorldSpec spec, Lessons lessons, Front front, boolean ambush)
    {
        this.spec = spec;
        this.lessons = lessons;
        this.front = front;
        this.ambush = ambush && front.foughtFor < WarBalance.AMBUSH_FOR;
        this.warded = spec.people() == People.HOLY && front.raisesHosts() && !front.under(Aid.SUFFERING);
    }

    static void second(WorldSpec spec, Lessons lessons, Front front, List<Squad> army, List<Squad> world, boolean ambush)
    {
        var clash = new Clash(spec, lessons, front, ambush);
        int room = front.land.frontage();
        var ours = drawUp(army, army.stream().anyMatch(Squad::greater) ? (int) (room * WarBalance.RANKS_DEEPER) : room);
        var theirs = drawUp(world, room);
        clash.strike(ours, theirs, true);
        clash.strike(theirs, ours, false);
        clash.ram(ours);
        clash.settle(ours, true);
        clash.settle(theirs, false);
        front.foughtFor++;
    }

    private static List<Line> drawUp(List<Squad> side, int room)
    {
        var ranks = new ArrayList<Line>();
        for (var squad : side)
            for (var rank : squad.ranks)
                if (rank.pool > 0)
                    ranks.add(new Line(squad, rank, rank.count(), true));
        ranks.sort(FRONT_FIRST);

        var lines = new ArrayList<Line>();
        double left = room;
        double behind = room;
        double above = room / 2D;
        for (var rank : ranks)
        {
            var troop = rank.rank.troop;
            double abreast = Math.min(rank.bodies, left / troop.width());
            left -= abreast * troop.width();
            if (abreast > 0)
                lines.add(new Line(rank.squad, rank.rank, abreast, true));
            double spare = rank.bodies - abreast;
            if (spare <= 0)
                continue;
            if (troop.has(FLIES))
            {
                double flying = Math.min(spare, above / troop.width());
                above -= flying * troop.width();
                if (flying > 0)
                    lines.add(new Line(rank.squad, rank.rank, flying, true));
            }
            else if (troop.shoots() || troop.has(HEALS))
            {
                double shooting = Math.min(spare, behind / troop.width());
                behind -= shooting * troop.width();
                if (shooting > 0)
                    lines.add(new Line(rank.squad, rank.rank, shooting, false));
            }
        }
        return lines;
    }

    private void strike(List<Line> strikers, List<Line> struck, boolean army)
    {
        double front = 0;
        double whole = 0;
        for (var target : struck)
        {
            whole += drawn(target);
            front += target.exposed ? drawn(target) : 0;
        }
        if (front <= 0)
            return;
        boolean corrodes = army && strikers.stream().anyMatch(line -> line.rank.troop.has(SPITS));

        for (var striker : strikers)
        {
            var troop = striker.rank.troop;
            double blows = striker.bodies / troop.interval() * WarBalance.PACE;
            blows *= army ? armyEffort(striker, blows * troop.blow()) : worldEffort(troop);
            boolean behind = reachesBehind(troop, army);
            for (var target : struck)
                if (target.exposed || behind)
                    land(striker, target, blows * drawn(target) / (behind ? whole : front), corrodes, army);
        }
    }

    private static double drawn(Line line)
    {
        return line.bodies * line.rank.troop.width() * (line.rank.troop.has(DRAWS_BLOWS) ? WarBalance.DRAWS_BLOWS : 1);
    }

    /** Whether it gets at those who shoot from behind the line. */
    private boolean reachesBehind(Troop troop, boolean army)
    {
        return troop.has(FLIES) || troop.has(PHASES) || !army && ambush && troop.has(AMBUSHES);
    }

    private void land(Line striker, Line target, double blows, boolean corrodes, boolean army)
    {
        var troop = striker.rank.troop;
        var body = target.rank.troop;
        double hit = troop.blow() * body.taken(troop.harm());
        if (warded && !army && body.has(PHASES))
        {
            woe(target, Undoing.WARDS, blows * hit * (WarBalance.WARDED - 1));
            hit *= WarBalance.WARDED;
        }
        if (body.has(FLIES) && !troop.reachesFliers() && troop.harm() == Harm.PHYSICAL)
        {
            woe(striker, Undoing.FLIERS, blows * hit * (1 - WarBalance.UNREACHED_FLIER));
            hit *= WarBalance.UNREACHED_FLIER;
        }
        if (body.has(FLIES) && troop.shoots())
            hit *= WarBalance.SHOT_AT_FLIERS;
        if (!army)
        {
            double learned = lessons.against(body);
            woe(target, Undoing.LEARNED, blows * hit * (learned - 1));
            hit *= learned;
        }
        double past = pastArmour(hit, armour(body, troop.harm(), corrodes, army));
        if (past < hit * 0.65)
            woe(striker, Undoing.ARMOUR, blows * (hit - past));
        // What a blow has left after felling its body is wasted, which is what makes crowds of small ones good against giants
        double felt = Math.min(past, body.health() * (troop.has(CLEAVES) ? WarBalance.CLEAVE : 1));
        double dealt = blows * felt;

        target.rank.hurt += dealt;
        // There is no blood in a machine to feed on
        if (!army || spec.people() != People.MACHINES)
            striker.rank.healed += dealt * troop.biteMend() * WarBalance.LEECH + dealt / body.health() * troop.killMend() * troop.health() * WarBalance.LEECH;
        if (striker.exposed && !troop.shoots())
            striker.rank.hurt += dealt * (body.spines() + (!army && front.held && body.has(BRIARS) ? WarBalance.BRIARS : 0));

        woe(target, Undoing.NUMBERS, dealt * 0.35);
        if (troop.harm() != Harm.PHYSICAL)
            woe(target, troop.harm() == Harm.FIRE ? Undoing.FIRE : Undoing.SORCERY, dealt * (body.taken(troop.harm()) > 1 ? 1 : 0.4));
        if (troop.has(CLEAVES))
            woe(target, Undoing.CRUSHED_FEW_BY_FEW, dealt);
    }

    private double armour(Troop body, Harm harm, boolean corroded, boolean army)
    {
        if (harm == Harm.MAGIC)
            return 0;
        double armour = body.armour() * (corroded ? WarBalance.CORRODED_ARMOUR : 1);
        return army ? armour : armour * (1 - WarBalance.PICKED_ARMOUR * lessons.of(Lesson.PICKS));
    }

    /** Vanilla's armour rule: light blows are turned far more than heavy ones. */
    static double pastArmour(double hit, double armour)
    {
        return hit * (1 - Math.clamp(Math.max(armour / 5, armour - hit / 2), 0, 20) / 25);
    }

    private double armyEffort(Line line, double potential)
    {
        var troop = line.rank.troop;
        double ground = footing(troop);
        double walls = 1;
        if (front.walls > 0 && !front.held && (!troop.passesWalls() || warded && troop.has(PHASES)))
            walls = troop.shoots() ? WarBalance.UNWALLED_SHOTS : WarBalance.UNWALLED_BLOWS;
        double surprise = ambush ? WarBalance.AMBUSHED : 1;
        woe(line, Undoing.GROUND, potential * (1 - ground));
        woe(line, Undoing.WALLS, potential * (1 - walls));
        woe(line, Undoing.AMBUSH, potential * (1 - surprise));
        double unseen = line.squad.unseen && front.foughtFor < WarBalance.AMBUSH_FOR ? WarBalance.AMBUSH : 1;
        return ground * walls * surprise * unseen * charge(troop) * (front.watched ? WarBalance.WATCHED : 1) * (troop.shoots() ? lessons.throughPavises() : 1);
    }

    private double footing(Troop troop)
    {
        var ground = front.land.ground();
        double footing = 1;
        if (ground.wet() && !troop.has(SWIMS) && !troop.has(FLIES))
            footing *= troop.has(SINKS) ? WarBalance.SINKING : ground == Ground.WATER ? WarBalance.WADING : (1 + WarBalance.WADING) / 2;
        if (ground.steep() && !front.held && !troop.passesWalls())
            footing *= WarBalance.UPHILL;
        if (!front.spent() && harsh(troop, ground))
            footing *= WarBalance.HARSH_LAND;
        return front.watched && !front.held ? 1 - (1 - footing) * WarBalance.WATCHED_GROUND : footing;
    }

    private boolean harsh(Troop troop, Ground ground)
    {
        var land = spec.land();
        if (land == Land.FROZEN || land == Land.VOLCANIC)
            return troop.has(BURNS_EASILY);
        return land == Land.VERDANT && ground == Ground.FOREST && !troop.has(SEES) && !troop.has(HEARS);
    }

    private double worldEffort(Troop troop)
    {
        double effort = charge(troop) * (front.under(Aid.SUFFERING) && !troop.has(STEADFAST) ? WarBalance.DREAD : 1);
        if (ambush)
            effort *= WarBalance.AMBUSH;
        if (front.steeped * 2 > front.thirst)
            effort *= WarBalance.STEEPED_LAND;
        if (front.held && !troop.has(FLIES))
            effort *= 1 - WarBalance.WORKS * front.works;
        return effort;
    }

    private double charge(Troop troop)
    {
        return troop.has(CHARGES) && front.foughtFor < WarBalance.CHARGE_FOR && !front.land.ground().wet() ? WarBalance.CHARGE : 1;
    }

    private void ram(List<Line> army)
    {
        if (front.walls <= 0)
            return;
        for (var line : army)
        {
            var troop = line.rank.troop;
            double force = line.exposed ? line.bodies * troop.blow() / troop.interval() * WarBalance.PACE : 0;
            if (troop.has(RAMS))
                force *= WarBalance.RAMMING;
            else if (troop.has(BUILDS))
                force *= WarBalance.BUILDERS_AT_WALLS;
            if (line.squad.army() && line.squad.doctrine.role() == Role.SIEGE)
                force *= WarBalance.SIEGE_AT_WALLS;
            front.walls = Math.max(0, front.walls - force);
        }
    }

    private void settle(List<Line> lines, boolean army)
    {
        // Nothing mends for ever in a fight, or two sides with healers would stand there till the end of the world
        double freshness = Math.max(0, 1 - front.foughtFor / WarBalance.MENDING_TIRES_IN);
        double tended = 0;
        for (var line : lines)
        {
            var troop = line.rank.troop;
            boolean follows = army && line.squad.doctrine.role() == Role.ESCORT;
            if (!army && front.under(Aid.SUFFERING))
                continue;
            if (troop.has(HEALS) || army && (front.held || follows) && troop.has(TENDS))
                tended += line.bodies * WarBalance.HEALER_MEND * troop.health() / 20 * (army ? 0.5 : 1);
        }
        double wounds = 0;
        for (var line : lines)
            wounds += line.rank.wounds();
        for (var line : lines)
        {
            var rank = line.rank;
            if (rank.hurt == 0 && rank.healed == 0 && wounds == 0)
                continue;
            double share = wounds > 0 ? Math.min(tended, wounds) * rank.wounds() / wounds : 0;
            double mended = (rank.healed + share + rank.pool * rank.troop.mend() * WarBalance.FIGHT_MEND) * freshness;
            rank.pool = Math.max(0, rank.pool - rank.hurt);
            if (rank.pool > 0)
                rank.mend(mended);
            rank.hurt = 0;
            rank.healed = 0;
        }
    }

    private static void woe(Line line, Undoing undoing, double health)
    {
        if (line.squad.army())
            line.squad.woes[undoing.ordinal()] += health;
    }
}
