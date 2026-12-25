package net.voxelindustry.voidheart.common.content.palatine.reliquary;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryGifts.Bundle;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryGifts.Gift;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ReliquaryGiftsTest
{
    private static final int DRAWS = 200;

    private static List<Identifier> blueprints(int count)
    {
        var list = new ArrayList<Identifier>();
        for (int i = 0; i < count; i++)
            list.add(Identifier.fromNamespaceAndPath("voidheart", "blueprint_" + i));
        return list;
    }

    private static List<Bundle> bundles(List<Gift> gifts)
    {
        return gifts.stream().filter(gift -> gift.blueprint().isEmpty()).map(Gift::bundle).toList();
    }

    @Test
    void holdsOutTwoBlueprintsAtMostAndNoBundleTwice()
    {
        for (int lacking = 0; lacking <= 4; lacking++)
        {
            for (int seed = 0; seed < DRAWS; seed++)
            {
                var gifts = ReliquaryGifts.draw(blueprints(lacking), true, new Random(seed));
                assertThat(gifts).hasSize(ReliquaryGifts.OFFERED);
                assertThat(bundles(gifts)).hasSize(ReliquaryGifts.OFFERED - Math.min(ReliquaryGifts.BLUEPRINTS, lacking)).doesNotHaveDuplicates();
                assertThat(gifts.stream().flatMap(gift -> gift.blueprint().stream()).toList()).doesNotHaveDuplicates().isSubsetOf(blueprints(lacking));
            }
        }
    }

    @Test
    void holdsOutContraptionsOnlyToWhoeverHasDesignsLeft()
    {
        boolean seen = false;
        for (int seed = 0; seed < DRAWS; seed++)
        {
            assertThat(bundles(ReliquaryGifts.draw(List.of(), false, new Random(seed)))).doesNotContain(Bundle.DESIGNED);
            seen |= bundles(ReliquaryGifts.draw(List.of(), true, new Random(seed))).contains(Bundle.DESIGNED);
        }
        assertThat(seen).isTrue();
    }

    @Test
    void keepsWhatItHeldOutButForABlueprintLearnedSince()
    {
        for (int seed = 0; seed < DRAWS; seed++)
        {
            var gifts = ReliquaryGifts.draw(blueprints(4), true, new Random(seed));
            assertThat(ReliquaryGifts.mend(gifts, Set.of(), true, new Random(seed + 1))).isEqualTo(gifts);
            var learned = gifts.getFirst().blueprint().orElseThrow();
            var mended = ReliquaryGifts.mend(gifts, Set.of(learned), true, new Random(seed + 1));
            assertThat(mended.subList(1, 3)).isEqualTo(gifts.subList(1, 3));
            assertThat(mended.getFirst().blueprint()).isEmpty();
            assertThat(bundles(mended)).hasSize(2).doesNotHaveDuplicates();
        }
    }

    @Test
    void everyBundleHasATable()
    {
        for (var bundle : Bundle.values())
            assertThat(Files.exists(Path.of("src/main/resources/data/voidheart/loot_table/" + bundle.table().getPath() + ".json"))).as(bundle.id()).isTrue();
    }
}
