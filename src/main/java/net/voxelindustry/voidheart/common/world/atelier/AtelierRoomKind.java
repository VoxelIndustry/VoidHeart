package net.voxelindustry.voidheart.common.world.atelier;

/** What a room of the atelier was for, which decides how it is dressed and furnished. */
public enum AtelierRoomKind
{
    FORECOURT(false),
    HALL_OF_INSTRUMENTS(true),
    ORRERY_HALL(false),
    GRAND_STAIR(false),
    FOUNDRY(false),
    BOILER_HALL(false),
    ASSEMBLY_BAY(false),
    STORES(false),
    VAULT(true),
    DRAFTING_HALL(true),
    OPTICS_GRINDERY(true),
    ARCHIVE(true),
    CALCULATING_ENGINE(true),
    STAR_CHART_ROOM(true),
    STUDY(true),
    /** The walled garden off the study, flagged and stone, not panelled. */
    GARDEN(false),
    STAIR_TOWER(false);

    private final boolean astronomer;

    AtelierRoomKind(boolean astronomer)
    {
        this.astronomer = astronomer;
    }

    /** @return whether it belongs to the astronomer's side, panelled in walnut over flags, rather than the factory's iron */
    public boolean isAstronomer()
    {
        return astronomer;
    }
}
