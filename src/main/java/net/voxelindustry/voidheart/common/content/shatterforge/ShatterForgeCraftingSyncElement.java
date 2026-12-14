package net.voxelindustry.voidheart.common.content.shatterforge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.steamlayer.common.utils.ItemUtils;
import net.voxelindustry.steamlayer.network.tilesync.TileSyncElement;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * @param ingredients what each pillar of the craft held, in the order the forge keeps its pillars
 */
public record ShatterForgeCraftingSyncElement(List<ItemStack> ingredients,
                                              ItemStack result) implements TileSyncElement<ShatterForgeCraftingSyncElement>
{
    public static final Identifier IDENTIFIER = Identifier.fromNamespaceAndPath(MODID, "shatter_forge_crafting_sync");

    public static final Codec<ShatterForgeCraftingSyncElement> CODEC = RecordCodecBuilder.create((instance) ->
            instance.group(
                    ItemUtils.FIXED_ITEMSTACK_CODEC.listOf().fieldOf("ingredients")
                            .forGetter(ShatterForgeCraftingSyncElement::ingredients),
                    ItemUtils.FIXED_ITEMSTACK_CODEC.fieldOf("result")
                            .forGetter(ShatterForgeCraftingSyncElement::result)
            ).apply(instance, ShatterForgeCraftingSyncElement::new));

    @Override
    public Identifier getIdentifier()
    {
        return IDENTIFIER;
    }

    @Override
    public Codec<ShatterForgeCraftingSyncElement> getCodec()
    {
        return CODEC;
    }
}
