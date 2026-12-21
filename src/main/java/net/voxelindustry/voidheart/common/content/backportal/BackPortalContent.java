package net.voxelindustry.voidheart.common.content.backportal;

import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

/** The Emergency Back Portal's registration. What it does is in {@link BackPortals}. */
public final class BackPortalContent
{
    public static EmergencyBackPortalItem EMERGENCY_BACK_PORTAL;

    private BackPortalContent()
    {
    }

    public static void registerItems()
    {
        EMERGENCY_BACK_PORTAL = VoidHeartItems.registerItem("emergency_back_portal", EmergencyBackPortalItem::new);
    }
}
