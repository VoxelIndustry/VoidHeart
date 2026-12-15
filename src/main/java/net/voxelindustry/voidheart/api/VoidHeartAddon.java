package net.voxelindustry.voidheart.api;


/**
 * An addon's way in, listed under the {@code voidheart} entrypoint of its fabric.mod.json. VoidHeart calls it once from its own initializer, after its
 * built-in content is registered and before anything reads it, so an addon registers here rather than in its own {@code main} entrypoint. Client-only work
 * goes in a {@link VoidHeartClientAddon} under {@code voidheart-client}, so that a dedicated server never loads it.
 */
@FunctionalInterface
public interface VoidHeartAddon
{
    void register(VoidHeartRegistrar registrar);
}
