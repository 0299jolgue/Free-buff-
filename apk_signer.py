"""Assina o APK Android (v1/JAR) com o URL do servidor.

O APK base fica em apk/base.apk com o URL escondido (XOR) num asset.
Assim cada download leva o endereco certo do servidor, sem texto simples.
"""

import base64
import hashlib
import io
import os
import zipfile

DIGEST_INFO = bytes.fromhex("3031300d060960864801650304020105000420")
HIDE_KEY = bytes([0x5a, 0x33, 0x71, 0x2c, 0x19, 0x6e, 0x44, 0x57])


def _hide(data):
    return bytes(c ^ HIDE_KEY[i % len(HIDE_KEY)] for i, c in enumerate(data))


def _b64(b):
    return base64.b64encode(b).decode()


def _rsa_sign(data, n, d):
    t = DIGEST_INFO + hashlib.sha256(data).digest()
    ps = b"\xff" * (256 - len(t) - 3)
    em = b"\x00\x01" + ps + b"\x00" + t
    return pow(int.from_bytes(em, "big"), d, n).to_bytes(256, "big")


class Signer:
    def __init__(self, folder):
        with open(os.path.join(folder, "base.apk"), "rb") as f:
            self.base = f.read()
        with open(os.path.join(folder, "template.der"), "rb") as f:
            self.template = f.read()
        with open(os.path.join(folder, "signer.txt")) as f:
            n_hex, d_hex = f.read().split()
        self.n = int(n_hex, 16)
        self.d = int(d_hex, 16)

    def build_apk(self, url):
        z = zipfile.ZipFile(io.BytesIO(self.base))
        entries = {}
        order = []
        for info in z.infolist():
            if info.filename.startswith("META-INF/"):
                continue
            data = z.read(info.filename)
            if info.filename == "assets/cfg.bin":
                data = _hide(url.encode())
            entries[info.filename] = data
            order.append(info.filename)
        main = b"Manifest-Version: 1.0\r\nCreated-By: 1.0 (Android)\r\n\r\n"
        man = [main]
        secs = []
        for name in order:
            sec = ("Name: " + name + "\r\nSHA-256-Digest: " +
                   _b64(hashlib.sha256(entries[name]).digest()) + "\r\n\r\n").encode()
            man.append(sec)
            secs.append(sec)
        manifest = b"".join(man)
        sf = ("Signature-Version: 1.0\r\nCreated-By: 1.0 (Android)\r\n" +
              "SHA-256-Digest-Manifest: " +
              _b64(hashlib.sha256(manifest).digest()) + "\r\n" +
              "SHA-256-Digest-Manifest-Main-Attributes: " +
              _b64(hashlib.sha256(main).digest()) + "\r\n\r\n").encode()
        for sec in secs:
            sf += ("Name: " + sec.split(b"\r\n", 1)[0][6:].decode() + "\r\nSHA-256-Digest: " +
                   _b64(hashlib.sha256(sec).digest()) + "\r\n\r\n").encode()
        sig = _rsa_sign(sf, self.n, self.d)
        p7 = self.template[:-256] + sig
        out = io.BytesIO()
        w = zipfile.ZipFile(out, "w", zipfile.ZIP_STORED)
        for name in order:
            w.writestr(name, entries[name])
        w.writestr("META-INF/MANIFEST.MF", manifest)
        w.writestr("META-INF/CERT.SF", sf)
        w.writestr("META-INF/CERT.RSA", p7)
        w.close()
        return out.getvalue()
