# Propuesta sobre la version que te gusto (22:29)
# Lo que cambia: solo los perfiles Musica y Dialogo. Nivelado queda igual.
eq = {
 "Nivelado": [(100,2.4),(400,-0.6),(1200,1.2),(3500,1.0),(9000,1.8)],
 "Dialogo":  [(100,-0.5),(400,0.0),(1200,1.0),(3500,1.6),(12000,2.0)],
 "Musica":   [(100,0.8),(400,0.0),(1200,0.6),(3500,0.8),(12000,2.2)],
}
print("PROPUESTA  (solo Dialogo y Musica cambian; Nivelado igual)")
print("="*56)
for name, bands in eq.items():
    print(f"\n{name}")
    print("  Hz      dB    grafico")
    for hz, g in bands:
        if g >= 0:
            bar = "#" * int((g + 3) * 2)
        else:
            bar = "  " + ":" * int((-g) * 2)
        print(f"  {hz:>5} {g:+.1f}   {bar}")
print("\nCortes de banda del compresor (solo Dialogo y Musica):")
print("  <100 | 100-300 | 300-1000 | 1000-11000 | 11000-20k")
print("   graves   bajos     medios        altos       agudos-brillo")
print("\nNivelado: cortes iguales a ahora (3500 / 9000), no se tocan.")