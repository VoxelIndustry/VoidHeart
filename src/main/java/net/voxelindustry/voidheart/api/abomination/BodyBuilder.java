package net.voxelindustry.voidheart.api.abomination;

import org.jetbrains.annotations.ApiStatus;

/**
 * Where a {@link BodyContributor} adds its boxes. Each box is set a little proud of the grid VoidHeart's own parts keep to, so none of its faces lies in
 * theirs; keep an addon's own boxes from sharing a face with each other.
 */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface BodyBuilder
{
    /** A box hanging from the torso, which it moves with. */
    void onTorso(String name, BodyRegion region, float x, float y, float z, float width, float height, float depth);

    /** A box hanging from the head, which it turns with. */
    void onHead(String name, BodyRegion region, float x, float y, float z, float width, float height, float depth);
}
