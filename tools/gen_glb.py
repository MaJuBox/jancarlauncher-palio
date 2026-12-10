#!/usr/bin/env python3
"""Gera os 4 modelos GLB genericos low-poly do Mya Car (frente B, etapa 3).

Um modelo por tipo de carroceria (hatch, sedan, suv, pickup), feito so de
caixas/prismas/cilindros de 8 lados, em metros, com a origem no centro do
carro e o chao em y=0. Comprimento no eixo X (frente em +X), largura em Z.

Materiais (nomes importam para o app):
  body  -> lataria (o app troca a cor deste material)
  glass -> janelas escuras (cabine)
  tire  -> pneus
  trim  -> para-choques, grade, rack, assoalho da cacamba
  light -> farois ; tail -> lanternas traseiras

GLB valido (glTF 2.0 binario): header 'glTF', chunk JSON + chunk BIN,
meshes com POSITION e NORMAL, indices UNSIGNED_SHORT.
Sem dependencias externas: so a biblioteca padrao do Python 3.

Uso:  python3 tools/gen_glb.py [--out app/src/main/assets/models]
Saida: hatch.glb, sedan.glb, suv.glb, pickup.glb
"""

import argparse
import json
import math
import struct
from pathlib import Path

MATERIALS = [
    ("body",  [0.77, 0.78, 0.80, 1.0], 0.55, 0.35, None),
    ("glass", [0.07, 0.08, 0.10, 1.0], 0.85, 0.12, None),
    ("tire",  [0.04, 0.04, 0.04, 1.0], 0.00, 0.95, None),
    ("trim",  [0.13, 0.13, 0.14, 1.0], 0.25, 0.55, None),
    ("light", [0.96, 0.96, 0.88, 1.0], 0.10, 0.25, [0.35, 0.35, 0.28]),
    ("tail",  [0.55, 0.04, 0.04, 1.0], 0.10, 0.30, [0.25, 0.02, 0.02]),
]
MAT_INDEX = {name: i for i, (name, *_rest) in enumerate(MATERIALS)}


class Part:
    """Uma peca: lista de vertices (pos, normal) e indices locais."""

    def __init__(self, name: str, material: str):
        self.name = name
        self.material = material
        self.pos: list[tuple[float, float, float]] = []
        self.nor: list[tuple[float, float, float]] = []
        self.idx: list[int] = []

    def _quad(self, a, b, c, d, n):
        """Duas faces triangulares (a,b,c) e (a,c,d), com normal plana n."""
        base = len(self.pos)
        for v in (a, b, c, d):
            self.pos.append(v)
            self.nor.append(n)
        self.idx += [base, base + 1, base + 2, base, base + 2, base + 3]

    def box(self, cx, cy, cz, sx, sy, sz):
        """Caixa centrada em (cx,cy,cz) com tamanhos (sx,sy,sz). 12 triangulos."""
        x0, x1 = cx - sx / 2, cx + sx / 2
        y0, y1 = cy - sy / 2, cy + sy / 2
        z0, z1 = cz - sz / 2, cz + sz / 2
        # +X, -X, +Y, -Y, +Z, -Z (ordem CCW vista de fora)
        self._quad((x1, y0, z1), (x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (1, 0, 0))
        self._quad((x0, y0, z0), (x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (-1, 0, 0))
        self._quad((x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0), (0, 1, 0))
        self._quad((x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1), (0, -1, 0))
        self._quad((x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1), (0, 0, 1))
        self._quad((x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0), (0, 0, -1))

    def wedge(self, x0, x1, y_bottom, y_top_front, y_top_rear, z0, z1):
        """Prisma do capo: comprimento em X, topo inclinado (mais baixo na
        frente, x1; mais alto atras, x0). 12 triangulos."""
        dy = y_top_rear - y_top_front
        dx = x1 - x0
        inv = 1.0 / math.hypot(dy, dx)
        n_top = (-dy * inv, dx * inv, 0.0)  # perpendicular a rampa, para cima
        # topo (rampa)
        self._quad((x1, y_top_front, z1), (x0, y_top_rear, z1),
                   (x0, y_top_rear, z0), (x1, y_top_front, z0), n_top)
        # base
        self._quad((x0, y_bottom, z0), (x1, y_bottom, z0),
                   (x1, y_bottom, z1), (x0, y_bottom, z1), (0, -1, 0))
        # frente (+X, baixa) e tras (-X, alta)
        self._quad((x1, y_bottom, z0), (x1, y_top_front, z0),
                   (x1, y_top_front, z1), (x1, y_bottom, z1), (1, 0, 0))
        self._quad((x0, y_bottom, z1), (x0, y_top_rear, z1),
                   (x0, y_top_rear, z0), (x0, y_bottom, z0), (-1, 0, 0))
        # lados (+Z / -Z): quadrilateros com topo inclinado
        self._quad((x0, y_bottom, z1), (x1, y_bottom, z1),
                   (x1, y_top_front, z1), (x0, y_top_rear, z1), (0, 0, 1))
        self._quad((x1, y_bottom, z0), (x0, y_bottom, z0),
                   (x0, y_top_rear, z0), (x1, y_top_front, z0), (0, 0, -1))

    def cylinder_z(self, cx, cy, cz, r, half_w, segments=8):
        """Cilindro com eixo em Z (roda). 8 lados -> 32 triangulos."""
        for i in range(segments):
            a0 = 2 * math.pi * i / segments
            a1 = 2 * math.pi * (i + 1) / segments
            p0 = (cx + r * math.cos(a0), cy + r * math.sin(a0))
            p1 = (cx + r * math.cos(a1), cy + r * math.sin(a1))
            n0 = (math.cos(a0), math.sin(a0), 0.0)
            n1 = (math.cos(a1), math.sin(a1), 0.0)
            n_avg = ((n0[0] + n1[0]) / 2, (n0[1] + n1[1]) / 2, 0.0)
            n_len = math.sqrt(n_avg[0] ** 2 + n_avg[1] ** 2)
            n_side = (n_avg[0] / n_len, n_avg[1] / n_len, 0.0)
            self._quad((p0[0], p0[1], cz - half_w), (p1[0], p1[1], cz - half_w),
                       (p1[0], p1[1], cz + half_w), (p0[0], p0[1], cz + half_w),
                       n_side)
            # tampas: leque de triangulos (normal +-Z)
            for z, n in ((cz + half_w, (0, 0, 1)), (cz - half_w, (0, 0, -1))):
                base = len(self.pos)
                c = (cx, cy, z)
                self.pos.append(c)
                self.nor.append(n)
                self.pos.append((p0[0], p0[1], z))
                self.nor.append(n)
                self.pos.append((p1[0], p1[1], z))
                self.nor.append(n)
                if n[2] > 0:
                    self.idx += [base, base + 1, base + 2]
                else:
                    self.idx += [base, base + 2, base + 1]

    @property
    def triangles(self):
        return len(self.idx) // 3


def _box(part, x0, x1, y0, y1, z0, z1):
    part.box((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2,
             x1 - x0, y1 - y0, z1 - z0)


def build_car(kind: str) -> list[Part]:
    """Monta as pecas de um tipo de carroceria. Frente em +X, chao em y=0."""
    parts: list[Part] = []

    def add(name, mat):
        p = Part(name, mat)
        parts.append(p)
        return p

    def wheels(xs, y, zs, r, half_w=0.11):
        for i, x in enumerate(xs):
            for j, z in enumerate(zs):
                w = add(f"wheel_{'f' if i else 'r'}{'r' if j else 'l'}", "tire")
                w.cylinder_z(x, y, z, r, half_w)

    def lights(front_x, rear_x, y0, y1, z0, z1):
        for s in (-1, 1):
            h = add(f"headlight_{'r' if s > 0 else 'l'}", "light")
            _box(h, front_x - 0.04, front_x, y0, y1, s * z0, s * z1)
            t = add(f"taillight_{'r' if s > 0 else 'l'}", "tail")
            _box(t, rear_x, rear_x + 0.04, y0, y1, s * z0, s * z1)

    if kind == "hatch":
        L, W = 3.90, 1.78
        b = add("body", "body")
        _box(b, -L / 2, L / 2, 0.30, 0.78, -W / 2, W / 2)
        hood = add("hood", "body")
        hood.wedge(1.00, L / 2, 0.55, 0.70, 0.78, -W / 2 + 0.02, W / 2 - 0.02)
        cab = add("cabin", "glass")
        _box(cab, -1.70, 0.95, 0.76, 1.40, -0.80, 0.80)
        roof = add("roof", "body")
        _box(roof, -1.65, 0.90, 1.38, 1.45, -0.78, 0.78)
        for s in (-1, 1):
            m = add(f"mirror_{'r' if s > 0 else 'l'}", "body")
            _box(m, 0.75, 0.95, 1.05, 1.15, s * 0.80, s * 0.92)
        for x0, x1 in ((1.90, 2.02), (-2.02, -1.90)):
            bp = add("bumper_f" if x0 > 0 else "bumper_r", "trim")
            _box(bp, x0, x1, 0.32, 0.58, -0.90, 0.90)
        g = add("grille", "trim")
        _box(g, 1.95, 1.99, 0.58, 0.70, -0.45, 0.45)
        lights(1.99, -1.99, 0.62, 0.72, 0.55, 0.85)
        wheels((-1.25, 1.25), 0.33, (-0.80, 0.80), 0.33)

    elif kind == "sedan":
        L, W = 4.50, 1.80
        b = add("body", "body")
        _box(b, -L / 2, L / 2, 0.30, 0.78, -W / 2, W / 2)
        hood = add("hood", "body")
        hood.wedge(1.10, L / 2, 0.55, 0.70, 0.78, -W / 2 + 0.02, W / 2 - 0.02)
        trunk = add("trunk", "body")
        _box(trunk, -L / 2, -1.15, 0.58, 0.74, -W / 2 + 0.02, W / 2 - 0.02)
        cab = add("cabin", "glass")
        _box(cab, -1.15, 1.05, 0.76, 1.38, -0.80, 0.80)
        roof = add("roof", "body")
        _box(roof, -1.10, 1.00, 1.36, 1.41, -0.78, 0.78)
        for s in (-1, 1):
            m = add(f"mirror_{'r' if s > 0 else 'l'}", "body")
            _box(m, 0.85, 1.05, 1.03, 1.13, s * 0.80, s * 0.92)
        for x0, x1 in ((2.20, 2.32), (-2.32, -2.20)):
            bp = add("bumper_f" if x0 > 0 else "bumper_r", "trim")
            _box(bp, x0, x1, 0.32, 0.58, -0.91, 0.91)
        g = add("grille", "trim")
        _box(g, 2.25, 2.29, 0.58, 0.70, -0.45, 0.45)
        lights(2.29, -2.29, 0.62, 0.72, 0.55, 0.85)
        wheels((-1.45, 1.45), 0.33, (-0.81, 0.81), 0.33)

    elif kind == "suv":
        L, W = 4.30, 1.86
        b = add("body", "body")
        _box(b, -L / 2, L / 2, 0.38, 0.95, -W / 2, W / 2)
        hood = add("hood", "body")
        hood.wedge(1.05, L / 2, 0.62, 0.86, 0.95, -W / 2 + 0.02, W / 2 - 0.02)
        cab = add("cabin", "glass")
        _box(cab, -1.85, 1.00, 0.93, 1.60, -0.82, 0.82)
        roof = add("roof", "body")
        _box(roof, -1.80, 0.95, 1.58, 1.64, -0.80, 0.80)
        for s in (-1, 1):
            rail = add(f"rail_{'r' if s > 0 else 'l'}", "trim")
            _box(rail, -1.70, 0.85, 1.64, 1.68, s * 0.55, s * 0.62)
            m = add(f"mirror_{'r' if s > 0 else 'l'}", "body")
            _box(m, 0.80, 1.00, 1.20, 1.32, s * 0.82, s * 0.94)
        for x0, x1 in ((2.10, 2.22), (-2.22, -2.10)):
            bp = add("bumper_f" if x0 > 0 else "bumper_r", "trim")
            _box(bp, x0, x1, 0.40, 0.66, -0.94, 0.94)
        g = add("grille", "trim")
        _box(g, 2.15, 2.19, 0.68, 0.80, -0.48, 0.48)
        lights(2.19, -2.19, 0.68, 0.80, 0.58, 0.88)
        wheels((-1.40, 1.40), 0.38, (-0.84, 0.84), 0.38)

    elif kind == "pickup":
        L, W = 4.70, 1.84
        b = add("body", "body")
        _box(b, -L / 2, L / 2, 0.32, 0.84, -W / 2, W / 2)
        hood = add("hood", "body")
        hood.wedge(1.30, L / 2, 0.58, 0.74, 0.84, -W / 2 + 0.02, W / 2 - 0.02)
        cab = add("cabin", "glass")
        _box(cab, 0.35, 1.95, 0.82, 1.52, -0.81, 0.81)
        roof = add("roof", "body")
        _box(roof, 0.40, 1.90, 1.50, 1.55, -0.79, 0.79)
        floor = add("bed_floor", "trim")
        _box(floor, -L / 2, 0.30, 0.82, 0.86, -0.84, 0.84)
        for s in (-1, 1):
            wall = add(f"bed_wall_{'r' if s > 0 else 'l'}", "body")
            _box(wall, -L / 2, 0.30, 0.86, 1.12, s * 0.78, s * 0.84)
            m = add(f"mirror_{'r' if s > 0 else 'l'}", "body")
            _box(m, 1.75, 1.95, 1.15, 1.27, s * 0.81, s * 0.93)
        tailgate = add("tailgate", "body")
        _box(tailgate, -L / 2, -2.29, 0.86, 1.12, -0.84, 0.84)
        bedfront = add("bed_front", "body")
        _box(bedfront, 0.24, 0.30, 0.86, 1.12, -0.84, 0.84)
        for x0, x1 in ((2.30, 2.42), (-2.41, -2.35)):
            bp = add("bumper_f" if x0 > 0 else "bumper_r", "trim")
            _box(bp, x0, x1, 0.34, 0.60, -0.92, 0.92)
        g = add("grille", "trim")
        _box(g, 2.35, 2.39, 0.62, 0.74, -0.46, 0.46)
        lights(2.39, -2.39, 0.64, 0.74, 0.56, 0.86)
        wheels((-1.50, 1.50), 0.36, (-0.83, 0.83), 0.36)

    else:
        raise ValueError(f"tipo desconhecido: {kind}")

    return parts


def write_glb(parts: list[Part], path: Path) -> dict:
    """Empacota as pecas num GLB (glTF 2.0). Retorna estatisticas."""
    bin_data = bytearray()
    buffer_views = []
    accessors = []
    meshes = []

    def align4():
        while len(bin_data) % 4:
            bin_data.append(0)

    def add_buffer_view(data: bytes) -> int:
        align4()
        offset = len(bin_data)
        bin_data.extend(data)
        buffer_views.append({"buffer": 0, "byteOffset": offset,
                             "byteLength": len(data)})
        return len(buffer_views) - 1

    for part in parts:
        pos = b"".join(struct.pack("<3f", *v) for v in part.pos)
        nor = b"".join(struct.pack("<3f", *v) for v in part.nor)
        idx = b"".join(struct.pack("<H", i) for i in part.idx)
        pos_bv = add_buffer_view(pos)
        nor_bv = add_buffer_view(nor)
        idx_bv = add_buffer_view(idx)
        mins = [min(v[i] for v in part.pos) for i in range(3)]
        maxs = [max(v[i] for v in part.pos) for i in range(3)]
        pos_acc = len(accessors)
        accessors.append({"bufferView": pos_bv, "componentType": 5126,
                          "count": len(part.pos), "type": "VEC3",
                          "min": mins, "max": maxs})
        nor_acc = len(accessors)
        accessors.append({"bufferView": nor_bv, "componentType": 5126,
                          "count": len(part.nor), "type": "VEC3"})
        idx_acc = len(accessors)
        accessors.append({"bufferView": idx_bv, "componentType": 5123,
                          "count": len(part.idx), "type": "SCALAR"})
        meshes.append({
            "name": part.name,
            "primitives": [{
                "attributes": {"POSITION": pos_acc, "NORMAL": nor_acc},
                "indices": idx_acc,
                "material": MAT_INDEX[part.material],
            }],
        })

    nodes = [{"name": p.name, "mesh": i} for i, p in enumerate(parts)]
    nodes.append({"name": "root", "children": list(range(len(parts)))})
    materials = []
    for name, color, metallic, roughness, emissive in MATERIALS:
        mat = {"name": name, "pbrMetallicRoughness": {
            "baseColorFactor": color,
            "metallicFactor": metallic,
            "roughnessFactor": roughness,
        }}
        if emissive is not None:
            mat["emissiveFactor"] = emissive
        materials.append(mat)

    gltf = {
        "asset": {"version": "2.0",
                  "generator": "tools/gen_glb.py (Mya Car, frente B)"},
        "scene": 0,
        "scenes": [{"nodes": [len(nodes) - 1]}],
        "nodes": nodes,
        "meshes": meshes,
        "materials": materials,
        "accessors": accessors,
        "bufferViews": buffer_views,
        "buffers": [{"byteLength": len(bin_data)}],
    }
    json_bytes = json.dumps(gltf, separators=(",", ":")).encode("utf-8")
    json_bytes += b" " * (-len(json_bytes) % 4)
    align4()
    total = 12 + 8 + len(json_bytes) + 8 + len(bin_data)
    header = struct.pack("<III", 0x46546C67, 2, total)
    chunk_json = struct.pack("<II", len(json_bytes), 0x4E4F534A) + json_bytes
    chunk_bin = struct.pack("<II", len(bin_data), 0x004E4942) + bytes(bin_data)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(header + chunk_json + chunk_bin)
    return {
        "file": path.name,
        "bytes": total,
        "triangles": sum(p.triangles for p in parts),
        "parts": len(parts),
        "vertices": sum(len(p.pos) for p in parts),
    }


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default="app/src/main/assets/models")
    args = ap.parse_args()
    out = Path(args.out)
    for kind in ("hatch", "sedan", "suv", "pickup"):
        stats = write_glb(build_car(kind), out / f"{kind}.glb")
        print(f"{kind}.glb: {stats['triangles']} triangulos, "
              f"{stats['parts']} pecas, {stats['vertices']} vertices, "
              f"{stats['bytes']} bytes")


if __name__ == "__main__":
    main()
