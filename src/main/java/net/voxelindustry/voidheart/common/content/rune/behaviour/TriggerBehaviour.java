package net.voxelindustry.voidheart.common.content.rune.behaviour;

/**
 * An addon's trigger. The carriers offering it set it off themselves, so it holds nothing yet: the mod's own carriers never answer it.
 */
public non-sealed interface TriggerBehaviour extends GlyphBehaviour
{
    TriggerBehaviour NONE = new TriggerBehaviour()
    {
    };
}
