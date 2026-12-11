package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;

import java.util.List;

/**
 * Everything built under one district, laid out in its frame: a station, a hub or a post.
 *
 * @param hatchAlong  where the hatch's shaft starts along the frame, on the districts' lattice of cells
 * @param hatchAcross where the hatch's shaft starts across the frame
 * @param footAlong   a block at the foot of the hatch's stairs, on the entry level
 * @param footAcross  the same block, across the frame
 * @param units       its security that still works, each named for good by its place in this list
 * @param temple      the bay its cult took, or null when it has none
 * @param caches      its lockers and supply crates, none in a fort that isn't armed
 * @param waves       what each section holds in reserve against a party, its units named after the fort's own in this order
 * @param surges      the bays of a flooded fort that the water rose into and their doors still hold
 */
public record UnderwayFort(DistrictPos pos, UnderwayNode node, UnderwayFrame frame, UnderwayRuin ruin, int hatchAlong, int hatchAcross, int footAlong, int footAcross,
                           List<UnderwayRoom> rooms, List<UnderwayOpening> openings, List<UnderwayShaft> shafts, List<UnderwayStroke> strokes, List<UnderwayPropSpot> props,
                           List<UnderwayUnit> units, UnderwayTemple temple, List<UnderwayCache> caches, List<UnderwayWave> waves,
                           List<UnderwaySurge> surges)
{
    /** @return where the breaker cabinet of a section hangs, or null when it has none */
    public UnderwayPropSpot cabinet(UnderwaySection section)
    {
        for (var spot : props)
        {
            if (spot.prop() == UnderwayProp.BREAKER_CABINET && UnderwaySection.at(spot.y()) == section)
                return spot;
        }
        return null;
    }

    /** @return how many units guard a section */
    public int unitCount(UnderwaySection section)
    {
        int count = 0;
        for (var unit : units)
        {
            if (unit.section() == section)
                count++;
        }
        return count;
    }

    /** @return the unit of the fort or of one of its waves named by that index, or null when there is none */
    public UnderwayUnit unit(int index)
    {
        if (index < 0)
            return null;
        if (index < units.size())
            return units.get(index);
        int first = units.size();
        for (var wave : waves)
        {
            if (index < first + wave.units().size())
                return wave.units().get(index - first);
            first += wave.units().size();
        }
        return null;
    }

    /** @return the indices of the units of that wave of a section, empty when the section holds no such wave */
    public List<Integer> wave(UnderwaySection section, int number)
    {
        int first = units.size();
        for (var wave : waves)
        {
            if (wave.section() == section && wave.number() == number)
            {
                int start = first;
                return java.util.stream.IntStream.range(start, start + wave.units().size()).boxed().toList();
            }
            first += wave.units().size();
        }
        return List.of();
    }

    /** @return how many waves a section holds in reserve */
    public int waveCount(UnderwaySection section)
    {
        int count = 0;
        for (var wave : waves)
        {
            if (wave.section() == section)
                count++;
        }
        return count;
    }

    /** @return whether a unit index names one of the waves' units rather than one the fort was built with */
    public boolean isWaveUnit(int index)
    {
        return index >= units.size() && unit(index) != null;
    }

    /** @return the lowest x of the 8 x 8 hatch in the floor of the district above */
    public int hatchX()
    {
        return Math.min(frame.x(hatchAlong, hatchAcross), frame.x(hatchAlong + StairShaft.SIZE - 1, hatchAcross + StairShaft.SIZE - 1));
    }

    /** @return the hatch's cell on the lattice of the district above, counted along x. A cell lies between it and the district's faces. */
    public int hatchI()
    {
        return (hatchX() - pos.originX()) / DistrictPos.CELL;
    }

    /** @return the hatch's cell on the lattice of the district above, counted along z */
    public int hatchJ()
    {
        return (hatchZ() - pos.originZ()) / DistrictPos.CELL;
    }

    /** @return the lowest z of the 8 x 8 hatch in the floor of the district above */
    public int hatchZ()
    {
        return Math.min(frame.z(hatchAlong, hatchAcross), frame.z(hatchAlong + StairShaft.SIZE - 1, hatchAcross + StairShaft.SIZE - 1));
    }
}
