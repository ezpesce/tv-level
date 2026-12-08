import pathlib, re
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/Profiles.java")
t = p.read_text(encoding="utf-8")

# Expose the EQ cutoffs and the base gains so the live tone controls can rebuild one band.
t = t.replace("    private static final float[] EQ_CUTOFFS = {100f, 400f, 1200f, 3500f, 9000f};",
              "    static final float[] EQ_CUTOFFS = {100f, 400f, 1200f, 3500f, 9000f};")

# Nivelado: the mids were being squeezed by the compressor and barely lifted by the EQ.
t = t.replace("""            thresholds = new float[]{-26f, -25f, -24f, -22f, -22f};
            ratios = new float[]{2.2f, 2.2f, 2.0f, 1.8f, 1.5f};
            attacks = new float[]{25f, 22f, 18f, 15f, 35f};
            releases = new float[]{350f, 320f, 280f, 250f, 420f};
            knees = new float[]{10f, 10f, 9f, 8f, 12f};
            makeup = new float[]{2.0f, 1.5f, 1.0f, 0.5f, 0.8f};
            eq = new float[]{0.5f, 0f, 0.4f, 1.0f, 1.8f};
            limiterThreshold = -1f;""",
"""            // The 300-1000 and 1k-3.5k bands used to take 2.2 and 2.0 of ratio with almost no
            // make-up, which is what made the midrange sound shut down: they lost level and the
            // EQ only gave 0.4 dB back. Now they compress less and carry a small static lift.
            thresholds = new float[]{-26f, -24f, -22f, -22f, -22f};
            ratios = new float[]{2.2f, 1.9f, 1.7f, 1.8f, 1.5f};
            attacks = new float[]{25f, 22f, 18f, 15f, 35f};
            releases = new float[]{350f, 320f, 280f, 250f, 420f};
            knees = new float[]{10f, 10f, 9f, 8f, 12f};
            makeup = new float[]{2.0f, 1.8f, 1.6f, 0.5f, 0.8f};
            eq = new float[]{0.8f, 0.6f, 1.2f, 1.0f, 1.8f};
            limiterThreshold = -1f;""")

# A single place that answers "what does this profile put in each EQ band".
t = t.replace("""    static DynamicsProcessing.Config build(String id, float trimDb) {""",
"""    /** Base pre-EQ gain per band for a profile, before the owner's tone offsets. */
    static float[] eqGains(String id) {
        if ("dialog".equals(id)) {
            return new float[]{-0.5f, 0f, 0.8f, 1.6f, 1.0f};
        }
        if ("music".equals(id)) {
            return new float[]{0.8f, 0f, 0.3f, 0.8f, 1.4f};
        }
        return new float[]{0.8f, 0.6f, 1.2f, 1.0f, 1.8f};
    }

    static DynamicsProcessing.Config build(String id, float trimDb) {""")
p.write_text(t, encoding="utf-8")
print("profiles ok")
