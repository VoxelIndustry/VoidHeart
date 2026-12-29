package net.voxelindustry.voidheart.common.content.glebe;

/** Whether what a ripe cell bears has a lid on it, as a strain showing Teeming's does, and whether that lid may lift. */
public enum Lids
{
    /** None: any other strain's. */
    NONE,
    /** Shut for good, in a garden where one lineage shows Teeming. */
    SHUT,
    /** Lifted for whoever comes near, in one where another does too. */
    OPEN;

    static final Lids[] ALL = values();
}
