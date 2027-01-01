#!/usr/bin/env python3
"""Percorre o app em um emulador ligado ao servidor de teste e guarda uma captura de cada tela.

Uso: python3 capturas.py SAIDA
Falha se o app fechar sozinho, se uma tela esperada não aparecer ou se a senha aparecer no log.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

OUT = Path(sys.argv[1])
OUT.mkdir(parents=True, exist_ok=True)
APP = "com.jwflix.mobile"
STARTED = time.time()
problems = []


def note(text):
    with (OUT / "passos.txt").open("a") as file:
        file.write(f"{time.time() - STARTED:6.1f}s {text}\n")


def adb(*args, binary=False):
    result = subprocess.run(["adb", *args], capture_output=True, timeout=60)
    return result.stdout if binary else result.stdout.decode(errors="replace")


def nodes():
    for _ in range(4):
        adb("shell", "rm", "-f", "/sdcard/tela.xml")
        said = adb("shell", "uiautomator", "dump", "/sdcard/tela.xml").strip()
        text = adb("exec-out", "cat", "/sdcard/tela.xml")
        if text.startswith("<?xml"):
            found = []
            for node in ET.fromstring(text).iter("node"):
                box = list(map(int, re.findall(r"\d+", node.get("bounds", "0 0 0 0"))))
                found.append((node.get("text") or "", node.get("content-desc") or "", box))
            return found
        note(f"uiautomator: {said[:120]}")
        time.sleep(1)
    return []


def find(label, exact=True):
    """O último com esse nome: nos formulários, o rótulo vem antes do campo."""
    for text, description, box in reversed(nodes()):
        for value in (text, description):
            if value == label or (not exact and label in value):
                return box
    return None


def wait(label, seconds=25, exact=True):
    limit = time.time() + seconds
    while time.time() < limit:
        box = find(label, exact)
        if box:
            return box
        time.sleep(0.7)
    problems.append(f"não apareceu: {label}")
    note(f"não apareceu: {label}; na tela: {[t or d for t, d, _ in nodes() if t or d][:25]}")
    shot(f"falha-{len(problems)}")
    return None


def tap(label, exact=True, seconds=25):
    box = wait(label, seconds, exact)
    if box:
        touch((box[0] + box[2]) // 2, (box[1] + box[3]) // 2)
    return bool(box)


def touch(x, y):
    adb("shell", "input", "tap", str(x), str(y))


def write(text):
    """Digita aos poucos: no emulador lento, um texto longo de uma vez perde letras."""
    time.sleep(1)
    for start in range(0, len(text), 4):
        adb("shell", f"input text '{text[start:start + 4]}'")
        time.sleep(0.25)
    time.sleep(0.5)


def shot(name):
    note(f"captura {name}")
    (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))


def back():
    adb("shell", "input", "keyevent", "BACK")
    time.sleep(1.5)


def main():
    adb("logcat", "-c")
    adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity")
    time.sleep(4)
    shot("01-login")
    tap("Servidor ou link da lista")
    write("http://10.0.2.2:8080")
    # Com o teclado aberto a tela rola, então a troca de campo vai pelo Tab e não pela posição.
    adb("shell", "input", "keyevent", "TAB")
    write("teste")
    adb("shell", "input", "keyevent", "TAB")
    write("senha-de-teste")
    back()
    shot("02-login-preenchido")
    tap("Entrar")
    if not wait("Assistir", 40) and not wait("Ver episódios", 5):
        finish()
    time.sleep(4)
    shot("03-inicio")
    adb("shell", "input", "swipe", "540", "1700", "540", "600", "500")
    time.sleep(2)
    shot("04-inicio-fileiras")
    tap("Filmes")
    time.sleep(3)
    shot("05-filmes")
    tap("Maré de Vidro")
    time.sleep(3)
    shot("06-filme")
    if tap("Assistir"):
        time.sleep(9)
        shot("07-player-filme")
        back()
        time.sleep(1)
        shot("08-filme-depois")
    back()
    tap("Séries")
    time.sleep(3)
    shot("09-series")
    tap("Distrito Lunar")
    time.sleep(3)
    shot("10-serie")
    back()
    tap("TV")
    time.sleep(4)
    shot("11-tv")
    if tap("Canal Aurora"):
        time.sleep(9)
        shot("12-player-canal")
        touch(1200, 300)
        time.sleep(1)
        if tap("Canais", seconds=8):
            time.sleep(2)
            shot("13-player-canais")
            back()
        back()
    tap("Busca")
    time.sleep(1)
    tap("Buscar")
    write("noi")
    time.sleep(3)
    shot("14-busca")
    back()
    tap("Início")
    time.sleep(2)
    shot("15-inicio-continuar")
    tap("Ajustes")
    time.sleep(2)
    shot("16-ajustes")
    tap("Roxo")
    time.sleep(2)
    shot("17-ajustes-roxo")
    tap("Azul")
    tap("Listas da tela inicial")
    time.sleep(2)
    shot("18-listas")

    finish()


def finish():
    log = adb("logcat", "-d")
    (OUT / "logcat.txt").write_text("\n".join(l for l in log.splitlines() if "jwflix" in l.lower() or "AndroidRuntime" in l or " E " in l)[-60000:])
    if "FATAL EXCEPTION" in log and APP in log:
        start = log.index("FATAL EXCEPTION")
        problems.append("o app fechou sozinho: " + log[start:start + 1500])
    # O uiautomator e o "input" citam o que o próprio teste digitou; o que interessa é o processo do app.
    pid_lines = [l for l in log.splitlines() if "senha-de-teste" in l and "input text" not in l]
    if pid_lines:
        problems.append("a senha apareceu no log: " + pid_lines[0][:200].replace("senha-de-teste", "***"))

    (OUT / "resultado.txt").write_text("\n".join(problems) or "tudo certo")
    print("\n".join(problems) or "tudo certo")
    sys.exit(1 if problems else 0)


main()
