package net.voxelindustry.voidheart.common.content.rune.behaviour;

/**
 * What an addon's glyph does where the mod's own are switched over by their {@link net.voxelindustry.voidheart.common.content.rune.BuiltInGlyph kind}. The
 * mod's own glyphs have none: the code that switches over them asks a glyph without a kind for its behaviour instead.
 */
public sealed interface GlyphBehaviour permits ElementBehaviour, FormBehaviour, TemperBehaviour, TriggerBehaviour
{
}
