package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;

/**
 * Addons' parts and forms for tests, never listed among the parts, so no other test meets them.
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

    /** A form of coral: half again as hard, slower, mending a little, shrugging off fire. */
    public static final FrameForm CORAL = FrameForm.unlisted(Identifier.fromNamespaceAndPath("addon", "coral"), Identifier.fromNamespaceAndPath("addon", "coral"),
            new FormBehaviour()
            {
                @Override
                public net.voxelindustry.voidheart.common.content.essence.EssenceType essence()
                {
                    throw new UnsupportedOperationException();
                }

                @Override
                public Numbers numbers()
                {
                    return new Numbers(1.5, 1.2, 0.8, 3, 0.002, 0.25, 1, 0.9);
                }

                @Override
                public net.minecraft.world.item.Item remains()
                {
                    throw new UnsupportedOperationException();
                }

                @Override
                public net.minecraft.world.level.block.state.BlockState burst()
                {
                    throw new UnsupportedOperationException();
                }

                @Override
                public net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds voice()
                {
                    throw new UnsupportedOperationException();
                }
            }, 1000);

    private FakeParts()
    {
    }
}
