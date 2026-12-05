package net.voxelindustry.voidheart.common.invasion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Locale;

/**
 * The tentacle one rib sends out, planned once when it first can be and kept in its {@link Breach}: the blocks of its body in the order they grow, the
 * blocks it digs out where the ground held no hollow, and the acid its pool takes, each laid in turn.
 */
public final class Tentacle
{
    public enum Stage implements StringRepresentable
    {
        GROWING,
        DIGGING,
        FILLING,
        DONE;

        public static final Codec<Stage> CODEC = StringRepresentable.fromEnum(Stage::values);

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Codec<Tentacle> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("rib").forGetter(Tentacle::rib),
            Stage.CODEC.optionalFieldOf("stage", Stage.GROWING).forGetter(Tentacle::stage),
            Codec.INT.optionalFieldOf("progress", 0).forGetter(Tentacle::progress),
            BlockPos.CODEC.listOf().optionalFieldOf("body", List.of()).forGetter(Tentacle::body),
            BlockPos.CODEC.listOf().optionalFieldOf("dig", List.of()).forGetter(Tentacle::dig),
            BlockPos.CODEC.listOf().optionalFieldOf("fill", List.of()).forGetter(Tentacle::fill)
    ).apply(instance, Tentacle::new));

    private final int             rib;
    private       Stage           stage;
    private       int             progress;
    private final List<BlockPos> body;
    private final List<BlockPos> dig;
    private final List<BlockPos> fill;

    public Tentacle(int rib, Stage stage, int progress, List<BlockPos> body, List<BlockPos> dig, List<BlockPos> fill)
    {
        this.rib = rib;
        this.stage = stage;
        this.progress = Math.max(0, progress);
        this.body = List.copyOf(body);
        this.dig = List.copyOf(dig);
        this.fill = List.copyOf(fill);
        // Planned or read back, it starts on a stage with something left to do
        settle();
    }

    public int rib()
    {
        return rib;
    }

    public Stage stage()
    {
        return stage;
    }

    public int progress()
    {
        return progress;
    }

    public List<BlockPos> body()
    {
        return body;
    }

    public List<BlockPos> dig()
    {
        return dig;
    }

    public List<BlockPos> fill()
    {
        return fill;
    }

    /**
     * What the stage now under way works through.
     */
    public List<BlockPos> current()
    {
        return switch (stage)
        {
            case GROWING -> body;
            case DIGGING -> dig;
            case FILLING -> fill;
            case DONE -> List.of();
        };
    }

    /**
     * One more done of the current stage, moving on to the next stage, past any with nothing to do, once it is through.
     */
    void advance()
    {
        progress++;
        settle();
    }

    /**
     * Past any stage with nothing left to do.
     */
    void settle()
    {
        while (stage != Stage.DONE && progress >= current().size())
        {
            stage = Stage.values()[stage.ordinal() + 1];
            progress = 0;
        }
    }

    void finish()
    {
        stage = Stage.DONE;
        progress = 0;
    }
}
