package net.voxelindustry.voidheart.common.content.palatine.reliquary;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a reliquary holds out to whoever set a shard in it, one to be taken: blueprints of the warp blights they lack, and bundles of what is hardest to
 * come by. Pure and unit tested.
 */
public final class ReliquaryGifts
{
    /** How many things a reliquary holds out, and how many of them are blueprints at most. */
    public static final int OFFERED = 3;
    public static final int BLUEPRINTS = 2;

    /** A bundle, rolled from a loot table of its name. */
    public enum Bundle
    {
        FORGED, UNDERSTOOD, GROWN, DISTILLED, CAST,
        /** Blessed contraptions, for whoever has designs left to learn from them. */
        DESIGNED;

        public String id()
        {
            return name().toLowerCase(Locale.ROOT);
        }

        public Identifier table()
        {
            return Identifier.fromNamespaceAndPath(MODID, "chests/palatine_reliquary/" + id());
        }

        public String nameKey()
        {
            return MODID + ".reliquary.bundle." + id();
        }

        public static Optional<Bundle> of(String id)
        {
            for (var bundle : values())
            {
                if (bundle.id().equals(id))
                    return Optional.of(bundle);
            }
            return Optional.empty();
        }
    }

    /**
     * One thing held out: a blueprint, or a bundle.
     *
     * @param seed what the bundle is rolled from, so it shows what it will give and never rerolls
     */
    public record Gift(Optional<Identifier> blueprint, Bundle bundle, long seed)
    {
        private static final Codec<Bundle> BUNDLE = Codec.STRING.xmap(id -> Bundle.of(id).orElse(Bundle.UNDERSTOOD), Bundle::id);

        public static final Codec<Gift> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.optionalFieldOf("blueprint").forGetter(Gift::blueprint),
                BUNDLE.optionalFieldOf("bundle", Bundle.UNDERSTOOD).forGetter(Gift::bundle),
                Codec.LONG.optionalFieldOf("seed", 0L).forGetter(Gift::seed)
        ).apply(instance, Gift::new));
    }

    private ReliquaryGifts()
    {
    }

    /**
     * What a reliquary holds out the first time: up to two blueprints lacked, one thing at least always a bundle, and no bundle twice.
     *
     * @param lacking the warp blights' blueprints its opener doesn't know
     * @param designs whether they have designs left to learn from a contraption
     */
    public static List<Gift> draw(Collection<Identifier> lacking, boolean designs, Random random)
    {
        var blueprints = new ArrayList<>(lacking);
        Collections.shuffle(blueprints, random);
        var gifts = new ArrayList<Gift>();
        for (var blueprint : blueprints.subList(0, Math.min(BLUEPRINTS, blueprints.size())))
            gifts.add(new Gift(Optional.of(blueprint), Bundle.UNDERSTOOD, 0));
        while (gifts.size() < OFFERED)
            gifts.add(bundle(gifts, designs, random));
        return List.copyOf(gifts);
    }

    /** What one opened before and left holds out now: the same, but for a blueprint learned elsewhere since, which a bundle takes the place of. */
    public static List<Gift> mend(List<Gift> gifts, Set<Identifier> known, boolean designs, Random random)
    {
        var mended = new ArrayList<>(gifts);
        for (int i = 0; i < mended.size(); i++)
        {
            if (mended.get(i).blueprint().filter(known::contains).isPresent())
                mended.set(i, bundle(mended, designs, random));
        }
        return List.copyOf(mended);
    }

    private static Gift bundle(List<Gift> beside, boolean designs, Random random)
    {
        var left = EnumSet.allOf(Bundle.class);
        if (!designs)
            left.remove(Bundle.DESIGNED);
        for (var gift : beside)
        {
            if (gift.blueprint().isEmpty())
                left.remove(gift.bundle());
        }
        var among = List.copyOf(left);
        return new Gift(Optional.empty(), among.get(random.nextInt(among.size())), random.nextLong());
    }
}
