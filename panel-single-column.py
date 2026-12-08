import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")
t = t.replace("""        LinearLayout firstRow = new LinearLayout(this);
        firstRow.setOrientation(LinearLayout.HORIZONTAL);
        firstRow.addView(smallButton("Bypass · A/B", this::toggleBypass), weight());
        firstRow.addView(smallButton("Perfil", this::cycleProfile), weight());
        panel.addView(firstRow);""",
"""        // One control per row, so Down on the remote always moves to the next item on screen.
        panel.addView(smallButton("Bypass · A/B", this::toggleBypass), matchWidth());
        panel.addView(smallButton("Cambiar perfil", this::cycleProfile), matchWidth());""")
p.write_text(t, encoding="utf-8")
print("ok")
