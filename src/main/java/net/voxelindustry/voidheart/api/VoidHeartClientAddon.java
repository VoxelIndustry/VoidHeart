package net.voxelindustry.voidheart.api;


/**
 * An addon's client side, listed under the {@code voidheart-client} entrypoint of its fabric.mod.json. VoidHeart calls it once from its client initializer,
 * after its own client setup.
 */
@FunctionalInterface
public interface VoidHeartClientAddon
{
    void registerClient(VoidHeartClientRegistrar registrar);
}
