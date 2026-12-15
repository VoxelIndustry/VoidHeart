package net.voxelindustry.voidheart.common.content.rune.behaviour;

import net.voxelindustry.voidheart.common.content.rune.RuneOutcome;
import net.voxelindustry.voidheart.common.content.rune.RuneTempering;

import java.util.List;

/**
 * An addon's form. It is carried by the {@link net.voxelindustry.voidheart.common.content.rune.FormDelivery delivery} it declares, and may stretch the rune
 * as a temper does and amend what its element does where it lands.
 */
public non-sealed interface FormBehaviour extends GlyphBehaviour
{
    FormBehaviour NONE = new FormBehaviour()
    {
    };

    /** Applied after the rune's tempers, as one more. */
    default RuneTempering temper(RuneTempering tempering)
    {
        return tempering;
    }

    /** What the rune does to one creature it lands on, spreads over or pulses on, given what its element does. */
    default List<RuneOutcome.Effect> amend(List<RuneOutcome.Effect> effects)
    {
        return effects;
    }
}
