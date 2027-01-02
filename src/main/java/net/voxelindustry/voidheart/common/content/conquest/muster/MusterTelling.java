package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.Soldier;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import org.jspecify.annotations.Nullable;

import java.util.stream.Stream;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a squad, its perch and its skull say of themselves. */
public final class MusterTelling
{
    private MusterTelling()
    {
    }

    static Component ofSkull(MusterSquad squad)
    {
        return squad.wait == Wait.NOTHING ? leads(squad) : wait(squad, squad.wait);
    }

    /** What it is called by, if its perch gave it a name. */
    static @Nullable Component named(MusterSquad squad)
    {
        return squad.name.isEmpty() ? null : Component.literal(squad.name);
    }

    /** Whom a soldier waits for or answers to. */
    public static Component told(ServerLevel level, Soldier soldier)
    {
        if (soldier.phase() != Soldier.Phase.RANKED)
            return soldier("wakes");
        var squad = soldier.enlisted() ? MusterState.of(level).squad(soldier.squad()) : null;
        if (squad == null)
            return soldier("waits");
        var name = named(squad);
        return name == null ? soldier("called") : Component.translatable(MODID + ".muster.soldier.called.named", name);
    }

    private static Component soldier(String at)
    {
        return Component.translatable(MODID + ".muster.soldier." + at);
    }

    /** Whom it leads, and to do what. */
    static Component leads(MusterSquad squad)
    {
        return Component.translatable(MODID + ".muster.leads", squad.count(), told(squad.doctrine.role()));
    }

    static Component wait(MusterSquad squad, Wait wait)
    {
        return Component.translatable(MODID + ".muster.wait." + wait.key(), squad.count(), squad.size());
    }

    static PerchSight sight(ServerLevel level, PerchTile perch)
    {
        var squad = MusterState.of(level).at(perch.getBlockPos());
        var coming = perch.heard().stream().flatMap(drum -> Stream.concat(drum.run().bodies().stream().map(HungBody::design),
                drum.kilns(level).stream().flatMap(kiln -> kiln.waiting(level).stream()))).toList();
        var rows = perch.scores().stream().map(design -> new PerchSight.Row(design, perch.roll().count(design),
                squad == null ? 0 : (int) squad.members.values().stream().filter(member -> Roll.same(member.design, design)).count(),
                (int) coming.stream().filter(one -> Roll.same(one, design)).count(), perch.makes(design))).toList();
        boolean leaving = squad != null && squad.phase != MusterSquad.Phase.GATHERING;
        return new PerchSight(rows, perch.doctrine(), perch.name(), squad == null ? 0 : squad.pieces, perch.offering(), perch.experience(), perch.lacksExperience(), perch.leads(), leaving,
                told(level, perch), perch.waits().lacks());
    }

    /** What keeps a perch's squad, or that it is on its way. */
    static Component told(ServerLevel level, PerchTile perch)
    {
        var squad = MusterState.of(level).at(perch.getBlockPos());
        int count = squad == null ? 0 : squad.count();
        return Component.translatable(MODID + ".muster.wait." + (perch.waits() == Wait.NOTHING ? "leaving" : perch.waits().key()), count, perch.roll().total());
    }

    public static Component told(Enum<?> one)
    {
        return Component.translatable(key(one));
    }

    /** The key a role, or what a doctrine seeks or bears, is worded under. */
    public static String key(Enum<?> one)
    {
        return MODID + ".muster." + Doctrine.name(one);
    }
}
