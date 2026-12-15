package net.voxelindustry.voidheart.common.addon;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.api.abomination.PartDefinition;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationParts;
import net.voxelindustry.voidheart.common.content.abomination.AbominationStats;
import net.voxelindustry.voidheart.common.content.abomination.PartBehaviour;

/**
 * Turns an addon's abomination parts, given in the API's terms, into the mod's own.
 */
public final class AddonParts
{
    private AddonParts()
    {
    }

    public static void register(Identifier id, PartDefinition definition)
    {
        var stats = definition.stats();
        var abilities = definition.abilities();
        AbominationParts.registerAddon(id, definition.weight(), definition.research(), definition.reagents(), new PartBehaviour()
        {
            @Override
            public AbominationStats stats(AbominationDesign design, AbominationStats held)
            {
                return held.tuned(stats.health(), stats.damage(), stats.speed(), stats.armor(), stats.knockback());
            }

            @Override
            public void tick(Abomination body)
            {
                abilities.tick(body);
            }

            @Override
            public void struck(Abomination body, LivingEntity target)
            {
                abilities.struck(body, target);
            }
        });
    }
}
