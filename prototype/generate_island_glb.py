"""
Zero-dependency glTF 2.0 binary (.glb) generator for Nongyu floating island.
Outputs: app/src/main/assets/island/island.glb
Style: Stylized low-poly Animal Crossing / Petit Planet floating island.
"""
import json
import math
import struct
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT_PATH = ROOT / "app" / "src" / "main" / "assets" / "island" / "island.glb"


class GlbBuilder:
    def __init__(self):
        self.materials = []
        self.mat_map = {}
        self.primitives_by_mat = {}  # mat_idx -> {"pos": [], "norm": [], "idx": []}

    def material(self, name: str, rgba, roughness: float = 0.85, metallic: float = 0.0) -> int:
        if name in self.mat_map:
            return self.mat_map[name]
        idx = len(self.materials)
        self.mat_map[name] = idx
        self.materials.append({
            "name": name,
            "pbrMetallicRoughness": {
                "baseColorFactor": [float(c) for c in rgba],
                "metallicFactor": float(metallic),
                "roughnessFactor": float(roughness),
            },
            "doubleSided": False,
        })
        self.primitives_by_mat[idx] = {"pos": [], "norm": [], "idx": []}
        return idx

    def _bucket(self, mat_idx: int):
        return self.primitives_by_mat[mat_idx]

    def tri(self, mat_idx: int, a, b, c):
        ux, uy, uz = b[0] - a[0], b[1] - a[1], b[2] - a[2]
        vx, vy, vz = c[0] - a[0], c[1] - a[1], c[2] - a[2]
        nx = uy * vz - uz * vy
        ny = uz * vx - ux * vz
        nz = ux * vy - uy * vx
        ln = math.sqrt(nx * nx + ny * ny + nz * nz)
        if ln < 1e-8:
            return
        n = (nx / ln, ny / ln, nz / ln)
        bk = self._bucket(mat_idx)
        base = len(bk["pos"]) // 3
        for p in (a, b, c):
            bk["pos"].extend([float(p[0]), float(p[1]), float(p[2])])
            bk["norm"].extend(n)
        bk["idx"].extend([base, base + 1, base + 2])

    def quad(self, mat_idx: int, a, b, c, d):
        self.tri(mat_idx, a, b, c)
        self.tri(mat_idx, a, c, d)

    def box(self, mat_idx: int, cx, cy, cz, sx, sy, sz, rot_y=0.0):
        hx, hy, hz = sx * 0.5, sy * 0.5, sz * 0.5
        cos_r, sin_r = math.cos(rot_y), math.sin(rot_y)

        def xf(x, y, z):
            rx = x * cos_r + z * sin_r
            rz = -x * sin_r + z * cos_r
            return (cx + rx, cy + y, cz + rz)

        p000 = xf(-hx, -hy, -hz)
        p100 = xf(hx, -hy, -hz)
        p110 = xf(hx, hy, -hz)
        p010 = xf(-hx, hy, -hz)
        p001 = xf(-hx, -hy, hz)
        p101 = xf(hx, -hy, hz)
        p111 = xf(hx, hy, hz)
        p011 = xf(-hx, hy, hz)

        # Outward CCW faces
        self.quad(mat_idx, p001, p101, p111, p011)  # +Z
        self.quad(mat_idx, p100, p000, p010, p110)  # -Z
        self.quad(mat_idx, p101, p100, p110, p111)  # +X
        self.quad(mat_idx, p000, p001, p011, p010)  # -X
        self.quad(mat_idx, p011, p111, p110, p010)  # +Y
        self.quad(mat_idx, p000, p100, p101, p001)  # -Y

    def cyl(self, mat_idx: int, cx, cy, cz, r_top, r_bot, h, segs=12, rot_y=0.0, wobble=0.0):
        hy = h * 0.5
        top_pts = []
        bot_pts = []
        for i in range(segs):
            a = rot_y + (i / segs) * math.tau
            w = 1.0 + wobble * math.sin(i * 2.7 + rot_y)
            top_pts.append((cx + math.cos(a) * r_top * w, cy + hy, cz + math.sin(a) * r_top * w))
            bot_pts.append((cx + math.cos(a) * r_bot * w, cy - hy, cz + math.sin(a) * r_bot * w))
        tc = (cx, cy + hy, cz)
        bc = (cx, cy - hy, cz)
        for i in range(segs):
            j = (i + 1) % segs
            # Sides (outward CCW)
            if r_top > 1e-4 or r_bot > 1e-4:
                self.quad(mat_idx, bot_pts[i], top_pts[i], top_pts[j], bot_pts[j])
            if r_top > 1e-4:
                self.tri(mat_idx, tc, top_pts[j], top_pts[i])
            if r_bot > 1e-4:
                self.tri(mat_idx, bc, bot_pts[i], bot_pts[j])

    def sphere(self, mat_idx: int, cx, cy, cz, rx, ry, rz, rings=7, segs=12):
        grid = []
        for r in range(rings + 1):
            phi = math.pi * r / rings
            sin_p, cos_p = math.sin(phi), math.cos(phi)
            row = []
            for s in range(segs):
                theta = math.tau * s / segs
                row.append((
                    cx + rx * sin_p * math.cos(theta),
                    cy + ry * cos_p,
                    cz + rz * sin_p * math.sin(theta),
                ))
            grid.append(row)
        for r in range(rings):
            for s in range(segs):
                ns = (s + 1) % segs
                a, b, c, d = grid[r][s], grid[r][ns], grid[r + 1][ns], grid[r + 1][s]
                if r > 0:
                    self.tri(mat_idx, a, b, c)
                if r < rings - 1:
                    self.tri(mat_idx, a, c, d)

    def pyramid_roof(self, mat_idx: int, cx, cy, cz, sx, sy, sz, rot_y=0.0):
        hx, hz = sx * 0.5, sz * 0.5
        cos_r, sin_r = math.cos(rot_y), math.sin(rot_y)

        def xf(x, y, z):
            return (cx + x * cos_r + z * sin_r, cy + y, cz - x * sin_r + z * cos_r)

        apex = xf(0, sy, 0)
        p0 = xf(-hx, 0, hz)
        p1 = xf(hx, 0, hz)
        p2 = xf(hx, 0, -hz)
        p3 = xf(-hx, 0, -hz)
        self.tri(mat_idx, p0, p1, apex)
        self.tri(mat_idx, p1, p2, apex)
        self.tri(mat_idx, p2, p3, apex)
        self.tri(mat_idx, p3, p0, apex)
        self.quad(mat_idx, p3, p2, p1, p0)

    def build_glb(self) -> bytes:
        bin_chunks = []
        buffer_views = []
        accessors = []
        primitives = []

        def push_bytes(raw: bytes, target: int) -> int:
            offset = sum(len(c) for c in bin_chunks)
            pad = (4 - (len(raw) % 4)) % 4
            bin_chunks.append(raw + b"\x00" * pad)
            bv_idx = len(buffer_views)
            buffer_views.append({
                "buffer": 0,
                "byteOffset": offset,
                "byteLength": len(raw),
                "target": target,
            })
            return bv_idx

        for mat_idx, bk in self.primitives_by_mat.items():
            if not bk["idx"]:
                continue
            pos = bk["pos"]
            norm = bk["norm"]
            idx = bk["idx"]

            min_p = [min(pos[i::3]) for i in range(3)]
            max_p = [max(pos[i::3]) for i in range(3)]

            pos_bytes = struct.pack(f"<{len(pos)}f", *pos)
            norm_bytes = struct.pack(f"<{len(norm)}f", *norm)
            idx_bytes = struct.pack(f"<{len(idx)}I", *idx)

            bv_pos = push_bytes(pos_bytes, 34962)   # ARRAY_BUFFER
            bv_norm = push_bytes(norm_bytes, 34962)
            bv_idx = push_bytes(idx_bytes, 34963)   # ELEMENT_ARRAY_BUFFER

            acc_pos = len(accessors)
            accessors.append({
                "bufferView": bv_pos,
                "componentType": 5126,  # FLOAT
                "count": len(pos) // 3,
                "type": "VEC3",
                "min": min_p,
                "max": max_p,
            })
            acc_norm = len(accessors)
            accessors.append({
                "bufferView": bv_norm,
                "componentType": 5126,
                "count": len(norm) // 3,
                "type": "VEC3",
            })
            acc_idx = len(accessors)
            accessors.append({
                "bufferView": bv_idx,
                "componentType": 5125,  # UNSIGNED_INT
                "count": len(idx),
                "type": "SCALAR",
            })
            primitives.append({
                "attributes": {"POSITION": acc_pos, "NORMAL": acc_norm},
                "indices": acc_idx,
                "material": mat_idx,
            })

        bin_blob = b"".join(bin_chunks)
        gltf = {
            "asset": {"version": "2.0", "generator": "nongyu-island-builder"},
            "scene": 0,
            "scenes": [{"nodes": [0]}],
            "nodes": [{"name": "NongyuIsland", "mesh": 0}],
            "meshes": [{"name": "IslandMesh", "primitives": primitives}],
            "materials": self.materials,
            "accessors": accessors,
            "bufferViews": buffer_views,
            "buffers": [{"byteLength": len(bin_blob)}],
        }
        json_bytes = json.dumps(gltf, separators=(",", ":")).encode("utf-8")
        json_pad = (4 - (len(json_bytes) % 4)) % 4
        json_bytes += b" " * json_pad

        total_len = 12 + 8 + len(json_bytes) + 8 + len(bin_blob)
        header = struct.pack("<III", 0x46546C67, 2, total_len)
        chunk0 = struct.pack("<II", len(json_bytes), 0x4E4F534A) + json_bytes
        chunk1 = struct.pack("<II", len(bin_blob), 0x004E4942) + bin_blob
        return header + chunk0 + chunk1


def add_pine_tree(b: GlbBuilder, m_trunk, m_leaf, x, y, z, scale=1.0):
    b.cyl(m_trunk, x, y + 0.35 * scale, z, 0.08 * scale, 0.13 * scale, 0.7 * scale, segs=7)
    b.cyl(m_leaf, x, y + 0.85 * scale, z, 0.0, 0.56 * scale, 0.85 * scale, segs=8)
    b.cyl(m_leaf, x, y + 1.32 * scale, z, 0.0, 0.42 * scale, 0.72 * scale, segs=8)


def add_ginkgo_tree(b: GlbBuilder, m_trunk, m_gold, x, y, z, scale=1.0):
    b.cyl(m_trunk, x, y + 0.42 * scale, z, 0.09 * scale, 0.14 * scale, 0.85 * scale, segs=8)
    b.sphere(m_gold, x, y + 1.05 * scale, z, 0.58 * scale, 0.48 * scale, 0.58 * scale, rings=6, segs=10)
    b.sphere(m_gold, x + 0.25 * scale, y + 0.92 * scale, z + 0.18 * scale, 0.35 * scale, 0.30 * scale, 0.35 * scale, rings=5, segs=8)


def build_island() -> bytes:
    b = GlbBuilder()

    # Palette (linear-friendly stylized Animal Crossing tones)
    m_grass = b.material("grass", (0.28, 0.67, 0.38, 1.0), 0.92)
    m_grass_light = b.material("grass_light", (0.39, 0.76, 0.44, 1.0), 0.92)
    m_soil = b.material("soil", (0.52, 0.33, 0.19, 1.0), 0.95)
    m_rock = b.material("rock", (0.38, 0.34, 0.31, 1.0), 0.95)
    m_water = b.material("water", (0.20, 0.66, 0.84, 1.0), 0.18, metallic=0.05)
    m_stone = b.material("stone", (0.83, 0.81, 0.74, 1.0), 0.88)
    m_cream = b.material("cream", (0.98, 0.95, 0.87, 1.0), 0.82)
    m_roof_red = b.material("roof_red", (0.84, 0.36, 0.26, 1.0), 0.78)
    m_roof_green = b.material("roof_green", (0.12, 0.44, 0.30, 1.0), 0.72)
    m_wheat = b.material("wheat", (0.95, 0.78, 0.25, 1.0), 0.90)
    m_wood = b.material("wood", (0.48, 0.28, 0.14, 1.0), 0.92)
    m_pine = b.material("pine", (0.17, 0.50, 0.30, 1.0), 0.90)
    m_ginkgo = b.material("ginkgo", (0.97, 0.74, 0.16, 1.0), 0.82)
    m_cloud = b.material("cloud", (0.98, 0.99, 1.00, 1.0), 0.95)

    # ── 1. Floating kite-silhouette inverted-cone island base (narrower, sharper bottom taper) ──
    b.cyl(m_grass, 0, 0.0, 0, 3.15, 2.95, 0.42, segs=16, wobble=0.04)
    b.cyl(m_grass_light, 0, 0.22, 0, 2.35, 2.55, 0.12, segs=14, wobble=0.04)
    b.cyl(m_soil, 0, -0.95, 0, 2.92, 1.78, 1.55, segs=14, wobble=0.06)
    b.cyl(m_rock, 0, -2.55, 0, 1.76, 0.65, 1.75, segs=12, wobble=0.08)
    b.cyl(m_rock, 0, -3.95, 0, 0.62, 0.02, 1.15, segs=10, wobble=0.06)

    # ── 2. Little pond & central cobblestone plaza ──
    b.cyl(m_water, -0.10, 0.25, 1.55, 0.72, 0.72, 0.05, segs=14, wobble=0.06)
    b.cyl(m_stone, 0.0, 0.26, 0.15, 0.88, 0.90, 0.08, segs=12)

    # ── 3. Wheat field + Windmill (Timetable POI) ──
    for row in range(3):
        for col in range(3):
            wx = -1.78 + col * 0.36
            wz = 0.72 + row * 0.34
            b.box(m_wheat, wx, 0.34, wz, 0.28, 0.22, 0.25, rot_y=0.12)
    # Windmill tower
    b.cyl(m_cream, -1.48, 1.08, 0.18, 0.28, 0.46, 1.65, segs=10)
    b.cyl(m_roof_red, -1.48, 2.08, 0.18, 0.0, 0.38, 0.48, segs=10)
    # Blades
    b.box(m_wood, -1.48, 1.52, 0.58, 0.12, 1.48, 0.05, rot_y=0.0)
    b.box(m_cream, -1.48, 2.02, 0.61, 0.28, 0.48, 0.04, rot_y=0.0)
    b.box(m_cream, -1.48, 1.02, 0.61, 0.28, 0.48, 0.04, rot_y=0.0)
    b.box(m_wood, -1.48, 1.52, 0.60, 1.48, 0.12, 0.05, rot_y=0.0)
    b.box(m_cream, -0.98, 1.52, 0.61, 0.48, 0.28, 0.04, rot_y=0.0)
    b.box(m_cream, -1.98, 1.52, 0.61, 0.48, 0.28, 0.04, rot_y=0.0)

    # ── 4. SICAU Second-Class Hall (East-North) ──
    b.box(m_cream, 1.15, 0.78, -1.05, 1.38, 1.02, 0.98, rot_y=-0.35)
    b.pyramid_roof(m_roof_green, 1.15, 1.29, -1.05, 1.62, 0.68, 1.20, rot_y=-0.35)
    # Entrance columns
    b.cyl(m_stone, 0.80, 0.72, -0.48, 0.07, 0.08, 0.95, segs=8)
    b.cyl(m_stone, 1.26, 0.72, -0.32, 0.07, 0.08, 0.95, segs=8)

    # ── 5. Cozy Cottage (West-North, Profile POI) ──
    b.box(m_cream, -1.15, 0.68, -1.12, 1.02, 0.80, 0.86, rot_y=0.45)
    b.pyramid_roof(m_roof_red, -1.15, 1.08, -1.12, 1.24, 0.58, 1.08, rot_y=0.45)
    b.box(m_wood, -0.96, 0.52, -0.72, 0.24, 0.44, 0.07, rot_y=0.45)

    # ── 6. Trees (Ginkgo grove + Pines) ──
    add_ginkgo_tree(b, m_wood, m_ginkgo, 1.62, 0.22, 0.68, 0.96)
    add_ginkgo_tree(b, m_wood, m_ginkgo, 1.18, 0.22, 1.22, 0.76)
    add_ginkgo_tree(b, m_wood, m_ginkgo, 2.02, 0.22, -0.02, 0.70)
    add_pine_tree(b, m_wood, m_pine, 0.12, 0.22, -1.82, 1.08)
    add_pine_tree(b, m_wood, m_pine, -0.42, 0.22, -2.08, 0.82)
    add_pine_tree(b, m_wood, m_pine, -2.18, 0.22, -0.55, 0.84)
    add_pine_tree(b, m_wood, m_pine, 2.18, 0.22, -0.92, 0.72)

    # ── 7. Floating satellite rocks ──
    b.cyl(m_rock, -3.15, -1.65, 1.25, 0.34, 0.06, 0.58, segs=7)
    b.cyl(m_grass, -3.15, -1.32, 1.25, 0.36, 0.34, 0.12, segs=7)
    b.cyl(m_rock, 3.22, -1.15, -0.72, 0.28, 0.05, 0.46, segs=7)
    b.cyl(m_grass, 3.22, -0.88, -0.72, 0.30, 0.28, 0.10, segs=7)

    # ── 8. Fluffy clouds ──
    def add_cloud(cx, cy, cz, s=1.0):
        b.sphere(m_cloud, cx, cy, cz, 0.62 * s, 0.38 * s, 0.48 * s, rings=6, segs=10)
        b.sphere(m_cloud, cx - 0.46 * s, cy - 0.07 * s, cz, 0.42 * s, 0.28 * s, 0.36 * s, rings=5, segs=8)
        b.sphere(m_cloud, cx + 0.46 * s, cy - 0.07 * s, cz, 0.44 * s, 0.30 * s, 0.38 * s, rings=5, segs=8)

    add_cloud(-2.5, 3.1, -1.6, 0.95)
    add_cloud(2.4, 2.8, 1.4, 0.85)
    add_cloud(0.2, 3.7, -2.6, 0.75)

    return b.build_glb()


def main():
    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    blob = build_island()
    OUT_PATH.write_bytes(blob)
    print(f"Wrote {OUT_PATH} ({len(blob):,} bytes)")


if __name__ == "__main__":
    main()
