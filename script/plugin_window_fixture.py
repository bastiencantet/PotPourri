"""Start a Marketplace window with a verified classpath and an isolated macOS worker."""
import hashlib
import json
from pathlib import Path
import shutil
import struct
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parents[1]


def text(value):
    data = str(value).encode()
    return struct.pack(">i", len(data)) + data


def group(items):
    return struct.pack(">i", len(items)) + b"".join(map(text, items))


def request(window, jars, project_root=None):
    extensions = window["extensions"]
    event = -1 if project_root is None else -5
    root = b"" if project_root is None else text(project_root)
    return (struct.pack(">qi", 1, event) + text(window["factory"]) + text("Fixture") + root + text(window["name"])
            + group(window["providers"]) + group(window["servers"]) + struct.pack(">i", len(extensions))
            + b"".join(text(k) + text(v) for k, v in extensions) + group(jars))


def read_window_rows(worker, payload):
    """Send one window event and read the complete response, including control indices."""
    worker.stdin.write(payload)
    worker.stdin.flush()
    header = worker.stdout.read(4)
    if len(header) != 4:
        raise RuntimeError("The window worker closed before replying")
    length, = struct.unpack(">i", header)
    if not 0 < length < 524288:
        raise RuntimeError("Invalid window response size")
    frame = worker.stdout.read(length)
    rows = []
    position = 0
    index = 0
    while position < len(frame) and frame[position] != 255:
        if len(frame) - position < 5:
            raise RuntimeError("Truncated window control")
        kind, size = struct.unpack_from(">Bi", frame, position)
        position += 5
        if size < 0 or position + size > len(frame):
            raise RuntimeError("Invalid window label length")
        label = frame[position:position + size].decode()
        position += size
        if kind in (4, 7, 16):
            raise RuntimeError(label)
        rows.append((kind, index, label))
        if kind in (5, 6, 8, 11, 12, 13, 14, 18):
            index += 1
    if len(frame) != length or frame[position:] != b"\xff":
        raise RuntimeError("Incomplete window reply")
    return rows


def verify(file, digest):
    if hashlib.sha256(file.read_bytes()).hexdigest() != digest:
        raise ValueError(f"Unexpected digest for {file.name}")


def stage(args, directory, archive_digest, *, jna=False, dependencies=(), window_name=None, project_root=None):
    d = directory
    scratch = d / "scratch"
    scratch.mkdir(mode=0o700)
    j = d / "jdk"
    # On APFS the disposable JDK uses private copy-on-write blocks.
    subprocess.run(["/bin/cp", "-cR", args.java_home, j], check=True)
    package = d / "plugin.zip"
    shutil.copyfile(args.archive, package)
    verify(package, archive_digest)
    metadata = json.loads(subprocess.check_output([args.inventory, package]))
    if window_name is None:
        window = next(item for item in metadata["windows"] if item["factory"] == "potpourri.ServicesWindow")
    else:
        window = next(item for item in metadata["windows"] if item["name"] == window_name)
    jars = []
    with zipfile.ZipFile(package) as archive:
        for entry in archive.infolist():
            if entry.filename.endswith(".jar") and "lib/" in entry.filename:
                target = d / f"plugin-{len(jars)}.jar"
                target.write_bytes(archive.read(entry))
                jars.append(target)
    for source, digest in dependencies:
        target = d / f"dependency-{len(jars)}.jar"
        shutil.copyfile(source, target)
        verify(target, digest)
        jars.append(target)
    base = [d / "host.jar"]
    shutil.copyfile(args.host, base[0])
    catalog = []
    for line in (ROOT / "src/bridge/runtime.tsv").read_text().splitlines():
        _, name, version, digest, family, *classifier = line.split("\t")
        stem = "-".join((name, version, *classifier))
        catalog.append((stem + ".jar", digest, family))
    installed_families = {family for name, _, family in catalog if (args.runtime / name).is_file()}
    for name, digest, family in catalog:
        if family == "jna" and not jna:
            continue
        if family not in ("base", "plugin", "jna") and family not in installed_families:
            continue
        target = d / name
        source = args.runtime / target.name
        if family == "desktop" and not source.is_file():
            continue
        # APFS makes the isolated runtime copy cheap even when several workers run together.
        subprocess.run(["/bin/cp", "-c", source, target], check=True)
        verify(target, digest)
        (base if family in ("base", "desktop", "reflect") else jars).append(target)
    if len(jars) > 128:
        raise ValueError("Too many plugin libraries")
    return scratch, j, base, request(window, jars, project_root)


def command(d, scratch, j, base, *, socket=None, kubectl=None, api_port=None, additional_ports=()):
    ports = ((api_port,) if api_port is not None else ()) + tuple(additional_ports)
    if socket and (kubectl or ports):
        raise ValueError("Choose exactly one way to reach the fixture")
    if any(not isinstance(port, int) or not 0 < port <= 65535 for port in ports):
        raise ValueError("Invalid fixture port")
    exceptions = ""
    if socket:
        exceptions = f'(allow network-outbound (remote unix-socket (literal "{socket}")))'
    if kubectl:
        exceptions = (
            f'(allow process-fork)\n'
            f'(allow process-exec (literal "{j}/lib/jspawnhelper") (literal "{kubectl}"))'
        )
    for port in ports:
        exceptions += f'\n(allow network-outbound (remote ip "localhost:{port}"))'

    profile = f"""(version 1)
(deny default)
(import "system.sb")
(deny network*)
{exceptions}
(deny file-read-data (subpath "/Volumes") (subpath "/Users"))
(allow process-exec (literal "{j}/bin/java"))
(allow sysctl-read)
(allow ipc-posix-sem*)
(allow mach-lookup (global-name "com.apple.system.logger") (global-name "com.apple.cfprefsd.daemon") (global-name "com.apple.system.notification_center"))
(allow file-read-metadata)
(allow file-read* (subpath "{d}") (subpath "/System") (subpath "/usr/lib") (subpath "/usr/share") (subpath "/private/var/db/timezone") (literal "/dev/null") (literal "/dev/random") (literal "/dev/urandom") (literal "/private/etc/localtime"))
(allow file-write* (subpath "{scratch}") (literal "/dev/null"))
"""
    network_options = ["-Djava.net.preferIPv4Stack=true"] if ports else []
    return ["/usr/bin/sandbox-exec", "-p", profile, j / "bin/java", "-Djna.nosys=true",
               f"-Djna.tmpdir={scratch}", "-Xmx48m", "-Xquickstart", "-Xshareclasses:none",
               "-XX:ActiveProcessorCount=2", "-Xms4m", "-Xss512k", "-Djava.awt.headless=true",
               f"-Dpotpourri.commands={str(kubectl is not None).lower()}", f"-Duser.home={scratch}", f"-Djava.io.tmpdir={scratch}",
               *network_options, "-cp", ":".join(map(str, base)), "potpourri.WindowPool"]
