package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateShape;
import net.voxelindustry.voidheart.client.scene.Scene.Beaming;
import net.voxelindustry.voidheart.client.scene.Scene.Change;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight.Bodies;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** What of conquest only its own renderers can show, each from one moment to another, among blocks placed as any others. */
public sealed interface ConquestCue extends Scene.Cue
{
    Moment from();

    Moment to();

    /** An Oculus Table with a Dominion Lens in it, {@code called} being how much of the essence that calls a world lies there, from 0 to 1. */
    record Table(Moment from, Moment to, BlockPos corner, int side, List<Globe> globes, int calls, List<Change> called, @Nullable War war) implements ConquestCue
    {
        public Table
        {
            globes = List.copyOf(globes);
            called = List.copyOf(called);
        }
    }

    /** {@code steeped} goes up to 1 for its landing and on to 2, and {@code beyond} stand x from the middle of its sill and z out toward whoever looks. */
    record Door(Moment from, Moment to, GateShape shape, BlockPos core, WorldSpec world, Moment opens, List<Change> steeped, Moment falls,
                List<Scene.Creature> beyond) implements ConquestCue
    {
        public Door
        {
            steeped = List.copyOf(steeped);
            beyond = List.copyOf(beyond);
        }
    }

    /** @param opens when its kiln's far door is lifted, the first body it fires coming out */
    record Line(Moment from, Moment to, StagedLine line, List<Change> beaten, List<ItemStack> moulds, Moment opens, Moment shuts) implements ConquestCue
    {
        public Line
        {
            beaten = List.copyOf(beaten);
            moulds = List.copyOf(moulds);
        }
    }

    record Perch(Moment from, Moment to, BlockPos foot, Direction front, List<Change> bones, List<Change> leads, Skull skull) implements ConquestCue
    {
        public Perch
        {
            bones = List.copyOf(bones);
            leads = List.copyOf(leads);
        }
    }

    /** @param goes somebody never drawn who goes where it does */
    record Skull(Moment from, Moment to, List<Change> pieces, Moment departs, List<Beaming> stuck, Scene.Creature goes, long card) implements ConquestCue
    {
        public Skull
        {
            pieces = List.copyOf(pieces);
            stuck = List.copyOf(stuck);
        }
    }

    /** @param at the foot of what Firstlight is set in, or a table's northwestern block, {@code side} blocks along each side */
    record Daylight(Moment from, Moment to, Betterment set, BlockPos at, Direction faces, int side, List<Change> held) implements ConquestCue
    {
        public Daylight
        {
            held = List.copyOf(held);
        }
    }

    /** @param place which of the table's five it hangs in, and {@code away} the way it drifts off once it leaves */
    record Globe(int place, WorldSpec world, Moment comes, List<Beaming> nears, Moment leaves, Vec3 away)
    {
        public Globe
        {
            nears = List.copyOf(nears);
        }
    }

    /** Written out rather than fought, so that no change to a war's rules ever turns it, {@code pulled} being the seconds its chains have hauled. */
    record War(Moment begins, WorldPlan plan, List<Steeps> steeps, List<Host> hosts, List<Cast> rites, List<Change> pulled)
    {
        public War
        {
            steeps = List.copyOf(steeps);
            hosts = List.copyOf(hosts);
            rites = List.copyOf(rites);
            pulled = List.copyOf(pulled);
        }
    }

    record Steeps(int territory, Moment from, Moment to)
    {
    }

    /** Land is held from when the army stands on it with nobody of the world's left there. Its bodies fall from {@code struck} on. */
    record Host(boolean army, List<Bodies> bodies, Moment comes, int at, List<March> marches, Moment struck, Moment falls)
    {
        public Host
        {
            bodies = List.copyOf(bodies);
            marches = List.copyOf(marches);
        }
    }

    record March(Moment from, Moment to, int territory)
    {
    }

    /** It works until it {@code fades}, and leaves its scar. */
    record Cast(Moment at, int territory, Aid aid, Moment fades)
    {
    }
}
