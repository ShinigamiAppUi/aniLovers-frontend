import base64
import json
import os
import sys
import urllib.error
import urllib.request

REPO = "ShinigamiAppUi/aniLovers-frontend"
BRANCH = "fase1/player-potret"
MARKER = "[fase1-simplify]"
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
            "User-Agent": "fase1-simplify",
        },
    )
    try:
        with urllib.request.urlopen(req) as res:
            body = res.read().decode()
            return json.loads(body) if body else {}
    except urllib.error.HTTPError as exc:
        print(method, path, exc.code, exc.read().decode()[:2000])
        raise


def get_file(path):
    res = call("GET", f"/repos/{REPO}/contents/{path}?ref={BRANCH}")
    return base64.b64decode(res["content"]).decode(), res["sha"]


def put_file(path, content, sha, message):
    payload = {
        "message": message,
        "content": base64.b64encode(content.encode()).decode(),
        "sha": sha,
        "branch": BRANCH,
    }
    res = call("PUT", f"/repos/{REPO}/contents/{path}", payload)
    print("pushed", path, res["commit"]["sha"])


commits = call("GET", f"/repos/{REPO}/commits?sha={BRANCH}&per_page=10")
for item in commits:
    message = item["commit"]["message"]
    if message.startswith("refactor(fase1):") and MARKER in message:
        print("already applied", item["sha"])
        sys.exit(0)

vm_path = "app/src/main/java/app/anilovers/media/MediaDetailsViewModel.kt"
vm, vm_sha = get_file(vm_path)

vm_old_1 = (
    "        val selectedKey = media.anime?.episodes?.getEpisodeKey(epKey) ?: epKey\n"
    "        media.anime?.selectedEpisode = selectedKey\n"
)
vm_new_1 = (
    "        media.anime?.selectedEpisode = media.anime?.episodes?.getEpisodeKey(epKey) ?: epKey\n"
)
vm_old_2 = (
    "                    media.anime?.episodes?.get(selectedKey)?.let { stored ->\n"
    "                        stored.selectedExtractor = ep.selectedExtractor\n"
    "                        stored.selectedVideo = ep.selectedVideo\n"
    "                    }\n"
)
vm_changed = False
if vm.count(vm_old_1) == 1:
    vm = vm.replace(vm_old_1, vm_new_1)
    vm_changed = True
if vm.count(vm_old_2) == 1:
    vm = vm.replace(vm_old_2, "")
    vm_changed = True
if not vm_changed:
    print("vm already simplified")

act_path = "app/src/main/java/app/anilovers/media/anime/MpvPlayerActivity.kt"
act, act_sha = get_file(act_path)

act_old_1 = (
    "        val shouldResume = !playerManager.isInitialized || playerManager.mpvView.playWhenReady\n"
    "        val resumePosition = if (playerManager.isInitialized) {\n"
)
act_new_1 = "        val resumePosition = if (playerManager.isInitialized) {\n"
act_old_2 = (
    "        episode.selectedExtractor = serverName\n"
    "        episode.selectedVideo = videoIndex\n"
    "        val epKey = episodes.getEpisodeKey(episode.number) ?: episode.number\n"
    "        media.anime?.episodes?.get(epKey)?.let { stored ->\n"
    "            stored.selectedExtractor = serverName\n"
    "            stored.selectedVideo = videoIndex\n"
    "        }\n"
    "        if (playerManager.isInitialized) releasePlayer()\n"
    "        initPlayer()\n"
    "        if (shouldResume) playerManager.play()\n"
)
act_new_2 = (
    "        episode.selectedExtractor = serverName\n"
    "        episode.selectedVideo = videoIndex\n"
    "        if (playerManager.isInitialized) releasePlayer()\n"
    "        initPlayer()\n"
)
act_old_3 = (
    "    private fun updateCommentsPanelVisibility() {\n"
    "        val panel = commentsPanel ?: return\n"
    "        val portrait = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT\n"
    "        binding.playerCommentsContainer.isVisible = portrait && !isInPipMode()\n"
    "        if (portrait) panel.loadComments()\n"
    "    }\n"
)
act_new_3 = (
    "    private fun updateCommentsPanelVisibility() {\n"
    "        commentsPanel ?: return\n"
    "        val portrait = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT\n"
    "        binding.playerCommentsContainer.isVisible = portrait && !isInPipMode()\n"
    "    }\n"
)
act_changed = False
for old, new in ((act_old_1, act_new_1), (act_old_2, act_new_2), (act_old_3, act_new_3)):
    if act.count(old) == 1:
        act = act.replace(old, new)
        act_changed = True
if not act_changed:
    print("activity already simplified")

if vm_changed:
    put_file(
        vm_path,
        vm,
        vm_sha,
        "refactor(fase1): hapus sinkronisasi episode berulang di launchBestEpisodeStream " + MARKER,
    )
if act_changed:
    put_file(
        act_path,
        act,
        act_sha,
        "refactor(fase1): sederhanakan switchStream dan toggle panel komentar " + MARKER,
    )
