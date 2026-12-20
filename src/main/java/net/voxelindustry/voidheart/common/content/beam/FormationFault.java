package net.voxelindustry.voidheart.common.content.beam;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Why a forge's build failed, and where, so the forge can mark the spot.
 *
 * @param at       the block at fault, standing out of place, or the spot of one missing; null when no one block is
 * @param expected where {@code subject} should stand instead of {@code at}, null when it isn't to be moved
 * @param subject  what is missing at {@code at}, or belongs at {@code expected}
 * @param track    the way the track concerned runs out from what it feeds, which a focus's ghost faces back along; null when none is
 * @param need     for a build too short, the pairs its recipe asks, the forge's own counted; else 0
 * @param have     for a build too short, the pairs it holds, the forge's own counted; else 0
 */
public record FormationFault(FormationError error, @Nullable BlockPos at, @Nullable BlockPos expected, BeamNodeKind subject, @Nullable Direction track,
                             int need, int have)
{
    private static final Codec<FormationError> ERROR_CODEC = Codec.STRING.comapFlatMap(FormationFault::parseError, FormationError::name);
    private static final Codec<BeamNodeKind> KIND_CODEC = Codec.STRING.comapFlatMap(FormationFault::parseKind, BeamNodeKind::name);

    public static final Codec<FormationFault> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ERROR_CODEC.fieldOf("error").forGetter(FormationFault::error),
            BlockPos.CODEC.optionalFieldOf("at").forGetter(fault -> Optional.ofNullable(fault.at())),
            BlockPos.CODEC.optionalFieldOf("expected").forGetter(fault -> Optional.ofNullable(fault.expected())),
            KIND_CODEC.optionalFieldOf("subject", BeamNodeKind.OTHER).forGetter(FormationFault::subject),
            Direction.CODEC.optionalFieldOf("track").forGetter(fault -> Optional.ofNullable(fault.track())),
            Codec.INT.optionalFieldOf("need", 0).forGetter(FormationFault::need),
            Codec.INT.optionalFieldOf("have", 0).forGetter(FormationFault::have)
    ).apply(instance, (error, at, expected, subject, track, need, have) ->
            new FormationFault(error, at.orElse(null), expected.orElse(null), subject, track.orElse(null), need, have)));

    /**
     * A fault with no place to mark.
     */
    public static @Nullable FormationFault of(@Nullable FormationError error)
    {
        return error == null ? null : new FormationFault(error, null, null, BeamNodeKind.OTHER, null, 0, 0);
    }

    /**
     * A fault in one block: what stands there out of place, or the spot where {@code subject} is missing.
     */
    public static FormationFault at(FormationError error, BlockPos at, BeamNodeKind subject)
    {
        return new FormationFault(error, at.immutable(), null, subject, null, 0, 0);
    }

    /**
     * What ends a track standing out of place, and where it belongs.
     */
    public static FormationFault moved(FormationError error, BlockPos at, BlockPos expected, BeamNodeKind subject, Direction track)
    {
        return new FormationFault(error, at.immutable(), expected.immutable(), subject, track, 0, 0);
    }

    public static FormationFault tooShort(int need, int have)
    {
        return new FormationFault(FormationError.TOO_SHORT, null, null, BeamNodeKind.OTHER, null, need, have);
    }

    public FormationFault withTrack(Direction track)
    {
        return new FormationFault(error, at, expected, subject, track, need, have);
    }

    /**
     * @return whether the forge has a block to mark for it
     */
    public boolean isPlaced()
    {
        return at != null || expected != null;
    }

    private static DataResult<FormationError> parseError(String name)
    {
        try
        {
            return DataResult.success(FormationError.valueOf(name));
        }
        catch (IllegalArgumentException e)
        {
            return DataResult.error(() -> "Unknown formation error " + name);
        }
    }

    private static DataResult<BeamNodeKind> parseKind(String name)
    {
        try
        {
            return DataResult.success(BeamNodeKind.valueOf(name));
        }
        catch (IllegalArgumentException e)
        {
            return DataResult.error(() -> "Unknown beam node kind " + name);
        }
    }
}
