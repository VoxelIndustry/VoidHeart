package net.voxelindustry.voidheart.common.content.glebe;

/**
 * The wild growth of the far places where no glebe can be planted, each sprouting once as its place is written and cut with the sickle for that place's
 * stock. Each is a patch clinging to the faces of the blocks round it.
 */
public enum PlaceGrowth
{
    INTAKE_ALGAE("intake_algae", WildStock.Source.INTAKE_ALGAE),
    DUST_MOSS("dust_moss", WildStock.Source.DUST_MOSS),
    VERDIGRIS("collar_verdigris", WildStock.Source.VERDIGRIS),
    HORN_LICHEN("horn_lichen", WildStock.Source.HORN_LICHEN),
    WELL_FERN("well_fern", WildStock.Source.WELL_FERN),
    CONDENSATE_MOSS("condensate_moss", WildStock.Source.CONDENSATE_MOSS),
    STRAND_WRACK("strand_wrack", WildStock.Source.STRAND_WRACK),
    BLOOD_RUSHES("blood_rushes", WildStock.Source.BLOOD_RUSHES),
    NAVE_IVY("nave_ivy", WildStock.Source.NAVE_IVY),
    CLINKER_MOSS("clinker_moss", WildStock.Source.CLINKER_MOSS),
    GILT_CLOVER("gilt_clover", WildStock.Source.GILT_CLOVER),
    CENSER_WEED("censer_weed", WildStock.Source.CENSER_WEED),
    RIME_LICHEN("rime_lichen", WildStock.Source.RIME_LICHEN),
    CINDER_RUSH("cinder_rush", WildStock.Source.CINDER_RUSH),
    BRINE_WORT("brine_wort", WildStock.Source.BRINE_WORT),
    GEODE_MOSS("geode_moss", WildStock.Source.GEODE_MOSS),
    CURTAIN_VINE("curtain_vine", WildStock.Source.CURTAIN_VINE),
    CLOISTER_BALM("cloister_balm", WildStock.Source.CLOISTER_BALM);

    public final String           id;
    public final WildStock.Source source;

    PlaceGrowth(String id, WildStock.Source source)
    {
        this.id = id;
        this.source = source;
    }
}
