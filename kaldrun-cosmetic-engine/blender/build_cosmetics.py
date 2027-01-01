"""Genera los cosméticos 3D originales de AZKERON.

Uso:  blender --background --factory-startup --python build_cosmetics.py

Por cada cosmético escribe en ../cosmetics/<id>/:
  model.glb       geometría y materiales, sin texturas externas ni código
  preview.png     vista previa sobre un maniquí neutro (el maniquí no se exporta)
  cosmetic.json   metadatos, incluido el SHA-256 de model.glb
y guarda la escena editable en cosmetics.blend.

Convenciones: 1 unidad = 1 bloque (1 píxel de modelo = 1/16). Z arriba, el jugador mira a -Y.
El origen es la articulación del cuello: la cabeza ocupa z 0..0.5 y el torso z -0.75..0.
"""
import hashlib
import json
import math
import sys
from pathlib import Path

import bmesh
import bpy
from mathutils import Matrix, Vector

HERE = Path(__file__).resolve().parent
OUT = HERE.parent / "cosmetics"
PX = 1 / 16
MAX_TRIANGLES = 2000
PUBLISHED = "2027-01-01"

PALETTE = {  # nombre: (rgb hex, metálico, rugosidad, emisión)
    "violeta": ("6D4AFF", 0.1, 0.45, 0.0),
    "indigo": ("2A2358", 0.3, 0.5, 0.0),
    "cian": ("38D5E6", 0.0, 0.4, 0.45),
    "dorado": ("F2B84B", 0.25, 0.4, 0.08),
    "estrella": ("FFD566", 0.0, 0.4, 0.5),
    "blanco": ("E8ECF6", 0.1, 0.4, 0.0),
    "coral": ("FF6F61", 0.0, 0.5, 0.0),
    "llama": ("FF9D3C", 0.0, 0.4, 0.8),
}


SLOTS = {"comet_thruster": "back", "crystal_wings": "back", "ringed_companion": "companion"}

def linear(hex_rgb):
    def channel(text):
        c = int(text, 16) / 255
        return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4
    return tuple(channel(hex_rgb[i:i + 2]) for i in (0, 2, 4)) + (1.0,)


def material(name, rgb, metallic, roughness, emission):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    shader = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    shader.inputs["Base Color"].default_value = linear(rgb)
    shader.inputs["Metallic"].default_value = metallic
    shader.inputs["Roughness"].default_value = roughness
    if emission:
        shader.inputs["Emission Color"].default_value = linear(rgb)
        shader.inputs["Emission Strength"].default_value = emission
    return mat


class Builder:
    """Acumula primitivas en una única malla con varios materiales."""

    def __init__(self, name):
        self.name = name
        self.bm = bmesh.new()
        self.slots = []

    def _paint(self, verts, color):
        if color not in self.slots:
            self.slots.append(color)
        index = self.slots.index(color)
        for face in {f for v in verts for f in v.link_faces}:
            face.material_index = index

    def box(self, size, at, color, rot=Matrix()):
        m = Matrix.Translation(at) @ rot.to_4x4() @ Matrix.Diagonal((*size, 1))
        self._paint(bmesh.ops.create_cube(self.bm, size=1, matrix=m)["verts"], color)

    def ball(self, radius, at, color, detail=1):
        m = Matrix.Translation(at)
        self._paint(bmesh.ops.create_icosphere(
            self.bm, subdivisions=detail, radius=radius, matrix=m)["verts"], color)

    def cone(self, r1, r2, depth, at, color, segments=8, rot=Matrix()):
        m = Matrix.Translation(at) @ rot.to_4x4()
        self._paint(bmesh.ops.create_cone(
            self.bm, cap_ends=True, segments=segments, radius1=r1, radius2=r2,
            depth=depth, matrix=m)["verts"], color)

    def ring(self, radius, width, height, color, at=(0, 0, 0), rot=Matrix(), segments=24):
        """Aro de sección rectangular."""
        m = Matrix.Translation(at) @ rot.to_4x4()
        loops = []
        for i in range(segments):
            a = math.tau * i / segments
            loops.append([self.bm.verts.new(m @ Vector((r * math.cos(a), r * math.sin(a), z)))
                          for r, z in ((radius - width / 2, -height / 2), (radius + width / 2, -height / 2),
                                       (radius + width / 2, height / 2), (radius - width / 2, height / 2))])
        for i, current in enumerate(loops):
            following = loops[(i + 1) % segments]
            for k in range(4):
                self.bm.faces.new((current[k], following[k], following[(k + 1) % 4], current[(k + 1) % 4]))
        self._paint([v for loop in loops for v in loop], color)

    def prism(self, outline, thickness, color, at=(0, 0, 0), rot=Matrix()):
        """Extruye en Y un contorno (x, z) estrellado respecto a su centro."""
        m = Matrix.Translation(at) @ rot.to_4x4()
        cx = sum(p[0] for p in outline) / len(outline)
        cz = sum(p[1] for p in outline) / len(outline)
        sides = []
        for y in (-thickness / 2, thickness / 2):
            edge = [self.bm.verts.new(m @ Vector((x, y, z))) for x, z in outline]
            sides.append((edge, self.bm.verts.new(m @ Vector((cx, y * 1.6, cz)))))
        n = len(outline)
        for edge, centre in sides:
            for i in range(n):
                self.bm.faces.new((edge[i], edge[(i + 1) % n], centre))
        for i in range(n):
            j = (i + 1) % n
            self.bm.faces.new((sides[0][0][i], sides[0][0][j], sides[1][0][j], sides[1][0][i]))
        self._paint([v for edge, centre in sides for v in (*edge, centre)], color)

    def star(self, radius, thickness, color, at, rot=Matrix(), points=5):
        outline = [(r * math.sin(a), r * math.cos(a))
                   for i in range(points * 2)
                   for r, a in [((radius if i % 2 == 0 else radius * 0.45), math.pi * i / points)]]
        self.prism(outline, thickness, color, at, rot)

    def finish(self, materials):
        bmesh.ops.recalc_face_normals(self.bm, faces=self.bm.faces)
        mesh = bpy.data.meshes.new(self.name)
        self.bm.to_mesh(mesh)
        self.bm.free()
        for slot in self.slots:
            mesh.materials.append(materials[slot])
        obj = bpy.data.objects.new(self.name, mesh)
        bpy.context.scene.collection.objects.link(obj)
        return obj


def rx(deg): return Matrix.Rotation(math.radians(deg), 3, "X")
def ry(deg): return Matrix.Rotation(math.radians(deg), 3, "Y")
def rz(deg): return Matrix.Rotation(math.radians(deg), 3, "Z")


# --- Modelos ---------------------------------------------------------------

def orbital_halo(b):
    centre = Vector((0, 0, 11.5 * PX))
    tilt = rx(-10) @ ry(8)
    b.ring(5 * PX, 0.9 * PX, 0.7 * PX, "cian", centre, tilt, 32)
    b.ring(6.6 * PX, 0.35 * PX, 0.35 * PX, "dorado", centre, tilt, 32)
    for angle, size, color in ((25, 1.3, "violeta"), (150, 0.9, "coral"), (265, 1.05, "blanco")):
        offset = tilt @ rz(angle) @ Vector((6.6 * PX, 0, 0))
        b.ball(size * PX, centre + offset, color)


def constellation_crown(b):
    b.ring(5.9 * PX, 0.8 * PX, 2 * PX, "dorado", (0, 0, 7.6 * PX), segments=16)
    b.ring(6.1 * PX, 0.8 * PX, 0.5 * PX, "indigo", (0, 0, 7.6 * PX), segments=16)
    for i in range(8):
        turn = rz(i * 45)
        tall = i % 2 == 0
        height = (3.2 if tall else 1.8) * PX
        base = 8.6 * PX
        b.cone(0.75 * PX, 0.25 * PX, height, turn @ Vector((0, -5.9 * PX, base + height / 2)), "dorado", 4)
        tip = turn @ Vector((0, -5.9 * PX, base + height + 0.7 * PX))
        if tall:
            b.star(1.5 * PX, 0.6 * PX, "estrella", tip, turn)
        else:
            b.ball(0.65 * PX, tip, "violeta")


def star_antennae(b):
    b.box((8.9 * PX, 1.4 * PX, 0.8 * PX), (0, 0, 8.4 * PX), "violeta")
    for side in (-1, 1):
        b.box((0.8 * PX, 1.4 * PX, 4.5 * PX), (side * 4.45 * PX, 0, 6.5 * PX), "violeta")
        b.ball(1.1 * PX, (side * 4.5 * PX, 0, 4.2 * PX), "indigo")
        start = Vector((side * 2 * PX, 0, 8.6 * PX))
        for k, lean in enumerate((10, 22, 36)):
            rot = ry(side * lean)
            step = rot @ Vector((0, 0, 1.9 * PX))
            b.cone((0.5 - 0.08 * k) * PX, (0.42 - 0.08 * k) * PX, 2.1 * PX, start + step / 2, "indigo", 6, rot)
            start = start + step
        b.star(1.9 * PX, 0.9 * PX, "estrella", start + Vector((side * 0.4 * PX, 0, 1.3 * PX)), ry(side * 18))


def crystal_wings(b):
    root = Vector((0, 2.6 * PX, -3 * PX))
    b.box((3 * PX, 1 * PX, 4 * PX), (0, 2.5 * PX, -3.4 * PX), "indigo")
    b.star(1.3 * PX, 0.7 * PX, "estrella", (0, 3.3 * PX, -3.4 * PX))
    shards = ((36, 16, 2.6, "violeta"), (60, 14.5, 2.4, "cian"), (84, 12, 2.2, "violeta"), (110, 9, 1.9, "cian"))
    for side in (-1, 1):
        for i, (angle, length, width, color) in enumerate(shards):
            outline = [(0, 0), (width * 0.5 * PX, length * 0.35 * PX), (0, length * PX),
                       (-width * 0.5 * PX, length * 0.35 * PX)]
            rot = rz(side * 20) @ ry(side * angle)
            at = root + Vector((side * 1.3 * PX, (0.25 + i * 0.3) * PX, (0.8 - i * 0.8) * PX))
            b.prism(outline, 0.7 * PX, color, at, rot)


def comet_thruster(b):
    b.box((6.5 * PX, 1 * PX, 8 * PX), (0, 2.6 * PX, -5 * PX), "indigo")
    b.box((2.4 * PX, 1 * PX, 2.4 * PX), (0, 3.4 * PX, -3.6 * PX), "blanco", ry(45))
    b.ball(0.9 * PX, (0, 4 * PX, -3.6 * PX), "cian")
    for side in (-1, 1):
        x, y = side * 2.6 * PX, 4.4 * PX
        b.cone(1.7 * PX, 1.7 * PX, 6.5 * PX, (x, y, -5 * PX), "blanco", 10)
        b.cone(1.7 * PX, 0.3 * PX, 2.2 * PX, (x, y, -0.65 * PX), "coral", 10)
        b.cone(1.8 * PX, 1.8 * PX, 0.7 * PX, (x, y, -3 * PX), "violeta", 10)
        b.cone(1.6 * PX, 0.9 * PX, 1.4 * PX, (x, y, -8.9 * PX), "dorado", 10)
        b.cone(0.1 * PX, 1.1 * PX, 3 * PX, (x, y, -11 * PX), "llama", 8)
        b.prism([(0, 0), (2.2 * PX, -2.6 * PX), (2.2 * PX, -4 * PX), (0, -3 * PX)], 0.5 * PX, "violeta",
                (x + side * 1.5 * PX, y, -4.6 * PX), Matrix() if side > 0 else rz(180))


def ringed_companion(b):
    centre = Vector((10.5 * PX, 1 * PX, 4 * PX))
    tilt = rx(20) @ ry(-14)
    b.ball(2.6 * PX, centre, "violeta", 2)
    b.ring(4.2 * PX, 1.3 * PX, 0.3 * PX, "dorado", centre, tilt, 28)
    b.ring(5.3 * PX, 0.4 * PX, 0.3 * PX, "cian", centre, tilt, 28)
    for side in (-1, 1):  # cara simpática mirando al frente
        b.box((0.7 * PX, 0.6 * PX, 1.3 * PX), centre + Vector((side * 0.9 * PX, -2.3 * PX, 0.9 * PX)), "blanco")
    b.ball(0.5 * PX, centre + tilt @ Vector((5.3 * PX, 0, 0)), "estrella")


COSMETICS = [
    ("orbital_halo", "Halo orbital", "Aro luminoso con tres pequeños planetas en órbita.", "head", orbital_halo),
    ("constellation_crown", "Corona de constelación", "Corona dorada rematada con estrellas.", "head", constellation_crown),
    ("star_antennae", "Antenas estelares", "Diadema con antenas acabadas en estrella.", "head", star_antennae),
    ("crystal_wings", "Alas de cristal", "Fragmentos de cristal dispuestos como alas.", "body", crystal_wings),
    ("comet_thruster", "Propulsor cometa", "Mochila con dos propulsores. Sólo decorativa.", "body", comet_thruster),
    ("ringed_companion", "Compañero anillado", "Planeta con anillos que flota junto al hombro.", "body", ringed_companion),
]


def mannequin():
    mat = material("maniqui", "59617A", 0.0, 0.8, 0.0)
    b = Builder("maniqui")
    parts = (((8, 8, 8), (0, 0, 4)), ((8, 4, 12), (0, 0, -6)),
             ((4, 4, 12), (-6, 0, -6)), ((4, 4, 12), (6, 0, -6)),
             ((3.96, 4, 12), (-2, 0, -18)), ((3.96, 4, 12), (2, 0, -18)))
    for size, at in parts:
        b.box([s * PX * 0.985 for s in size], [a * PX for a in at], "maniqui")
    return b.finish({"maniqui": mat})


def setup_render():
    scene = bpy.context.scene
    scene.render.engine = "BLENDER_EEVEE"
    scene.render.resolution_x = scene.render.resolution_y = 512
    scene.render.image_settings.file_format = "PNG"
    scene.view_settings.view_transform = "Standard"
    world = bpy.data.worlds.new("fondo")
    world.use_nodes = True
    background = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
    background.inputs["Color"].default_value = linear("1B1E33")
    scene.world = world
    for name, at, energy, color in (("clave", (-2, -3, 2.5), 110, "FFFFFF"), ("relleno", (3, -2, 0.5), 45, "B9C4FF"),
                                    ("contra", (0.5, 3, 2), 110, "C9B8FF")):
        light = bpy.data.objects.new(name, bpy.data.lights.new(name, "AREA"))
        light.data.energy, light.data.size = energy, 2
        light.data.color = linear(color)[:3]
        light.location = at
        light.rotation_euler = (-Vector(at)).to_track_quat("-Z", "Y").to_euler()
        scene.collection.objects.link(light)
    camera = bpy.data.objects.new("camara", bpy.data.cameras.new("camara"))
    camera.data.type = "ORTHO"
    scene.collection.objects.link(camera)
    scene.camera = camera
    return camera


def aim(camera, cid, anchor):
    """Encuadre: la cabeza de frente, la espalda desde atrás y el compañero junto al hombro."""
    if cid == "ringed_companion":
        target, at, scale = Vector((0.35, 0, 0.1)), Vector((0.9, -3.4, 0.9)), 1.55
    elif anchor == "head":
        target, at, scale = Vector((0, 0, 0.42)), Vector((-1.6, -3.4, 1.5)), 1.35
    else:
        target, at, scale = Vector((0, 0, -0.05)), Vector((1.0, 3.4, 0.8)), 2.1
    camera.data.ortho_scale = scale
    camera.location = target + at
    camera.rotation_euler = (-at).to_track_quat("-Z", "Y").to_euler()


def main():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    materials = {name: material(name, *values) for name, values in PALETTE.items()}
    camera = setup_render()
    mannequin()
    objects = [(spec, Builder(spec[0])) for spec in COSMETICS]
    built = []
    for spec, builder in objects:
        spec[4](builder)
        built.append((spec, builder.finish(materials)))

    for (cid, name, description, anchor, _), obj in built:
        for _, other in built:
            other.hide_render = other is not obj
        folder = OUT / cid
        folder.mkdir(parents=True, exist_ok=True)

        obj.data.calc_loop_triangles()
        triangles = len(obj.data.loop_triangles)
        if triangles > MAX_TRIANGLES:
            raise RuntimeError(f"{cid}: {triangles} triángulos, máximo {MAX_TRIANGLES}")

        bpy.ops.object.select_all(action="DESELECT")
        obj.select_set(True)
        bpy.context.view_layer.objects.active = obj
        model = folder / "model.glb"
        bpy.ops.export_scene.gltf(filepath=str(model), export_format="GLB", use_selection=True,
                                  export_apply=True, export_yup=True, export_animations=False)

        aim(camera, cid, anchor)
        bpy.context.scene.render.filepath = str(folder / "preview.png")
        bpy.ops.render.render(write_still=True)

        metadata = {
            "id": cid, "name": name, "description": description, "author": "AZKERON",
            "version": "1.0.0", "category": "decorative", "slot": SLOTS.get(cid, "head"), "anchor": anchor, "file": "model.glb",
            "sha256": hashlib.sha256(model.read_bytes()).hexdigest(), "triangles": triangles,
            "license": "MIT", "published": PUBLISHED,
        }
        (folder / "cosmetic.json").write_text(
            json.dumps(metadata, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
        print(f"KALDRUN {cid} {triangles} tri {model.stat().st_size} bytes")

    for _, obj in built:
        obj.hide_render = False
    bpy.context.preferences.filepaths.save_version = 0
    bpy.ops.wm.save_as_mainfile(filepath=str(HERE / "cosmetics.blend"), compress=True)


try:
    main()
except Exception:
    import traceback
    traceback.print_exc()
    sys.exit(1)
