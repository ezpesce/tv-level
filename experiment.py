import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/Profiles.java")
t = p.read_text(encoding="utf-8")
# EXPERIMENT ONLY: crush everything. If the multiband stage is really applied, this is unmissable.
t = t.replace("""        return new float[][]{
                {-26f, 2.2f, 25f, 350f, 10f, 2.0f},
                {-24f, 1.9f, 22f, 320f, 10f, 1.8f},
                {-22f, 1.7f, 18f, 280f, 9f, 1.6f},
                {-22f, 1.8f, 15f, 250f, 8f, 0.5f},
                {-22f, 1.5f, 35f, 420f, 12f, 0.8f}};""",
"""        return new float[][]{
                {-55f, 20f, 5f, 100f, 3f, 6.0f},
                {-55f, 20f, 5f, 100f, 3f, 6.0f},
                {-55f, 20f, 5f, 100f, 3f, 6.0f},
                {-55f, 20f, 5f, 100f, 3f, 6.0f},
                {-55f, 20f, 5f, 100f, 3f, 6.0f}};""")
p.write_text(t, encoding="utf-8")
print("extremo aplicado")
