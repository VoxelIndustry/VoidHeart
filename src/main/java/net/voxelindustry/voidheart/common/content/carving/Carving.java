package net.voxelindustry.voidheart.common.content.carving;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.BitSet;
import java.util.List;

/**
 * A carving laid on a wall, and which of its fragments are in place. Never changed in place: filling or losing a fragment gives a new one.
 */
public final class Carving
{
    public static final Codec<Carving> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(Carving::id),
            CarvingKind.CODEC.fieldOf("kind").forGetter(Carving::kind),
            BlockPos.CODEC.fieldOf("anchor").forGetter(carving -> carving.frame.anchor()),
            Direction.CODEC.fieldOf("facing").forGetter(carving -> carving.frame.facing()),
            Codec.INT.listOf().fieldOf("filled").forGetter(Carving::filledList)
    ).apply(instance, Carving::new));

    public static final StreamCodec<ByteBuf, Carving> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Carving::id,
            ByteBufCodecs.idMapper(index -> CarvingKind.values()[index], CarvingKind::ordinal), Carving::kind,
            BlockPos.STREAM_CODEC, carving -> carving.frame.anchor(),
            Direction.STREAM_CODEC, carving -> carving.frame.facing(),
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Carving::filledList,
            Carving::new);

    private final int          id;
    private final CarvingKind  kind;
    private final CarvingFrame frame;
    private final BitSet       filled;

    private Carving(int id, CarvingKind kind, BlockPos anchor, Direction facing, List<Integer> filled)
    {
        this.id = id;
        this.kind = kind;
        frame = CarvingFrame.of(kind, anchor, facing);
        this.filled = new BitSet(kind.pieces());
        for (int cell : filled)
            if (cell >= 0 && cell < kind.pieces())
                this.filled.set(cell);
    }

    private Carving(int id, CarvingKind kind, CarvingFrame frame, BitSet filled)
    {
        this.id = id;
        this.kind = kind;
        this.frame = frame;
        this.filled = filled;
    }

    public static Carving begun(int id, CarvingKind kind, CarvingFrame frame, int cell)
    {
        var filled = new BitSet(kind.pieces());
        filled.set(cell);
        return new Carving(id, kind, frame, filled);
    }

    public int id()
    {
        return id;
    }

    public CarvingKind kind()
    {
        return kind;
    }

    public CarvingFrame frame()
    {
        return frame;
    }

    /** A copy of which cells are filled. */
    public BitSet filled()
    {
        return (BitSet) filled.clone();
    }

    public boolean isFilled(int cell)
    {
        return filled.get(cell);
    }

    public int count()
    {
        return filled.cardinality();
    }

    public boolean isComplete()
    {
        return filled.cardinality() >= kind.pieces();
    }

    public Carving with(int cell)
    {
        var next = filled();
        next.set(cell);
        return new Carving(id, kind, frame, next);
    }

    /** The carving without the fragments touching the given blocks, as bits from {@link CarvingPattern#blocksOf}. */
    public Carving without(long blocks)
    {
        var next = filled();
        var pattern = kind.pattern();
        for (int cell = filled.nextSetBit(0); cell >= 0; cell = filled.nextSetBit(cell + 1))
            if ((pattern.blocksOf(cell) & blocks) != 0)
                next.clear(cell);
        return new Carving(id, kind, frame, next);
    }

    /** A key for what is drawn of it: which fragments are in place. */
    public String fillKey()
    {
        var key = new StringBuilder(kind.getSerializedName());
        for (long word : filled.toLongArray())
            key.append('_').append(Long.toHexString(word));
        return key.toString();
    }

    private List<Integer> filledList()
    {
        return filled.stream().boxed().toList();
    }

    @Override
    public boolean equals(Object other)
    {
        return other instanceof Carving carving && carving.id == id && carving.kind == kind && carving.frame.equals(frame) && carving.filled.equals(filled);
    }

    @Override
    public int hashCode()
    {
        return id * 31 + filled.hashCode();
    }
}
