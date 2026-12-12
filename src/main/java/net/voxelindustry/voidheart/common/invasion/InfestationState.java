package net.voxelindustry.voidheart.common.invasion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every secondary infestation a spreader started on the overworld: its flesh nexus, the breach whose matter it gathers for, and how far its front has
 * spread. One whose nexus was destroyed is gone from here, though the flesh it grew stays.
 */
public class InfestationState extends SavedData
{
    public static final class Infestation
    {
        // An artery whole, or growing for the first time
        public static final long NOT_CUT = Long.MIN_VALUE;

        public static final Codec<Infestation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("nexus").forGetter(Infestation::nexus),
                Codec.LONG.fieldOf("node").forGetter(Infestation::node),
                Codec.INT.optionalFieldOf("front", 0).forGetter(Infestation::front),
                Codec.INT.optionalFieldOf("artery", 0).forGetter(Infestation::artery),
                Codec.LONG.optionalFieldOf("cut_at", NOT_CUT).forGetter(Infestation::cutAt)
        ).apply(instance, Infestation::new));

        private final BlockPos nexus;
        private final long     node;
        private       int      front;
        private       int      artery;
        private       long     cutAt;

        public Infestation(BlockPos nexus, long node, int front)
        {
            this(nexus, node, front, 0, NOT_CUT);
        }

        private Infestation(BlockPos nexus, long node, int front, int artery, long cutAt)
        {
            this.nexus = nexus.immutable();
            this.node = node;
            this.front = Math.max(0, front);
            this.artery = Math.max(0, artery);
            this.cutAt = cutAt;
        }

        /**
         * How many columns of its artery are laid, in the order {@link ArteryPath} gives them.
         */
        public int artery()
        {
            return artery;
        }

        void setArtery(int artery)
        {
            this.artery = Math.max(0, artery);
        }

        /**
         * When its artery was last cut, or {@link #NOT_CUT} while it is whole or growing for the first time.
         */
        public long cutAt()
        {
            return cutAt;
        }

        /**
         * Whether its artery is cut and not yet grown back, so nothing it gathers reaches its breach.
         */
        public boolean isCut()
        {
            return cutAt != NOT_CUT;
        }

        void cut(int at, long now)
        {
            artery = Math.min(artery, Math.max(0, at));
            cutAt = now;
        }

        void heal()
        {
            cutAt = NOT_CUT;
        }

        public BlockPos nexus()
        {
            return nexus;
        }

        /**
         * The node of the breach it gathers for.
         */
        public long node()
        {
            return node;
        }

        public int front()
        {
            return front;
        }

        void setFront(int front)
        {
            this.front = front;
        }

        public boolean covers(double x, double z)
        {
            double dx = x - nexus.getX() - 0.5, dz = z - nexus.getZ() - 0.5;
            return dx * dx + dz * dz <= (double) InvasionBalance.NEXUS_RADIUS * InvasionBalance.NEXUS_RADIUS;
        }
    }

    public static final Codec<InfestationState> CODEC = Infestation.CODEC.listOf().fieldOf("infestations").codec()
            .xmap(InfestationState::new, state -> state.infestations);

    public static final SavedDataType<InfestationState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "infestations"), InfestationState::new,
            CODEC, null);

    private final List<Infestation> infestations = new ArrayList<>();

    public InfestationState()
    {
    }

    private InfestationState(List<Infestation> saved)
    {
        infestations.addAll(saved);
    }

    public static InfestationState get(ServerLevel level)
    {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Infestation> all()
    {
        return Collections.unmodifiableList(infestations);
    }

    public @Nullable Infestation at(BlockPos nexus)
    {
        for (var infestation : infestations)
            if (infestation.nexus().equals(nexus))
                return infestation;
        return null;
    }

    public @Nullable Infestation covering(double x, double z)
    {
        for (var infestation : infestations)
            if (infestation.covers(x, z))
                return infestation;
        return null;
    }

    public void add(Infestation infestation)
    {
        infestations.add(infestation);
        setDirty();
    }

    public void remove(BlockPos nexus)
    {
        if (infestations.removeIf(infestation -> infestation.nexus().equals(nexus)))
            setDirty();
    }

    public void changed()
    {
        setDirty();
    }
}
