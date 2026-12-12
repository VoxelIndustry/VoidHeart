package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The steam mains a fort runs under its galleries and through the rooms that made and used the steam: every gallery of the living level carries at least one run, each run is whole from its west
 * end to its east end as its models are, with one valve and one gauge, and every length hangs in the air against a wall, the galleries' under their vault.
 */
class UnderwayMainsTest
{
    private static final long[] SEEDS = { 1L, 1234L, -987654321L };
    private static final int RANGE = 3;
    private static final int[] DX = { 0, 1, 0, -1 };
    private static final int[] DZ = { -1, 0, 1, 0 };
    private static final EnumSet<UnderwayProp> MAINS = EnumSet.of(UnderwayProp.MAIN, UnderwayProp.MAIN_GAUGE, UnderwayProp.MAIN_VALVE, UnderwayProp.MAIN_END_WEST,
            UnderwayProp.MAIN_END_EAST);
    // A ruin's rubble may come down over a length of main, which the canvas then keeps instead
    private static final EnumSet<UnderwayRuin> WHOLE = EnumSet.of(UnderwayRuin.SEALED, UnderwayRuin.DRY, UnderwayRuin.FLOODED);

    @Test
    void everyFortRunsWholeMainsUnderItsGalleries()
    {
        var runs = new EnumMap<UnderwayNode, int[]>(UnderwayNode.class);
        for (long seed : SEEDS)
        {
            for (int dz = -RANGE; dz <= RANGE; dz++)
            {
                for (int dx = -RANGE; dx <= RANGE; dx++)
                {
                    var pos = new DistrictPos(dx, dz);
                    if (Ateliers.at(seed, pos) != null)
                        continue;
                    var fort = UnderwayPlans.fort(seed, pos);
                    var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
                    canvas.reset(fort.pos().originX(), fort.pos().originZ());
                    UnderwayPlans.paint(seed, canvas);
                    var frame = fort.frame();
                    String where = fort.node() + " " + fort.ruin() + " under " + pos;

                    for (var spot : fort.props())
                    {
                        if (!MAINS.contains(spot.prop()))
                            continue;
                        int x = frame.x(spot.along(), spot.across());
                        int z = frame.z(spot.along(), spot.across());
                        if (WHOLE.contains(fort.ruin()))
                            assertThat(canvas.propAt(x, spot.y(), z)).as("%s at %d %d %d, %s", spot.prop(), x, spot.y(), z, where).isEqualTo(spot.prop());
                        if (canvas.propAt(x, spot.y(), z) != spot.prop())
                            continue;
                        int facing = canvas.propFacing(x, spot.y(), z);
                        int back = (facing + 2) % 4;
                        assertThat(canvas.get(x + DX[back], spot.y(), z + DZ[back]).isOpen()).as("the wall behind %d %d %d, %s", x, spot.y(), z, where).isFalse();
                        assertThat(canvas.get(x, spot.y() - 1, z).isOpen() || canvas.propAt(x, spot.y() - 1, z) != null).as("room under %d %d %d, %s", x, spot.y(), z, where).isTrue();
                        if (UnderwaySection.at(spot.y()) == UnderwaySection.LIVING && isInGallery(fort, spot))
                            assertThat(canvas.get(x, spot.y() + 1, z).isOpen()).as("the vault over %d %d %d, %s", x, spot.y(), z, where).isFalse();
                        if (spot.prop() == UnderwayProp.MAIN_END_WEST)
                            walk(canvas, x, spot.y(), z, facing, where, runs.computeIfAbsent(fort.node(), node -> new int[2]));
                    }
                    for (var room : fort.rooms())
                    {
                        if (room.kind() == UnderwayRoomKind.GALLERY && WHOLE.contains(fort.ruin()))
                            assertThat(fort.props().stream().anyMatch(spot -> spot.prop() == UnderwayProp.MAIN_VALVE && isIn(room, spot))).as("a run in the gallery %s of the %s", room, where).isTrue();
                    }
                    runs.computeIfAbsent(fort.node(), node -> new int[2])[1]++;
                }
            }
        }
        runs.forEach((node, tally) -> System.out.printf("%s: %d forts, %.1f runs of main each%n", node, tally[1], tally[0] / (double) tally[1]));
        assertThat(runs).containsKeys(UnderwayNode.STATION, UnderwayNode.HUB, UnderwayNode.POST);
    }

    /** Walks a run east from its west end, as the block walks it, and checks it is whole. */
    private static void walk(UnderwayCanvas canvas, int x, int y, int z, int facing, String where, int[] tally)
    {
        int east = (facing + 1) % 4;
        int length = 0;
        int valves = 0;
        int gauges = 0;
        int valveAt = -1;
        UnderwayProp prop;
        do
        {
            prop = canvas.propAt(x + DX[east] * length, y, z + DZ[east] * length);
            assertThat(prop).as("length %d of the run from %d %d %d, %s", length, x, y, z, where).isIn(MAINS);
            assertThat(canvas.propFacing(x + DX[east] * length, y, z + DZ[east] * length)).as("its facing").isEqualTo(facing);
            if (length > 0)
                assertThat(prop).as("a second west end in the run from %d %d %d, %s", x, y, z, where).isNotEqualTo(UnderwayProp.MAIN_END_WEST);
            if (prop == UnderwayProp.MAIN_VALVE)
            {
                valves++;
                valveAt = length;
            }
            if (prop == UnderwayProp.MAIN_GAUGE)
                gauges++;
            length++;
        }
        while (prop != UnderwayProp.MAIN_END_EAST && length <= UnderwayBalance.MAIN_RUN);
        assertThat(prop).as("the run from %d %d %d ends east, %s", x, y, z, where).isEqualTo(UnderwayProp.MAIN_END_EAST);
        assertThat(length).isBetween(UnderwayBalance.MAIN_RUN_MIN, UnderwayBalance.MAIN_RUN);
        assertThat(valves).isEqualTo(1);
        assertThat(gauges).isEqualTo(1);
        assertThat(valveAt == 1 || valveAt == length - 2).as("the valve beside an end").isTrue();
        assertThat(canvas.propAt(x + DX[east] * length, y, z + DZ[east] * length)).as("a gap after the run, %s", where).isNotIn(MAINS);
        assertThat(canvas.propAt(x - DX[east], y, z - DZ[east])).as("a gap before the run, %s", where).isNotIn(MAINS);
        tally[0]++;
    }

    private static boolean isInGallery(UnderwayFort fort, UnderwayPropSpot spot)
    {
        return fort.rooms().stream().anyMatch(room -> room.kind() == UnderwayRoomKind.GALLERY && isIn(room, spot));
    }

    private static boolean isIn(UnderwayRoom room, UnderwayPropSpot spot)
    {
        return spot.along() >= room.a0() && spot.along() <= room.a1() && spot.across() >= room.c0() && spot.across() <= room.c1() && spot.y() > room.floorY()
                && spot.y() <= room.floorY() + room.height();
    }
}
