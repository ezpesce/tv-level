import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")
start = t.index("    /**\n     * Pushes the profile's compressors plus the owner's per-zone offsets into the live effect.")
end = t.index("    private void loadComp() {")
new = '''    /**
     * Rebuilds the effect with the owner's per-zone offsets applied.
     *
     * The band setters on a live DynamicsProcessing instance were not reliable on this firmware: the
     * call returns and the sound does not change. Recreating the effect guarantees the new band
     * numbers are the ones audioserver is running, at the cost of a few milliseconds of audio.
     */
    private void applyLeveling() {
        if (processor == null) {
            return;
        }
        float totalTrim = Profiles.profileTrim(profile) + agcTrimDb;
        DynamicsProcessing fresh;
        try {
            fresh = new DynamicsProcessing(0, 0, Profiles.build(profile, totalTrim, comp));
            fresh.setEnabled(true);
        } catch (Throwable t) {
            Log.w(TAG, "leveling rebuild failed: " + t);
            return;
        }
        DynamicsProcessing old = processor;
        processor = fresh;
        bypassed = false;
        if (old != null) {
            try {
                old.setEnabled(false);
            } catch (Throwable ignored) {
            }
            try {
                old.release();
            } catch (Throwable ignored) {
            }
        }
        Log.i(TAG, String.format("leveling rebuilt low=%.1f mid=%.1f high=%.1f trim=%.1f",
                comp[0], comp[1], comp[2], totalTrim));
    }

'''
t = t[:start] + new + t[end:]
p.write_text(t, encoding="utf-8")
print("service ok")
