import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/Profiles.java")
t = p.read_text(encoding="utf-8")

# 1. Update band cutoffs to shift the high-frequency crossover to 11kHz.
# OLD: BAND_CUTOFFS = {100f, 300f, 1000f, 3500f, 20000f}
# NEW: BAND_CUTOFFS = {100f, 300f, 1000f, 11000f, 20000f}
t = t.replace("static final float[] BAND_CUTOFFS = {100f, 300f, 1000f, 3500f, 20000f};",
              "static final float[] BAND_CUTOFFS = {100f, 300f, 1000f, 11000f, 20000f};")

# 2. Update EQ cutoffs to lift the high-shelf to 12kHz.
# OLD: EQ_CUTOFFS = {100f, 400f, 1200f, 3500f, 9000f}
# NEW: EQ_CUTOFFS = {100f, 400f, 1200f, 3500f, 12000f}
t = t.replace("static final float[] EQ_CUTOFFS = {100f, 400f, 1200f, 3500f, 9000f};",
              "static final float[] EQ_CUTOFFS = {100f, 400f, 1200f, 3500f, 12000f};")

# 3. Apply changes to Profiles:
# Dialog: Pre-EQ 12kHz +2.5, Mid 1.2kHz +1.2. Music: 12kHz +2.9, Mid 1.2kHz +0.8.
t = t.replace("""        if ("dialog".equals(id)) {
            return new float[]{-0.5f, 0f, 0.8f, 1.6f, 1.0f};
        }
        if ("music".equals(id)) {
            return new float[]{0.8f, 0f, 0.3f, 0.8f, 1.4f};
        }
        return new float[]{2.4f, -0.6f, 1.2f, 1.0f, 1.8f};""",
"""        if ("dialog".equals(id)) {
            return new float[]{-0.5f, 0f, 1.2f, 1.6f, 2.5f};
        }
        if ("music".equals(id)) {
            return new float[]{0.8f, 0f, 0.8f, 0.8f, 2.9f};
        }
        return new float[]{2.4f, -0.6f, 1.2f, 1.0f, 1.8f};""")

p.write_text(t, encoding="utf-8")
print("perfiles actualizados")
