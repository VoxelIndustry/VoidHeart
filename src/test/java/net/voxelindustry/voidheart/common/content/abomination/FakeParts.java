package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;

/**
 * Addons' parts for tests, never listed among the parts, so no other test meets them.
 */
public final class FakeParts
{
    /** A crest of plates down the back: half again the health, slower, more armor, and it marks what it strikes. */
    public static final AbominationPart CREST = AbominationPart.unlisted(Identifier.fromNamespaceAndPath("addon", "crest"), 2,
            Identifier.fromNamespaceAndPath("addon", "crest_lore"), null, new PartBehaviour()
            {
                @Override
                public AbominationStats stats(AbominationDesign design, AbominationStats stats)
                {
                    return stats.tuned(1.5, 1, 0.9, 4, 0.2);
                }

                @Override
                public void struck(Abomination body, LivingEntity target)
                {
                    target.addTag("addon.crested");
                }
            }, 1000);

    private FakeParts()
    {
    }
}
