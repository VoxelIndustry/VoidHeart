package net.voxelindustry.voidheart.client.scene;

import net.voxelindustry.voidheart.client.scene.ConquestCue.Cast;
import net.voxelindustry.voidheart.client.scene.ConquestCue.Host;
import net.voxelindustry.voidheart.client.scene.ConquestCue.March;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulSight;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.Alarm;
import net.voxelindustry.voidheart.common.content.conquest.war.Role;
import net.voxelindustry.voidheart.common.content.conquest.war.Storm;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** What the server would tell a table of a scene's war at any of its ticks. Pure and unit tested. */
public record StagedWar(ConquestCue.War war, SceneTimeline timeline)
{
    private static final float TICKS_A_SECOND = 20;

    /** Where a squad is: marching while {@code march} is one. */
    private record Stands(int at, int from, March march)
    {
    }

    public int begins()
    {
        return war.begins().resolve(timeline);
    }

    public WarSight at(int tick)
    {
        int size = war.plan().size();
        var held = new boolean[size];
        for (int territory = 0; territory < size; territory++)
            held[territory] = heldFrom(territory) <= tick;
        var fields = new ArrayList<WarSight.Field>();
        for (int territory = 0; territory < size; territory++)
        {
            boolean seen = held[territory];
            for (int near : war.plan().territory(territory).neighbours())
                seen |= held[near];
            fields.add(new WarSight.Field(steeped(territory, tick), held[territory], held[territory], seen, fought(territory, tick), false, false, rite(territory, tick)));
        }
        var hosts = new ArrayList<WarSight.Host>();
        for (int index = 0; index < war.hosts().size(); index++)
        {
            var host = war.hosts().get(index);
            if (tick < at(host.comes()) || tick >= at(host.falls()))
                continue;
            var stands = stands(host, tick);
            if (host.army() || fields.get(stands.at).seen())
                hosts.add(told(index, host, stands, tick));
        }
        boolean over = pulled(tick) >= 0;
        return new WarSight(war.plan().spec(), Math.max(0, tick - begins()) / (int) TICKS_A_SECOND, Alarm.ROUSED, over ? War.Outcome.WON : War.Outcome.FOUGHT, Storm.NONE, fields,
                hosts, List.of(""), Optional.empty());
    }

    private WarSight.Host told(int id, Host host, Stands stands, int tick)
    {
        var bodies = new ArrayList<WarSight.Bodies>();
        for (var kind : host.bodies())
        {
            int left = left(host, kind.count(), tick);
            if (left > 0)
                bodies.add(new WarSight.Bodies(kind.kind(), kind.width(), left));
        }
        var sent = host.army() ? Optional.of(new WarSight.Sent(0, Role.VANGUARD)) : Optional.<WarSight.Sent>empty();
        if (stands.march == null)
            return new WarSight.Host(id, sent, false, true, stands.at, stands.from, WarSight.NOWHERE, 0, 0, bodies);
        float from = at(stands.march.from()), takes = Math.max(1, at(stands.march.to()) - from);
        return new WarSight.Host(id, sent, false, false, stands.at, stands.from, stands.march.territory(), (tick - from) / takes, takes / TICKS_A_SECOND, bodies);
    }

    /** They fall one after another, the last of them only as its squad does. */
    private int left(Host host, int count, int tick)
    {
        int struck = at(host.struck()), falls = at(host.falls());
        return tick < struck ? count : Math.max(1, count - count * (tick - struck) / Math.max(1, falls - struck));
    }

    private Stands stands(Host host, int tick)
    {
        int at = host.at(), from = host.at();
        for (var march : host.marches())
        {
            if (tick < at(march.from()))
                break;
            if (tick < at(march.to()))
                return new Stands(at, from, march);
            from = at;
            at = march.territory();
        }
        return new Stands(at, from, null);
    }

    /** From which tick a territory is held: the first at which the army is on it and nobody of the world's. */
    private int heldFrom(int territory)
    {
        int arrives = Integer.MAX_VALUE;
        for (var host : war.hosts())
        {
            if (!host.army())
                continue;
            if (host.at() == territory)
                arrives = Math.min(arrives, at(host.comes()));
            for (var march : host.marches())
                if (march.territory() == territory)
                    arrives = Math.min(arrives, at(march.to()));
        }
        int cleared = arrives;
        for (var host : war.hosts())
            if (!host.army() && host.at() == territory && arrives != Integer.MAX_VALUE)
                cleared = Math.max(cleared, at(host.falls()));
        return cleared;
    }

    private boolean fought(int territory, int tick)
    {
        boolean army = false, world = false;
        for (var host : war.hosts())
        {
            if (tick < at(host.comes()) || tick >= at(host.falls()))
                continue;
            var stands = stands(host, tick);
            if (stands.at != territory || stands.march != null)
                continue;
            army |= host.army();
            world |= !host.army();
        }
        return army && world;
    }

    private float steeped(int territory, int tick)
    {
        for (var steeps : war.steeps())
        {
            float from = at(steeps.from());
            if (steeps.territory() == territory)
                return Math.clamp((tick - from) / Math.max(1, at(steeps.to()) - from), 0, 1);
        }
        return 0;
    }

    private Optional<WarSight.Rite> rite(int territory, int tick)
    {
        Cast last = null;
        for (var cast : war.rites())
            if (cast.territory() == territory && tick >= at(cast.at()))
                last = cast;
        if (last == null)
            return Optional.empty();
        // Its clock runs as it would, then leaps to its last seconds in time for it to fade when it should
        int age = (int) Math.max((tick - at(last.at())) / TICKS_A_SECOND, last.aid().lasts - (at(last.fades()) - (long) tick) / TICKS_A_SECOND);
        return Optional.of(new WarSight.Rite(last.aid(), Math.max(1, Aid.REST - age)));
    }

    /** How many seconds its chains have hauled, or -1 before they are thrown. */
    private int pulled(int tick)
    {
        if (war.pulled().isEmpty() || tick < at(war.pulled().getFirst().from()))
            return -1;
        return (int) SceneFrame.level(war.pulled(), timeline, tick);
    }

    public Optional<HaulSight> haul(int tick)
    {
        int pulled = pulled(tick);
        if (pulled < 0)
            return Optional.empty();
        return Optional.of(new HaulSight(1, 1, pulled >= HaulBalance.SECONDS ? HaulSight.Stage.GONE : HaulSight.Stage.PULLS, pulled));
    }

    /** How many of its seconds go by in one, which is one but while it is hauled. */
    public int pace(int tick)
    {
        return Math.max(1, pulled(tick + (int) TICKS_A_SECOND) - Math.max(0, pulled(tick)));
    }

    private int at(Moment moment)
    {
        return moment.resolve(timeline);
    }
}
