"""Verify walkable paths from actual 1.21.1 MCA files, for the default 732916235 site."""
import collections
import functools
import io
from pathlib import Path
import struct
import sys
import zlib


def chunk(root, x, z):
    path = root / "region" / f"r.{x // 32}.{z // 32}.mca"
    with path.open("rb") as f:
        f.seek(4 * (x % 32 + z % 32 * 32))
        sector = int.from_bytes(f.read(3), "big")
        if not sector:
            raise ValueError(f"missing chunk {x} {z}")
        f.seek(4096 * sector)
        length = int.from_bytes(f.read(4), "big")
        assert f.read(1) == b"\x02", "requires standard zlib region storage"
        buf = io.BytesIO(zlib.decompress(f.read(length - 1)))

    def take(fmt):
        return struct.unpack(">" + fmt, buf.read(struct.calcsize(">" + fmt)))[0]

    def string():
        return buf.read(take("H")).decode("utf8", "replace")

    def nbt(tag):
        if tag in range(1, 7):
            return take(" bhiqfd"[tag])
        if tag == 7:
            return buf.read(take("i"))
        if tag == 8:
            return string()
        if tag == 9:
            kind = take("B")
            return [nbt(kind) for _ in range(take("i"))]
        if tag == 10:
            compound = {}
            while kind := take("B"):
                name = string()
                compound[name] = nbt(kind)
            return compound
        if tag in (11, 12):
            n = take("i")
            return struct.unpack(f">{n}{'I' if tag == 11 else 'Q'}", buf.read(n * (4 if tag == 11 else 8)))
        raise ValueError(tag)

    assert take("B") == 10
    string()
    data = nbt(10)
    assert data["Status"].endswith("full"), (x, z, data["Status"])
    return {s["Y"]: s["block_states"] for s in data["sections"] if "block_states" in s}


def verify(root):
    @functools.cache
    def blocks(x, z):
        return chunk(root, x, z)

    def get(x, y, z):
        section = blocks(x // 16, z // 16)[y // 16]
        palette = section["palette"]
        bits = max(4, (len(palette) - 1).bit_length())
        word, slot = divmod(y % 16 * 256 + z % 16 * 16 + x % 16, 64 // bits)
        i = 0 if len(palette) == 1 else (section["data"][word] >> (bits * slot)) & ((1 << bits) - 1)
        return palette[i]["Name"].removeprefix("minecraft:")

    walkable = {"stone_bricks", "stone_brick_stairs", "polished_andesite"}
    def road(x, y, z):
        return get(x, y, z) in walkable and all(get(x, y + n, z) in {"air", "cave_air", "short_grass", "snow"} for n in (1, 2))

    start = (3456, 148, -1884)
    assert road(*start), [get(start[0], start[1] + i, start[2]) for i in range(3)]
    queue = collections.deque([start])
    seen = {start}
    while queue:
        x, y, z = queue.popleft()
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, nz = x + dx, z + dz
            if not (-1884 <= nz <= -1770 and (abs(nx - 3456) <= 7 or any(
                    abs(nz - row) <= 1 and abs(nx - 3456) <= span
                    for row, span in ((-1856, 46), (-1820, 24), (-1798, 17))))):
                continue
            for h in (y - 1, y, y + 1):
                p = (nx, h, nz)
                if p not in seen and road(*p):
                    seen.add(p)
                    queue.append(p)
    goals = [(3456, 109, -1770)]
    for y, z, xs in [(142, -1856, [-46, -18, 18, 46]), (131, -1820, [-24, 22]), (119, -1798, [-17, 17])]:
        goals.extend((3456 + dx, y, z) for dx in xs)
    print(f"Visited {len(seen)} road blocks. Furthest Z {max(p[2] for p in seen)}. Reached {sum(p in seen for p in goals)} / 9 endpoints.")
    for p in goals:
        if p not in seen:
            print("unreachable", p, get(*p))
    assert set(goals).issubset(seen)

    walkable.update(['mossy_stone_bricks','stone_brick_slab'])
    # The last eleven blocks of the approach from the gate were checked above.
    queue = collections.deque([(3456, 109, -1770)])
    distance = {queue[0]: 11}
    seen = set(queue)
    while queue:
        x,y,z=queue.popleft()
        for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
            nx,nz=x+dx,z+dz
            if not (-1770<=nz<=-656 and 3346<=nx<=3626): continue
            for h in (y,y+1,y-1):
                v=(nx,h,nz)
                deck = (nx > 3502 and abs(nz + 736) <= 2 and get(*v) == "spruce_planks"
                        and all(get(nx, h + i, nz) == "air" for i in (1, 2)))
                if v not in seen and (road(*v) or deck):
                    distance[v] = distance[x, y, z] + 1
                    queue.append(v)
                    seen.add(v)
                    break
    print(f"City route: {len(seen)} walkable blocks, last Z={max(q[2] for q in seen)}")
    city_goals=[(3424,73,z) for z in (-814,-808,-800,-736,-664)]
    city_goals.extend([(3352,73,-736),(3496,73,-736)])
    print("City checkpoints",[(v,v in seen) for v in city_goals])
    assert set(city_goals) <= seen
    print("Gate to market by four-way road steps", distance[3424, 73, -736])
    pier = max(v for v in seen if v[2] == -736)
    assert pier[0] > 3503 and get(*pier) == "spruce_planks", pier
    assert get(pier[0], 62, pier[2]) == "water", pier
    print("Walkable pier reaches river at", pier)
    for x,z in ((3456,-1920),(3456,-1781)):
        dist=((x-3424)**2+(z+736)**2)**.5
        assert 800<=dist<=1200
        print(f"City distance from {x},{z} = {dist:.1f}")
    for z in range(-759,-726):
        assert road(3424,73,z), ("blocked main street",3424,z)
    for x,z,b in [(3410,-1866,'xianmen_workshop:alchemy_core'),(3502,-1866,'xianmen_workshop:smith_core')]:
        assert get(x,143,z)==b
    assert get(3424-43,73,-746)=="spruce_planks"
    assert get(3424+43,73,-746)=="spruce_planks"
    assert get(3424,74,-736)=="air"
    print("Main street clear. Workshop cores and town floors verified.")


if __name__ == "__main__":
    world = Path(sys.argv[1])
    verify(world)
    if "--preload" in sys.argv:
        cx, cz = 3456 // 16, -1772 // 16
        for x in range(cx - 25, cx + 26):
            for z in range(cz - 25, cz + 26):
                chunk(world, x, z)
        print("All 2601 initial chunks decoded at full status.")
