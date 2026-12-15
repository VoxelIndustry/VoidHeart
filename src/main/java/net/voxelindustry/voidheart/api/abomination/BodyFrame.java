package net.voxelindustry.voidheart.api.abomination;

import org.jetbrains.annotations.ApiStatus;

/**
 * The body a part is built onto, in model pixels. On the torso, its middle is the origin, x runs across, y down and z from its front, at {@code -length / 2},
 * to its back; on the head, the origin is where the head meets the torso's front, and the head reaches forward from it to {@code headFront}.
 *
 * @param seatFront where a saddle back's seat begins along the torso, or {@code NaN} for a body without one
 * @param seatBack  where it ends
 */
@ApiStatus.Experimental
public record BodyFrame(BodySize size, float length, float width, float height, float headWidth, float headHeight, float headDepth, float headTop,
                        float headFront, float seatFront, float seatBack)
{
    /** Whether a saddle back's seat takes the middle of the back, where a part should leave room. */
    public boolean saddled()
    {
        return !Float.isNaN(seatFront);
    }
}
