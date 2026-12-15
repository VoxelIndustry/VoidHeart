package net.voxelindustry.voidheart.api;

import org.jetbrains.annotations.ApiStatus;

/**
 * What an addon registers its looks through, handed to {@link VoidHeartClientAddon#registerClient}. It is only good during that call.
 */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface VoidHeartClientRegistrar
{
    /**
     * The mod id of the addon being registered.
     */
    String addonId();

    /**
     * Gives an addon's abomination part its look: the boxes it adds to a body that has it.
     *
     * @param part a part registered through {@link VoidHeartRegistrar#abominationPart}, by this addon or another
     * @throws IllegalArgumentException when no addon registered that part, or it already has a look
     */
    void abominationBody(net.minecraft.resources.Identifier part, net.voxelindustry.voidheart.api.abomination.BodyContributor contributor);
}
