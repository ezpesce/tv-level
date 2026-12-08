import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")

# 1. Never push the input up more than a little: boosting into the limiter is what sounds distorted.
t = t.replace("""            float step = Math.max(-0.35f, Math.min(0.35f, error * 0.12f));
            float next = Math.max(-8f, Math.min(8f, agcTrimDb + step));""",
"""            float step = Math.max(-0.35f, Math.min(0.35f, error * 0.12f));
            // Only small upward corrections. The first version allowed +8 dB and the material was
            // driven into the limiter, which is exactly what sounds distorted; pulling down is safe.
            float next = Math.max(-8f, Math.min(2f, agcTrimDb + step));""")

# 2. Swap the effect without ever having two of them processing at once.
t = t.replace("""        DynamicsProcessing fresh;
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
        }""",
"""        DynamicsProcessing fresh;
        try {
            fresh = new DynamicsProcessing(0, 0, Profiles.build(profile, totalTrim, comp));
        } catch (Throwable t) {
            Log.w(TAG, "leveling rebuild failed: " + t);
            return;
        }
        // Swap in this order: hand the chain over, then enable. Enabling the new effect while the old
        // one was still processing doubled the gain for a moment, which clicked and distorted.
        DynamicsProcessing old = processor;
        processor = fresh;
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
        try {
            fresh.setEnabled(true);
        } catch (Throwable t) {
            Log.w(TAG, "leveling enable failed: " + t);
        }
        bypassed = false;""")
p.write_text(t, encoding="utf-8")
print("agc clamp:", "Math.min(2f" in t, "| swap:", "Swap in this order" in t)
