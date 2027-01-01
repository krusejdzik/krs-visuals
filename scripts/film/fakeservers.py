# invented servers that only answer the status question; also writes servers.dat for a test copy. fakeservers.py <run dir> <seconds>
import socket, threading, json, base64, io, struct, sys, time, random
S = [("Wyspy Północy", 25701, [("§b§lWyspy Północy §7- §fSkyBlock i Survival\n§aNowa edycja już otwarta!")], 214, 500, (60, 150, 220), 774, 20),
     ("Krasnalowo", 25702, ["§6Krasnalowo §8| §eSpokojny survival bez resetów\n§7Zapraszamy całe rodziny"], 37, 60, (220, 150, 50), 774, 120),
     ("Arena Cieni", 25703, ["§5§lARENA CIENI §r§7» §dBedWars, SkyWars, Duels"], 1382, 2000, (140, 70, 210), 774, 45),
     ("Stary Zamek", 25704, ["§7Serwer fabularny na starszej wersji"], 8, 40, (120, 130, 140), 765, 60),
     ("Kreatywni", 25705, ["§aDziałki 128×128 §7i konkursy budowania"], 92, 200, (80, 190, 110), 774, 230)]
def vi(n):
    o = b''
    n &= 0xffffffff
    while True:
        b = n & 127; n >>= 7
        o += bytes([b | (128 if n else 0)])
        if not n: return o


def read_frame(connection):
    """The local menu fixture only needs small handshake, status and ping frames."""
    size = 0
    for shift in range(0, 35, 7):
        part = connection.recv(1)
        if not part:
            raise EOFError
        size |= (part[0] & 127) << shift
        if not part[0] & 128:
            break
    else:
        raise ValueError('Invalid frame length')
    if not 0 < size <= 4096:
        raise ValueError('Invalid frame length')
    data = bytearray()
    while len(data) < size:
        part = connection.recv(size - len(data))
        if not part:
            raise EOFError
        data.extend(part)
    return bytes(data)


def icon(col):
    from PIL import Image, ImageDraw
    im = Image.new('RGB', (64, 64), tuple(v // 3 for v in col)); d = ImageDraw.Draw(im); random.seed(str(col))
    for y in range(8):
        for x in range(4):
            if random.random() < .5:
                f = .6 + .4 * random.random(); k = tuple(int(v * f) for v in col)
                d.rectangle((x*8, y*8, x*8+7, y*8+7), k); d.rectangle((56-x*8, y*8, 63-x*8, y*8+7), k)
    b = io.BytesIO(); im.save(b, 'PNG'); return 'data:image/png;base64,' + base64.b64encode(b.getvalue()).decode()
def talk(c, s):
    try:
        c.settimeout(5)
        h = read_frame(c)
        if h[-1] == 2: time.sleep(600); return
        while True:
            d = read_frame(c)
            if d[0] == 0:
                j = json.dumps({"version": {"name": "1.21.11" if s[6] == 774 else "1.20.4", "protocol": s[6]}, "description": {"text": s[2][0]}, "favicon": icon(s[5]),
                    "players": {"max": s[4], "online": s[3], "sample": [{"name": f"Gracz{i}", "id": f"00000000-0000-0000-0000-00000000000{i}"} for i in range(1, 7)]}}).encode()
                p = b'\0' + vi(len(j)) + j
            else: time.sleep(s[7] / 1000); p = d
            c.sendall(vi(len(p)) + p)
    except (OSError, EOFError, ValueError):
        pass
    finally:
        c.close()


def serve(s):
    slots = threading.BoundedSemaphore(8)

    def handle(connection):
        try:
            talk(connection, s)
        finally:
            slots.release()

    with socket.socket() as listener:
        listener.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        listener.bind(('127.0.0.1', s[1]))
        listener.listen(8)
        while True:
            connection, _ = listener.accept()
            if slots.acquire(blocking=False):
                threading.Thread(target=handle, args=(connection,), daemon=True).start()
            else:
                connection.close()



if __name__ == '__main__':
    st = lambda v: struct.pack('>H', len(v.encode())) + v.encode()
    L = [(s[0], f'127.0.0.1:{s[1]}') for s in S] + [("Nieczynny", "127.0.0.1:25799")]
    b = b'\x0a\0\0\x09' + st('servers') + b'\x0a' + struct.pack('>i', len(L))
    for n, a in L: b += b'\x08' + st('name') + st(n) + b'\x08' + st('ip') + st(a) + b'\0'
    open(sys.argv[1] + '/servers.dat', 'wb').write(b + b'\0')
    for s in S: threading.Thread(target=serve, args=(s,), daemon=True).start()
    time.sleep(float(sys.argv[2]))
