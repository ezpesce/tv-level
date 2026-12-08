import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")

start = t.index("    /**\n     * Slow integrator: corrects the input trim by at most 0.4 dB every 500 ms")
end = t.index("    // ---------------------------------------------------------------- floating control")
new = '''    /**
     * Slow leveller, anchored to the content's own level.
     *
     * The first version aimed every source at a fixed -18 dBFS. On real material that just pushed the
     * trim into its clamp and made everything quieter than an unprocessed HDMI input, which is exactly
     * what the owner heard. Now the fast meter follows a slow reference of the program's own level:
     * quiet passages come up, sudden jumps between apps or channels are evened out, and the overall
     * level stays where the source already was. The limiter still guards the ceiling.
     */
    private void agcLoop() {
        float ref = 0f;
        while (agcRunning) {
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            if (processor == null || bypassed) {
                continue;
            }
            boolean audio = System.currentTimeMillis() - lastAudioMs < 1500;
            if (!audio) {
                ref = 0f;      // forget the reference over silence
                continue;
            }
            float rms = rmsDb;
            if (rms < -60f) {
                continue;
            }
            // Reference: about 25 s of program, so speech and music seasons out and only slow drift
            // is corrected.
            ref = ref == 0f ? rms : ref + (rms - ref) * 0.02f;
            float error = ref - rms;
            if (Math.abs(error) < 2.5f) {
                continue;
            }
            float step = Math.max(-0.35f, Math.min(0.35f, error * 0.12f));
            float next = Math.max(-8f, Math.min(8f, agcTrimDb + step));
            if (next == agcTrimDb) {
                continue;
            }
            agcTrimDb = next;
            float total = Profiles.profileTrim(profile) + agcTrimDb;
            try {
                processor.setInputGainbyChannel(0, total);
                processor.setInputGainbyChannel(1, total);
            } catch (Throwable t) {
                Log.w(TAG, "agc set failed: " + t);
            }
            Log.i(TAG, String.format("agc rms=%.1f ref=%.1f trim=%.1f total=%.1f", rms, ref, agcTrimDb, total));
        }
    }

'''
t = t[:start] + new + t[end:]
p.write_text(t, encoding="utf-8")
print("agc ok:", "anchored to the content" in t)
