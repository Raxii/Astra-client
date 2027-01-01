# Cosméticos

Seis modelos 3D originales y gratuitos. De momento son recursos: el motor que los mostrará en el juego y
en el Wardrobe llega en la fase 7.

| Identificador | Nombre | Anclaje |
|---|---|---|
| `orbital_halo` | Halo orbital | Cabeza |
| `constellation_crown` | Corona de constelación | Cabeza |
| `star_antennae` | Antenas estelares | Cabeza |
| `crystal_wings` | Alas de cristal | Torso |
| `comet_thruster` | Propulsor cometa | Torso |
| `ringed_companion` | Compañero anillado | Torso |

Cada carpeta de `cosmetics/` contiene `model.glb`, `preview.png` y `cosmetic.json`, con el SHA-256 del
modelo. Un cosmético es sólo geometría y color; nunca incluye código.

## Regenerar

Los modelos se definen en `blender/build_cosmetics.py`. Con Blender 5.3:

```powershell
blender --background --factory-startup --python kaldrun-cosmetic-engine\blender\build_cosmetics.py
```

El script sobrescribe `cosmetics/` y `blender/cosmetics.blend`. Los cambios hechos a mano en el `.blend`
se pierden al ejecutarlo: modifica el script o guarda el archivo con otro nombre.

Convenciones: 1 unidad es 1 bloque, el origen es la articulación del cuello y el límite es de 2000
triángulos por modelo.
