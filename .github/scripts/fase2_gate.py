import base64
import json
import os
import sys
import urllib.error
import urllib.request

REPO = "ShinigamiAppUi/aniLovers-frontend"
BRANCH = "fase2/gate-countdown"
MARKER = "[fase2-gate]"
PATH = "app/src/main/java/app/anilovers/media/anime/MpvPlayerActivity.kt"
API = "https://api.github.com"
TOKEN = os.environ["GITHUB_TOKEN"]


def call(method, path, payload=None):
    data = None if payload is None else json.dumps(payload).encode()
    req = urllib.request.Request(
        API + path,
        data=data,
        method=method,
        headers={
            "Authorization": "Bearer " + TOKEN,
            "Accept": "application/vnd.github+json",
            "X-GitHub-Api-Version": "2022-11-28",
            "Content-Type": "application/json",
            "User-Agent": "fase2-gate",
        },
    )
    try:
        with urllib.request.urlopen(req) as res:
            body = res.read().decode()
            return json.loads(body) if body else {}
    except urllib.error.HTTPError as exc:
        print(method, path, exc.code, exc.read().decode()[:2000])
        raise


commits = call("GET", f"/repos/{REPO}/commits?sha={BRANCH}&per_page=10")
for item in commits:
    message = item["commit"]["message"]
    if message.startswith("feat(fase2):") and MARKER in message:
        print("already applied", item["sha"])
        sys.exit(0)

res = call("GET", f"/repos/{REPO}/contents/{PATH}?ref={BRANCH}")
source = base64.b64decode(res["content"]).decode()
sha = res["sha"]

call_anchor = (
    "        setupCommentsPanel()\n"
    "        initEpisodeProgressAndLaunch()\n"
)
if call_anchor not in source:
    print("call anchor missing")
    sys.exit(1)
if "setupPrePlayGate()" not in source:
    source = source.replace(
        call_anchor,
        "        setupCommentsPanel()\n"
        "        initEpisodeProgressAndLaunch()\n"
        "        setupPrePlayGate()\n",
        1,
    )

fn_anchor = "    override fun onConfigurationChanged(newConfig: Configuration) {\n"
if fn_anchor not in source:
    print("fn anchor missing")
    sys.exit(1)

function = (
    "    /** Fase 2: layar pra-putar dengan countdown sebelum video diputar. */\n"
    "    private fun setupPrePlayGate() {\n"
    "        if (playerManager.isInitialized) playerManager.pause()\n"
    "        binding.prePlayGate.start {\n"
    "            if (playerManager.isInitialized) playerManager.play()\n"
    "        }\n"
    "    }\n"
    "\n"
)
if "private fun setupPrePlayGate()" not in source:
    source = source.replace(fn_anchor, function + fn_anchor, 1)

payload = {
    "message": "feat(fase2): pasang gate countdown di onCreate player " + MARKER,
    "content": base64.b64encode(source.encode()).decode(),
    "sha": sha,
    "branch": BRANCH,
}
result = call("PUT", f"/repos/{REPO}/contents/{PATH}", payload)
print("pushed", result["commit"]["sha"])
