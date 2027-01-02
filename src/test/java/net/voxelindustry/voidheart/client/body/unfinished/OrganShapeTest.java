package net.voxelindustry.voidheart.client.body.unfinished;

import net.voxelindustry.voidheart.client.body.unfinished.OrganShape.Bone;
import net.voxelindustry.voidheart.client.body.unfinished.OrganShape.Box;
import net.voxelindustry.voidheart.client.body.unfinished.OrganShape.Root;
import net.voxelindustry.voidheart.client.body.unfinished.OrganShape.Skin;
import net.voxelindustry.voidheart.common.content.body.unfinished.Organ;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OrganShapeTest
{
    private static void gather(Bone bone, List<Box> boxes)
    {
        boxes.addAll(bone.boxes());
        bone.next().forEach(next -> gather(next, boxes));
    }

    private static List<Box> boxes(List<Root> roots)
    {
        var boxes = new ArrayList<Box>();
        roots.forEach(root -> gather(root.bone(), boxes));
        return boxes;
    }

    @Test
    void everyBoxKeepsToItsOwnStretchOfTheSheet()
    {
        var all = boxes(OrganShape.NAPE);
        for (var organ : Organ.values())
            all.addAll(boxes(OrganShape.of(organ)));
        for (var box : all)
        {
            var skin = box.skin();
            assertThat(box.u()).as("%s", box).isGreaterThanOrEqualTo(skin.u);
            assertThat(box.v()).as("%s", box).isGreaterThanOrEqualTo(skin.v);
            assertThat(box.u() + 2 * (box.wide() + box.deep())).as("%s", box).isLessThanOrEqualTo(skin.u + skin.wide);
            assertThat(box.v() + box.deep() + box.high()).as("%s", box).isLessThanOrEqualTo(skin.v + skin.high);
        }
    }

    @Test
    void stretchesOfTheSheetLieApart()
    {
        for (var one : Skin.values())
        {
            assertThat(one.u + one.wide).isLessThanOrEqualTo(OrganShape.SHEET);
            assertThat(one.v + one.high).isLessThanOrEqualTo(OrganShape.SHEET);
            for (var other : Skin.values())
                if (one != other)
                    assertThat(one.u < other.u + other.wide && other.u < one.u + one.wide && one.v < other.v + other.high && other.v < one.v + one.high)
                            .as("%s over %s", one, other).isFalse();
        }
    }

    @Test
    void everyOrganBreaksThroughARim()
    {
        for (var organ : Organ.values())
            for (var root : OrganShape.of(organ))
            {
                assertThat(root.bone().stage()).isZero();
                assertThat(root.bone().boxes()).allMatch(box -> box.skin() == Skin.RAW);
                grows(root.bone());
            }
    }

    private static void grows(Bone bone)
    {
        for (var next : bone.next())
        {
            assertThat(next.stage()).isGreaterThan(0).isGreaterThanOrEqualTo(bone.stage());
            grows(next);
        }
    }

    @Test
    void comesOutFromItsRimToItsTips()
    {
        int stages = OrganShape.stages(Organ.HORNS);
        assertThat(stages).isEqualTo(5);
        for (int stage = 0; stage <= stages; stage++)
        {
            assertThat(OrganMotion.out(stage, stages, 1)).isEqualTo(1);
            assertThat(OrganMotion.out(stage, stages, 0)).isZero();
        }
        assertThat(OrganMotion.out(1, stages, 0.4F)).isGreaterThan(OrganMotion.out(2, stages, 0.4F));
        assertThat(OrganMotion.out(5, stages, 0.5F)).isZero();
    }

    @Test
    void eyesShutNowAndThenAndNotTogether()
    {
        int shut = 0, together = 0;
        for (int age = 0; age < 4000; age++)
        {
            boolean first = OrganMotion.shut(1, age), second = OrganMotion.shut(2, age);
            shut += first ? 1 : 0;
            together += first && second ? 1 : 0;
        }
        assertThat(shut).isBetween(80, 300);
        assertThat(together).isLessThan(shut / 4);
    }
}
