package net.voxelindustry.voidheart.common.content.conquest.war;

public record Arms(double addedBlow, double secondsBetweenBlows, boolean shoots, boolean shielded)
{
    public static final Arms NONE = new Arms(0, 1, false, false);
}
