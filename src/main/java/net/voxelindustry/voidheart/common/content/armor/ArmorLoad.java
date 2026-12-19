package net.voxelindustry.voidheart.common.content.armor;

import java.util.Set;

/**
 * What a worn frame is running right now: its fitted modules, less the sights and pylon its wearer has off and whatever it has cut to save charge.
 *
 * @param levitation   the wings can lift the wearer; they only cost charge while actually flying
 * @param anchor       the inertial anchor holds against pushes, paying for each one it holds
 * @param arc          the arc conductor can be thrown, paying for each throw
 * @param walkingPylon the frame is a pylon field around its wearer
 * @param plating      the ablative plating pays for the heavy part of each blow, by the point it takes
 */
public record ArmorLoad(int exoskeletons, boolean nightVision, boolean spectral, boolean levitation, boolean anchor, boolean arc, boolean walkingPylon,
                        boolean limp, boolean plating)
{
    public static final ArmorLoad NONE = new ArmorLoad(0, false, false, false, false, false, false, false, false);

    public boolean exoskeleton()
    {
        return exoskeletons > 0;
    }

    public static ArmorLoad of(ArmorStats stats, Set<ArmorModule> on, LoadShedding.Stage stage)
    {
        return new ArmorLoad(
                stage.keeps(ArmorModule.EXOSKELETON_POWER) ? stats.exoskeletons() : 0,
                stats.nightVision() && on.contains(ArmorModule.NIGHT_VISION) && stage.keeps(ArmorModule.NIGHT_VISION),
                stats.spectralLens() && on.contains(ArmorModule.SPECTRAL_LENS) && stage.keeps(ArmorModule.SPECTRAL_LENS),
                stats.levitation() && stage.keeps(ArmorModule.LEVITATION),
                stats.inertialAnchor() && stage.keeps(ArmorModule.INERTIAL_ANCHOR),
                stats.arcConductor() && stage.keeps(ArmorModule.ARC_CONDUCTOR),
                stats.walkingPylon() && on.contains(ArmorModule.WALKING_PYLON) && stage.keeps(ArmorModule.WALKING_PYLON),
                stage.limp(),
                stats.ablativePlating() && stage.keeps(ArmorModule.ABLATIVE_PLATING));
    }
}
