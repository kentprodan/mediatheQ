"""Generates :core:data routing delegates and :provider:subsonic stubs from the :core:server interfaces.

Run from anywhere: python -I tools/gen_routing.py <repo root>, then ./gradlew spotlessApply.
"""
import re, sys
root = sys.argv[1]
C = root + '/core/server/src/main/kotlin/io/github/kentprodan/mediatheq/core/server/'
IFACES = [('LibrarySource','library'),('PlaybackSource','playback'),('UserDataSink','userData'),
          ('PlaylistEditor','playlists'),('LyricsSource','lyrics'),('LiveEvents','live')]

SERVER = {'io.github.kentprodan.mediatheq.core.server.' + n for n in
          ['LibrarySource','PlaybackSource','UserDataSink','PlaylistEditor','LyricsSource','LiveEvents','LiveEvent','SignedInServer','LibraryPage']}

def parse(name):
    src = open(C+name+'.kt',encoding='utf-8').read()
    imports = re.findall(r'^import (.+)$', src, re.M)
    body = src[src.index('interface '+name):]
    body = re.sub(r'/\*\*.*?\*/', '', body, flags=re.S)
    funs = []
    for m in re.finditer(r'(suspend\s+)?fun\s+(\w+)\((.*?)\)\s*:\s*([^\n{]+)', body, re.S):
        params = []
        for p in [x.strip() for x in m.group(3).split(',') if x.strip()]:
            pn, pt = [s.strip() for s in p.split(':',1)]
            pt = pt.split('=')[0].strip()
            params.append((pn, pt))
        funs.append((bool(m.group(1)), m.group(2), params, m.group(4).strip()))
    return imports, funs

def route(params):
    n0, t0 = params[0]
    if t0 == 'SignedInServer': return f'registry.of({n0}.serverId)'
    for n, t in params:
        if t == 'MediaId': return f'registry.of({n}.serverId)'
    if n0 == 'baseUrl': return f'registry.forBaseUrl({n0})'
    raise SystemExit('no route for ' + str(params))

def sig(susp, name, params, ret):
    ps = ''.join(f'        {n}: {t},\n' for n, t in params)
    return f"    override {'suspend ' if susp else ''}fun {name}(\n{ps}    ): {ret} ="

def routing():
    out_imports = {'javax.inject.Inject'} | SERVER
    classes = []
    for name, prop in IFACES:
        imports, funs = parse(name)
        out_imports.update(imports)
        ms = []
        for susp, fn, params, ret in funs:
            args = ', '.join(n for n, _ in params)
            ms.append(f"{sig(susp, fn, params, ret)}\n        {route(params)}.{prop}.{fn}({args})")
        classes.append(f"/** [{name}] of the provider each call's server belongs to (ADR 0043 amended, #249). */\n"
                       f"internal class Routing{name}\n    @Inject\n    constructor(\n        private val registry: ProviderRegistry,\n    ) : {name} {{\n"
                       + '\n\n'.join(ms) + "\n    }\n")
    imp = '\n'.join(f'import {i}' for i in sorted(out_imports) if not i.startswith('io.github.kentprodan.mediatheq.core.server.') or i in SERVER)
    return ("// Generated from the :core:server interfaces (tools/gen_routing.py); keep in step when they change.\n"
            "package io.github.kentprodan.mediatheq.core.data.provider\n\n" + imp + "\n\n" + '\n'.join(classes))

def stub_value(susp, fn, ret):
    video = {'movies','series','seasons','episodes','collections','collectionItems'}
    if fn in video: return 'MqResult.Success(LibraryPage(emptyList(), totalCount = 0))'
    if fn in {'resumeVideos'}: return 'MqResult.Success(emptyMap())'
    if fn in {'people','searchPeople','personItems','similarVideos','segments'}: return 'MqResult.Success(emptyList())'
    if ret.startswith('Flow'): return 'emptyFlow()'
    if ret == 'String': return '""'
    if ret == 'String?': return 'null'
    if ret.startswith('Map'): return 'emptyMap()'
    return 'NOT_YET'

def stubs():
    out_imports = {'kotlinx.coroutines.flow.emptyFlow','io.github.kentprodan.mediatheq.core.common.MqError'} | SERVER
    classes = []
    for name, prop in IFACES:
        imports, funs = parse(name)
        out_imports.update(imports)
        ms = [f"{sig(susp, fn, params, ret)} {stub_value(susp, fn, ret)}" for susp, fn, params, ret in funs]
        classes.append(f"internal object Subsonic{name}Stub : {name} {{\n" + '\n\n'.join(ms) + "\n}\n")
    imp = '\n'.join(f'import {i}' for i in sorted(out_imports) if not i.startswith('io.github.kentprodan.mediatheq.core.server.') or i in SERVER)
    return ("// Generated (tools/gen_routing.py). Placeholders until #251-#254: video answers empty (Navidrome has none),\n"
            "// everything else \"not implemented yet\"; each issue replaces its stub with the real source.\n"
            "package io.github.kentprodan.mediatheq.provider.subsonic\n\n" + imp + "\n\n"
            "private val NOT_YET = MqResult.Failure(MqError.Client(0, \"not implemented yet\"))\n\n" + '\n'.join(classes))

open(root+'/core/data/src/main/kotlin/io/github/kentprodan/mediatheq/core/data/provider/RoutingSources.kt','w',encoding='utf-8',newline='\n').write(routing())
open(root+'/provider/subsonic/src/main/kotlin/io/github/kentprodan/mediatheq/provider/subsonic/SubsonicStubs.kt','w',encoding='utf-8',newline='\n').write(stubs())
