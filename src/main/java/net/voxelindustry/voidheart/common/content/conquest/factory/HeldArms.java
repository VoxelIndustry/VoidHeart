package net.voxelindustry.voidheart.common.content.conquest.factory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.BipedArms;
import net.voxelindustry.voidheart.common.content.conquest.war.Arms;

import java.util.Optional;

/** What the Armoury put in an upright body's hands. Templates rather than stacks, since a line tells its bodies apart by their value. */
public record HeldArms(Optional<ItemStackTemplate> weapon, Optional<ItemStackTemplate> shield)
{
    public static final HeldArms NONE = new HeldArms(Optional.empty(), Optional.empty());

    /** Read only once asked for, so that a line can be worked through with no game started. */
    private static final Codec<ItemStackTemplate> THING = Codec.lazyInitialized(() -> ItemStackTemplate.CODEC);

    public static final Codec<HeldArms> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            THING.optionalFieldOf("weapon").forGetter(HeldArms::weapon),
            THING.optionalFieldOf("shield").forGetter(HeldArms::shield)
    ).apply(instance, HeldArms::new));

    public static HeldArms of(ItemStack weapon, ItemStack shield)
    {
        return new HeldArms(template(weapon), template(shield));
    }

    private static Optional<ItemStackTemplate> template(ItemStack stack)
    {
        return stack.isEmpty() ? Optional.empty() : Optional.of(ItemStackTemplate.fromNonEmptyStack(stack.copyWithCount(1)));
    }

    public static boolean isWeapon(ItemStack stack)
    {
        return BipedArms.isMelee(stack) || BipedArms.isBow(stack);
    }

    public ItemStack weaponStack()
    {
        return weapon.map(ItemStackTemplate::create).orElse(ItemStack.EMPTY);
    }

    public ItemStack shieldStack()
    {
        return shield.map(ItemStackTemplate::create).orElse(ItemStack.EMPTY);
    }

    /** What they are worth in a war, a bow shooting as often as an upright creature draws one. */
    public Arms inWar()
    {
        var held = weaponStack();
        boolean shoots = BipedArms.isBow(held);
        int ticks = shoots ? AbominationBalance.BIPED_BOW_DRAW + AbominationBalance.BIPED_BOW_REST : BipedArms.blowInterval(held);
        return new Arms(shoots ? 0 : BipedArms.weaponDamage(held), ticks / 20.0, shoots, shield.isPresent());
    }
}
