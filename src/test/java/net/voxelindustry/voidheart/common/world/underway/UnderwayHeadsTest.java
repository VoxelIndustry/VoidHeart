package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Each armed station has one head unit, its Stoker, standing in its power plant or failing one a living bay, each armed hub its Marshal, standing in its
 * control room, or in a living bay where the water drowned the rail level, and each armed post its Gunlayer, standing in its vestibule. Each stands on open
 * floor with room round it and over it, is never refitted, never in a bay held behind a surge door, and on the emergency circuit. A breached fort has
 * none, nor has a fort a world kept from before armed forts.
 */
class UnderwayHeadsTest
{
    private static final long[] SEEDS = { 1L, 1234L, -987654321L, 77L };
    private static final int RANGE = 4;

    @Test
    void everyArmedStationAndHubHasItsHead()
    {
        int stations = 0;
        int hubs = 0;
        int posts = 0;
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
                    String where = fort.node() + " " + fort.ruin() + " under " + pos + " of seed " + seed;
                    var heads = fort.units().stream().filter(unit -> unit.kind().isHead()).toList();
                    var unarmed = ArmedForts.unarmed(() -> UnderwayPlans.plan(seed, pos));
                    assertThat(unarmed.units()).as("head units of the unarmed %s", where).noneMatch(unit -> unit.kind().isHead());
                    // The void burnt out what guarded the fort it broke into, its head with the rest
                    var kind = UnderwayUnitKind.headOf(fort.node());
                    if (kind == null || fort.ruin() == UnderwayRuin.BREACHED)
                    {
                        assertThat(heads).as("head units of the %s", where).isEmpty();
                        continue;
                    }
                    switch (kind)
                    {
                        case STOKER -> stations++;
                        case MARSHAL -> hubs++;
                        default -> posts++;
                    }
                    assertThat(heads).as("head units of the %s", where).hasSize(1);
                    var head = heads.getFirst();
                    String what = "the " + kind + " of the " + where;
                    assertThat(head.kind()).as("the head unit of the %s", where).isEqualTo(kind);
                    assertThat(head.refit()).as("the refit of %s", what).isNull();
                    assertThat(head.emergency()).as("whether %s is on the emergency circuit", what).isTrue();
                    checkRoom(fort, head, what);
                    checkClear(seed, fort, head, what);
                    assertThat(fort.surges()).as("held bays round %s", what).noneMatch(surge -> surge.holds(head.along(), head.y(), head.across()));
                    assertThat(fort.waves()).as("waves of the %s", where).allSatisfy(wave -> assertThat(wave.units()).noneMatch(unit -> unit.kind().isHead()));
                }
            }
        }
        assertThat(stations).as("stations among the forts tried").isGreaterThan(5);
        assertThat(hubs).as("hubs among the forts tried").isGreaterThan(2);
        assertThat(posts).as("posts among the forts tried").isGreaterThan(5);
    }

    /** It stands in its room when the fort has it and it is not drowned, else in a living bay. */
    private static void checkRoom(UnderwayFort fort, UnderwayUnit head, String what)
    {
        var homeKind = switch (head.kind())
        {
            case MARSHAL -> UnderwayRoomKind.CONTROL_ROOM;
            case GUNLAYER -> UnderwayRoomKind.VESTIBULE;
            default -> UnderwayRoomKind.POWER_PLANT;
        };
        var home = fort.rooms().stream().filter(room -> room.kind() == homeKind).findFirst().orElse(null);
        boolean drowned = home != null && fort.ruin() == UnderwayRuin.FLOODED && UnderwaySection.at(home.floorY() + 1) == UnderwaySection.RAIL;
        var room = fort.rooms().stream().filter(candidate -> inside(candidate, head)).findFirst().orElse(null);
        assertThat(room).as("the room of %s", what).isNotNull();
        if (home != null && !drowned)
        {
            assertThat(room).as("the room of %s", what).isEqualTo(home);
            return;
        }
        assertThat(room.kind().bayWidth()).as("the room of %s, a %s", what, room.kind()).isPositive();
        assertThat(room.floorY()).as("the floor of the room of %s", what).isEqualTo(UnderwayLevels.LIVING_FLOOR);
        assertThat(head.section()).as("the section of %s", what).isEqualTo(UnderwaySection.LIVING);
    }

    /** Its footprint, 3 by 3 or for the Gunlayer 1 by 1, and 3 high, is open air over a floor, with nothing of the fort's in it. */
    private static void checkClear(long seed, UnderwayFort fort, UnderwayUnit head, String where)
    {
        var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
        canvas.reset(fort.pos().originX(), fort.pos().originZ());
        UnderwayPlans.paint(seed, canvas);
        var frame = fort.frame();
        int reach = head.kind().headReach();
        for (int along = head.along() - reach; along <= head.along() + reach; along++)
        {
            for (int across = head.across() - reach; across <= head.across() + reach; across++)
            {
                int x = frame.x(along, across);
                int z = frame.z(along, across);
                assertThat(canvas.get(x, head.y() - 1, z)).as("the floor under %d %d %d by %s", x, head.y() - 1, z, where).isNotEqualTo(UnderwayMaterial.AIR);
                for (int y = head.y(); y < head.y() + UnderwayUnitKind.HEAD_CLEAR; y++)
                {
                    assertThat(canvas.get(x, y, z)).as("the air at %d %d %d by %s", x, y, z, where).isEqualTo(UnderwayMaterial.AIR);
                    assertThat(canvas.propAt(x, y, z)).as("a prop at %d %d %d by %s", x, y, z, where).isNull();
                }
            }
        }
    }

    private static boolean inside(UnderwayRoom room, UnderwayUnit unit)
    {
        return unit.along() >= room.a0() && unit.along() <= room.a1() && unit.across() >= room.c0() && unit.across() <= room.c1() && unit.y() == room.floorY() + 1;
    }

}
