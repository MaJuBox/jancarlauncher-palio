#!/usr/bin/env python3
"""Gera os 4 modelos GLB genericos low-poly do Mya Car (frente B, etapa 3).

Um modelo por tipo de carroceria (hatch, sedan, suv, pickup). Cada carro e
montado a partir do PERFIL LATERAL (poligono da silhueta: para-choque,
capo inclinado, para-brisa, teto, traseira) extrudado na largura, mais
cabine de vidro com o mesmo perfil, rodas redondas com aro e raios,
farol/lanterna, grade, para-choques, espelhos, macanetas e friso lateral.
O objetivo e o carro ser reconhecivel a primeira vista, mesmo low-poly —
referencias: Palio vermelho em 3/4 dianteira e Palio prata de lado/traseira.

Coordenadas em metros, origem no centro do carro, chao em y=0.
Comprimento no eixo X (frente em +X), largura em Z.

Materiais (nomes importam para o app; a ordem importa: "body" tem que
continuar sendo o indice 0, que e o fallback da troca de cor):
  body  -> lataria (o app troca a cor deste material)
  glass -> janelas escuras (cabine)
  tire  -> pneus
  trim  -> para-choques, grade, friso, retrovisor (haste), rack
  light -> farois (e placa / detalhe claro)
  tail  -> lanternas traseiras
  rim   -> aros das rodas e emblema da grade (prateado)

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
    ("rim",   [0.82, 0.83, 0.85, 1.0], 0.90, 0.30, None),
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

    def box_rot_z(self, cx, cy, cz, sx, sy, sz, angle_deg):
        """Caixa girada de `angle_deg` no plano XY (para os raios do aro)."""
        a = math.radians(angle_deg)
        ca, sa = math.cos(a), math.sin(a)

        def rot(x, y):
            return (cx + x * ca - y * sa, cy + x * sa + y * ca)

        x0, x1 = -sx / 2, sx / 2
        y0, y1 = -sy / 2, sy / 2
        z0, z1 = cz - sz / 2, cz + sz / 2
        # Cantos (x, y) girados; normais giradas junto.
        p = {}
        for kx, x in (("0", x0), ("1", x1)):
            for ky, y in (("0", y0), ("1", y1)):
                p[kx + ky] = rot(x, y)
        n_px, n_nx = (ca, sa, 0.0), (-ca, -sa, 0.0)
        n_py, n_ny = (-sa, ca, 0.0), (sa, -ca, 0.0)
        self._quad((p["10"][0], p["10"][1], z1), (p["11"][0], p["11"][1], z1),
                   (p["11"][0], p["11"][1], z0), (p["10"][0], p["10"][1], z0), n_px)
        self._quad((p["00"][0], p["00"][1], z0), (p["01"][0], p["01"][1], z0),
                   (p["01"][0], p["01"][1], z1), (p["00"][0], p["00"][1], z1), n_nx)
        self._quad((p["01"][0], p["01"][1], z1), (p["11"][0], p["11"][1], z1),
                   (p["11"][0], p["11"][1], z0), (p["01"][0], p["01"][1], z0), n_py)
        self._quad((p["00"][0], p["00"][1], z0), (p["10"][0], p["10"][1], z0),
                   (p["10"][0], p["10"][1], z1), (p["00"][0], p["00"][1], z1), n_ny)
        self._quad((p["00"][0], p["00"][1], z1), (p["10"][0], p["10"][1], z1),
                   (p["11"][0], p["11"][1], z1), (p["01"][0], p["01"][1], z1), (0, 0, 1))
        self._quad((p["10"][0], p["10"][1], z0), (p["00"][0], p["00"][1], z0),
                   (p["01"][0], p["01"][1], z0), (p["11"][0], p["11"][1], z0), (0, 0, -1))

    def profile_prism(self, points, z0, z1):
        """Prisma do perfil lateral: poligono (x, y) em CCW (visto de +Z),
        extrudado de z0 a z1. Tampas +-Z e laterais com normais para fora.
        E o que da o formato de carro (capo, para-brisa, teto, traseira)."""
        n = len(points)
        for z, nrm, flip in ((z1, (0, 0, 1), False), (z0, (0, 0, -1), True)):
            base = len(self.pos)
            for (x, y) in points:
                self.pos.append((x, y, z))
                self.nor.append(nrm)
            for i in range(1, n - 1):
                if not flip:
                    self.idx += [base, base + i, base + i + 1]
                else:
                    self.idx += [base, base + i + 1, base + i]
        for i in range(n):
            ax, ay = points[i]
            bx, by = points[(i + 1) % n]
            dx, dy = bx - ax, by - ay
            ln = math.hypot(dx, dy)
            if ln == 0:
                continue
            nx, ny = dy / ln, -dx / ln  # para fora (poligono CCW)
            self._quad((ax, ay, z0), (bx, by, z0), (bx, by, z1),
                       (ax, ay, z1), (nx, ny, 0.0))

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

    def cylinder_z(self, cx, cy, cz, r, half_w, segments=16):
        """Cilindro com eixo em Z (roda / aro)."""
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
    """Monta as pecas de um tipo de carroceria. Frente em +X, chao em y=0.

    Partes comuns a todos: carroceria de perfil, cabine de vidro, teto,
    para-choques, grade + emblema, farois, lanternas, espelhos, macanetas,
    friso lateral, placas e rodas com aro + raios.
    """
    parts: list[Part] = []

    def add(name, mat):
        p = Part(name, mat)
        parts.append(p)
        return p

    def wheels(xs, y, zs, r):
        """Rodas redondas (16 lados) com aro prateado, 5 raios e cubo."""
        for i, x in enumerate(xs):
            for j, z in enumerate(zs):
                s = 1 if z > 0 else -1
                side = "r" if s > 0 else "l"
                w = add(f"wheel_{'f' if i else 'r'}{side}", "tire")
                w.cylinder_z(x, y, z, r, 0.11, 16)
                rm = add(f"rim_{'f' if i else 'r'}{side}", "rim")
                rm.cylinder_z(x, y, z + s * 0.105, r * 0.62, 0.025, 16)
                hub = add(f"hub_{'f' if i else 'r'}{side}", "trim")
                hub.cylinder_z(x, y, z + s * 0.13, r * 0.16, 0.02, 8)
                for k in range(5):
                    ang = k * 72 + 18
                    a = math.radians(ang)
                    sp = add(f"spoke_{'f' if i else 'r'}{side}_{k}", "rim")
                    sp.box_rot_z(x + 0.32 * r * math.cos(a),
                                 y + 0.32 * r * math.sin(a),
                                 z + s * 0.135, 0.36 * r, 0.09 * r, 0.03, ang)

    def bumpers(front_x, rear_x, y0, y1, z0, z1):
        """Para-choques na cor da lataria + entrada de ar preta embaixo."""
        bf = add("bumper_f", "body")
        _box(bf, front_x, front_x + 0.12, y0, y1, -z1, z1)
        br = add("bumper_r", "body")
        _box(br, rear_x - 0.12, rear_x, y0, y1, -z1, z1)
        intake_f = add("intake_f", "trim")
        _box(intake_f, front_x - 0.02, front_x + 0.13, y0, y0 + 0.14,
             -0.45, 0.45)
        intake_r = add("intake_r", "trim")
        _box(intake_r, rear_x - 0.13, rear_x + 0.02, y0, y0 + 0.10,
             -0.60, 0.60)

    def front_face(front_x, y0, y1, z0, z1):
        """Grade + emblema + farois + placa na frente."""
        g = add("grille", "trim")
        _box(g, front_x - 0.03, front_x + 0.01, y0 + 0.04, y1, -0.45, 0.45)
        badge = add("badge", "rim")
        _box(badge, front_x - 0.01, front_x + 0.03, (y0 + y1) / 2 - 0.05,
             (y0 + y1) / 2 + 0.05, -0.05, 0.05)
        for s in (-1, 1):
            h = add(f"headlight_{'r' if s > 0 else 'l'}", "light")
            _box(h, front_x - 0.10, front_x + 0.01, y0 + 0.02, y1,
                 s * (z0 - 0.04), s * z1)
        plate = add("plate_f", "rim")
        _box(plate, front_x - 0.01, front_x + 0.03, 0.40, 0.52, -0.17, 0.17)

    def rear_face(rear_x, y0, y1, z0, z1):
        """Lanternas + pisca + placa na traseira."""
        for s in (-1, 1):
            t = add(f"taillight_{'r' if s > 0 else 'l'}", "tail")
            _box(t, rear_x - 0.03, rear_x + 0.01, y0, y1, s * z0, s * z1)
            ind = add(f"indicator_{'r' if s > 0 else 'l'}", "light")
            _box(ind, rear_x - 0.03, rear_x + 0.01, y1 - 0.02, y1 + 0.06,
                 s * (z1 - 0.14), s * z1)
        plate = add("plate_r", "rim")
        _box(plate, rear_x - 0.03, rear_x + 0.01, 0.42, 0.54, -0.17, 0.17)

    def mirrors(x0, x1, y0, y1, z0):
        for s in (-1, 1):
            stalk = add(f"mirror_stalk_{'r' if s > 0 else 'l'}", "trim")
            _box(stalk, x0, x1, y0 + 0.03, y1 - 0.03, s * z0, s * (z0 + 0.05))
            m = add(f"mirror_{'r' if s > 0 else 'l'}", "body")
            _box(m, x0, x1, y0, y1, s * (z0 + 0.04), s * (z0 + 0.12))

    def details(x_handles, y_handle, y_rub, x_rub0, x_rub1, z_side):
        """Macanetas das portas e friso lateral preto."""
        for hx in x_handles:
            for s in (-1, 1):
                h = add(f"handle_{hx}_{'r' if s > 0 else 'l'}", "trim")
                _box(h, hx - 0.07, hx + 0.07, y_handle - 0.025,
                     y_handle + 0.025, s * z_side, s * (z_side + 0.02))
        for s in (-1, 1):
            rub = add(f"rubstrip_{'r' if s > 0 else 'l'}", "trim")
            _box(rub, x_rub0, x_rub1, y_rub - 0.02, y_rub + 0.02,
                 s * z_side, s * (z_side + 0.015))

    if kind == "hatch":
        # Palio: hatch curto, capô curto e inclinado, cabine ereta, traseira
        # quase vertical (hatchback). L=3.90, W=1.78.
        L, W = 3.90, 1.78
        b = add("body", "body")
        b.profile_prism([
            (-1.95, 0.30), (1.88, 0.30), (1.95, 0.42), (1.95, 0.66),
            (0.95, 0.85), (0.90, 0.80), (-1.60, 0.80), (-1.90, 0.76),
            (-1.95, 0.42),
        ], -W / 2, W / 2)
        cab = add("cabin", "glass")
        cab.profile_prism([
            (0.90, 0.82), (0.30, 1.38), (-1.30, 1.38), (-1.72, 0.84),
        ], -0.78, 0.78)
        roof = add("roof", "body")
        _box(roof, -1.32, 0.32, 1.36, 1.42, -0.80, 0.80)
        for s in (-1, 1):
            pil = add(f"bpillar_{'r' if s > 0 else 'l'}", "body")
            _box(pil, -0.38, -0.30, 0.80, 1.38, s * 0.78, s * 0.80)
        bumpers(1.90, -1.90, 0.30, 0.60, 0, 0.90)
        front_face(1.95, 0.58, 0.70, 0.48, 0.88)
        rear_face(-1.95, 0.60, 0.76, 0.50, 0.88)
        mirrors(0.72, 0.92, 1.02, 1.14, 0.89)
        details((0.35, -0.75), 0.95, 0.62, -1.70, 1.70, 0.89)
        exh = add("exhaust", "rim")
        _box(exh, -2.00, -1.92, 0.18, 0.26, 0.42, 0.52)
        wheels((-1.25, 1.25), 0.33, (-0.80, 0.80), 0.33)

    elif kind == "sedan":
        # Sedan: capô e porta-malas longos, cabine mais curta, vidro
        # traseiro inclinado até o porta-malas. L=4.50, W=1.80.
        L, W = 4.50, 1.80
        b = add("body", "body")
        b.profile_prism([
            (-2.25, 0.30), (2.18, 0.30), (2.25, 0.42), (2.25, 0.66),
            (1.05, 0.85), (1.00, 0.80), (-1.05, 0.80), (-2.15, 0.76),
            (-2.25, 0.42),
        ], -W / 2, W / 2)
        trunk = add("trunk", "body")
        trunk.wedge(-2.20, -1.05, 0.58, 0.74, 0.80, -W / 2 + 0.02, W / 2 - 0.02)
        cab = add("cabin", "glass")
        cab.profile_prism([
            (1.00, 0.82), (0.45, 1.36), (-0.95, 1.36), (-1.55, 0.84),
        ], -0.78, 0.78)
        roof = add("roof", "body")
        _box(roof, -0.97, 0.47, 1.34, 1.40, -0.80, 0.80)
        for s in (-1, 1):
            pil = add(f"bpillar_{'r' if s > 0 else 'l'}", "body")
            _box(pil, -0.28, -0.20, 0.80, 1.36, s * 0.78, s * 0.80)
        bumpers(2.20, -2.20, 0.30, 0.60, 0, 0.91)
        front_face(2.25, 0.58, 0.70, 0.48, 0.88)
        rear_face(-2.25, 0.60, 0.76, 0.50, 0.88)
        mirrors(0.82, 1.02, 1.00, 1.12, 0.90)
        details((0.45, -0.65), 0.94, 0.62, -2.00, 2.00, 0.90)
        exh = add("exhaust", "rim")
        _box(exh, -2.30, -2.22, 0.18, 0.26, 0.42, 0.52)
        wheels((-1.45, 1.45), 0.33, (-0.81, 0.81), 0.33)

    elif kind == "suv":
        # SUV: alto, capô alto e reto, cabine ereta e comprida, rack no
        # teto, rodas grandes. L=4.30, W=1.86.
        L, W = 4.30, 1.86
        b = add("body", "body")
        b.profile_prism([
            (-2.15, 0.36), (2.08, 0.36), (2.15, 0.50), (2.15, 0.82),
            (1.05, 0.95), (1.00, 0.92), (-1.80, 0.92), (-2.10, 0.88),
            (-2.15, 0.50),
        ], -W / 2, W / 2)
        cab = add("cabin", "glass")
        cab.profile_prism([
            (1.00, 0.94), (0.55, 1.60), (-1.70, 1.60), (-1.95, 0.94),
        ], -0.80, 0.80)
        roof = add("roof", "body")
        _box(roof, -1.72, 0.57, 1.58, 1.64, -0.82, 0.82)
        for s in (-1, 1):
            rail = add(f"rail_{'r' if s > 0 else 'l'}", "trim")
            _box(rail, -1.60, 0.50, 1.64, 1.68, s * 0.55, s * 0.62)
            pil = add(f"bpillar_{'r' if s > 0 else 'l'}", "body")
            _box(pil, -0.35, -0.27, 0.92, 1.60, s * 0.80, s * 0.82)
        bumpers(2.10, -2.10, 0.38, 0.68, 0, 0.94)
        front_face(2.15, 0.68, 0.80, 0.50, 0.90)
        rear_face(-2.15, 0.68, 0.84, 0.52, 0.90)
        mirrors(0.78, 0.98, 1.18, 1.30, 0.93)
        details((0.40, -0.80), 1.10, 0.72, -1.90, 1.90, 0.93)
        exh = add("exhaust", "rim")
        _box(exh, -2.20, -2.12, 0.24, 0.32, 0.42, 0.52)
        wheels((-1.40, 1.40), 0.38, (-0.84, 0.84), 0.38)

    elif kind == "pickup":
        # Pickup: cabine na frente, caçamba atrás com paredes e tampa,
        # capô longo. L=4.70, W=1.84.
        L, W = 4.70, 1.84
        b = add("body", "body")
        b.profile_prism([
            (-2.35, 0.32), (2.28, 0.32), (2.35, 0.46), (2.35, 0.72),
            (1.30, 0.84), (1.25, 0.80), (0.30, 0.80), (0.28, 0.86),
            (-2.30, 0.86), (-2.35, 0.46),
        ], -W / 2, W / 2)
        cab = add("cabin", "glass")
        cab.profile_prism([
            (1.25, 0.82), (0.90, 1.52), (0.40, 1.52), (0.35, 0.82),
        ], -0.79, 0.79)
        roof = add("roof", "body")
        _box(roof, 0.38, 0.92, 1.50, 1.55, -0.81, 0.81)
        floor = add("bed_floor", "trim")
        _box(floor, -2.35, 0.30, 0.82, 0.86, -0.84, 0.84)
        for s in (-1, 1):
            wall = add(f"bed_wall_{'r' if s > 0 else 'l'}", "body")
            _box(wall, -2.35, 0.30, 0.86, 1.12, s * 0.78, s * 0.84)
            pil = add(f"bpillar_{'r' if s > 0 else 'l'}", "body")
            _box(pil, 0.72, 0.80, 0.82, 1.52, s * 0.79, s * 0.81)
        tailgate = add("tailgate", "body")
        _box(tailgate, -2.35, -2.29, 0.86, 1.12, -0.84, 0.84)
        bumpers(2.30, -2.35, 0.34, 0.62, 0, 0.92)
        front_face(2.35, 0.62, 0.74, 0.50, 0.88)
        rear_face(-2.35, 0.64, 0.80, 0.52, 0.88)
        mirrors(1.72, 1.92, 1.12, 1.24, 0.92)
        details((1.05,), 1.05, 0.66, 0.55, 2.10, 0.92)
        exh = add("exhaust", "rim")
        _box(exh, -2.40, -2.32, 0.20, 0.28, 0.42, 0.52)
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
