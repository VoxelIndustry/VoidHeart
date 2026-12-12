package net.voxelindustry.voidheart.client.render;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperties;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorItem;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Item model property {@code voidheart:anchor_depth}: how many of a trawl anchor's rings are lit, which picks its texture.
 */
public record AnchorDepthProperty() implements RangeSelectItemModelProperty
{
    public static final Identifier                    ID        = Identifier.fromNamespaceAndPath(MODID, "anchor_depth");
    public static final MapCodec<AnchorDepthProperty> MAP_CODEC = MapCodec.unit(new AnchorDepthProperty());

    /**
     * Both the client and datagen need the id known before item models are read or written.
     */
    public static void register()
    {
        RangeSelectItemModelProperties.ID_MAPPER.put(ID, MAP_CODEC);
    }

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed)
    {
        return TrawlAnchorItem.depth(stack);
    }

    @Override
    public MapCodec<AnchorDepthProperty> type()
    {
        return MAP_CODEC;
    }
}
