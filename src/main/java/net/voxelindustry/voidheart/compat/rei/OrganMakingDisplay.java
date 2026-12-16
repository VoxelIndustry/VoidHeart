package net.voxelindustry.voidheart.compat.rei;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.ReagentItem;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * One page of what the Amalgamation Organ makes with: a frame and the creature it becomes, a part's reagent and a creature wearing it, or a blood.
 *
 * @param subject what the page is about, as {@code frame/<size>/<form>}, {@code part/<part>} or {@code blood/<tier>}
 */
public class OrganMakingDisplay extends BasicDisplay
{
    public static final CategoryIdentifier<OrganMakingDisplay> CATEGORY = CategoryIdentifier.of(MODID, "amalgamation_organ");

    public static final DisplaySerializer<OrganMakingDisplay> SERIALIZER = DisplaySerializer.of(
            RecordCodecBuilder.mapCodec(instance -> instance.group(
                    EntryIngredient.codec().listOf().fieldOf("inputs").forGetter(OrganMakingDisplay::getInputEntries),
                    EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(OrganMakingDisplay::getOutputEntries),
                    Codec.STRING.fieldOf("subject").forGetter(OrganMakingDisplay::subject)
            ).apply(instance, OrganMakingDisplay::new)),
            StreamCodec.composite(
                    EntryIngredient.streamCodec().apply(ByteBufCodecs.list()), OrganMakingDisplay::getInputEntries,
                    EntryIngredient.streamCodec().apply(ByteBufCodecs.list()), OrganMakingDisplay::getOutputEntries,
                    ByteBufCodecs.STRING_UTF8, OrganMakingDisplay::subject,
                    OrganMakingDisplay::new));

    private static final long PICTURE_SEED = 0x0E6A_11L;

    private final String subject;

    public OrganMakingDisplay(List<EntryIngredient> inputs, List<EntryIngredient> outputs, String subject)
    {
        super(inputs, outputs);
        this.subject = subject;
    }

    public String subject()
    {
        return subject;
    }

    public static List<OrganMakingDisplay> all()
    {
        var displays = new ArrayList<OrganMakingDisplay>();
        for (var size : FrameSize.values())
            for (var form : FrameForm.values())
            {
                var frame = AbominationContent.FRAMES.get(size).get(form);
                var made = new AbominationDesign(size, form, size == FrameSize.SMALL ? BloodTier.MAKER : BloodTier.QUICKENED, List.of(), Set.of(),
                        Calling.COMPANION, PICTURE_SEED + size.ordinal() * 3 + form.index());
                displays.add(new OrganMakingDisplay(List.of(EntryIngredients.of(frame)), List.of(EntryIngredients.of(GlassJarItem.picturing(made))),
                        "frame/" + name(size) + "/" + form.id()));
            }

        for (var item : BuiltInRegistries.ITEM)
        {
            if (!(item instanceof ReagentItem reagent))
                continue;
            displays.add(partPage(EntryIngredients.of(reagent), reagent.part()));
        }
        // A graft is paid with a scion of the strain it grows
        displays.add(partPage(EntryIngredients.of(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.SCION), AbominationPart.GRAFT));
        // An addon's part is paid for by a tag of its own
        for (var part : AbominationPart.all())
            if (part.kind() == null && part.reagents() != null)
                displays.add(partPage(EntryIngredients.ofItemTag(part.reagents()), part));

        displays.add(new OrganMakingDisplay(List.of(EntryIngredients.of(AbominationContent.ORGAN_FONT)), List.of(), "blood/" + name(BloodTier.MAKER)));

        displays.add(new OrganMakingDisplay(List.of(EntryIngredients.of(new ItemStack(AbominationContent.QUICKENED_BLOOD))), List.of(),
                "blood/" + name(BloodTier.QUICKENED)));
        displays.add(new OrganMakingDisplay(List.of(EntryIngredients.of(new ItemStack(AbominationContent.ICHOR))), List.of(), "blood/" + name(BloodTier.ICHOR)));
        return displays;
    }

    private static OrganMakingDisplay partPage(EntryIngredient reagent, AbominationPart part)
    {
        var size = part == AbominationPart.SADDLE_BACK ? FrameSize.MEDIUM : FrameSize.SMALL;
        // Only an earth body takes any graft
        var wearing = new AbominationDesign(size, part == AbominationPart.GRAFT ? FrameForm.EARTH : FrameForm.FLESH, size == FrameSize.SMALL ? BloodTier.MAKER : BloodTier.QUICKENED,
                part == AbominationPart.LEGS ? List.of(part) : List.of(AbominationPart.LEGS, part), Set.of(),
                part == AbominationPart.SADDLE_BACK ? Calling.MOUNT : Calling.COMPANION, PICTURE_SEED + 16 + part.index());
        return new OrganMakingDisplay(List.of(reagent), List.of(EntryIngredients.of(GlassJarItem.picturing(wearing))), "part/" + part.id());
    }

    /** The research the page waits on: the organ's own for frames and the maker's blood, else the part's or blood's. */
    public Identifier research()
    {
        var parts = subject.split("/");
        return switch (parts[0])
        {
            case "part" -> part(parts[1]).research();
            case "blood" -> Identifier.fromNamespaceAndPath(MODID, switch (BloodTier.valueOf(parts[1].toUpperCase(Locale.ROOT)))
            {
                case QUICKENED -> "quickened_blood";
                case ICHOR -> "ichor";
                default -> "maker_of_life";
            });
            default -> Identifier.fromNamespaceAndPath(MODID, "maker_of_life");
        };
    }

    /** The part a page's subject names by its whole id. */
    static AbominationPart part(String id)
    {
        var part = AbominationPart.byId(Identifier.parse(id));
        if (part == null)
            throw new IllegalArgumentException("No abomination part " + id);
        return part;
    }

    static String name(Enum<?> value)
    {
        return value.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public CategoryIdentifier<?> getCategoryIdentifier()
    {
        return CATEGORY;
    }

    @Override
    public DisplaySerializer<? extends OrganMakingDisplay> getSerializer()
    {
        return SERIALIZER;
    }
}
