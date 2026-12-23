package net.voxelindustry.voidheart.common.world.atelier;

import net.voxelindustry.voidheart.common.content.atelier.AtelierStarFloorBlock;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.EnumSet;

import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;
import static org.assertj.core.api.Assertions.assertThat;

class AtelierFurnishingTest
{
    private final AtelierPlan plan = AtelierPlan.get();

    @Test
    void everyBayIsFurnishedAndLit()
    {
        var furnished = EnumSet.noneOf(AtelierRoomKind.class);
        var lit = EnumSet.noneOf(AtelierRoomKind.class);
        for (var room : plan.rooms())
        {
            for (int y = room.floorY() + 1; y <= room.floorY() + room.height(); y++)
            {
                for (int z = room.z0(); z <= room.z1(); z++)
                {
                    for (int x = room.x0(); x <= room.x1(); x++)
                    {
                        int placed = plan.prop(x, y, z);
                        if (placed == NO_PROP)
                            continue;
                        furnished.add(room.kind());
                        if (light(placed) > 0)
                            lit.add(room.kind());
                    }
                }
            }
        }
        var bare = EnumSet.of(AtelierRoomKind.FORECOURT, AtelierRoomKind.ORRERY_HALL, AtelierRoomKind.GRAND_STAIR, AtelierRoomKind.STAIR_TOWER);
        assertThat(furnished).containsAll(EnumSet.complementOf(bare));
        assertThat(lit).containsAll(EnumSet.allOf(AtelierRoomKind.class));
    }

    /** A prop spanning blocks is placed whole, and every prop is used somewhere. */
    @Test
    void propsArePlacedWhole()
    {
        // Each piece points back to the corner its prop was laid from; every corner must gather all of its prop's pieces
        var placements = new java.util.HashMap<String, java.util.Set<Integer>>();
        var used = EnumSet.noneOf(AtelierProp.class);
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int z = 0; z < LENGTH; z++)
            {
                for (int x = 0; x < WIDTH; x++)
                {
                    int placed = plan.prop(x, y, z);
                    if (placed == NO_PROP || isUnderwayProp(placed))
                        continue;
                    var prop = AtelierProp.of(propOrdinal(placed));
                    int facing = propFacing(placed);
                    var piece = prop.pieces().stream().filter(candidate -> candidate.index() == propPiece(placed)).findFirst().orElseThrow();
                    int[] at = prop.turned(piece.x(), piece.z(), facing);
                    placements.computeIfAbsent(prop + " " + facing + " " + (x - at[0]) + " " + (y - piece.y()) + " " + (z - at[1]), key -> new java.util.HashSet<>())
                            .add(piece.index());
                    used.add(prop);
                }
            }
        }
        for (var placement : placements.entrySet())
        {
            var prop = AtelierProp.valueOf(placement.getKey().split(" ")[0]);
            assertThat(placement.getValue()).as("pieces of %s", placement.getKey()).hasSize(prop.pieces().size());
        }
        var unused = EnumSet.allOf(AtelierProp.class);
        unused.removeAll(used);
        // The wreck is left where the Mess falls
        unused.remove(AtelierProp.MESS_WRECK);
        // These stand in the transport wrecked on the Shores, where ShoresTransportTest looks for them
        unused.removeAll(AtelierProp.TRANSPORTS);
        assertThat(unused).as("props never placed").isEmpty();
    }

    /** Light spread the way the game spreads it, a level lost each block through open air, from the lamps and the powered star chart, reaches every floor of the route. */
    @Test
    void theRouteIsNeverDark()
    {
        int[] light = spread();
        var walker = new AtelierWalker(plan, ENTRY_X, ENTRY_Y, ENTRY_Z, true, true);
        var report = new StringBuilder();
        var darkRooms = EnumSet.noneOf(AtelierRoomKind.class);
        for (var room : plan.rooms())
        {
            int darkest = 15, dark = 0, cells = 0;
            for (int y = room.floorY() + 1; y <= room.floorY() + room.height(); y++)
            {
                for (int z = room.z0(); z <= room.z1(); z++)
                {
                    for (int x = room.x0(); x <= room.x1(); x++)
                    {
                        if (!walker.reaches(x, y, z))
                            continue;
                        int level = light[index(x, y, z)];
                        darkest = Math.min(darkest, level);
                        cells++;
                        if (level < 4)
                            dark++;
                    }
                }
            }
            report.append(String.format("%-20s darkest %2d, %4d of %5d places under 4%n", room.kind(), darkest, dark, cells));
            if (darkest < 2)
                darkRooms.add(room.kind());
        }
        System.out.println(report);
        assertThat(darkRooms).as("rooms with a dark floor").isEmpty();
    }

    @Test
    void theDeskAndTheVaultHaveRoomBeforeThemAndTheStarChartIsBare()
    {
        assertThat(plan.isFree(DIARY_X, DIARY_Y, DIARY_Z)).isTrue();
        assertThat(AtelierProp.of(propOrdinal(plan.prop(REWARD_X, REWARD_Y, REWARD_Z)))).isEqualTo(AtelierProp.REWARD_VAULT);
        assertThat(plan.isFree(REWARD_X, REWARD_Y, REWARD_Z + 1)).isTrue();
        assertThat(AtelierProp.of(propOrdinal(plan.prop(DIARY_X, DIARY_Y, DIARY_Z - 1)))).isEqualTo(AtelierProp.STUDY_DESK);
        assertThat(plan.prop(DIARY_X, DIARY_Y, DIARY_Z - 1)).isNotEqualTo(NO_PROP);
        for (int z = 0; z < LENGTH; z++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                if (!onStarFloor(x, z))
                    continue;
                for (int y = FOUNDRY_FLOOR + 1; y <= FOUNDRY_FLOOR + 2; y++)
                {
                    int placed = plan.prop(x, y, z);
                    // But the gantry the Mess stands in
                    if (placed != NO_PROP && !isUnderwayProp(placed) && AtelierProp.of(propOrdinal(placed)) == AtelierProp.MESS_GANTRY)
                        continue;
                    assertThat(placed).as("nothing stands on the star chart at %d %d %d", x, y, z).isEqualTo(NO_PROP);
                }
            }
        }
    }

    private int[] spread()
    {
        int[] light = new int[WIDTH * LENGTH * HEIGHT];
        var open = new ArrayDeque<int[]>();
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int z = 0; z < LENGTH; z++)
            {
                for (int x = 0; x < WIDTH; x++)
                {
                    int placed = plan.prop(x, y, z);
                    int level = placed != NO_PROP ? light(placed) : plan.material(x, y, z) == AtelierMaterial.STAR_FLOOR ? AtelierStarFloorBlock.GLOW : 0;
                    if (level > 0)
                    {
                        light[index(x, y, z)] = level;
                        open.add(new int[] { x, y, z });
                    }
                }
            }
        }
        int[][] steps = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
        while (!open.isEmpty())
        {
            int[] at = open.poll();
            int level = light[index(at[0], at[1], at[2])] - 1;
            if (level <= 0)
                continue;
            for (int[] step : steps)
            {
                int x = at[0] + step[0], y = at[1] + step[1], z = at[2] + step[2];
                if (!inside(x, y, z) || !letsLightThrough(plan.material(x, y, z)) || light[index(x, y, z)] >= level)
                    continue;
                light[index(x, y, z)] = level;
                open.add(new int[] { x, y, z });
            }
        }
        return light;
    }

    /** Railings are fences, which light passes through. */
    private static boolean letsLightThrough(AtelierMaterial material)
    {
        return material == AtelierMaterial.AIR || material == AtelierMaterial.RAILING;
    }

    private static int light(int placed)
    {
        return isUnderwayProp(placed) ? UnderwayProp.of(propOrdinal(placed)).light() : AtelierProp.of(propOrdinal(placed)).light();
    }

    private static int index(int x, int y, int z)
    {
        return (y * LENGTH + z) * WIDTH + x;
    }
}
