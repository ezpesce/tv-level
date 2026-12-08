import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/Profiles.java")
t = p.read_text(encoding="utf-8")

t = t.replace("""    static float limiterThreshold(String id) {
        if ("dialog".equals(id)) {
            return -1.5f;
        }
        return -1f;
    }""",
"""    /**
     * The limiter now works lower and lifts afterwards: threshold -6 dBFS and post-gain +4.5 dB put
     * the peaks back at about -1.5 dBFS. That is the loud, dense sound the owner liked, but the gain
     * is added AFTER the limiter, so nothing clips. Boosting before it (what caused the distortion) is
     * a different thing entirely.
     */
    static float limiterThreshold(String id) {
        if ("dialog".equals(id)) {
            return -6.5f;
        }
        return -6f;
    }

    static float limiterPostGain(String id) {
        if ("dialog".equals(id)) {
            return 4.5f;
        }
        if ("music".equals(id)) {
            return 4f;
        }
        return 4.5f;
    }""")

t = t.replace("""            channel.setLimiter(new DynamicsProcessing.Limiter(
                    true, true, 0, 1f, 80f, 12f, limiterThreshold(id), 0f));""",
"""            channel.setLimiter(new DynamicsProcessing.Limiter(
                    true, true, 0, 1f, 80f, 12f, limiterThreshold(id), limiterPostGain(id)));""")
p.write_text(t, encoding="utf-8")
print("postgain:", "limiterPostGain" in t)
