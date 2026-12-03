package net.voxelindustry.voidheart.common.content.inventorymover;

import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

public interface SingleStackInsertable
{
    ItemStack getStack();

    void setStack(ItemStack stack);

    /** Sets the stack in the name of whoever placed the machine bringing it, for what checks their research; most places don't care who. */
    default void setStack(ItemStack stack, @Nullable UUID placer)
    {
        setStack(stack);
    }
}
