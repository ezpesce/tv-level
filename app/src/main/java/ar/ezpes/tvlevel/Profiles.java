package ar.ezpes.tvlevel;

import android.media.audiofx.DynamicsProcessing;

/**
 * The processing, built on the platform's DynamicsProcessing effect attached to the global mix.
 *
 * Five bands split at 100, 300, 1000 and 3500 Hz, a five-band pre EQ, and a final limiter. The
 * numbers are set for two things the previous app got wrong:
 *
 *  - "apagado" (dull): the top band is the gentlest of the five (lowest ratio, slowest attack,
 *    highest threshold) and the pre EQ lifts 3.5 kHz and 9 kHz, so compression does not eat the
 *    transients that carry air; the old build compressed everything above 2.4 kHz as one band with
 *    a fast attack, which is exactly what dulls a mix.
 *  - level: bands are compressed with a soft knee and the limiter sits at -1 dBFS instead of -3,
 *    so 2 dB of loudness come back and the ceiling still holds.
 *
 * The owner's per-zone controls act on the compressors, not on an EQ: see {@link #bands(String)}.
 */
final class Profiles {

    static final String[] IDS = {"dialog", "movie", "music"};
    static final String[] NAMES = {"Diálogo", "Película", "Música"};

    static final float[] BAND_CUTOFFS = {100f, 300f, 1000f, 3500f, 20000f};
    static final float[] EQ_CUTOFFS = {100f, 400f, 1200f, 3500f, 9000f, 13000f};

    /** Zones the owner can push: band 0 is graves, 1-2 medios, 3-4 agudos. */
    static final int[][] ZONES = {{0}, {1, 2}, {3, 4}};

    private Profiles() {
    }

    static String name(String id) {
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i].equals(id)) {
                return NAMES[i];
            }
        }
        return NAMES[0];
    }

    /** Input gain this profile wants before the chain (dB), on top of the AGC's own correction. */
    static float profileTrim(String id) {
        if ("dialog".equals(id)) {
            return 2.5f;
        }
        if ("music".equals(id)) {
            return 1.5f;
        }
        return 2.0f;
    }

    /**
     * The limiter now works lower and lifts afterwards: threshold -6 dBFS and post-gain +4.5 dB put
     * the peaks back at about -1.5 dBFS. That is the loud, dense sound the owner liked, but the gain
     * is added AFTER the limiter, so nothing clips. Boosting before it (what caused the distortion) is
     * a different thing entirely.
     */
    static float limiterThreshold(String id) {
        if ("dialog".equals(id) || "movie".equals(id)) {
            return -6.5f;
        }
        if ("music".equals(id)) {
            return -6f;
        }
        return -6f;
    }

    static float limiterPostGain(String id) {
        if ("dialog".equals(id) || "movie".equals(id)) {
            return 4.5f;
        }
        if ("music".equals(id)) {
            return 4f;
        }
        return 4.5f;
    }

    static float limiterAttackMs(String id) {
        if ("dialog".equals(id) || "movie".equals(id)) {
            return 0.5f;  // más rápido para atrapar picos vocales/explosiones
        }
        if ("music".equals(id)) {
            return 1f;    // default
        }
        return 1f;
    }

    static float limiterReleaseMs(String id) {
        if ("dialog".equals(id) || "movie".equals(id)) {
            return 100f;  // menos pumping
        }
        if ("music".equals(id)) {
            return 80f;
        }
        return 80f;
    }

    /**
     * Per band: {threshold dB, ratio, attack ms, release ms, knee dB, make-up dB}.
     *
     * These are the numbers the owner's zone controls modify at runtime: more "comp" on a zone
     * lowers its threshold, raises its ratio and adds make-up, so that zone is levelled harder than
     * its neighbours. That is what makes the controls a dynamics control rather than an EQ.
     */
    static float[][] bands(String id) {
        if ("dialog".equals(id)) {
            // Diálogo: ataque rápido en medios/altos para picos vocales/explosiones.
            // Bandas 2-3: threshold más bajo, attack más rápido, ratio mayor para atrapar picos.
            return new float[][]{
                    {-28f, 2.0f, 20f, 300f, 9f, 1.0f},
                    {-27f, 2.2f, 18f, 280f, 9f, 1.2f},
                    {-27f, 3.0f, 6f, 220f, 8f, 1.6f},   // Banda 2 (1kHz): thresh -27, ratio 3.0, attack 6ms
                    {-26f, 2.5f, 6f, 200f, 8f, 1.0f},   // Banda 3 (3.5kHz): thresh -26, ratio 2.5, attack 6ms
                    {-26f, 1.4f, 40f, 450f, 12f, 0.6f}};
        }
        if ("movie".equals(id)) {
            // Película: misma compresión que Diálogo + graves con más make-up
            return new float[][]{
                    {-26f, 2.0f, 15f, 350f, 9f, 2.0f},
                    {-27f, 2.2f, 18f, 280f, 9f, 1.2f},
                    {-27f, 3.0f, 6f, 220f, 8f, 1.6f},   // Banda 2 (1kHz): thresh -27, ratio 3.0, attack 6ms
                    {-26f, 2.5f, 6f, 200f, 8f, 1.0f},   // Banda 3 (3.5kHz): thresh -26, ratio 2.5, attack 6ms
                    {-26f, 1.4f, 40f, 450f, 12f, 0.6f}};
        }
        if ("music".equals(id)) {
            // Música hi-fi: compresión suave, transientes intactos, cuerpo y presencia.
            return new float[][]{
                    {-22f, 1.7f, 45f, 500f, 12f, 1.2f},
                    {-21f, 1.7f, 40f, 450f, 12f, 1.0f},
                    {-21f, 1.6f, 35f, 400f, 10f, 0.8f},
                    {-20f, 1.5f, 30f, 380f, 10f, 0.6f},
                    {-22f, 1.3f, 50f, 500f, 14f, 0.8f}};
        }
        // Nivelado: the mid bands used to take 2.2 and 2.0 of ratio with almost no make-up, which is
        // what made the midrange sound shut down.
        return new float[][]{
                {-24f, 1.9f, 30f, 300f, 10f, 2.4f},
                {-24f, 1.9f, 22f, 320f, 10f, 1.8f},
                {-22f, 1.7f, 18f, 280f, 9f, 1.6f},
                {-22f, 1.8f, 15f, 250f, 8f, 0.5f},
                {-22f, 1.5f, 35f, 420f, 12f, 0.8f}};
    }

    /** Static pre-EQ per band for a profile; the zone controls do not touch this. */
    static float[] eqGains(String id) {
        if ("dialog".equals(id)) {
            // Diálogo: escalera en agudos +2.0 @ 9kHz → +2.5 @ 13kHz. Graves recortados, cuerpo restaurado.
            return new float[]{-5.0f, -0.5f, 1.3f, 1.6f, 2.0f, 2.5f};
        }
        if ("movie".equals(id)) {
            // Película: mismo EQ que Diálogo + graves +1.5 dB para cuerpo/rumble
            // Escalera en agudos: +2.0 @ 9kHz → +2.5 @ 13kHz
            return new float[]{+1.5f, 0f, 1.0f, 1.6f, 2.0f, 2.5f};
        }
        if ("music".equals(id)) {
            // Música: graves +1.5 dB, presencia +0.6 dB, aire +2.2 @ 9kHz → +2.7 @ 13kHz
            return new float[]{+1.5f, 0f, 0.6f, 0.8f, 2.2f, 2.7f};
        }
        return new float[]{2.4f, -0.6f, 1.2f, 1.0f, 1.8f, 1.8f};
    }

    /**
     * Builds the config. {@code trimDb} is the total input gain: the profile's trim plus whatever the
     * AGC has decided, applied before the compressors so the limiter still guards the ceiling.
     */
    static DynamicsProcessing.Config build(String id, float trimDb) {
        return build(id, trimDb, new float[3]);
    }

    /**
     * Same graph, with the owner's per-zone offsets applied to the band compressors.
     *
     * One unit of comp is deliberately strong, because a leveller that cannot be heard is useless:
     * -3 dB of threshold, +0.4 of ratio and +0.6 dB of make-up per zone. At ±6 that is up to 18 dB
     * of threshold and 3.6 dB of gain, which is impossible to miss.
     */
    static DynamicsProcessing.Config build(String id, float trimDb, float[] comp) {
        float[][] b = bands(id);
        float[] eq = eqGains(id);
        for (int zone = 0; zone < ZONES.length && comp != null && zone < comp.length; zone++) {
            float c = comp[zone];
            if (c == 0f) {
                continue;
            }
            for (int band : ZONES[zone]) {
                b[band][0] = b[band][0] - c * 3f;                                  // threshold
                b[band][1] = Math.max(1.05f, Math.min(20f, b[band][1] + c * 0.4f)); // ratio
                b[band][5] = Math.max(0f, b[band][5] + c * 0.6f);                   // make-up
            }
        }

        DynamicsProcessing.Config.Builder builder = new DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                true, EQ_CUTOFFS.length,
                true, BAND_CUTOFFS.length,
                false, 0,
                true);

        for (int channelIndex = 0; channelIndex < 2; channelIndex++) {
            DynamicsProcessing.Channel channel = new DynamicsProcessing.Channel(
                    trimDb,
                    true, EQ_CUTOFFS.length,
                    true, BAND_CUTOFFS.length,
                    false, 0,
                    true);

            DynamicsProcessing.Eq preEq = channel.getPreEq();
            for (int i = 0; i < EQ_CUTOFFS.length; i++) {
                preEq.setBand(i, new DynamicsProcessing.EqBand(true, EQ_CUTOFFS[i], eq[i]));
            }
            channel.setPreEq(preEq);

            DynamicsProcessing.Mbc mbc = channel.getMbc();
            for (int band = 0; band < BAND_CUTOFFS.length; band++) {
                mbc.setBand(band, bandConfig(band, b[band]));
            }
            channel.setMbc(mbc);

            channel.setLimiter(new DynamicsProcessing.Limiter(
                    true, true, 0, limiterAttackMs(id), limiterReleaseMs(id), 12f, limiterThreshold(id), limiterPostGain(id)));

            builder.setChannelTo(channelIndex, channel);
        }
        return builder.build();
    }

    /** One MbcBand from {threshold, ratio, attack, release, knee, make-up}. */
    static DynamicsProcessing.MbcBand bandConfig(int band, float[] p) {
        // MbcBand(enabled, cutoff, attack, release, ratio, threshold, knee, noiseGate,
        //         expanderRatio, preGain, postGain)
        return new DynamicsProcessing.MbcBand(true, BAND_CUTOFFS[band], p[2], p[3], p[1], p[0],
                p[4], -80f, 1f, 0f, p[5]);
    }
}