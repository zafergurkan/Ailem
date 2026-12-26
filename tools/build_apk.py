"""Build an unsigned Ailem APK from a local Android SDK without Gradle."""
import os
import shutil
import subprocess
import tempfile
import zipfile
from pathlib import Path

root = Path(__file__).resolve().parents[1]
app = root / "app" / "src" / "main"
sdk = Path(os.environ.get("ANDROID_HOME", os.environ.get("ANDROID_SDK_ROOT", "")))
tools = Path(os.environ.get("BUILD_TOOLS_DIR", sdk / "build-tools" / "35.0.0")).resolve()
android = Path(os.environ.get("ANDROID_JAR", sdk / "platforms" / "android-35" / "android.jar")).resolve()
if not android.exists() or not tools.is_dir():
    raise SystemExit("Check ANDROID_HOME. Android SDK 35 and Build Tools 35.0.0 are required.")
apk = root / "build" / "Ailem-unsigned.apk"
apk.parent.mkdir(exist_ok=True)

def tool(name):
    path = shutil.which(name, path=str(tools))
    if not path:
        raise SystemExit(f"{name} missing from {tools}")
    return path

def run(*args):
    subprocess.run([str(a) for a in args], check=True)

with tempfile.TemporaryDirectory(prefix="ailem-") as tmp:
    d = Path(tmp)
    classes, dex = d / "classes", d / "dex"
    classes.mkdir()
    dex.mkdir()
    xml = (app / "AndroidManifest.xml").read_text(encoding="utf-8")
    if 'package="tr.ailem.ev"' not in xml:
        xml = xml.replace("<manifest ", '<manifest package="tr.ailem.ev" ', 1)
    manifest = d / "AndroidManifest.xml"
    manifest.write_text(xml, encoding="utf-8")
    compiled, base = d / "compiled.zip", d / "base.apk"
    run(tool("aapt2"), "compile", "--dir", app / "res", "-o", compiled)
    run(tool("aapt2"), "link", "-o", base, "--manifest", manifest, "-I", android, compiled)
    ecj = os.environ.get("ECJ_JAR")
    compiler = ["java", "-jar", ecj, "-8"] if ecj else ["javac", "-source", "8", "-target", "8"]
    boot = os.pathsep.join([str(android), str(tools / "core-lambda-stubs.jar")])
    run(*compiler, "-encoding", "UTF-8", "-proc:none", "-nowarn", "-bootclasspath", boot,
        "-d", classes, *sorted((app / "java").rglob("*.java")))
    jar = d / "classes.jar"
    with zipfile.ZipFile(jar, "w") as archive:
        for path in sorted(classes.rglob("*.class")):
            archive.write(path, path.relative_to(classes).as_posix())
    run(tool("d8"), "--min-api", "23", "--release", "--lib", android, "--output", dex, jar)
    with zipfile.ZipFile(base, "a", zipfile.ZIP_DEFLATED) as archive:
        for path in dex.glob("*.dex"):
            archive.write(path, path.name)
    run(tool("zipalign"), "-f", "-p", "4", base, apk)
    run(tool("zipalign"), "-c", "4", apk)
print(f"Unsigned APK: {apk}")
