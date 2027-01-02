package net.voxelindustry.voidheart.compat.rei;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.MakingIngredients;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.LineBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** One page of what a soldier of a size and form is made of on a line: its score, what the press and the vat use up, and the clots a better blood is grown from. */
public class SoldierLineDisplay extends BasicDisplay
{
    public static final CategoryIdentifier<SoldierLineDisplay> CATEGORY = CategoryIdentifier.of(MODID, "soldier_line");

    public static final DisplaySerializer<SoldierLineDisplay> SERIALIZER = DisplaySerializer.of(
            RecordCodecBuilder.mapCodec(instance -> instance.group(
                    Codec.INT.fieldOf("size").forGetter(display -> display.size.ordinal()),
                    Identifier.CODEC.fieldOf("form").forGetter(display -> display.form.id())
            ).apply(instance, SoldierLineDisplay::new)),
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, display -> display.size.ordinal(),
                    Identifier.STREAM_CODEC, display -> display.form.id(),
                    SoldierLineDisplay::new));

    private static final long PICTURED = 0x50_1D1EL;

    private final FrameSize size;
    private final FrameForm form;

    private SoldierLineDisplay(int size, Identifier form)
    {
        this(FrameSize.values()[size], Objects.requireNonNull(FrameForm.byId(form)));
    }

    private SoldierLineDisplay(FrameSize size, FrameForm form)
    {
        super(List.of(score(size, form), EntryIngredients.of(new ItemStack(MakingIngredients.remains(form), LineBalance.bulk(size))),
                EntryIngredients.of(new ItemStack(Items.ROTTEN_FLESH, LineBalance.flesh(size))), EntryIngredients.of(AbominationContent.VOID_CLOT),
                EntryIngredients.of(AbominationContent.GILDED_CLOT)), List.of());
        this.size = size;
        this.form = form;
    }

    private static EntryIngredient score(FrameSize size, FrameForm form)
    {
        var score = new ItemStack(ConquestContent.SOLDIER_SCORE);
        score.set(VoidHeartDataComponents.SOLDIER_SCORE, new AbominationDesign(size, form, size == FrameSize.SMALL ? BloodTier.MAKER : BloodTier.QUICKENED, List.of(), Set.of(),
                Calling.SOLDIER, PICTURED));
        return EntryIngredients.of(score);
    }

    public static List<SoldierLineDisplay> all()
    {
        var pages = new ArrayList<SoldierLineDisplay>();
        for (var form : FrameForm.values())
            for (var size : FrameSize.values())
                pages.add(new SoldierLineDisplay(size, form));
        return pages;
    }

    public FrameSize size()
    {
        return size;
    }

    public FrameForm form()
    {
        return form;
    }

    @Override
    public CategoryIdentifier<?> getCategoryIdentifier()
    {
        return CATEGORY;
    }

    @Override
    public DisplaySerializer<? extends SoldierLineDisplay> getSerializer()
    {
        return SERIALIZER;
    }
}
