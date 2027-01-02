package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.content.abomination.BipedArms;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Puts a weapon in the hands of each upright body that comes by, and a shield if it has one, from what is laid in it. It goes from one place to the next, so
 * that what lies side by side is given out in turn, and keeps a body waiting while no weapon is left.
 */
public class ArmouryTile extends StationTile
{
    /** What an Officiant may lay in it, and only plain ones: never a weapon somebody made more of. */
    public static final TagKey<Item> LAID_BY_WORKS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "soldier_arms"));

    private int turn;

    public ArmouryTile(BlockPos pos, BlockState state)
    {
        super(FactoryContent.ARMOURY_TILE, pos, state);
    }

    public List<ItemStack> stock()
    {
        return List.copyOf(items);
    }

    /** The place the next body's weapon comes from, or -1 with none left. */
    public int nextWeapon()
    {
        for (int tried = 0; tried < StationStock.WEAPONS; tried++)
            if (!items.get((turn + tried) % StationStock.WEAPONS).isEmpty())
                return (turn + tried) % StationStock.WEAPONS;
        return -1;
    }

    /** The place its shield comes from, or -1 with none left or for a bow, which takes both hands. */
    public int nextShield()
    {
        int weapon = nextWeapon();
        if (weapon >= 0 && BipedArms.isBow(items.get(weapon)))
            return -1;
        for (int slot = StationStock.WEAPONS; slot < items.size(); slot++)
            if (!items.get(slot).isEmpty())
                return slot;
        return -1;
    }

    /** What the next body is given, as it would be now. */
    public HeldArms next()
    {
        int weapon = nextWeapon(), shield = nextShield();
        return HeldArms.of(weapon < 0 ? ItemStack.EMPTY : items.get(weapon), shield < 0 ? ItemStack.EMPTY : items.get(shield));
    }

    HeldArms hand(boolean free)
    {
        int weapon = nextWeapon(), shield = nextShield();
        var given = next();
        if (weapon >= 0)
            turn = (weapon + 1) % StationStock.WEAPONS;
        if (!free && weapon >= 0)
            items.get(weapon).shrink(1);
        if (!free && shield >= 0)
            items.get(shield).shrink(1);
        changed();
        return given;
    }

    @Override
    public @Nullable Lack lack(ServerLevel level, HungBody body, Direction way)
    {
        return nextWeapon() < 0 ? Lack.WEAPON : super.lack(level, body, way);
    }

    @Override
    public boolean lacks(ItemStack stack)
    {
        if (!stack.is(LAID_BY_WORKS) || !stack.getComponentsPatch().isEmpty() || !asksFor(stack) || !takes(stack))
            return false;
        boolean shield = BipedArms.isShield(stack);
        return items.subList(shield ? StationStock.WEAPONS : 0, shield ? items.size() : StationStock.WEAPONS).stream().mapToInt(ItemStack::getCount).sum() < LAID_BODIES;
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        tag.putInt("turn", turn);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        turn = tag.getIntOr("turn", 0);
    }
}
