import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/Profiles.java")
t = p.read_text(encoding="utf-8")

# Bass presence without mud: lift the low shelf, take a little out of the 400 Hz mud band, and let
# the sub band compress a bit less so it keeps its punch.
t = t.replace("""        return new float[][]{
                {-26f, 2.2f, 25f, 350f, 10f, 2.0f},
                {-24f, 1.9f, 22f, 320f, 10f, 1.8f},
                {-22f, 1.7f, 18f, 280f, 9f, 1.6f},
                {-22f, 1.8f, 15f, 250f, 8f, 0.5f},
                {-22f, 1.5f, 35f, 420f, 12f, 0.8f}};""",
"""        return new float[][]{
                {-24f, 1.9f, 30f, 300f, 10f, 2.4f},
                {-24f, 1.9f, 22f, 320f, 10f, 1.8f},
                {-22f, 1.7f, 18f, 280f, 9f, 1.6f},
                {-22f, 1.8f, 15f, 250f, 8f, 0.5f},
                {-22f, 1.5f, 35f, 420f, 12f, 0.8f}};""")

t = t.replace("""        return new float[]{0.8f, 0.6f, 1.2f, 1.0f, 1.8f};""",
"""        return new float[]{2.4f, -0.6f, 1.2f, 1.0f, 1.8f};""")
p.write_text(t, encoding="utf-8")
print("graves:", "2.4f, -0.6f" in t)
