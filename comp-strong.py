import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/Profiles.java")
t = p.read_text(encoding="utf-8")

t = t.replace("""    static DynamicsProcessing.Config build(String id, float trimDb) {
        float[][] b = bands(id);
        float[] eq = eqGains(id);""",
"""    static DynamicsProcessing.Config build(String id, float trimDb) {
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
        }""")
p.write_text(t, encoding="utf-8")
print("profiles ok")
