package net.voxelindustry.voidheart.common.content.armor;

/**
 * Where everything sits on the frame's screen, from the panel's top left corner. Shared by the menu, which places its slots, and the screen, which draws
 * around them.
 */
public final class VoidArmorLayout
{
    public static final int PANEL_W = 304;
    public static final int PANEL_H = 252;
    public static final int PAD     = 10;

    public static final int CELL       = 20;
    public static final int WELL_RIM   = 4;
    public static final int LABEL_Y    = 18;
    public static final int WELL_Y     = 28;
    public static final int HELM_X     = PAD;
    public static final int CORE_X     = 88;
    public static final int LIMBS_X    = 206;

    /** The keys' row reads as the hotbar does: the racks, then the capabilities' keys, then any the frame has no key left for. */
    public static final int SLOT       = 18;
    public static final int KEY_PLATES = 11;
    public static final int RACK_X     = PANEL_W - PAD - KEY_PLATES * SLOT + 1;
    public static final int RACK_Y     = 138;

    public static final int CHARGE_LABEL_Y = 102;
    public static final int CHARGE_Y       = 114;
    public static final int CELL_SLOT_X    = HELM_X + 2;
    public static final int CELL_SLOT_Y    = 114;
    public static final int PIPS_X         = 34;

    public static final int WHISPER_Y   = 158;
    public static final int INVENTORY_X = PAD;
    public static final int INVENTORY_Y = 170;
    public static final int HOTBAR_GAP  = 4;

    public static final int TABLET_X = 182;
    public static final int TABLET_Y = 169;
    public static final int TABLET_W = PANEL_W - PAD - TABLET_X;
    public static final int TABLET_H = 76;

    private VoidArmorLayout()
    {
    }

    /**
     * Where the plate of the capability at an index of the frame's arranged list draws its icon, after the racks.
     */
    public static int keyX(int index)
    {
        return RACK_X + (ArmorBalance.RACKS + index) * SLOT;
    }

    public static int wellX(ArmorGridKind kind)
    {
        return switch (kind)
        {
            case HELM -> HELM_X;
            case CORE -> CORE_X;
            case LIMBS -> LIMBS_X;
        };
    }

    public static int wellW(ArmorGridKind kind)
    {
        return kind.width() * CELL + 2 * WELL_RIM;
    }

    public static int wellH(ArmorGridKind kind)
    {
        return kind.height() * CELL + 2 * WELL_RIM;
    }

    public static int gridX(ArmorGridKind kind)
    {
        return wellX(kind) + WELL_RIM;
    }

    public static int gridY(ArmorGridKind kind)
    {
        return WELL_Y + WELL_RIM;
    }

    /**
     * Where the apparatus socket's slot draws its item: centred on the core's middle cell.
     */
    public static int socketX()
    {
        return gridX(ArmorGridKind.CORE) + ArmorGridKind.CORE.socketX() * CELL + (CELL - 16) / 2;
    }

    public static int socketY()
    {
        return gridY(ArmorGridKind.CORE) + ArmorGridKind.CORE.socketY() * CELL + (CELL - 16) / 2;
    }
}
