package net.voxelindustry.voidheart.common.content.oculus;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.beholder.BeholderRegistry;
import net.voxelindustry.voidheart.common.content.beholder.BeholderTile;
import net.voxelindustry.voidheart.common.content.shores.window.TideWindows;
import net.voxelindustry.voidheart.common.energy.grid.GridLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * What a table can make out of the land it shows: around itself dimly, around its owners' beholders, with a Tide Lens through their panes, and
 * once {@link OculusGridSight#RESEARCH} is known, dimly around every pylon and lantern of the network it stands in. Elsewhere it only knows the lay of
 * the land as the world was first shaped.
 *
 * @param network whether the table sees through a network, which lets it lay the network's current over its land
 */
public record OculusSight(List<Source> sources, boolean network)
{
    public static final int MAX_SOURCES = 256;

    public static final StreamCodec<ByteBuf, OculusSight> STREAM_CODEC = StreamCodec.composite(
            Source.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_SOURCES)), OculusSight::sources,
            ByteBufCodecs.BOOL, OculusSight::network,
            OculusSight::new);

    public OculusSight(List<Source> sources)
    {
        this(sources, false);
    }

    public enum Resolution
    {
        /**
         * Only the elevation of the land is known.
         */
        UNSEEN,
        /**
         * The land and the presence of entities, but not who or what they are.
         */
        LOW,
        /**
         * Player names and mob types too.
         */
        HIGH
    }

    /**
     * A point seeing the land around it, measured horizontally from its block center.
     *
     * @param beholder whether it is a beholder rather than the table itself
     * @param mate     whether it is a beholder of a covenant mate of the table's owners, rather than their own
     */
    public record Source(BlockPos pos, int lowRange, int highRange, boolean beholder, boolean mate)
    {
        public static final StreamCodec<ByteBuf, Source> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Source::pos,
                ByteBufCodecs.VAR_INT, Source::lowRange,
                ByteBufCodecs.VAR_INT, Source::highRange,
                ByteBufCodecs.BOOL, Source::beholder,
                ByteBufCodecs.BOOL, Source::mate,
                Source::new);

        double distanceSq(double x, double z)
        {
            double dx = x - (pos.getX() + 0.5);
            double dz = z - (pos.getZ() + 0.5);
            return dx * dx + dz * dz;
        }

        /**
         * Whether any column of this chunk lies within the low range.
         */
        boolean touchesChunk(int chunkX, int chunkZ)
        {
            double minX = SectionPos.sectionToBlockCoord(chunkX);
            double minZ = SectionPos.sectionToBlockCoord(chunkZ);
            double nearestX = Math.clamp(pos.getX() + 0.5, minX + 0.5, minX + 15.5);
            double nearestZ = Math.clamp(pos.getZ() + 0.5, minZ + 0.5, minZ + 15.5);
            return distanceSq(nearestX, nearestZ) <= (double) lowRange * lowRange;
        }
    }

    public Resolution resolutionAt(double x, double z)
    {
        var best = Resolution.UNSEEN;
        for (var source : sources)
        {
            double distanceSq = source.distanceSq(x, z);
            if (source.highRange() > 0 && distanceSq <= (double) source.highRange() * source.highRange())
                return Resolution.HIGH;
            if (source.lowRange() > 0 && distanceSq <= (double) source.lowRange() * source.lowRange())
                best = Resolution.LOW;
        }
        return best;
    }

    /**
     * Whether the land of a block column is seen, by its block coordinates.
     */
    public boolean seesColumn(int x, int z)
    {
        return resolutionAt(x + 0.5, z + 0.5) != Resolution.UNSEEN;
    }

    public boolean touchesChunk(int chunkX, int chunkZ)
    {
        return sources.stream().anyMatch(source -> source.touchesChunk(chunkX, chunkZ));
    }

    /**
     * The table sees around its center, and its owners' beholders in the same dimension see for it, as far as the ley reaching them lets them.
     */
    public static OculusSight of(ServerLevel level, BlockPos table)
    {
        var footprint = OculusTableStructure.footprint(level, table);
        if (footprint.isEmpty())
            return new OculusSight(List.of());

        var config = VoidHeartConfig.get();
        var sources = new ArrayList<Source>();
        var center = BlockPos.containing(footprint.get().centerX(), footprint.get().y(), footprint.get().centerZ());
        if (config.oculusTableSightRange > 0)
            sources.add(new Source(center, config.oculusTableSightRange, 0, false, false));

        var owners = OculusTableStructure.owners(level, table);
        addBeholders(level, BeholderRegistry.get(level).ownedBy(owners), false, sources);

        // Then the beholders of their covenant's mates
        var mates = new java.util.HashSet<java.util.Optional<java.util.UUID>>();
        for (var owner : owners)
            owner.ifPresent(id -> net.voxelindustry.voidheart.common.content.covenant.Covenants.matesOf(level.getServer(), id).forEach(mate -> mates.add(java.util.Optional.of(mate))));
        mates.removeAll(owners);
        if (!mates.isEmpty())
            addBeholders(level, BeholderRegistry.get(level).ownedBy(mates), true, sources);

        var tile = OculusTableStructure.getTile(level, table);
        if (tile != null && tile.getView().windows())
        {
            addWindows(TideWindows.get(level).windowsOf(owners), false, sources);
            if (!mates.isEmpty())
                addWindows(TideWindows.get(level).windowsOf(mates), true, sources);
        }

        // Last, so a vast network never crowds out the beholders and windows
        var network = OculusGridSight.of(level, table);
        for (var pylon : network.pylons())
        {
            if (sources.size() >= MAX_SOURCES)
                break;
            sources.add(new Source(pylon.bundle(), GridLayout.sightRadius(pylon), 0, false, false));
        }
        return new OculusSight(sources, !network.isEmpty());
    }

    private static void addWindows(List<BlockPos> windows, boolean mate, List<Source> sources)
    {
        for (var window : windows)
        {
            if (sources.size() >= MAX_SOURCES)
                break;
            sources.add(new Source(window, TideWindows.SIGHT, 0, false, mate));
        }
    }

    private static void addBeholders(ServerLevel level, Iterable<BlockPos> beholders, boolean mate, List<Source> sources)
    {
        var config = VoidHeartConfig.get();
        for (var beholder : beholders)
        {
            if (sources.size() >= MAX_SOURCES)
                break;
            float sight = BeholderTile.sightAt(level, beholder);
            if (sight > 0)
                sources.add(new Source(beholder, Math.round(config.beholderLowRange * sight), Math.round(config.beholderHighRange * sight), true, mate));
        }
    }
}
