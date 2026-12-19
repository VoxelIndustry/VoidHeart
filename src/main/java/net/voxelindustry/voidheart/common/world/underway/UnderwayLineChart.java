package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;

import java.util.HashSet;
import java.util.function.LongPredicate;

/**
 * What a line map of the Underway shows: a window of districts round its own sector, with the lines through them and the state of every tunnel, which
 * stations and posts the sector holds, its hub and the atelier the hub leads to, and where the map hangs. From the seed and a district's position alone.
 *
 * @param minX     the westernmost district shown
 * @param minZ     the northernmost district shown
 * @param size     how many districts the window shows each way
 * @param here     the place in the window of the district the map hangs in, as {@code z * size + x}
 * @param cells    what stands under each district of the window, a {@code KIND_} and for a post the side its gallery leaves by, as {@code KIND_POST + side}
 * @param links    the state of the tunnel leaving each district of the window to the east then to the south, as an {@link UnderwayLink} ordinal each, with
 *                 {@link #OPENED} on a gate thrown open
 * @param atelier  the place in the window of the atelier the sector's hub leads to, or -1
 */
public record UnderwayLineChart(int minX, int minZ, int size, int here, byte[] cells, byte[] links, int atelier)
{
    public static final byte KIND_NONE = 0;
    public static final byte KIND_STATION = 1;
    public static final byte KIND_HUB = 2;
    /** A station or hub of another sector. */
    public static final byte KIND_STATION_AWAY = 3;
    public static final byte KIND_HUB_AWAY = 4;
    public static final byte KIND_ATELIER = 5;
    /** A post of the sector, plus the side its gallery leaves by. */
    public static final byte KIND_POST = 8;
    /** The most districts a map shows each way, enough for a sealed region's sector and the gates round it. */
    public static final int MOST = 15;
    /** Marks a gate's tunnel whose gate was thrown open; the sector shown stays the one its gates shut. */
    public static final byte OPENED = 0x40;

    public static UnderwayLineChart of(long seed, DistrictPos here)
    {
        return of(seed, here, gate -> false);
    }

    /** @param opened whether a gate, packed as {@link UnderwayGates.Gate#pack()}, was thrown open */
    public static UnderwayLineChart of(long seed, DistrictPos here, LongPredicate opened)
    {
        // Under an atelier, the map is of the sector of the hub its gallery leads from
        var built = Ateliers.at(seed, here);
        var station = built != null ? built.hub() : UnderwayNetwork.nodeAt(seed, here).isOnLine() ? here : UnderwayNetwork.stationOf(seed, here);
        var stations = UnderwayWayfinding.stations(seed, station);
        var posts = new HashSet<>(UnderwayWayfinding.posts(seed, stations));
        var site = UnderwayWayfinding.atelierOf(seed, stations);

        int minX = here.x(), maxX = here.x(), minZ = here.z(), maxZ = here.z();
        var shown = new HashSet<>(stations.keySet());
        shown.addAll(posts);
        if (site != null)
            shown.add(site.district());
        for (var pos : shown)
        {
            minX = Math.min(minX, pos.x());
            maxX = Math.max(maxX, pos.x());
            minZ = Math.min(minZ, pos.z());
            maxZ = Math.max(maxZ, pos.z());
        }
        // A district round it all, to show the gates that close the sector and the lines beyond
        int size = Math.min(MOST, Math.max(maxX - minX, maxZ - minZ) + 3);
        // The middle rounded up, so an odd extent keeps a district on each side
        int left = Math.clamp(Math.floorDiv(minX + maxX + 1, 2) - size / 2, here.x() - size + 1, here.x());
        int top = Math.clamp(Math.floorDiv(minZ + maxZ + 1, 2) - size / 2, here.z() - size + 1, here.z());

        var cells = new byte[size * size];
        var links = new byte[size * size * 2];
        int atelier = -1;
        for (int z = 0; z < size; z++)
        {
            for (int x = 0; x < size; x++)
            {
                var pos = new DistrictPos(left + x, top + z);
                int at = z * size + x;
                if (Ateliers.at(seed, pos) != null)
                {
                    cells[at] = KIND_ATELIER;
                    if (site != null && site.district().equals(pos))
                        atelier = at;
                }
                else
                {
                    var node = UnderwayNetwork.nodeAt(seed, pos);
                    boolean ours = stations.containsKey(pos);
                    cells[at] = switch (node)
                    {
                        case HUB -> ours ? KIND_HUB : KIND_HUB_AWAY;
                        case STATION -> ours ? KIND_STATION : KIND_STATION_AWAY;
                        case POST -> posts.contains(pos) ? (byte) (KIND_POST + UnderwayNetwork.galleryDirection(seed, pos)) : KIND_NONE;
                    };
                }
                links[at * 2] = link(seed, pos, true, opened);
                links[at * 2 + 1] = link(seed, pos, false, opened);
            }
        }
        return new UnderwayLineChart(left, top, size, (here.z() - top) * size + (here.x() - left), cells, links, atelier);
    }

    private static byte link(long seed, DistrictPos pos, boolean east, LongPredicate opened)
    {
        var link = UnderwayNetwork.linkFrom(seed, pos, east ? Compass.EAST : Compass.SOUTH);
        boolean thrown = link == UnderwayLink.GATED && opened.test(new UnderwayGates.Gate(pos.x(), pos.z(), east).pack());
        return (byte) (link.ordinal() | (thrown ? OPENED : 0));
    }

    public byte cell(int x, int z)
    {
        return cells[z * size + x];
    }

    /** @return the tunnel leaving a district of the window east, or south when not {@code east} */
    public UnderwayLink link(int x, int z, boolean east)
    {
        return UnderwayLink.values()[links[(z * size + x) * 2 + (east ? 0 : 1)] & ~OPENED];
    }

    /** @return whether the gate in the tunnel leaving a district of the window east, or south, was thrown open */
    public boolean isOpened(int x, int z, boolean east)
    {
        return (links[(z * size + x) * 2 + (east ? 0 : 1)] & OPENED) != 0;
    }

    /** @return whether any gate shown was thrown open */
    public boolean anyOpened()
    {
        for (byte link : links)
        {
            if ((link & OPENED) != 0)
                return true;
        }
        return false;
    }

    public static boolean isPost(byte cell)
    {
        return cell >= KIND_POST;
    }

    /** @return whether a district of the window belongs to the map's own sector */
    public boolean isOurs(int x, int z)
    {
        byte cell = cell(x, z);
        return cell == KIND_STATION || cell == KIND_HUB || isPost(cell);
    }
}
