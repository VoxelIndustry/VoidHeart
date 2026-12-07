package net.voxelindustry.voidheart.common.content.crystal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BundleSizeTest
{
    @Test
    void binding_alwaysCostsMoreThanTheBundleBreaksInto()
    {
        for (var size : BundleSize.values())
            assertThat(size.bindingCost()).isGreaterThan(size.worth());
    }

    @Test
    void binding_costsAtLeastTwiceWhatTheCradleAsks()
    {
        for (var size : BundleSize.values())
            assertThat(size.bindingCost()).isGreaterThanOrEqualTo(2 * size.worth());
    }

    @Test
    void binding_fitsTheCraftingGrid()
    {
        for (var size : BundleSize.values())
            assertThat(size.bindingShards() + (size.boundOnto() == null ? 0 : 1)).isLessThanOrEqualTo(9);
    }

    @Test
    void binding_goesOntoTheSizeBelow()
    {
        assertThat(BundleSize.SMALL.boundOnto()).isNull();
        assertThat(BundleSize.MEDIUM.boundOnto()).isEqualTo(BundleSize.SMALL);
        assertThat(BundleSize.LARGE.boundOnto()).isEqualTo(BundleSize.MEDIUM);
        assertThat(BundleSize.LARGE.bindingCost()).isEqualTo(16);
    }
}
