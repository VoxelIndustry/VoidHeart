package net.voxelindustry.voidheart.client.screen;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WorksCategoryTest
{
    @Test
    void itemsSplitByKind_keepingTheOrderTheSearchListedThem()
    {
        // Kind is the item's first letter: a 0, b 1, c 2
        var groups = WorksCategory.group(List.of("cobalt", "amber", "basalt", "ash", "cinder"), item -> item.charAt(0) - 'a', 4);

        assertThat(groups).containsExactly(List.of("amber", "ash"), List.of("basalt"), List.of("cobalt", "cinder"), List.of());
    }

    static class Quiet
    {
        void pickLook()
        {
        }
    }

    static class Answering extends Quiet
    {
        void useItemOn()
        {
        }
    }

    static class Inheriting extends Answering
    {
    }

    @Test
    void aBlockIsFunctionalWhenItsOwnClassesDoSomething()
    {
        assertThat(WorksCategory.behaves(Quiet.class)).isFalse();
        assertThat(WorksCategory.behaves(Answering.class)).isTrue();
        assertThat(WorksCategory.behaves(Inheriting.class)).isTrue();
        // The game's own building blocks are looked past, whatever they override
        assertThat(WorksCategory.behaves(net.minecraft.world.level.block.StairBlock.class)).isFalse();
    }

    @Test
    void aStainedGlassWindowIsDecorative_thoughItHasABlockEntity()
    {
        assertThat(WorksCategory.ofBlock(net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassBlock.class)).isEqualTo(WorksCategory.DECORATIVE);
        assertThat(WorksCategory.ofBlock(net.minecraft.world.level.block.ChestBlock.class)).isEqualTo(WorksCategory.MACHINES);
    }

    @Test
    void anEmptyKindTakesNoBandOnTheShelf()
    {
        var bands = HoardShelf.bands(new int[] { 3, -1, 10 }, 9);

        assertThat(bands).extracting(HoardShelf.Band::section).containsExactly(0, 2);
        assertThat(bands.get(1).top()).isEqualTo(bands.get(0).bottom() + HoardShelf.GAP);
        assertThat(bands.get(1).rows()).isEqualTo(2);
    }
}
