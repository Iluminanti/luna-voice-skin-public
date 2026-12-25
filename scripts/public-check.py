"""Read-only checks for tracked public sources. Never print matched content."""
from pathlib import Path
from urllib.parse import unquote, urljoin, urlsplit
import concurrent.futures
import html
import posixpath
import re
import subprocess
import sys

PUBLIC = {"iluminanti", "lcars-dashboard-public", "luna-voice-skin-public"}
HOSTS = {"github.com", "raw.githubusercontent.com", "iluminanti.github.io",
         "kiosksatellite.com", "khs.agency", "www.knowhowsolutions.cz", "creativecommons.org", "www.thelcars.com",
         "community.home-assistant.io", "lcards.unimatrix01.ca"}
RULES = {
    "local path": r"(?i)(?:/(?:Users|home)/[^/\s]+/|[A-Z]:[\\/]Users[\\/]|file:[/]/|/private/var/folders[/])",
    "private endpoint": r"(?i)https?://(?:localhost|127\.|10\.|192\.168\.|172\.(?:1[6-9]|2\d|3[01])\.|[\w.-]+\.local\b)",
    "credential": r"(?i)(?:gh[pousr]_[a-z0-9]{30,}|github_pat_\w{40,}|AKIA[A-Z0-9]{16}|eyJ[\w-]{15,}\.[\w-]{12,}\.[\w-]+|-----BEGIN [A-Z ]*PRIVATE KEY-----|https?://[^/\s]+:[^/\s]+@|bearer\s+[\w.-]{16,}|(?:password|access_token|api[_-]?key|client_secret)[\"']?\s*[:=]\s*[\"']?[\w.-]{8,})",
    "household identifier": r"(?i)\b(?:person|device_tracker)\.[a-z0-9_]+\b|\b(?:latitude|longitude)[\"']?\s*[:=]\s*-?\d+\.\d{4,}",
}
LINK = re.compile(r"""\]\(<?([^\s)>]+)>?(?:\s+"[^"]*")?\)|(?:src|href)=["']([^"']+)["']|^\s*\[[^\]]+\]:\s*<?([^\s>]+)""", re.I)
files = set(subprocess.check_output(["git","ls-files","-z"]).decode().strip("\0").split("\0"))
errors, urls, docs = [], {}, {}


def fail(path, line, reason):
    errors.append(f"{path!r}:{line} {reason}")


def anchors(text):
    ids = set(re.findall(r'(?:id|name)=["\']([^"\']+)', text))
    for title in re.findall(r"^#+\s+(.+)$", text, re.M):
        slug = re.sub(r"[^\w -]", "", title.lower()).replace(" ", "-")
        ids.add(slug)
    return ids


for path in sorted(files):
    p = Path(path)
    if p.is_symlink() or p.name in {".env", "secrets.yaml", "id_rsa"} or p.suffix in {".pem",".key",".p12"}:
        fail(path, 0, "review sensitive file or symlink")
        continue
    raw = p.read_bytes()
    if b"\0" in raw:
        continue
    text = raw.decode("utf-8", errors="replace")
    if p.suffix in {".md", ".html", ".svg"}:
        docs[path] = text
    for i, line in enumerate(text.splitlines(), 1):
        decoded = unquote(unquote(html.unescape(line))).replace("\\/", "/")
        for reason, pattern in RULES.items():
            if re.search(pattern, decoded):
                fail(path, i, reason)
        for repo in re.findall(r"(?i)(?:\biluminanti/|iluminanti\.github\.io/)([\w.-]+)", decoded):
            if repo.lower().removesuffix(".git") not in PUBLIC:
                fail(path, i, "unapproved repository reference")

count = 0
for path, text in docs.items():
    fenced = False
    for i, line in enumerate(text.splitlines(), 1):
        if line.strip().startswith(("```", "~~~")):
            fenced = not fenced
        if fenced:
            continue
        for match in LINK.finditer(line):
            url = html.unescape(next(x for x in match.groups() if x))
            u = urlsplit(url)
            count += 1
            if u.scheme or u.netloc:
                if u.scheme == "mailto" or url.startswith("data:image/png;base64,"):
                    continue
                if u.scheme != "https" or u.netloc.lower() not in HOSTS:
                    fail(path, i, "review external destination")
                else:
                    urls.setdefault(url.split("#")[0], (path, i))
                continue
            target = posixpath.normpath(posixpath.join(posixpath.dirname(path), unquote(u.path))) if u.path else path
            if target not in files and not any(f.startswith(target + "/") for f in files):
                fail(path, i, "missing relative target")
            elif u.fragment and target in docs and unquote(u.fragment) not in anchors(docs[target]):
                fail(path, i, "missing anchor")


def online(url):
    # No credentials, arbitrary redirect following or response body in logs.
    path, line = urls[url]
    for _ in range(5):
        if urlsplit(url).netloc.lower() not in HOSTS or urlsplit(url).scheme != "https":
            print(f"WARNING {path!r}:{line} redirect outside approved hosts")
            return
        r = subprocess.run(["curl","-q","-s","--max-time","15","--proto","=https",
                            "-o","/dev/null","-w","%{http_code} %{redirect_url}",url],
                           capture_output=True,text=True)
        code, _, redirect = r.stdout.partition(" ")
        if r.returncode or not code.startswith("3") or not redirect:
            break
        url = urljoin(url, redirect)
    else:
        fail(path, line, "redirect loop or too many hops")
        return
    if code in {"404", "410"}:
        fail(path, line, f"HTTP {code}")
    elif r.returncode or not code.startswith(("2","3")):
        print(f"WARNING {path!r}:{line} HTTP {code or 'unverified'}")


if "--online" in sys.argv and not errors:
    with concurrent.futures.ThreadPoolExecutor(4) as pool:
        list(pool.map(online, urls))
print(f"{len(files)} tracked files, {count} links, {len(urls)} external targets, {len(errors)} findings")
for error in errors:
    print(error)
sys.exit(bool(errors))
