"""Build the client mod and the Windows launcher from pinned dependencies."""
from concurrent.futures import ThreadPoolExecutor
from hashlib import sha256
import json
import os
from pathlib import Path
import shutil
import subprocess
from urllib.request import urlopen
from zipfile import ZipFile, ZIP_DEFLATED

ROOT = Path(__file__).resolve().parent
os.chdir(ROOT)
cache = Path(".build")
cache.mkdir(exist_ok=True)
dist = Path("dist")
dist.mkdir(exist_ok=True)
jar = dist / "Lumen-1.21.11.jar"
exe = dist / "Lumen-1.21.11.exe"
deps = json.loads(Path("dependencies.json").read_text())

def digest(path):
    return sha256(path.read_bytes()).hexdigest()

def download(name):
    meta = deps[name]
    path = cache / name
    if path.exists() and digest(path) == meta["sha256"]:
        return
    path.parent.mkdir(exist_ok=True, parents=True)
    with urlopen(meta["url"], timeout=100) as response:
        payload = response.read()
    if sha256(payload).hexdigest() != meta["sha256"]:
        raise RuntimeError(f"Bad SHA-256 for {name}")
    path.write_bytes(payload)

def run(*args, **kwargs):
    subprocess.run(args, check=True, **kwargs)

def remap(src, dst, maps, source, target, *classpath):
    run("java", "-Xmx1536m", "-jar", cache/"remap.jar", src, dst, cache/(maps+".tiny"),
        source, target, *classpath)

with ThreadPoolExecutor(max_workers=5) as pool:
    list(pool.map(download, deps))
for n in ("intermediary","yarn"):
    with ZipFile(cache/(n+".jar")) as z:
        (cache/(n+".tiny")).write_bytes(z.read("mappings/mappings.tiny"))
mapped = cache/"named.jar"
if not mapped.is_file() or any(mapped.stat().st_mtime < (cache/f).stat().st_mtime for f in deps):
    remap(cache/"client.jar", cache/"mc-intermediary.jar","intermediary","official","intermediary")
    remap(cache/"mc-intermediary.jar",mapped,"yarn","intermediary","named")

out = cache/"classes"
if out.exists():
    shutil.rmtree(out)
out.mkdir()
classpath = os.pathsep.join(map(str,[mapped,*sorted((cache/"deps").glob("*.jar"))]))
run("java","-m","jdk.compiler/com.sun.tools.javac.Main","-source","21","-target","21",
    "-encoding","UTF-8","-proc:none","-cp",classpath,"-d",out,*sorted(Path("src").rglob("*.java")))
with ZipFile(cache/"named-mod.jar","w",compression=ZIP_DEFLATED) as z:
    for folder in (out,Path("assets"),Path("resources")):
        for path in sorted(folder.rglob("*")):
            if path.is_file():
                z.write(path,path.relative_to(folder))
remap(cache/"named-mod.jar",jar,"yarn","named","intermediary",mapped)
shutil.copyfile(jar,"launcher/Lumen.jar")
shutil.copyfile("assets/Manrope.ttf","launcher/Manrope.ttf")
run("go","test","./...",cwd="launcher")
run("go","build","-buildvcs=false","-trimpath","-ldflags=-s -w -H=windowsgui","-o",exe.resolve(),".",
    cwd="launcher",env={**os.environ,"GOOS":"windows","GOARCH":"amd64","CGO_ENABLED":"0"})
(dist/"SHA256SUMS.txt").write_text("".join(f"{digest(p)}  {p.name}\n" for p in (exe,jar)))
