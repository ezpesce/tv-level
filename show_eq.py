eq = {
 "Nivelado": [(100,2.4),(400,-0.6),(1200,1.2),(3500,1.0),(9000,1.8)],
 "Diálogo": [(100,-0.5),(400,0.0),(1200,0.8),(3500,1.6),(9000,1.0)],
 "Música":  [(100,0.8),(400,0.0),(1200,0.3),(3500,0.8),(9000,1.4)],
}
print("PRE-EQ  (dB de ganancia por corte de frecuencia)")
print("="*52)
for name, bands in eq.items():
    print(f"\n{name}")
    print("  Hz      dB    grafico")
    for hz, g in bands:
        if g >= 0:
            bar = "#" * int((g + 3) * 2)
        else:
            bar = "  " + ":" * int((-g) * 2)
        print(f"  {hz:>5} {g:+.1f}   {bar}")
print("\nZonas de compresion (bandas del multibanda, fijas):")
print("  <100 Hz | 100-300 | 300-1000 | 1000-3500 | 3500-20k")
print("   graves     bajos      medios      altos      agudos")