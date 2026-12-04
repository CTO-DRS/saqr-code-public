package com.ctodrs.saqrcode.services.cloud

import java.util.Base64
import org.json.JSONObject

/**
 * v0.2.14 · the cloud machine's own helper: a small Python program the app installs once per machine (in
 * `~/.saqr/`) and calls through the proxy's existing exec route. It is how the cloud computer became real without a
 * proxy redeploy (the proxy has only fixed routes: open, zip, exec, cu/start · screenshot · look · click · type · key):
 *
 *  - `frame`: grab the screen with Pillow, encode JPEG/WebP at a quality and scale, shrink until it fits the reply;
 *  - `pointer`: XTest pointer moves, button down/up and wheel notches (libXtst from the image, no xdotool needed);
 *  - `res`: xrandr modes on the Xvfb screen (bounded by its maximum framebuffer);
 *  - `ls` / `prep` / `get` / `put`: list the home folder, prepare a download (gzipped when smaller), read it in
 *    slices, and assemble an upload from pieces with a SHA-256 check (paths never leave the home folder);
 *  - `pack` / `unpack`: the home folder's visible files to and from ~/.saqr (turn off and keep files);
 *  - `freeze` / `thaw`: SIGSTOP / SIGCONT the desktop's processes (Xvfb, x11vnc, websockify and every process on
 *    display :0) so an idle machine uses no CPU and keeps its exact state; `ping`; `caps`.
 *
 * Verified on a live machine of the free tier on 2026-12-04 (Pillow 13 with WebP, libXtst, xrandr, Xvfb 1024×768
 * max). Arguments travel as base64 JSON, so file names with spaces or quotes are safe. The proxy's exec runs the
 * command through a shell that expands `$` first, so nothing here uses `$`.
 */
class MachineAgent(private val sb: CloudSandbox) {

    data class Caps(
        val version: String, val pil: Boolean, val webp: Boolean, val xtest: Boolean, val xrandr: Boolean,
        val w: Int, val h: Int, val maxW: Int, val maxH: Int, val frozen: Boolean,
        /** Native routes the proxy itself reports (GET /s/:id/caps); empty on today's proxy. */
        val proxyRoutes: Set<String> = emptySet(),
    ) {
        val realFrames get() = pil
        val realPointer get() = xtest
        val resolution get() = xrandr && maxW > 0 && maxH > 0
        /** A provider-level stop/start (saves the provider's machine time) when the proxy has it; else freeze. */
        val pauseKind get() = when { "stop" in proxyRoutes && "start" in proxyRoutes -> Pause.PROVIDER; else -> Pause.FREEZE }
    }

    enum class Pause { PROVIDER, FREEZE }

    /** One grabbed frame: the image bytes, the real screen size it came from, and how it was encoded. */
    class Frame(val bytes: ByteArray, val screenW: Int, val screenH: Int, val format: String, val quality: Int, val w: Int, val h: Int)

    private var installed = false

    /** Runs the helper with [args]; installs it first when missing (once per machine). Null = no reply. */
    suspend fun call(args: List<String>, timeoutSec: Int = 60): String? {
        if (!installed) install()
        var out = sb.exec(command(args), timeoutSec).output.trim()
        if (out == NO_HELPER) { installed = false; install(); out = sb.exec(command(args), timeoutSec).output.trim() }
        return out.ifBlank { null }
    }

    private suspend fun install() {
        val r = sb.exec(installCommand(), 60)
        if (!r.output.contains("SAQR_OK")) throw CloudException("Could not set up the machine helper.")
        installed = true
    }

    suspend fun caps(proxyRoutes: Set<String> = emptySet()): Caps? = call(listOf("caps"), 30)?.let { parseCaps(it, proxyRoutes) }

    suspend fun frame(format: String, quality: Int, scale: Float, budget: Int): Frame? =
        call(listOf("frame", format, quality.toString(), String.format(java.util.Locale.ROOT, "%.2f", scale), budget.toString()), 30)?.let { parseFrame(it) }

    suspend fun pointer(spec: String): Boolean = call(listOf("pointer", spec), 30)?.let { json(it)?.optBoolean("ok") } == true

    /** Sets the desktop size; returns the size the machine reports afterwards, or null. */
    suspend fun resolution(w: Int, h: Int): Pair<Int, Int>? = call(listOf("res", w.toString(), h.toString()), 30)
        ?.let { json(it) }?.takeIf { it.optInt("w") > 0 }?.let { it.optInt("w") to it.optInt("h") }

    suspend fun list(dir: String): JSONObject? = call(listOf("ls", dir), 30)?.let { json(it) }
    suspend fun prepare(path: String): JSONObject? = call(listOf("prep", path), 120)?.let { json(it) }
    suspend fun slice(key: String, offset: Long, length: Int): ByteArray? = call(listOf("get", key, offset.toString(), length.toString()), 60)?.let { parseChunk(it) }
    suspend fun putPiece(dest: String, index: Int, last: Boolean, sha: String): JSONObject? =
        call(listOf("put", dest, index.toString(), if (last) "1" else "0", sha), 120)?.let { json(it) }
    suspend fun freeze(on: Boolean): Boolean = call(listOf(if (on) "freeze" else "thaw"), 30)?.let { json(it)?.optBoolean("ok") } == true
    suspend fun ping(): Boolean = call(listOf("ping"), 15) == "pong"
    /** Packs the home folder's visible files into ~/.saqr/park.tgz (refused above [limit] bytes); its size, or null. */
    suspend fun pack(limit: Long): Long? = call(listOf("pack", limit.toString()), 600)?.let { json(it) }?.optLong("size")
    /** Unpacks ~/.saqr/park-in.tgz into the home folder (the tar "data" filter keeps it inside home). */
    suspend fun unpack(): Boolean = call(listOf("unpack"), 600)?.let { json(it)?.optBoolean("ok") } == true

    companion object {
        const val VERSION = "1"
        const val NO_HELPER = "SAQR_NOHELPER"
        private const val FILE = "~/.saqr/sx$VERSION.py"

        /** The helper call: base64 JSON arguments, and a marker when the helper is not on this machine (yet). */
        fun command(args: List<String>): String {
            val a = Base64.getEncoder().encodeToString(org.json.JSONArray(args).toString().toByteArray())
            return "if [ -f $FILE ]; then python3 $FILE --j $a; else echo $NO_HELPER; fi"
        }

        fun installCommand(): String =
            "mkdir -p ~/.saqr && echo ${Base64.getEncoder().encodeToString(SCRIPT.toByteArray())} | base64 -d > $FILE && echo SAQR_OK"

        fun json(s: String): JSONObject? = runCatching { JSONObject(s.trim()) }.getOrNull()?.takeIf { !it.has("error") }

        /** The helper's error code ("outside_home", "checksum", …) or null when the reply is not an error. */
        fun error(s: String?): String? = s?.let { runCatching { JSONObject(it.trim()) }.getOrNull() }?.optString("error")?.ifBlank { null }

        fun parseCaps(s: String, proxyRoutes: Set<String> = emptySet()): Caps? {
            val j = json(s) ?: return null
            if (!j.has("v")) return null
            return Caps(
                j.optString("v"), j.optBoolean("pil"), j.optBoolean("webp"), j.optBoolean("xtest"), j.optBoolean("xrandr"),
                j.optInt("w"), j.optInt("h"), j.optInt("maxW"), j.optInt("maxH"), j.optBoolean("frozen"), proxyRoutes,
            )
        }

        /** "F <screenW> <screenH> <fmt> <q> <w> <h> <base64>" → a [Frame] (bytes checked to be an image), or null. */
        fun parseFrame(s: String): Frame? {
            val p = s.trim().split(' ')
            if (p.size != 8 || p[0] != "F") return null
            val bytes = runCatching { Base64.getDecoder().decode(p[7]) }.getOrNull() ?: return null
            if (!isImage(bytes)) return null
            return Frame(bytes, p[1].toIntOrNull() ?: return null, p[2].toIntOrNull() ?: return null, p[3], p[4].toIntOrNull() ?: 0,
                p[5].toIntOrNull() ?: 0, p[6].toIntOrNull() ?: 0)
        }

        /** "C <n> <base64>" → exactly n bytes, or null. */
        fun parseChunk(s: String): ByteArray? {
            val p = s.trim().split(' ')
            if (p.isEmpty() || p[0] != "C") return null
            val n = p.getOrNull(1)?.toIntOrNull() ?: return null
            val b = if (n == 0) ByteArray(0) else runCatching { Base64.getDecoder().decode(p.getOrNull(2) ?: "") }.getOrNull() ?: return null
            return b.takeIf { it.size == n }
        }

        fun isImage(b: ByteArray): Boolean {
            val png = b.size > 8 && b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte()
            val jpg = b.size > 3 && b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte()
            val webp = b.size > 12 && String(b, 0, 4, Charsets.US_ASCII) == "RIFF" && String(b, 8, 4, Charsets.US_ASCII) == "WEBP"
            return png || jpg || webp
        }

        /** The helper itself (Python 3, stdlib + Pillow + libX11/libXtst through ctypes). */
        val SCRIPT: String = """
import sys, os, io, json, base64, ctypes, subprocess, hashlib, gzip, time, signal
V = "1"
HOME = os.path.expanduser("~")
D = ":0"
os.environ["DISPLAY"] = D
def out(o): sys.stdout.write(o if isinstance(o, str) else json.dumps(o, separators=(",", ":"))); sys.stdout.flush()
def xlib():
    x = ctypes.cdll.LoadLibrary("libX11.so.6"); t = ctypes.cdll.LoadLibrary("libXtst.so.6")
    x.XOpenDisplay.restype = ctypes.c_void_p
    d = x.XOpenDisplay(D.encode())
    if not d: raise SystemExit(out({"error": "no_display"}))
    return x, t, ctypes.c_void_p(d)
def screen():
    try:
        r = subprocess.run(["xdpyinfo"], capture_output=True, text=True, timeout=5).stdout
        for l in r.splitlines():
            if "dimensions:" in l:
                w, h = l.split()[1].split("x"); return int(w), int(h)
    except Exception: pass
    return 0, 0
def maxsize():
    try:
        r = subprocess.run(["xrandr"], capture_output=True, text=True, timeout=5).stdout.splitlines()[0]
        m = r.split("maximum")[1].split(",")[0].strip().split(" x ")
        return int(m[0]), int(m[1])
    except Exception: return 0, 0
def frozen(): return os.path.exists("/tmp/.saqr-frozen")
def caps():
    c = {"v": V, "pil": False, "webp": False, "xtest": False, "xrandr": bool(subprocess.run("command -v xrandr", shell=True, capture_output=True).stdout)}
    try:
        from PIL import features; c["pil"] = True; c["webp"] = bool(features.check("webp"))
    except Exception: pass
    try: ctypes.cdll.LoadLibrary("libXtst.so.6"); c["xtest"] = True
    except Exception: pass
    w, h = screen(); mw, mh = maxsize()
    c.update(w=w, h=h, maxW=mw or w, maxH=mh or h, frozen=frozen(), home=HOME)
    out(c)
def frame(fmt, q, scale, budget):
    from PIL import ImageGrab
    im = ImageGrab.grab(xdisplay=D).convert("RGB"); w, h = im.size
    fmt = "WEBP" if fmt == "webp" else ("PNG" if fmt == "png" else "JPEG")
    q = max(10, min(95, q)); scale = max(0.2, min(1.0, scale))
    for _ in range(8):
        i = im if scale >= 0.999 else im.resize((max(1, int(w * scale)), max(1, int(h * scale))))
        b = io.BytesIO(); i.save(b, fmt, **({} if fmt == "PNG" else {"quality": q})); data = b.getvalue()
        if len(data) <= budget or (q <= 20 and scale <= 0.35): break
        if fmt == "PNG": fmt = "JPEG"
        elif q > 30: q = int(q * 0.7)
        else: scale = scale * 0.8
    out("F %d %d %s %d %d %d %s" % (w, h, fmt.lower(), q, i.size[0], i.size[1], base64.b64encode(data).decode()))
def pointer(spec):
    x, t, d = xlib()
    for op in [s.strip() for s in spec.split(";") if s.strip()]:
        p = op.split(); k = p[0]
        if k == "m": t.XTestFakeMotionEvent(d, -1, int(p[1]), int(p[2]), 0)
        elif k == "d": t.XTestFakeButtonEvent(d, int(p[1]), 1, 0)
        elif k == "u": t.XTestFakeButtonEvent(d, int(p[1]), 0, 0)
        elif k == "w":
            dx, dy = int(p[1]), int(p[2])
            for b, n in ((5 if dy > 0 else 4, abs(dy)), (7 if dx > 0 else 6, abs(dx))):
                for _ in range(min(n, 30)): t.XTestFakeButtonEvent(d, b, 1, 0); t.XTestFakeButtonEvent(d, b, 0, 0); x.XFlush(d); time.sleep(0.008)
        elif k == "s": time.sleep(min(int(p[1]), 500) / 1000.0)
        x.XFlush(d)
    x.XSync(d, 0); out({"ok": True})
def res(w, h):
    mw, mh = maxsize(); w = max(320, min(w, mw)); h = max(240, min(h, mh)); w -= w % 8; h -= h % 8
    name = "saqr_%dx%d" % (w, h)
    have = subprocess.run(["xrandr"], capture_output=True, text=True).stdout
    if name not in have:
        subprocess.run(["xrandr", "--newmode", name, "0", str(w), str(w), str(w), str(w), str(h), str(h), str(h), str(h)], capture_output=True)
        subprocess.run(["xrandr", "--addmode", "screen", name], capture_output=True)
    mode = "%dx%d" % (mw, mh) if (w, h) == (mw, mh) else name
    r = subprocess.run(["xrandr", "--output", "screen", "--mode", mode], capture_output=True, text=True)
    sw, sh = screen(); out({"ok": r.returncode == 0 and (sw, sh) == (w, h), "w": sw, "h": sh, "err": r.stderr.strip()[:200]})
def safe(p):
    p = os.path.realpath(os.path.join(HOME, p.lstrip("/")) if not p.startswith(HOME) else p)
    if p != HOME and not p.startswith(HOME + "/"): raise SystemExit(out({"error": "outside_home"}))
    return p
def ls(p):
    p = safe(p); items = []
    try:
        for n in sorted(os.listdir(p))[:500]:
            f = os.path.join(p, n)
            try: st = os.stat(f); items.append({"n": n, "d": os.path.isdir(f), "s": st.st_size, "t": int(st.st_mtime)})
            except Exception: pass
    except Exception as e: raise SystemExit(out({"error": "cannot_list", "detail": str(e)[:120]}))
    out({"path": os.path.relpath(p, HOME) if p != HOME else "", "items": items})
def prep(p):
    p = safe(p)
    if not os.path.isfile(p): raise SystemExit(out({"error": "not_a_file"}))
    raw = open(p, "rb").read(); g = gzip.compress(raw, 6)
    os.makedirs("/tmp/saqr-dl", exist_ok=True)
    key = hashlib.sha1(p.encode()).hexdigest()[:16]; z = len(g) < len(raw) * 0.9
    open("/tmp/saqr-dl/" + key, "wb").write(g if z else raw)
    out({"key": key, "size": len(raw), "wire": len(g) if z else len(raw), "gz": z, "sha": hashlib.sha256(raw).hexdigest()})
def get(key, off, n):
    with open("/tmp/saqr-dl/" + "".join(ch for ch in key if ch.isalnum()), "rb") as f: f.seek(off); b = f.read(n)
    out("C %d %s" % (len(b), base64.b64encode(b).decode()))
def put(dest, part, last, sha):
    import zipfile
    dest = safe(dest); os.makedirs(os.path.dirname(dest), exist_ok=True)
    with zipfile.ZipFile("/tmp/snap.zip") as z: b = z.read("chunk")
    tmp = dest + ".saqr-part"
    with open(tmp, "wb" if part == 0 else "ab") as f: f.write(b)
    if last:
        if sha and hashlib.sha256(open(tmp, "rb").read()).hexdigest() != sha: os.remove(tmp); raise SystemExit(out({"error": "checksum"}))
        os.replace(tmp, dest)
    out({"ok": True, "size": os.path.getsize(dest if last else tmp)})
GUI = ("Xvfb", "x11vnc", "websockify")
def procs():
    me = {os.getpid(), os.getppid()}; r = []
    for pid in os.listdir("/proc"):
        if not pid.isdigit() or int(pid) in me: continue
        try:
            comm = open("/proc/%s/comm" % pid).read().strip()
            env = open("/proc/%s/environ" % pid, "rb").read()
            if comm.startswith("daytona") or comm in ("bash", "sh", "zsh", "python3"): continue
            if comm in GUI or b"DISPLAY=:0" in env: r.append(int(pid))
        except Exception: pass
    return r
def freeze(on):
    n = 0
    for pid in procs():
        try: os.kill(pid, signal.SIGSTOP if on else signal.SIGCONT); n += 1
        except Exception: pass
    if on: open("/tmp/.saqr-frozen", "w").write(str(int(time.time())))
    elif frozen(): os.remove("/tmp/.saqr-frozen")
    out({"ok": True, "frozen": on, "procs": n})
def pack(limit):
    import tarfile
    d = os.path.join(HOME, ".saqr"); os.makedirs(d, exist_ok=True); dst = os.path.join(d, "park.tgz")
    names = [n for n in sorted(os.listdir(HOME)) if not n.startswith(".")]
    with tarfile.open(dst, "w:gz") as t:
        for n in names: t.add(os.path.join(HOME, n), arcname=n)
    size = os.path.getsize(dst)
    if size > limit: os.remove(dst); raise SystemExit(out({"error": "too_big", "size": size}))
    out({"ok": True, "size": size, "items": names})
def unpack():
    import tarfile
    src = os.path.join(HOME, ".saqr", "park-in.tgz")
    with tarfile.open(src, "r:gz") as t:
        try: t.extractall(HOME, filter="data")
        except TypeError: t.extractall(HOME)
    os.remove(src); out({"ok": True})
a = sys.argv[1:]
if a and a[0] == "--j": a = json.loads(base64.b64decode(a[1]).decode())
c = a[0] if a else "caps"
if c == "caps": caps()
elif c == "ping": out("pong")
elif c == "frame": frame(a[1], int(a[2]), float(a[3]), int(a[4]))
elif c == "pointer": pointer(" ".join(a[1:]))
elif c == "res": res(int(a[1]), int(a[2]))
elif c == "ls": ls(a[1] if len(a) > 1 else "")
elif c == "prep": prep(a[1])
elif c == "get": get(a[1], int(a[2]), int(a[3]))
elif c == "put": put(a[1], int(a[2]), a[3] == "1", a[4] if len(a) > 4 else "")
elif c == "pack": pack(int(a[1]))
elif c == "unpack": unpack()
elif c == "freeze": freeze(True)
elif c == "thaw": freeze(False)
else: out({"error": "unknown"})
""".trimIndent()
    }
}
