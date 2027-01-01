# Mediciones de rendimiento

**Son parciales.** Estaban previstas tres repeticiones de cada configuración y se detuvieron antes de terminar: hay una
de cada una y dos de Fabric y Sodium. Sirven para ver la tendencia, no para anunciar cifras.

## Condiciones

- 1 de enero de 2027, Minecraft 1.21.1, ventana de 1280 × 720 sin límite de FPS, mismo mundo y mismo recorrido.
- Portátil con Ryzen 9 8940HX y RTX 5060, con el juego limitado a 4 procesadores y 2 GB. **No es un equipo de bajos
  recursos**: en uno así los FPS serán mucho menores y la mejora puede ser distinta, sobre todo con gráfica integrada.
- Dynamic FPS no se incluyó, porque sólo actúa con la ventana en segundo plano.

## Resultados

«1 % peor» son los FPS en los fotogramas más lentos: cuanto más alto, menos tirones.

| Configuración | N.º | Quieto: FPS | 1 % peor | Volando: FPS | 1 % peor | Memoria en uso (MB) | Abrir el juego (s) | Entrar al mundo (s) |
|---|---|---|---|---|---|---|---|---|
| Fabric limpio | 1 | 1038 | 318 | 1109 | 263 | 471 | 20.2 | 3.9 |
| Fabric limpio | 2 | 982 | 313 | 782 | 149 | 470 | 18.8 | 3.9 |
| Sólo Sodium | 1 | 1168 | 294 | 1715 | 349 | 457 | 21.8 | 4.4 |
| Sólo Sodium | 2 | 1399 | 459 | 2068 | 501 | 456 | 23.9 | 4.4 |
| Todos los mods | 1 | 1510 | 400 | 1783 | 370 | 378 | 23.4 | 6.9 |
| Competitivo | 1 | 1806 | 476 | 2078 | 478 | 290 | 22.7 | 6.5 |
| Equilibrado | 1 | 1674 | 432 | 1865 | 429 | 310 | 20.5 | 6.4 |
| Calidad | 1 | 1512 | 352 | 2034 | 482 | 345 | 23.2 | 7.4 |

Las tres primeras usan los mismos gráficos. Competitivo, Equilibrado y Calidad usan los suyos para equipos modestos, con 6, 8 y 10
chunks de distancia, así que su diferencia viene de los mods y también de los gráficos.

## Qué se puede decir

- Con todos los mods hubo más FPS que con Fabric limpio en los dos recorridos, también en el 1 % peor.
- Con estos datos no está claro que el conjunto dé más FPS que Sodium solo; sí usa menos memoria.
- La memoria en uso bajó de unos 470 MB a entre 290 y 380 MB.
- **Abrir el juego y entrar al mundo no es más rápido**: entrar tarda unos segundos más con los mods.
- La variación entre repeticiones es grande: volando, Fabric dio 1109 FPS una vez y 782 la otra.

## Repetir

```powershell
.\scripts\build.ps1 :kaldrun-launcher:gameCheck --args="bench 1.21.1 3"
```

Tarda una media hora. Conviene no usar el equipo mientras tanto. Lo ideal es hacerlo en un equipo modesto de verdad.
