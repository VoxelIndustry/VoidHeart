package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.conquest.war.Arms;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HeldArmsTest
{
    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        if (!Items.STICK.builtInRegistryHolder().areComponentsBound())
            BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup()).forEach(DataComponentInitializers.PendingComponents::apply);
    }

    private static Arms arms(ItemStack weapon, ItemStack shield)
    {
        return HeldArms.of(weapon, shield).inWar();
    }

    @Test
    void whatIsHeldIsWorthWhatTheSweepArmsItsSoldiersWith()
    {
        assertThat(arms(new ItemStack(Items.IRON_SWORD), new ItemStack(Items.SHIELD))).isEqualTo(new Arms(5, 0.65, false, true));
        assertThat(arms(new ItemStack(Items.IRON_AXE), ItemStack.EMPTY)).isEqualTo(new Arms(8, 1.15, false, false));
        assertThat(arms(new ItemStack(Items.BOW), ItemStack.EMPTY)).isEqualTo(new Arms(0, 2, true, false));
        assertThat(HeldArms.NONE.inWar().addedBlow()).isZero();
    }

    @Test
    void whatWasHandedOverIsKeptWholeAndOnlyOnce()
    {
        var worn = new ItemStack(Items.IRON_SWORD);
        worn.setDamageValue(40);

        var held = HeldArms.of(worn, new ItemStack(Items.SHIELD, 1));

        assertThat(held.weaponStack().getDamageValue()).isEqualTo(40);
        assertThat(held.weaponStack().getCount()).isOne();
        assertThat(held).isEqualTo(HeldArms.of(worn.copy(), new ItemStack(Items.SHIELD)));
    }

    @Test
    void onlyWhatStrikesOrShootsIsAWeapon()
    {
        assertThat(HeldArms.isWeapon(new ItemStack(Items.CROSSBOW))).isTrue();
        assertThat(HeldArms.isWeapon(new ItemStack(Items.IRON_SPEAR))).isTrue();
        assertThat(HeldArms.isWeapon(new ItemStack(Items.SHIELD))).isFalse();
        assertThat(HeldArms.isWeapon(new ItemStack(Items.BREAD))).isFalse();
    }
}
