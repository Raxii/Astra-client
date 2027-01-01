"""Motivo gráfico de la pantalla de inicio: planeta facetado con anillo, fondo transparente.

Uso:  blender --background --factory-startup --python branding/render_planet.py
"""
import math
from pathlib import Path

import bpy
from mathutils import Vector

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "kaldrun-launcher/src/main/resources/kaldrun/launcher/ui/planet.png"


def linear(text):
    def channel(c):
        c /= 255
        return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4
    return tuple(channel(int(text[i:i + 2], 16)) for i in (0, 2, 4)) + (1,)


def material(name, color, roughness):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    shader = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    shader.inputs["Base Color"].default_value = linear(color)
    shader.inputs["Roughness"].default_value = roughness
    return mat


bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=3, radius=1)
bpy.context.object.data.materials.append(material("planeta", "7665D8", 0.55))

tilt = (math.radians(-68 + 90), math.radians(-20), 0)
for inner, outer, color in ((1.38, 1.74, "C9CCDC"), (1.80, 1.86, "7665D8")):
    vertices, faces, n = [], [], 96
    for i in range(n):
        a = math.tau * i / n
        for r, z in ((inner, -.012), (outer, -.012), (outer, .012), (inner, .012)):
            vertices.append((r * math.cos(a), r * math.sin(a), z))
    for i in range(n):
        j = (i + 1) % n
        faces += [(4 * i + k, 4 * j + k, 4 * j + (k + 1) % 4, 4 * i + (k + 1) % 4) for k in range(4)]
    mesh = bpy.data.meshes.new("anillo")
    mesh.from_pydata(vertices, [], faces)
    mesh.materials.append(material("anillo" + color, color, 0.5))
    ring = bpy.data.objects.new("anillo", mesh)
    ring.rotation_euler = tilt
    scene.collection.objects.link(ring)

for at, energy, size, color in (((-3, -4, 4), 420, 2, "FFFFFF"), ((4, -3, -2), 90, 4, "B9C4FF"), ((2, 4, 2), 160, 3, "D8CCFF")):
    light = bpy.data.objects.new("luz", bpy.data.lights.new("luz", "AREA"))
    light.data.energy, light.data.size, light.data.color = energy, size, linear(color)[:3]
    light.location = at
    light.rotation_euler = (-Vector(at)).to_track_quat("-Z", "Y").to_euler()
    scene.collection.objects.link(light)
world = bpy.data.worlds.new("ambiente")
world.use_nodes = True
next(n for n in world.node_tree.nodes if n.type == "BACKGROUND").inputs["Color"].default_value = linear("6E7190")
scene.world = world

camera = bpy.data.objects.new("camara", bpy.data.cameras.new("camara"))
camera.data.type, camera.data.ortho_scale = "ORTHO", 3.9
camera.location = (0, -6, 0)
camera.rotation_euler = (math.radians(90), 0, 0)
scene.collection.objects.link(camera)
scene.camera = camera
scene.render.engine = "BLENDER_EEVEE"
scene.render.film_transparent = True
scene.render.resolution_x = scene.render.resolution_y = 1000
scene.render.image_settings.file_format = "PNG"
scene.render.image_settings.color_mode = "RGBA"
scene.view_settings.view_transform = "Standard"
scene.render.filepath = str(OUT)
bpy.ops.render.render(write_still=True)
