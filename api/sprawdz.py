"""Checks the page from outside: python api/sprawdz.py http://127.0.0.1:8080"""
import json, sys, urllib.request, urllib.error
HOME = sys.argv[1].rstrip('/')
A, B, C, D = 'a' * 32, 'b' * 32, 'c' * 32, 'd' * 32
K1, K2 = '1' * 32, '2' * 32
LOOK = {'wings': {'Kind': 'Laser', 'Mode': 'Dragon', 'Size': 1.2, 'Colour': {'argb': 'ff8b5cf6', 'rainbow': False, 'gradient': True, 'second': 'ff06b6d4'}}}
bad = 0

def post(path, body, raw=None):
    r = urllib.request.Request(HOME + path, raw if raw is not None else json.dumps(body).encode(), {'Content-Type': 'application/json', 'User-Agent': 'krs-check'})
    try:
        with urllib.request.urlopen(r, timeout=10) as a: return a.status, json.load(a)
    except urllib.error.HTTPError as e: return e.code, json.loads(e.read() or b'{}')

def check(what, ok, got=''):
    global bad
    bad += not ok
    print('OK ' if ok else 'ZLE', what, '' if ok else got)

def sync(me=None, ask=()): return post('/v1/sync', {'v': 1, **({'me': me} if me else {}), 'ask': list(ask)})
def who(key=K1, look=LOOK, a=A, b=B): return {'id': [a, b], 'key': key, 'look': look}

for k in (K1, K2): post('/v1/leave', {'v': 1, 'me': {'id': [A, B], 'key': k}})
c, r = sync(ask=[[A, B, '']]); check('nobody yet', c == 200 and r['looks'] == [None], r)
c, r = sync(who()); check('written down', r.get('mine') == 'ok' and 'next' in r, r)
c, r = sync(who()); check('again in the same second', r.get('mine') == 'ok', r)
c, r = sync(ask=[[C, D, ''], [A, D, ''], [C, B, '']]); check('found by either name, in order', r['looks'][0] is None and r['looks'][1]['look'] == LOOK and r['looks'][2]['look'] == LOOK, r)
v = r['looks'][1]['ver']
c, r = sync(ask=[[A, B, v]]); check('nothing new', r['looks'] == [1], r)
c, r = sync(who(K2)); check('somebody else cannot change it', r.get('mine') == 'taken', r)
post('/v1/leave', {'v': 1, 'me': {'id': [A, B], 'key': K2}}); c, r = sync(ask=[[A, B, v]]); check('nor remove it', r['looks'] == [1], r)
c, r = sync(who(look={})); c, r = sync(ask=[[A, B, v]]); check('undressed is still an answer', r['looks'][0]['look'] == {}, r)
for name, look in {'unknown effect': {'x': {}}, 'markup': {'wings': {'Mode': '<b>'}}, 'long word': {'wings': {'Mode': 'a' * 41}}, 'deep': {'wings': {'Mode': {'a': {'b': 1}}}}, 'text': 'x', 'line end': {'wings': {'Mode': 'Dragon\n'}}}.items():
    c, r = sync(who(look=look)); check('refused: ' + name, c == 400, (c, r))
for name, body in {'bad id': {'v': 1, 'ask': [["' OR 1=1", B, '']]}, 'too many': {'v': 1, 'ask': [[A, B, '']] * 81}, 'other version': {'v': 2}, 'list': [1]}.items():
    c, r = post('/v1/sync', body); check('refused: ' + name, c == 400, (c, r))
c, r = post('/v1/sync', None, b'{'); check('refused: broken', c == 400, c)
c, r = post('/v1/sync', None, b' ' * 30000); check('refused: huge', c == 413, c)
c, r = post('/config.php', {'v': 1}); check('config stays inside', c in (403, 404), c)
post('/v1/leave', {'v': 1, 'me': {'id': [A, B], 'key': K1}}); c, r = sync(ask=[[A, B, '']]); check('gone after leaving', r['looks'] == [None], r)
if '--limit' in sys.argv:
    codes = [sync()[0] for _ in range(100)]; check('slows down who asks too often', 429 in codes, set(codes))
sys.exit(bad > 0)
