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
 * A first encounter worth remembering: slaying a kind of creature, reaching a kind of place, or a gene of the Glebe ripening in a strain the player planted.
 * It pays its worth in insights, and knowledge for each point of it, once per player.
 *
 * @param target the creature's entity type, the key of the place, or the gene's id
 * @param where  the region a player is told to look in while it is still unmet, such as {@code depths} or {@code daedalus}
 */
public record Discovery(Kind kind, Identifier target, int worth, String where)
{
    public static final ResourceKey<Registry<Discovery>> REGISTRY = ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MODID, "discovery"));

    public static final Codec<Discovery> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Kind.CODEC.fieldOf("kind").forGetter(Discovery::kind),
            Identifier.CODEC.fieldOf("target").forGetter(Discovery::target),
            Codec.intRange(1, 100).fieldOf("worth").forGetter(Discovery::worth),
            Codec.STRING.fieldOf("where").forGetter(Discovery::where)
    ).apply(instance, Discovery::new));

    /** Found before the void is reached, so early that knowledge on top would fill a new player's pool many times over. */
    public static final String OVERWORLD = "overworld";

    /** Where the ids of a gene's discoveries lie under their namespace, an addon's too, so they can be told from the rest by their id alone. */
    private static final String GENES = "gene/";

    /** Whether the id is a gene's ripening rather than an encounter out in the void. */
    public static boolean isGene(Identifier id)
    {
        return id.getPath().startsWith(GENES);
    }

    /** The knowledge this pays beside its insights: none for what lies in the overworld or grows in a glebe, which pay insights alone. */
    public double knowledge(int perWorth)
    {
        return kind == Kind.RIPEN || where.equals(OVERWORLD) ? 0 : worth * (double) perWorth;
    }

    public enum Kind implements StringRepresentable
    {
        SLAY,
        VISIT,
        RIPEN;

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
