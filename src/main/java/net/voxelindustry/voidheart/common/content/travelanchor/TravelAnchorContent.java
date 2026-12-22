package net.voxelindustry.voidheart.common.content.travelanchor;

import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

/** The Travel Anchor's registration. What it does is in {@link TravelAnchors}. */
public final class TravelAnchorContent
{
    public static TravelAnchorItem TRAVEL_ANCHOR;

    private TravelAnchorContent()
    {
    }

    public static void registerItems()
    {
        TRAVEL_ANCHOR = VoidHeartItems.registerItem("travel_anchor", TravelAnchorItem::new);
    }
}
