package net.voxelindustry.voidheart.common.content.conquest.factory;

import com.mojang.serialization.Codec;

import java.util.Locale;

/** What stands along a line, in the order a body needs them. */
public enum Station
{
    DRUM(0),
    PRESS(30),
    VAT(30),
    ARMS(20),
    ARMOURY(12),
    KILN(40);

    public static final Codec<Station> CODEC = Codec.STRING.xmap(name -> valueOf(name.toUpperCase(Locale.ROOT)), Station::key);

    /** How many beats it works on a body, for the Grafting Arms on each part. */
    private final int beats;

    Station(int beats)
    {
        this.beats = beats;
    }

    public int beats()
    {
        return beats;
    }

    public String key()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
