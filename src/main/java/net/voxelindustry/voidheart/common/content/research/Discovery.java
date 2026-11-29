package net.voxelindustry.voidheart.common.content.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A first encounter worth remembering: slaying a kind of creature, or reaching a kind of place. It pays its worth in insights, and knowledge for each point of it,
 * once per player.
 *
 * @param target the creature's entity type, or the key of the place
 */
public record Discovery(Kind kind, Identifier target, int worth)
{
    public static final ResourceKey<Registry<Discovery>> REGISTRY = ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MODID, "discovery"));

    public static final Codec<Discovery> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Kind.CODEC.fieldOf("kind").forGetter(Discovery::kind),
            Identifier.CODEC.fieldOf("target").forGetter(Discovery::target),
            Codec.intRange(1, 100).fieldOf("worth").forGetter(Discovery::worth)
    ).apply(instance, Discovery::new));

    public enum Kind implements StringRepresentable
    {
        SLAY,
        VISIT;

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
