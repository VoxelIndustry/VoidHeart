package net.voxelindustry.voidheart.common.content.research;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;

/**
 * Which face of the repository a research is shown on. The first is the eye, with the constellations' islands around it. Over the eye stands the threshold,
 * in no constellation, and once every threshold research is finished the eye opens onto the second face, the star, where the late researches lie.
 */
public enum ResearchPage implements StringRepresentable
{
    EYE("eye"),
    /** Over the eye of the first face, laid out by no plan, and opening the star once finished. */
    THRESHOLD("threshold"),
    STAR("star");

    public static final Codec<ResearchPage> CODEC = StringRepresentable.fromEnum(ResearchPage::values);

    private final String name;

    ResearchPage(String name)
    {
        this.name = name;
    }

    @Override
    public String getSerializedName()
    {
        return name;
    }

    /** The researches laid out as islands on this face: none for the threshold, which stands over the eye instead. */
    public static Map<Identifier, Research> laidOut(Map<Identifier, Research> tree, ResearchPage page)
    {
        var shown = new TreeMap<Identifier, Research>();
        if (page != THRESHOLD)
            tree.forEach((id, research) -> { if (research.page() == page) shown.put(id, research); });
        return shown;
    }

    /** The researches standing over the eye, in id order. */
    public static Map<Identifier, Research> thresholds(Map<Identifier, Research> tree)
    {
        var thresholds = new TreeMap<Identifier, Research>();
        tree.forEach((id, research) -> { if (research.page() == THRESHOLD) thresholds.put(id, research); });
        return thresholds;
    }

    /** Whether the star can be turned to: some threshold stands over the eye and every one is finished. */
    public static boolean starOpen(Map<Identifier, Research> tree, Collection<Identifier> completed)
    {
        var thresholds = thresholds(tree);
        return !thresholds.isEmpty() && completed.containsAll(thresholds.keySet());
    }

    /** The face a research is found on: a threshold is found on the eye's. */
    public ResearchPage face()
    {
        return this == THRESHOLD ? EYE : this;
    }
}
