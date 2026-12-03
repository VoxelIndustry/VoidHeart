package net.voxelindustry.voidheart.common.content.works;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WorksOrderableTest
{
    @Test
    void onlyVoidHeartItemsAreOrderable()
    {
        assertThat(WorksCatalogue.orderable(Identifier.fromNamespaceAndPath("voidheart", "voidstone_bookshelf"))).isTrue();
        assertThat(WorksCatalogue.orderable(Identifier.fromNamespaceAndPath("minecraft", "chest"))).isFalse();
        assertThat(WorksCatalogue.orderable(Identifier.fromNamespaceAndPath("ae2", "crafting_unit"))).isFalse();
    }
}
