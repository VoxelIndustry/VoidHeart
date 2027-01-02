package net.voxelindustry.voidheart.client.model.abomination;

import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PartsGrownTest
{
    private static int boxes(AbominationBodyPlan.Plan plan)
    {
        return plan.bones().stream().mapToInt(bone -> bone.cubes().size()).sum();
    }

    private static List<AbominationDesign> designs()
    {
        var designs = new ArrayList<AbominationDesign>();
        // An upright body has no seat
        var beast = Arrays.stream(AbominationPart.values()).filter(part -> part.kind() != null).toList();
        var upright = beast.stream().filter(part -> part != AbominationPart.SADDLE_BACK).toList();
        for (var size : FrameSize.values())
            for (long seed = 0; seed < 12; seed++)
            {
                designs.add(new AbominationDesign(size, FrameForm.FLESH, BloodTier.QUICKENED, beast, Set.of(), Calling.GUARDIAN, seed));
                designs.add(new AbominationDesign(size, FrameForm.METAL, BloodTier.QUICKENED, upright, Set.of(), Calling.GUARDIAN, seed).withShape(BodyShape.BIPED));
            }
        return designs;
    }

    @Test
    void aBodyWithEveryPartSetIsTheWholeOne()
    {
        for (var design : designs())
            assertThat(PartsGrown.with(design, design.parts())).isEqualTo(AbominationBodyPlan.of(design));
    }

    @Test
    void everyPartBringsBoxesOfItsOwn()
    {
        for (var design : designs())
        {
            int whole = boxes(AbominationBodyPlan.of(design));
            int brought = 0;
            for (var part : design.parts())
            {
                int without = boxes(PartsGrown.with(design, design.parts().stream().filter(other -> other != part).toList()));
                // A graft may show as veins alone, and a seat may leave a small back no room for a shell
                if (part != AbominationPart.GRAFT && !(part == AbominationPart.CARAPACE && design.has(AbominationPart.SADDLE_BACK)))
                    assertThat(without).as("%s in %s", part, design).isLessThan(whole);
                brought += whole - without;
            }
            assertThat(boxes(PartsGrown.with(design, List.of()))).isEqualTo(whole - brought);
        }
    }
}
