package net.voxelindustry.voidheart.common.content.rune.mark;

import com.mojang.serialization.Codec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.voxelindustry.voidheart.common.content.rune.Rune;

import java.util.ArrayList;
import java.util.List;

/**
 * The Graven Marks a player carries in their flesh, oldest first.
 */
public record BodyMarks(List<Rune> marks)
{
    public static final BodyMarks NONE = new BodyMarks(List.of());

    public static final Codec<BodyMarks> CODEC = Rune.CODEC.listOf().xmap(BodyMarks::new, BodyMarks::marks);

    public static final StreamCodec<RegistryFriendlyByteBuf, BodyMarks> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public BodyMarks
    {
        marks = List.copyOf(marks);
    }

    public BodyMarks with(Rune mark)
    {
        var grown = new ArrayList<>(marks);
        grown.add(mark);
        return new BodyMarks(grown);
    }

    /**
     * The marks without the newest, which salt takes first.
     */
    public BodyMarks withoutNewest()
    {
        return marks.isEmpty() ? this : new BodyMarks(marks.subList(0, marks.size() - 1));
    }

    public boolean isEmpty()
    {
        return marks.isEmpty();
    }
}
