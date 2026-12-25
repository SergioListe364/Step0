"""Lee una captura de `adb exec-out screencap` y mira si los reels de la app de pega están tapados.

En la app de pega los reels son rojos y las fotos azules. Sale con 0 si no queda rojo a la vista,
hay negro donde estaban los reels y se siguen viendo fotos.
"""
import struct
import sys

raw = open(sys.argv[1], "rb").read()
w, h = struct.unpack("<II", raw[:8])
data = raw[len(raw) - w * h * 4:]
count = {"rojo": 0, "azul": 0, "negro": 0}
# Sin la barra de estado ni la de abajo, y por un lado: el texto de la capa va en el centro.
x = w // 6
rows = range(h // 20, h * 9 // 10)
for y in rows:
    r, g, b = data[(y * w + x) * 4:(y * w + x) * 4 + 3]
    if r > 180 and g < 80 and b < 80:
        count["rojo"] += 1
    elif b > 180 and r < 80:
        count["azul"] += 1
    elif r < 10 and g < 10 and b < 10:
        count["negro"] += 1
print({k: f"{100 * v // len(rows)} %" for k, v in count.items()})
sys.exit(0 if count["rojo"] == 0 and count["azul"] > 50 and count["negro"] > 50 else 1)
