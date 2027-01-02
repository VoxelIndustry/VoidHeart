package net.voxelindustry.voidheart.client.sound.last;

interface Tone
{
    int RATE    = 44100;
    int A_TICK  = RATE / 20;

    boolean renderTick(float[] samples);

    void hush();
}
