"""Cliente REST do Discord (token de bot ou de conta). Sem gateway: so envia mensagens."""
import json, re, random, time, threading, urllib.error, urllib.request

API = "https://discord.com/api/v10"
UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
MAX_LEN = 2000
PREFERRED = ("general", "geral", "chat", "lobby", "bate-papo", "divulgacao", "divulgação", "promo", "shill", "main")


class DiscordError(Exception):
    def __init__(self, msg, code=0):
        super().__init__(msg)
        self.code = code


def _req(method, path, auth, body=None, timeout=20):
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(API + path, data=data, method=method)
    req.add_header("Authorization", auth)
    req.add_header("User-Agent", UA)
    if data is not None:
        req.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            raw = r.read().decode("utf-8", "replace")
            try:
                return r.status, (json.loads(raw) if raw else {})
            except Exception:
                return r.status, {"message": raw[:200]}
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        try:
            j = json.loads(raw)
        except Exception:
            j = {"message": raw[:200]}
        return e.code, j
    except Exception as e:
        return 0, {"message": "Sem ligacao ao Discord: " + str(e)}


def _err(code, j):
    msg = (j or {}).get("message") or "Erro"
    if code == 401:
        msg = "Token invalido"
    elif code == 403:
        msg = "Sem permissao"
    elif code == 404:
        msg = "Canal ou servidor nao encontrado"
    elif code == 429:
        msg = "Limite de mensagens"
    elif code >= 500:
        msg = "Discord com erro"
    return "%s (%s)" % (msg, code) if code else msg


def clean_token(t):
    t = str(t or "").strip()
    if t.lower().startswith("bot "):
        t = t[4:].strip()
    return t


def auth_of(cfg):
    tok = str(cfg.get("token") or "")
    return ("Bot " + tok) if cfg.get("type") == "bot" else tok


def split_variants(text, limit=MAX_LEN):
    """Separa mensagens por linhas --- e devolve a lista (sem vazios)."""
    parts = re.split(r"(?m)^\s*-{3,}\s*$", str(text or ""))
    out = []
    for p in parts:
        p = p.strip()
        if p:
            out.append(p[:limit])
    return out


def identify(token):
    tok = clean_token(token)
    if not tok:
        raise DiscordError("Token vazio.")
    code, j = _req("GET", "/users/@me", "Bot " + tok)
    if code == 200 and isinstance(j, dict) and j.get("id"):
        return "bot", tok, j
    code2, j2 = _req("GET", "/users/@me", tok)
    if code2 == 200 and isinstance(j2, dict) and j2.get("id"):
        return "user", tok, j2
    if code2 == 0 or code == 0:
        raise DiscordError(_err(code2 or code, j2 or j))
    raise DiscordError("Token invalido.")


def me(cfg):
    code, j = _req("GET", "/users/@me", auth_of(cfg))
    if code != 200:
        raise DiscordError(_err(code, j), code)
    return j


def guilds(cfg):
    code, j = _req("GET", "/users/@me/guilds?with_counts=true", auth_of(cfg))
    if code != 200 or not isinstance(j, list):
        raise DiscordError(_err(code, j), code)
    out = []
    for g in j:
        out.append({
            "id": g.get("id"), "name": g.get("name", "?"),
            "icon": g.get("icon") or "", "members": g.get("approximate_member_count") or 0,
            "owner": bool(g.get("owner")),
        })
    out.sort(key=lambda x: str(x["name"]).lower())
    return out


def bot_invite(cfg):
    if cfg.get("type") != "bot":
        return ""
    code, j = _req("GET", "/oauth2/applications/@me", auth_of(cfg))
    if code != 200 or not j.get("id"):
        return ""
    return "https://discord.com/oauth2/authorize?client_id=%s&permissions=3072&scope=bot" % j["id"]


def invite_code(text):
    s = str(text or "").strip()
    m = re.search(r"discord(?:app)?\.com/invite/([A-Za-z0-9-]+)", s)
    if m:
        return m.group(1)
    m = re.search(r"discord\.gg/([A-Za-z0-9-]+)", s)
    if m:
        return m.group(1)
    s = s.strip("/").split("/")[-1].split("?")[0]
    return s if re.fullmatch(r"[A-Za-z0-9-]{2,32}", s or "") else ""


def accept_invite(cfg, invite):
    code = invite_code(invite)
    if not code:
        raise DiscordError("Convite invalido.")
    if cfg.get("type") == "bot":
        raise DiscordError("Token de bot nao entra por convite. Usa o link 'Convidar bot'.")
    c, j = _req("POST", "/invites/" + code, auth_of(cfg), body={})
    if c >= 400 or c == 0:
        raise DiscordError(_err(c, j), c)
    return j if isinstance(j, dict) else {}


def get_channels(cfg, guild_id):
    code, j = _req("GET", "/guilds/%s/channels" % guild_id, auth_of(cfg))
    if code != 200 or not isinstance(j, list):
        raise DiscordError(_err(code, j), code)
    out = [c for c in j if c.get("type") in (0, 5) and c.get("id")]
    out.sort(key=lambda c: (c.get("position", 0), str(c.get("name", ""))))
    return [{"id": c["id"], "name": c.get("name", "canal"), "pos": c.get("position", 0)} for c in out]


def pick_channel(chans):
    """Escolhe o canal principal do servidor (general/geral/chat...), senao o primeiro."""
    if not chans:
        return None
    for c in chans:
        if str(c.get("name", "")).lower() in PREFERRED:
            return c
    for c in chans:
        nm = str(c.get("name", "")).lower()
        if any(p in nm for p in PREFERRED):
            return c
    return chans[0]


def send_message(cfg, channel_id, content, retries=4):
    auth = auth_of(cfg)
    last = DiscordError("Erro")
    for attempt in range(retries):
        code, j = _req("POST", "/channels/%s/messages" % channel_id, auth, {"content": content[:MAX_LEN]})
        if code in (200, 201):
            return j
        last = DiscordError(_err(code, j), code)
        if code == 429:
            try:
                wait = float((j or {}).get("retry_after", 1)) + 0.3
            except Exception:
                wait = 2.0
            time.sleep(min(max(wait, 0.5), 30))
            continue
        if code == 0 or code >= 500:
            time.sleep(1.5 * (attempt + 1))
            continue
        break
    raise last


class Broadcaster:
    def __init__(self):
        self.lock = threading.Lock()
        self.stop_ev = threading.Event()
        self.job = self._fresh(False)

    def _fresh(self, running):
        return {"running": running, "total": 0, "done": 0, "sent": 0, "failed": 0,
                "guilds": 0, "guilds_total": 0, "log": [],
                "started": time.time() if running else 0, "finished": 0, "error": "", "mode": "one", "dmin": 2.0, "dmax": 2.0}

    def snapshot(self):
        with self.lock:
            j = dict(self.job, log=list(self.job["log"]))
        if j["started"]:
            end = j["finished"] if j["finished"] else time.time()
            j["elapsed"] = max(0, int(end - j["started"]))
        else:
            j["elapsed"] = 0
        return j

    def _log(self, text):
        with self.lock:
            self.job["log"].append(time.strftime("%H:%M:%S ") + text)
            if len(self.job["log"]) > 500:
                del self.job["log"][:-500]

    def stop(self):
        self.stop_ev.set()

    def start(self, targets, variants, delay, mode="one"):
        if isinstance(variants, str):
            variants = split_variants(variants)
        if not variants:
            raise DiscordError("Mensagem vazia.")
        mode = "all" if mode == "all" else "one"
        with self.lock:
            if self.job.get("running"):
                raise DiscordError("Ja ha um envio em curso.")
            self.stop_ev.clear()
            self.job = self._fresh(True)
            self.job["mode"] = mode
            self.job["guilds_total"] = len(targets)
        try:
            dmin, dmax = delay
        except Exception:
            dmin = dmax = delay
        dmin = max(0.5, min(float(dmin), 60))
        dmax = max(dmin, min(float(dmax), 60))
        self.job["dmin"], self.job["dmax"] = dmin, dmax
        threading.Thread(target=self._run, args=(targets, variants, dmin, dmax, mode), daemon=True).start()

    def _run(self, targets, variants, dmin, dmax, mode):
        try:
            modo = "1 canal por servidor" if mode == "one" else "todos os canais"
            nacc = len(set(a.get("id", "") for g in targets for a in (g.get("accounts") or [])))
            self._log("Inicio: %d servidor(es), %d conta(s), %d mensagem(ns), %s." % (len(targets), nacc, len(variants), modo))
            chans = []
            for idx, g in enumerate(targets):
                if self.stop_ev.is_set():
                    break
                gname = g.get("name", g.get("id", "?"))
                accs = g.get("accounts") or []
                if not accs:
                    with self.lock:
                        self.job["guilds"] += 1
                    continue
                rot = idx % len(accs)
                cs, err, used = None, None, None
                for a in accs[rot:] + accs[:rot]:
                    try:
                        cs = get_channels(a, g["id"])
                        used = a
                        break
                    except DiscordError as e:
                        err = e
                if cs is None:
                    self._log("x %s: %s" % (gname, err))
                    with self.lock:
                        self.job["guilds"] += 1
                    continue
                if not cs:
                    self._log("- %s: sem canais de texto (%s)" % (gname, used.get("label", "conta")))
                chosen = g.get("channels") or []
                if chosen:
                    sel = [c for c in cs if c["id"] in chosen]
                    if sel:
                        for c in sel:
                            chans.append((gname, c, used))
                    elif mode == "one":
                        chans.append((gname, pick_channel(cs), used))
                    else:
                        for c in cs:
                            chans.append((gname, c, used))
                elif mode == "one":
                    chans.append((gname, pick_channel(cs), used))
                else:
                    for c in cs:
                        chans.append((gname, c, used))
                with self.lock:
                    self.job["guilds"] += 1
                    self.job["total"] = len(chans)
            with self.lock:
                self.job["total"] = len(chans)
            if not chans:
                self._log("Nenhum canal para enviar.")
            last = -1
            for i, (gname, c, acc) in enumerate(chans):
                if self.stop_ev.is_set():
                    self._log("Parado.")
                    break
                if len(variants) == 1:
                    msg = variants[0]
                else:
                    k = random.randrange(len(variants))
                    if k == last:
                        k = (k + 1) % len(variants)
                    last = k
                    msg = variants[k]
                try:
                    send_message(acc, c["id"], msg)
                    with self.lock:
                        self.job["done"] += 1
                        self.job["sent"] += 1
                    self._log("OK #%s - %s (%s)" % (c["name"], gname, acc.get("label", "conta")))
                except DiscordError as e:
                    with self.lock:
                        self.job["done"] += 1
                        self.job["failed"] += 1
                    self._log("x #%s - %s (%s): %s" % (c["name"], gname, acc.get("label", "conta"), e))
                if i < len(chans) - 1 and not self.stop_ev.is_set():
                    time.sleep(random.uniform(dmin, dmax) + random.uniform(0, 0.4))
        except Exception as e:
            with self.lock:
                self.job["error"] = str(e)
            self._log("Erro: %s" % e)
        finally:
            with self.lock:
                self.job["running"] = False
                self.job["finished"] = time.time()
                el = int(self.job["finished"] - self.job["started"]) if self.job["started"] else 0
                sn, fl = self.job["sent"], self.job["failed"]
            self._log("Fim: %d enviadas, %d falhas, %ds." % (sn, fl, el))


BROADCAST = Broadcaster()
