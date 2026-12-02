#!/usr/bin/env python3
"""
Saqr Code license token tool (v0.1.89) · أداة تراخيص صقر كود

Mints the offline license tokens the app accepts on the paywall
("License token (SQ2.…)"). Since 0.1.89 tokens are signed with Ed25519:
the app carries only the PUBLIC key, so the APK can verify tokens but can
never mint them. Workflow after a Moyasar payment lands:

  1. Read the invoice: paid? (Moyasar dashboard or the app's merchant tools)
  2. Mint a token with the private signing seed (64 hex chars):

     SAQR_LICENSE_SIGNING_KEY=<64 hex> python3 scripts/license_tool.py \
         --tier pro --email user@example.com --order inv_abc123 --days 31

     lifetime:   --tier lifetime          (no --days)
     student:    --tier student --days 31

  3. Send the printed SQ2.… token to the customer; they paste it in
     Settings → Plans & licensing → "Activate token".

  New key pair:  python3 scripts/license_tool.py --genkey
  Public key:    python3 scripts/license_tool.py --pubkey   (from the seed)

SQ1 (HMAC) tokens are retired: the shared key had to ship inside the APK.
Licenses already activated with SQ1 stay active on the device.

Requires: python3 (stdlib only). Ed25519 below follows RFC 8032 §5.1
(reference arithmetic; not constant-time — run it on your own machine).
"""
import argparse
import base64
import hashlib
import json
import os
import secrets
import sys
import time

VERSION = "SQ2"
TIERS = {"pro", "student", "lifetime"}
MONTH_MS = 31 * 24 * 60 * 60 * 1000

# ---------------------------------------------------------------- Ed25519 (RFC 8032)
_P = 2 ** 255 - 19
_L = 2 ** 252 + 27742317777372353535851937790883648493
_D = (-121665 * pow(121666, _P - 2, _P)) % _P
_SQRT_M1 = pow(2, (_P - 1) // 4, _P)


def _sha512(b: bytes) -> bytes:
    return hashlib.sha512(b).digest()


def _add(a, b):
    x1, y1, z1, t1 = a
    x2, y2, z2, t2 = b
    A = (y1 - x1) * (y2 - x2) % _P
    B = (y1 + x1) * (y2 + x2) % _P
    C = 2 * t1 * t2 * _D % _P
    Dd = 2 * z1 * z2 % _P
    E, F, G, H = B - A, Dd - C, Dd + C, B + A
    return (E * F % _P, G * H % _P, F * G % _P, E * H % _P)


def _mul(s: int, pt):
    q = (0, 1, 1, 0)
    while s > 0:
        if s & 1:
            q = _add(q, pt)
        pt = _add(pt, pt)
        s >>= 1
    return q


def _equal(a, b) -> bool:
    x1, y1, z1, _ = a
    x2, y2, z2, _ = b
    return (x1 * z2 - x2 * z1) % _P == 0 and (y1 * z2 - y2 * z1) % _P == 0


def _recover_x(y: int, sign: int):
    if y >= _P:
        return None
    x2 = (y * y - 1) * pow(_D * y * y + 1, _P - 2, _P) % _P
    if x2 == 0:
        return None if sign else 0
    x = pow(x2, (_P + 3) // 8, _P)
    if (x * x - x2) % _P != 0:
        x = x * _SQRT_M1 % _P
    if (x * x - x2) % _P != 0:
        return None
    if (x & 1) != sign:
        x = _P - x
    return x


_GY = 4 * pow(5, _P - 2, _P) % _P
_GX = _recover_x(_GY, 0)
_G = (_GX, _GY, 1, _GX * _GY % _P)


def _compress(pt) -> bytes:
    x, y, z, _ = pt
    zi = pow(z, _P - 2, _P)
    x, y = x * zi % _P, y * zi % _P
    return int.to_bytes(y | ((x & 1) << 255), 32, "little")


def _decompress(s: bytes):
    if len(s) != 32:
        return None
    y = int.from_bytes(s, "little")
    sign = y >> 255
    y &= (1 << 255) - 1
    x = _recover_x(y, sign)
    if x is None:
        return None
    return (x, y, 1, x * y % _P)


def _expand(seed: bytes):
    if len(seed) != 32:
        raise ValueError("seed must be 32 bytes")
    h = _sha512(seed)
    a = int.from_bytes(h[:32], "little")
    a &= (1 << 254) - 8
    a |= 1 << 254
    return a, h[32:]


def ed25519_public(seed: bytes) -> bytes:
    a, _ = _expand(seed)
    return _compress(_mul(a, _G))


def ed25519_sign(seed: bytes, msg: bytes) -> bytes:
    a, prefix = _expand(seed)
    A = _compress(_mul(a, _G))
    r = int.from_bytes(_sha512(prefix + msg), "little") % _L
    R = _compress(_mul(r, _G))
    h = int.from_bytes(_sha512(R + A + msg), "little") % _L
    s = (r + h * a) % _L
    return R + int.to_bytes(s, 32, "little")


def ed25519_verify(public: bytes, msg: bytes, sig: bytes) -> bool:
    if len(public) != 32 or len(sig) != 64:
        return False
    A = _decompress(public)
    R = _decompress(sig[:32])
    if A is None or R is None:
        return False
    s = int.from_bytes(sig[32:], "little")
    if s >= _L:
        return False
    h = int.from_bytes(_sha512(sig[:32] + public + msg), "little") % _L
    return _equal(_mul(s, _G), _add(R, _mul(h, A)))


# ---------------------------------------------------------------- tokens
def b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).decode().rstrip("=")


def unb64url(text: str) -> bytes:
    return base64.urlsafe_b64decode(text + "=" * (-len(text) % 4))


def generate_seed() -> str:
    return secrets.token_hex(32)


def mint(tier: str, email, order: str, expires_at, seed: bytes) -> str:
    payload = {
        "v": 2,
        "tier": tier,
        "email": email,
        "order": order,
        "exp": expires_at,
        "iat": int(time.time() * 1000),
    }
    body = json.dumps(payload, separators=(",", ":"), ensure_ascii=False).encode()
    return f"{VERSION}.{b64url(body)}.{b64url(ed25519_sign(seed, body))}"


def verify(token: str, public: bytes) -> dict:
    parts = token.strip().split(".")
    if len(parts) != 3 or parts[0] != VERSION:
        raise ValueError("malformed")
    body = unb64url(parts[1])
    if not ed25519_verify(public, body, unb64url(parts[2])):
        raise ValueError("bad signature")
    payload = json.loads(body.decode())
    exp = payload.get("exp")
    if exp and time.time() * 1000 > exp:
        raise ValueError("expired")
    return payload


def _hex32(value: str, what: str) -> bytes:
    v = value.strip().lower()
    if len(v) != 64:
        sys.exit(f"{what} must be exactly 64 hex chars (32 bytes)")
    try:
        return bytes.fromhex(v)
    except ValueError:
        sys.exit(f"{what} is not hex")


def read_seed(args) -> bytes:
    seed_hex = args.key or os.environ.get("SAQR_LICENSE_SIGNING_KEY")
    if not seed_hex and os.path.exists("keystore.properties"):
        for line in open("keystore.properties"):
            if line.startswith("licenseSigningKey="):
                seed_hex = line.split("=", 1)[1].strip()
                break
    if not seed_hex:
        sys.exit("no signing key: pass --key, set SAQR_LICENSE_SIGNING_KEY, or keystore.properties → licenseSigningKey")
    return _hex32(seed_hex, "signing key")


def main() -> None:
    ap = argparse.ArgumentParser(description="Saqr Code license token tool (Ed25519, SQ2)")
    ap.add_argument("--tier", choices=sorted(TIERS), help="plan tier")
    ap.add_argument("--email", default=None, help="customer email (optional)")
    ap.add_argument("--order", default="manual", help="order/invoice id for your records")
    ap.add_argument("--days", type=int, default=None, help="validity in days (omit for lifetime)")
    ap.add_argument("--key", default=None, help="Ed25519 signing seed, 64 hex chars (else env/keystore.properties)")
    ap.add_argument("--genkey", action="store_true", help="generate a fresh key pair and exit")
    ap.add_argument("--pubkey", action="store_true", help="print the public key of the signing seed and exit")
    ap.add_argument("--verify", metavar="TOKEN", default=None, help="verify a token instead of minting")
    ap.add_argument("--public", default=None, help="public key (64 hex) for --verify; default derives it from the seed")
    args = ap.parse_args()

    if args.genkey:
        seed = generate_seed()
        pub = ed25519_public(bytes.fromhex(seed)).hex()
        print(f"licenseSigningKey={seed}")
        print(f"licensePublicKey={pub}")
        print("# keep licenseSigningKey secret (keystore.properties / vault); "
              "licensePublicKey goes into app/build.gradle.kts (it is public)", file=sys.stderr)
        return

    if args.verify:
        public = _hex32(args.public, "public key") if args.public else ed25519_public(read_seed(args))
        try:
            print(json.dumps(verify(args.verify, public), indent=2, ensure_ascii=False))
        except Exception as e:
            sys.exit(f"INVALID: {e}")
        return

    seed = read_seed(args)
    if args.pubkey:
        print(ed25519_public(seed).hex())
        return

    if not args.tier:
        sys.exit("--tier is required")
    expires = int(time.time() * 1000) + args.days * 24 * 60 * 60 * 1000 if args.days else None
    if args.tier == "lifetime" and expires:
        sys.exit("lifetime tokens take no --days")
    if args.tier in ("pro", "student") and not expires:
        expires = int(time.time() * 1000) + MONTH_MS  # default: one month
    token = mint(args.tier, args.email, args.order, expires, seed)
    print(token)
    print(f"# tier={args.tier} email={args.email or '-'} order={args.order} exp={expires}", file=sys.stderr)


if __name__ == "__main__":
    main()
