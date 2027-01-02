package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.conquest.factory.HeldArms;
import net.voxelindustry.voidheart.common.content.conquest.war.Troop;

/** A soldier gone through a portal, of which nothing but this is left on the near side. */
public record Crosser(AbominationDesign design, HeldArms arms)
{
    public static final Codec<Crosser> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            AbominationDesign.CODEC.fieldOf("design").forGetter(Crosser::design),
            HeldArms.CODEC.fieldOf("arms").forGetter(Crosser::arms)
    ).apply(instance, Crosser::new));

    public Troop troop()
    {
        return Troop.of(design, arms.inWar());
    }
}
