package net.voxelindustry.voidheart.api;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.api.abomination.BodyContributor;
import org.jetbrains.annotations.ApiStatus;

/**
 * What an addon registers its looks through, handed to {@link VoidHeartClientAddon#registerClient}. It is only good during that call.
 */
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
    @ApiStatus.Experimental
    void abominationBody(Identifier part, BodyContributor contributor);

    /**
     * Gives an addon's frame form the trims along its bodies' backs, as VoidHeart's Flesh swells, its Earth bears boulders and its Metal plates. Without
     * one the form's bodies have none.
     *
     * @param form a form registered through {@link VoidHeartRegistrar#frameForm}, by this addon or another
     * @throws IllegalArgumentException when no addon registered that form, or it already has trims
     */
    @ApiStatus.Experimental
    void abominationForm(Identifier form, BodyContributor contributor);
}
