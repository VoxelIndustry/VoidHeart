package net.voxelindustry.voidheart.common.content.chthonian;

/**
 * The numbers of the armour past netherite, all guesses to tune in play. Chthonian armour answers the Underway's heavy blows with armour and toughness above
 * netherite's; Firmament armour keeps those numbers and adds what it does instead.
 */
public final class ChthonianBalance
{
    /** Netherite's 37, a fifth above. */
    public static final int    DURABILITY            = 44;
    public static final int    HELMET_ARMOR          = 4;
    public static final int    CHESTPLATE_ARMOR      = 9;
    public static final int    LEGGINGS_ARMOR        = 7;
    public static final int    BOOTS_ARMOR           = 4;
    /** Netherite's 3 a piece. Points past 20 and toughness both blunt large blows, which netherite no longer turns in the Underway. */
    public static final float  TOUGHNESS             = 4;
    public static final float  KNOCKBACK_RESISTANCE  = 0.15F;
    public static final int    ENCHANTABILITY        = 15;

    /** The share of Underway walkers that leave Salvaged Plating to a killer who knows the research. Head units always leave some. */
    public static final float  SALVAGE_CHANCE        = 0.4F;
    public static final int    HEAD_UNIT_SALVAGE     = 3;

    /** How much slower corruption climbs for each Firmament piece worn: the whole set halves it. */
    public static final float  CORRUPTION_SHARE      = 0.125F;
    /** Seconds for a Firmament piece's rune to refill from empty while worn in the void. */
    public static final int    RUNE_FILL_SECONDS     = 600;

    private ChthonianBalance()
    {
    }
}
