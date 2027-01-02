package net.voxelindustry.voidheart.common.content.conquest.lens;

import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.OrganStop;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import net.voxelindustry.voidheart.common.content.conquest.war.Losses;
import net.voxelindustry.voidheart.common.content.conquest.war.Role;
import net.voxelindustry.voidheart.common.content.conquest.war.Seek;
import net.voxelindustry.voidheart.common.content.conquest.war.Troop;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.abomination.AbominationPart.*;

/** Armies to send over by command, until players make their own. */
public record ReviewArmy(List<Score> scores)
{
    /** What the portal of four blocks by four passes, at two essences a tick through each. */
    static final double POUR         = 640;
    static final double HEAD_START   = 8 * 60;
    static final double MOST_WAITING = 20 * 60;

    /** @param seconds how long one line takes to make the squad */
    public record Score(List<Troop> bodies, Doctrine doctrine, double seconds)
    {
    }

    /** One that takes most middling worlds. */
    public static ReviewArmy strong()
    {
        return new ReviewArmy(List.of(
                squad(4, 75, FrameSize.LARGE, FrameForm.METAL, Role.SIEGE, Seek.RICHEST, Losses.HALF, ARMS, POUCH, BELLOWS, WINGS, CLAWS, FINS, CARAPACE),
                squad(5, 75, FrameSize.LARGE, FrameForm.EARTH, Role.VANGUARD, Seek.WEAKEST, Losses.HALF, HOOKED_LEGS, POUCH, SPINES, SPIT, MAW, FINS, EARS),
                squad(8, 40, FrameSize.MEDIUM, FrameForm.FLESH, Role.VANGUARD, Seek.RICHEST, Losses.HALF, WINGS, ARMS, CLAWS, FEEDING_MOUTH, EARS),
                squad(3, 75, FrameSize.LARGE, FrameForm.WRAITH, Role.GARRISON, Seek.RICHEST, Losses.TO_THE_LAST, CARAPACE, POUCH, SPINES, FEEDING_MOUTH, HOOKED_LEGS, EYES, FINS)));
    }

    /** One of every role, in greater numbers, that loses about as often as it wins. */
    public static ReviewArmy mixed()
    {
        return new ReviewArmy(List.of(
                squad(8, 40, FrameSize.MEDIUM, FrameForm.EARTH, Role.VANGUARD, Seek.NEAREST, Losses.HALF, CLAWS, MAW, HORNS, SPINES, ARMS),
                squad(8, 40, FrameSize.MEDIUM, FrameForm.FLESH, Role.SIEGE, Seek.NEAREST, Losses.HALF, HOOKED_LEGS, CLAWS, MAW, LEGS, EARS),
                squad(8, 21, FrameSize.SMALL, FrameForm.FLESH, Role.SCOUT, Seek.NEAREST, Losses.A_QUARTER, EYES, EARS, WINGS),
                squad(12, 21, FrameSize.SMALL, FrameForm.FLESH, Role.VANGUARD, Seek.WEAKEST, Losses.HALF, LEGS, CLAWS, MAW),
                squad(6, 50, FrameSize.MEDIUM, FrameForm.METAL, Role.GARRISON, Seek.NEAREST, Losses.TO_THE_LAST, CARAPACE, SPINES, BELLOWS, CLAWS, ARMS)));
    }

    private static Score squad(int count, double secondsEach, FrameSize size, FrameForm form, Role role, Seek seek, Losses losses, AbominationPart... parts)
    {
        var stops = switch (size)
        {
            case SMALL -> Set.<OrganStop>of();
            case MEDIUM -> Set.of(OrganStop.FEROCITY);
            case LARGE -> Set.of(OrganStop.FEROCITY, OrganStop.BULK);
        };
        var body = Troop.of(new AbominationDesign(size, form, BloodTier.ICHOR, List.of(parts), stops, Calling.GUARDIAN, 0));
        return new Score(Collections.nCopies(count, body), new Doctrine(role, seek, losses, null), count * secondsEach);
    }
}
