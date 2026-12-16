package net.voxelindustry.voidheart.common.content.abomination.perennial;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;

import java.util.Optional;
import java.util.UUID;

/**
 * A Perennial Seed cut of a creature: whose it is and which body, the design it grows back into, shown through its cabbage, and the number the roster knows its living seed by, so a
 * seed cut before the last one has withered. The name is the creature's when the seed was cut, to call the seed by.
 */
public record PerennialSeed(UUID maker, UUID body, AbominationDesign design, int number, Optional<String> name)
{
    public static final Codec<PerennialSeed> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("maker").forGetter(PerennialSeed::maker),
            UUIDUtil.CODEC.fieldOf("body").forGetter(PerennialSeed::body),
            AbominationDesign.CODEC.fieldOf("design").forGetter(PerennialSeed::design),
            Codec.INT.fieldOf("number").forGetter(PerennialSeed::number),
            Codec.STRING.optionalFieldOf("name").forGetter(PerennialSeed::name)
    ).apply(instance, PerennialSeed::new));

    public FrameSize size()
    {
        return design.size();
    }

    public FrameForm form()
    {
        return design.form();
    }
}
