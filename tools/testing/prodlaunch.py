"""Minimal Minecraft launcher for production tests: resolves a version (with inheritsFrom), downloads what is missing
(copying from the CurseForge install when it has the file), and writes the launch command for a game directory.

usage: prodlaunch.py <root> <version-id> <game-dir> <java> <out-cmd-file> [extra jvm args...] [-- extra game args...]
"""
import concurrent.futures, hashlib, json, os, shutil, sys, urllib.request

CF = os.path.expanduser('~/curseforge/minecraft/Install')
MANIFEST = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'


def fetch(url, dest, sha1=None):
    if os.path.exists(dest) and (sha1 is None or sha1_of(dest) == sha1):
        return
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    tmp = dest + '.part'
    with urllib.request.urlopen(url, timeout=120) as r, open(tmp, 'wb') as f:
        shutil.copyfileobj(r, f)
    os.replace(tmp, dest)


def sha1_of(path):
    h = hashlib.sha1()
    with open(path, 'rb') as f:
        for chunk in iter(lambda: f.read(1 << 20), b''):
            h.update(chunk)
    return h.hexdigest()


def copy_or_fetch(rel, root, url, sha1=None):
    dest = os.path.join(root, rel)
    if os.path.exists(dest):
        return dest
    local = os.path.join(CF, rel)
    if os.path.exists(local) and (sha1 is None or sha1_of(local) == sha1):
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        shutil.copy2(local, dest)
    else:
        fetch(url, dest, sha1)
    return dest


def vanilla_json(root, vid):
    path = os.path.join(root, 'versions', vid, vid + '.json')
    if not os.path.exists(path):
        with urllib.request.urlopen(MANIFEST) as r:
            entry = next(v for v in json.load(r)['versions'] if v['id'] == vid)
        fetch(entry['url'], path)
    return path


def load(root, vid):
    path = os.path.join(root, 'versions', vid, vid + '.json')
    if not os.path.exists(path):
        path = vanilla_json(root, vid)
    with open(path) as f:
        data = json.load(f)
    parent = data.get('inheritsFrom')
    if not parent:
        return data
    base = load(root, parent)
    merged = dict(base)
    for k, v in data.items():
        if k == 'libraries':
            merged['libraries'] = v + base.get('libraries', [])
        elif k == 'arguments':
            merged['arguments'] = {t: base.get('arguments', {}).get(t, []) + v.get(t, []) for t in ('game', 'jvm')}
        elif k != 'inheritsFrom':
            merged[k] = v
    merged['jar'] = data.get('jar') or base.get('jar') or parent
    return merged


def allowed(rules):
    if not rules:
        return True
    ok = False
    for rule in rules:
        os_rule = rule.get('os', {})
        if rule.get('features'):
            matches = False
        else:
            matches = (os_rule.get('name') in (None, 'windows')) and (os_rule.get('arch') in (None, 'x86_64', 'x64'))
        if matches:
            ok = rule['action'] == 'allow'
    return ok


def maven_path(name):
    parts = name.split(':')
    group, art, ver = parts[0], parts[1], parts[2]
    ext = 'jar'
    if '@' in ver:
        ver, ext = ver.split('@')
    classifier = parts[3] if len(parts) > 3 else None
    if classifier and '@' in classifier:
        classifier, ext = classifier.split('@')
    file = f'{art}-{ver}' + (f'-{classifier}' if classifier else '') + '.' + ext
    return '/'.join(group.split('.') + [art, ver, file])


def libraries(root, data):
    paths, seen = [], set()
    for lib in data['libraries']:
        if not allowed(lib.get('rules')):
            continue
        key = ':'.join(lib['name'].split(':')[:2] + lib['name'].split(':')[3:4])
        if key in seen:  # child versions list their copy first; keep it
            continue
        seen.add(key)
        art = lib.get('downloads', {}).get('artifact')
        if art:
            rel = art.get('path') or maven_path(lib['name'])
            url, sha1 = art.get('url'), art.get('sha1')
        else:
            rel = maven_path(lib['name'])
            url = lib.get('url', 'https://libraries.minecraft.net/').rstrip('/') + '/' + rel
            sha1 = lib.get('sha1')
        rel = 'libraries/' + rel
        if url:
            copy_or_fetch(rel, root, url, sha1)
        elif not os.path.exists(os.path.join(root, rel)):
            raise SystemExit(f'missing library with no URL: {rel}')
        paths.append(os.path.join(root, rel))
    return paths


def assets(root, data):
    idx = data['assetIndex']
    rel = f'assets/indexes/{idx["id"]}.json'
    copy_or_fetch(rel, root, idx['url'], idx.get('sha1'))
    with open(os.path.join(root, rel)) as f:
        objects = json.load(f)['objects']

    def one(obj):
        h = obj['hash']
        copy_or_fetch(f'assets/objects/{h[:2]}/{h}', root, f'https://resources.download.minecraft.net/{h[:2]}/{h}')

    with concurrent.futures.ThreadPoolExecutor(16) as pool:
        list(pool.map(one, objects.values()))
    return idx['id']


def main():
    args = sys.argv[1:]
    extra_game = []
    if '--' in args:
        i = args.index('--')
        args, extra_game = args[:i], args[i + 1:]
    root, vid, game_dir, java, out = args[:5]
    extra_jvm = args[5:]
    data = load(root, vid)
    jar_id = data['jar']
    client = data['downloads']['client'] if 'downloads' in data else None
    client_rel = f'versions/{jar_id}/{jar_id}.jar'
    if client:
        copy_or_fetch(client_rel, root, client['url'], client['sha1'])
    cp = libraries(root, data)
    # As the official launcher does: the game jar sits on the classpath under the launched version's name (Forge and
    # NeoForge skip that exact file name, via -DignoreList, and load the game themselves).
    own_rel = f'versions/{vid}/{vid}.jar'
    if not os.path.exists(os.path.join(root, own_rel)):
        shutil.copy2(os.path.join(root, client_rel), os.path.join(root, own_rel))
    cp.append(os.path.join(root, own_rel))
    asset_id = assets(root, data)
    natives = os.path.join(root, 'natives', vid)
    os.makedirs(natives, exist_ok=True)
    os.makedirs(game_dir, exist_ok=True)
    values = {
        'auth_player_name': 'Tester', 'version_name': vid, 'game_directory': game_dir,
        'assets_root': os.path.join(root, 'assets'), 'assets_index_name': asset_id,
        'auth_uuid': '00000000000000000000000000000000', 'auth_access_token': '0', 'clientid': '0', 'auth_xuid': '0',
        'user_type': 'msa', 'version_type': 'release', 'natives_directory': natives, 'launcher_name': 'irtest',
        'launcher_version': '1', 'classpath': os.pathsep.join(cp), 'classpath_separator': os.pathsep,
        'library_directory': os.path.join(root, 'libraries'), 'user_properties': '{}',
    }

    def expand(items):
        result = []
        for item in items:
            if isinstance(item, dict):
                if not allowed(item.get('rules')):
                    continue
                vals = item['value'] if isinstance(item['value'], list) else [item['value']]
            else:
                vals = [item]
            for v in vals:
                for k, val in values.items():
                    v = v.replace('${' + k + '}', val)
                result.append(v)
        return result

    jvm = expand(data['arguments']['jvm'])
    game = expand(data['arguments']['game'])
    # A Java argument file: Windows command lines are limited to 32k characters, which Forge's classpath can exceed.
    argv = extra_jvm + jvm + [data['mainClass']] + game + extra_game
    with open(out + '.args', 'w', encoding='utf-8') as f:
        for a in argv:
            f.write('"' + a.replace('\\', '\\\\').replace('"', '\\"') + '"\n')
    with open(out, 'w') as f:
        f.write(f'"{java}" @"{out}.args"')
    print(f'{vid}: {len(cp)} classpath entries, assets {asset_id}, command in {out}')


if __name__ == '__main__':
    main()
