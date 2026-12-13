"""Marks a test world's level.dat as last saved by another game version.

Opening an older world in a snapshot, pre-release or release candidate shows vanilla's "back up this world?" prompt,
which waits for a click that a test on the invisible desktop never gives (the game then idles before the world loads).
Run this on a copy of the world, never on a real one.

usage: worldversion.py <level.dat> <version-name> <world-version>
       (the world version is "world_version" in the client jar's version.json; a snapshot flag is set when the name
       has a "-", as in 26.4.1-rc-1)
"""
import gzip, struct, sys
path, name, dv = sys.argv[1], sys.argv[2], int(sys.argv[3])
b = gzip.open(path).read(); p = 0
def rd(n):
    global p; v = b[p:p+n]; p += n; return v
def rstr(): return rd(struct.unpack('>H', rd(2))[0]).decode('utf-8')
def payload(t):
    if t == 1: return struct.unpack('>b', rd(1))[0]
    if t == 2: return struct.unpack('>h', rd(2))[0]
    if t == 3: return struct.unpack('>i', rd(4))[0]
    if t == 4: return struct.unpack('>q', rd(8))[0]
    if t == 5: return struct.unpack('>f', rd(4))[0]
    if t == 6: return struct.unpack('>d', rd(8))[0]
    if t == 7: n = struct.unpack('>i', rd(4))[0]; return rd(n)
    if t == 8: return rstr()
    if t == 9:
        et = rd(1)[0]; n = struct.unpack('>i', rd(4))[0]; return (et, [payload(et) for _ in range(n)])
    if t == 10:
        out = []
        while True:
            ct = rd(1)[0]
            if ct == 0: return out
            out.append([ct, rstr(), payload(ct)])
    if t == 11: n = struct.unpack('>i', rd(4))[0]; return list(struct.unpack('>%di' % n, rd(4*n)))
    if t == 12: n = struct.unpack('>i', rd(4))[0]; return list(struct.unpack('>%dq' % n, rd(8*n)))
    raise ValueError(t)
def wstr(s): e = s.encode('utf-8'); return struct.pack('>H', len(e)) + e
def wpay(t, v):
    if t == 1: return struct.pack('>b', v)
    if t == 2: return struct.pack('>h', v)
    if t == 3: return struct.pack('>i', v)
    if t == 4: return struct.pack('>q', v)
    if t == 5: return struct.pack('>f', v)
    if t == 6: return struct.pack('>d', v)
    if t == 7: return struct.pack('>i', len(v)) + v
    if t == 8: return wstr(v)
    if t == 9: et, items = v; return bytes([et]) + struct.pack('>i', len(items)) + b''.join(wpay(et, i) for i in items)
    if t == 10: return b''.join(bytes([ct]) + wstr(n) + wpay(ct, x) for ct, n, x in v) + b'\0'
    if t == 11: return struct.pack('>i', len(v)) + struct.pack('>%di' % len(v), *v)
    if t == 12: return struct.pack('>i', len(v)) + struct.pack('>%dq' % len(v), *v)
rt = rd(1)[0]; rn = rstr(); root = payload(rt)
get = lambda c, k: next(e for e in c if e[1] == k)
data = get(root, 'Data')[2]
get(data, 'DataVersion')[2] = dv
ver = get(data, 'Version')[2]
print('was', [(e[1], e[2]) for e in ver])
get(ver, 'Id')[2] = dv; get(ver, 'Name')[2] = name; get(ver, 'Snapshot')[2] = 1 if '-' in name else 0
gzip.open(path, 'wb').write(bytes([rt]) + wstr(rn) + wpay(rt, root))
print('now', [(e[1], e[2]) for e in ver])
