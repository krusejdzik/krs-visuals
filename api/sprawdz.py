"""Checks the page from outside: python api/sprawdz.py http://127.0.0.1:8080"""
import json, sys, urllib.request, urllib.error
HOME = sys.argv[1].rstrip('/')
A, B, C, D = 'a' * 32, 'b' * 32, 'c' * 32, 'd' * 32
K1, K2 = '1' * 32, '2' * 32
LOOK = {'wings': {'Kind': 'Laser', 'Mode': 'Dragon', 'Size': 1.2, 'Colour': {'argb': 'ff8b5cf6', 'rainbow': False, 'gradient': True, 'second': 'ff06b6d4'}}}
bad = 0

def post(path, body, raw=None, media='application/json'):
    r = urllib.request.Request(HOME + path, raw if raw is not None else json.dumps(body).encode(), {'Content-Type': media, 'User-Agent': 'krs-check'})
    try:
        with urllib.request.urlopen(r, timeout=10) as a: return a.status, json.load(a)
    except urllib.error.HTTPError as e:
        b = e.read()
        try: return e.code, json.loads(b)
        except ValueError: return e.code, b[:200]

def check(what, ok, got=''):
    global bad
    bad += not ok
    print('OK ' if ok else 'ZLE', what, '' if ok else got)

def sync(me=None, ask=()): return post('/v2/sync', {'v': 2, **({'me': me} if me else {}), 'ask': list(ask)})
def who(key=K1, look=LOOK, a=A, b=B, **more): return {'id': [a, b], 'key': key, 'text': look if isinstance(look, str) else json.dumps(look), **more}
def leave(key, a=A, b=B): return post('/v2/leave', {'v': 2, 'me': {'id': [a, b], 'key': key}})
def worn(one): return [json.loads(x['text']) for x in one]

for media, expected in [('application/json; charset=utf-8', 200), ('Application/JSON', 200), ('application/jsonx', 415)]:
    c, r = post('/v2/sync', {'v': 2}, media=media)
    check('media type ' + media, c == expected, c)
c, r = sync(ask=[[A, B, 'bad']]); check('invalid revision', c == 400, r)
c, r = sync(who(look='[]')); check('object required for a look', c == 400, r)
for k in (K1, K2): leave(k)
c, r = sync(ask=[[A, B, '']]); check('nobody yet', c == 200 and r['looks'] == [None], r)
quiet = r['next']
c, r = sync(who()); check('written down', r.get('mine') == 'ok' and 'next' in r, r)
c, r = sync(who()); check('again in the same second', r.get('mine') == 'ok', r)
c, r = sync(ask=[[C, D, ''], [A, D, ''], [C, B, '']]); check('found by either name, in order', r['looks'][0] is None and worn(r['looks'][1]) == [LOOK] and worn(r['looks'][2]) == [LOOK], r)
check('asks more often in company', r['next'] < quiet, (quiet, r['next']))
v = r['looks'][1][0]['ver']
c, r = sync(ask=[[A, B, v]]); check('nothing new', r['looks'] == [1], r)

# somebody else under the same name: both are told of, the owner is never pushed out, and the watching game takes the true one
FAKE = {'hat': {'Hat': 'Witch'}}
c, r = sync(who(K2, FAKE)); c, r = sync(ask=[[A, B, '']]); check('an impostor stands beside, not instead', worn(r['looks'][0]) == [LOOK, FAKE], r)
c, r = sync(ask=[[A, B, v]]); check('and changes nothing for those who know', r['looks'] == [1], r)
leave(K2); c, r = sync(ask=[[A, B, v]]); check('nor can remove the owner', r['looks'] == [1], r)
fakes = [f'{i:032x}' for i in range(3, 9)]
got = [sync(who(k, FAKE))[1]['mine'] for k in fakes]; check('nobody alone takes all places of another player', got == ['ok'] + ['full'] * 5, got)
c, r = sync(who()); check('the owner still can change', r['mine'] == 'ok', r)
for k in fakes: leave(k)
many = [f'{i:032x}' for i in range(100, 116)]
got = [sync(who(k, FAKE, k, k))[1]['mine'] for k in many]; check('at most twelve from one address', got == ['ok'] * 11 + ['full'] * 5, got)
for k in many: leave(k, k, k)

proof = [1, 'QUJD' * 20, 'QUJD' * 20, 2, 'QUJD' * 20]
c, r = sync(who(proof=proof)); c, r = sync(ask=[[A, B, '']]); check('a signature goes on as it came', r['looks'][0][0]['proof'] == proof and r['looks'][0][0]['id'] == [A, B], r)
text = '{"wings": {"Size":1.10}}'
c, r = sync(who(look=text)); c, r = sync(ask=[[A, B, '']]); check('so does the text', r['looks'][0][0]['text'] == text, r)
c, r = sync(who(look={})); c, r = sync(ask=[[A, B, v]]); check('undressed is still an answer', worn(r['looks'][0]) == [{}], r)
every = {e: {'Turn': 5} for e in ('wings', 'hat', 'halo', 'aura', 'cape', 'pet', 'trail', 'jump', 'sword', 'ride', 'emote', 'fatality')}
c, r = sync(who(look=every)); check('every effect', c == 200, r)
for name, look in {'unknown effect': {'x': {}}, 'markup': {'wings': {'Mode': '<b>'}}, 'long word': {'wings': {'Mode': 'a' * 41}}, 'deep': {'wings': {'Mode': {'a': {'b': 1}}}}, 'text': '"x"', 'line end': {'wings': {'Mode': 'Dragon\n'}},
                   'address': {'wings': {'Mode': 'http://a.b'}}, 'many settings': {'wings': {'a' * i: 1 for i in range(1, 27)}}, 'long': ' ' * 7000 + '{}', 'nest': '[' * 3000, 'no json': '{', 'empty': ''}.items():
    c, r = sync(who(look=look)); check('refused: ' + name, c == 400, (c, r))
for name, p in {'text': 'x', 'short': [1, 'a'], 'words': [1, '<script>' * 10, 'QUJD' * 20, 2, 'QUJD' * 20], 'long': [1, 'QUJD' * 400, 'QUJD' * 20, 2, 'QUJD' * 20], 'numbers': ['1'] * 5}.items():
    c, r = sync(who(proof=p)); check('refused signature: ' + name, c == 400, (c, r))
for name, body in {'bad id': {'v': 2, 'ask': [["' OR 1=1", B, '']]}, 'bad key': {'v': 2, 'me': {'id': [A, B], 'key': "x' --", 'text': '{}'}}, 'too many': {'v': 2, 'ask': [[A, B, '']] * 81}, 'other version': {'v': 1}, 'list': [1], 'id is an object': {'v': 2, 'me': {'id': {'0': A, '1': B, 'x': 1}, 'key': K1, 'text': '{}'}}}.items():
    c, r = post('/v2/sync', body); check('refused: ' + name, c == 400, (c, r))
c, r = post('/v2/sync', None, b'{'); check('refused: broken', c == 400, c)
c, r = post('/v2/sync', None, b'\xff\xfe{}'); check('refused: not text', c == 400, c)
c, r = post('/v2/sync', None, b' ' * 40000); check('refused: huge', c == 413, c)
c, r = post('/v2/sync', None, b'[' * 30000); check('refused: a tower of brackets', c == 400, c)
r = urllib.request.Request(HOME + '/v2/sync', b'{"v":2}', {'Content-Type': 'text/plain', 'User-Agent': 'krs-check'})
try: c = urllib.request.urlopen(r, timeout=10).status
except urllib.error.HTTPError as e: c = e.code
check('refused: sent by another website', c == 415, c)
for p in ('/config.php', '/config.example.php', '/.baza/efekty.sqlite', '/.baza/', '/.htaccess', '/index.php/../config.php', '/v2/sync/../../config.php', '/%2e%2e/config.php', '/config.php.bak', '/v1/sync'):
    c, r = post(p, {'v': 2}); check('stays inside: ' + p, c in (400, 403, 404) and 'dsn' not in str(r), c)
leave(K1); c, r = sync(ask=[[A, B, '']]); check('gone after leaving', r['looks'] == [None], r)
if '--limit' in sys.argv:
    from concurrent.futures import ThreadPoolExecutor
    with ThreadPoolExecutor(8) as pool: codes = list(pool.map(lambda _: sync()[0], range(500))) # a minute may turn in between
    check('slows down who asks too often', 429 in codes, set(codes))
sys.exit(bad > 0)
