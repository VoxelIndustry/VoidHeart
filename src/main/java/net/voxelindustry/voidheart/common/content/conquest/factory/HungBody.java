package net.voxelindustry.voidheart.common.content.conquest.factory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;

/**
 * A body on a line's hooks, nothing but this until it walks out of the kiln.
 *
 * @param worked the beats its station has spent on what it is doing to it
 */
public record HungBody(int number, AbominationDesign design, Stage stage, int parts, BlockPos at, BlockPos from, int worked, @Nullable HeldArms arms)
{
    public enum Stage
    {
        /** Empty hooks on their way to a press. */
        HOOKS,
        PRESSED,
        BLED;

        public static final Codec<Stage> CODEC = Codec.STRING.xmap(name -> valueOf(name.toUpperCase(Locale.ROOT)), stage -> stage.name().toLowerCase(Locale.ROOT));
    }

    public static final Codec<HungBody> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("number").forGetter(HungBody::number),
            AbominationDesign.CODEC.fieldOf("design").forGetter(HungBody::design),
            Stage.CODEC.fieldOf("stage").forGetter(HungBody::stage),
            Codec.INT.optionalFieldOf("parts", 0).forGetter(HungBody::parts),
            BlockPos.CODEC.fieldOf("at").forGetter(HungBody::at),
            BlockPos.CODEC.fieldOf("from").forGetter(HungBody::from),
            Codec.INT.optionalFieldOf("worked", 0).forGetter(HungBody::worked),
            HeldArms.CODEC.optionalFieldOf("arms").forGetter(body -> Optional.ofNullable(body.arms()))
    ).apply(instance, (number, design, stage, parts, at, from, worked, arms) -> new HungBody(number, design, stage, parts, at, from, worked, arms.orElse(null))));

    public HungBody(int number, AbominationDesign design, Stage stage, int parts, BlockPos at, BlockPos from, int worked)
    {
        this(number, design, stage, parts, at, from, worked, null);
    }

    /** The station that has the next thing to do to it, never an Armoury, which it can go without. */
    public Station needs()
    {
        return switch (stage)
        {
            case HOOKS -> Station.PRESS;
            case PRESSED -> Station.VAT;
            case BLED -> parts < design.parts().size() ? Station.ARMS : Station.KILN;
        };
    }

    public boolean wants(Station station)
    {
        return station == needs() || station == Station.ARMOURY && stage == Stage.BLED && design.biped() && arms == null;
    }

    /** How many lengths of rail it keeps before whatever hangs behind it. */
    public int room()
    {
        return switch (design.size())
        {
            case SMALL, MEDIUM -> 2;
            case LARGE -> 3;
        };
    }

    public boolean moved()
    {
        return !at.equals(from);
    }

    HungBody still()
    {
        return moved() ? new HungBody(number, design, stage, parts, at, at, worked, arms) : this;
    }

    HungBody to(BlockPos next)
    {
        return new HungBody(number, design, stage, parts, next, at, 0, arms);
    }

    HungBody workedOn()
    {
        return new HungBody(number, design, stage, parts, at, at, worked + 1, arms);
    }

    HungBody armed(HeldArms given)
    {
        return new HungBody(number, design, stage, parts, at, at, 0, given);
    }

    /** With what a station had to do to it done, an Armoury having had nothing to give, and whatever the kiln does being the line's to see to. */
    HungBody done(Station station)
    {
        return switch (station)
        {
            case PRESS -> new HungBody(number, design, Stage.PRESSED, 0, at, at, 0);
            case VAT -> new HungBody(number, design, Stage.BLED, 0, at, at, 0);
            case ARMS -> new HungBody(number, design, stage, parts + 1, at, at, 0, arms);
            case ARMOURY -> armed(HeldArms.NONE);
            case DRUM, KILN -> this;
        };
    }
}
