package net.voxelindustry.voidheart.common.content.conquest.daylight;

/** Something Firstlight can be set in by hand, which betters it for as long as it stands and is given back once it is taken up. */
public interface Daylit
{
    Betterment betterment();

    int daylight();

    void setDaylight(int daylight);

    default boolean bettered()
    {
        return betterment().reached(daylight()) > 0;
    }
}
