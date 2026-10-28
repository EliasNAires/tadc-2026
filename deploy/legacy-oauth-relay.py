"""Reenvía el callback de Google al binario dentro del contenedor.

El proceso escucha el callback en 127.0.0.1 de su network namespace.
Este script escucha ese mismo puerto en la máquina donde está el navegador
y se lo entrega al contenedor. Sirve en Docker Desktop y en una VM Linux.

Uso, con el compose ya levantado, desde deploy/:
  python legacy-oauth-relay.py
  python legacy-oauth-relay.py compose.legacy.restart.yml
"""

import os
import re
import socket
import subprocess
import sys
import threading
import time

ANSI = re.compile(r"\x1b\[[0-9;?]*[A-Za-z]|\x1b\][^\x07]*(?:\x07|\\)")
PORT_RE = re.compile(r"redirect_uri=http(?:%3A%2F%2F|://)localhost(?:%3A|:)(\d{2,5})")
URL_RE = re.compile(r"https://accounts\.google\.com/o/oauth2/auth\?\S+")


def docker(*args):
    completed = subprocess.run(
        ["docker", *args],
        check=False,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
    )
    return ANSI.sub("", completed.stdout + completed.stderr)


def container_id(compose_file):
    raw = docker("compose", "-f", compose_file, "ps", "-q", "legacy-weather").strip()
    return raw.split()[0] if raw else ""


def logs_of(container):
    return docker("logs", container)


def pump_socket_to_stdin(sock, stdin):
    try:
        while True:
            chunk = sock.recv(8192)
            if not chunk:
                break
            stdin.write(chunk)
            stdin.flush()
    except Exception:
        pass
    finally:
        try:
            stdin.close()
        except Exception:
            pass


def pump_stdout_to_socket(stdout, sock):
    try:
        while True:
            chunk = os.read(stdout.fileno(), 8192)
            if not chunk:
                break
            sock.sendall(chunk)
    except Exception:
        pass
    finally:
        try:
            sock.shutdown(socket.SHUT_WR)
        except Exception:
            pass


def handle(client, container, port):
    print("BROWSER_CONNECTED", flush=True)
    client.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
    proc = subprocess.Popen(
        [
            "docker",
            "run",
            "--rm",
            "-i",
            f"--network=container:{container}",
            "--entrypoint",
            "socat",
            "alpine/socat",
            "-",
            f"TCP:127.0.0.1:{port}",
        ],
        stdin=subprocess.PIPE,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        bufsize=0,
    )
    left = threading.Thread(target=pump_socket_to_stdin, args=(client, proc.stdin), daemon=True)
    right = threading.Thread(target=pump_stdout_to_socket, args=(proc.stdout, client), daemon=True)
    left.start()
    right.start()
    code = proc.wait(timeout=60)
    if code != 0:
        err = proc.stderr.read().decode("utf-8", "replace").strip()
        if err:
            print(f"SOCAT_EXIT {code} {err}", flush=True)
    right.join(timeout=2)
    client.close()
    print("BROWSER_DONE", flush=True)


def main():
    compose_file = sys.argv[1] if len(sys.argv) > 1 else "compose.legacy.yml"
    print("Esperando el puerto de callback en los logs...", flush=True)
    subprocess.run(["docker", "pull", "alpine/socat"], check=False, capture_output=True)

    container = ""
    port = None
    auth_url = ""
    for _ in range(90):
        container = container_id(compose_file)
        if not container:
            time.sleep(1)
            continue
        text = logs_of(container)
        if "session restored" in text:
            print("SESSION_RESTORED", flush=True)
            return
        found = PORT_RE.findall(text)
        if found:
            port = int(found[-1])
            match = URL_RE.search(text)
            auth_url = match.group(0) if match else ""
            break
        time.sleep(1)

    if port is None:
        raise SystemExit("No apareció el puerto de callback.")

    listener = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    listener.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    listener.bind(("127.0.0.1", port))
    listener.listen(8)
    print(f"RELAY_READY port={port}", flush=True)
    if auth_url:
        print(f"OPEN_THIS {auth_url}", flush=True)
    print(
        f"Abrí ese link. El navegador vuelve a http://localhost:{port}/ y este proceso se lo pasa al contenedor.",
        flush=True,
    )

    def wait_signed_in():
        while True:
            if "signed in as" in logs_of(container) or "session restored" in logs_of(container):
                print("SIGNED_IN", flush=True)
                listener.close()
                return
            time.sleep(0.5)

    threading.Thread(target=wait_signed_in, daemon=True).start()
    while True:
        try:
            client, _ = listener.accept()
        except OSError:
            return
        threading.Thread(target=handle, args=(client, container, port), daemon=True).start()


if __name__ == "__main__":
    main()
