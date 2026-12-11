"""Keep a confined plugin replay at a positively observed protocol frame for measurement."""
from pathlib import Path
import runpy
import subprocess
import signal
import sys
import tempfile
import time
from types import SimpleNamespace

kind, repo, coordination, *files = sys.argv[1:]
repo, coordination = Path(repo), Path(coordination)
sys.path.insert(0, str(repo / 'script'))
script = repo / ('script/test-graphql-project-chooser-mac' if kind == 'graphql' else f'script/test-{kind}-plugin-mac')
module = runpy.run_path(str(script))
exercise = module['exercise']
original_command = module["command"]
marker = {'docker': b'fixture-log-line', 'kubernetes': b'fixture-worker',
          'key-promoter': '☑ Snooze Notifications'.encode(),
          'plantuml': b'Show Border Around Links',
          'checkstyle': '☐ Display Warnings'.encode(),
          'dart': '☐ Group by Severity'.encode(),
          'flutter-inspector': b'No running applications'}.get(kind)
scenario = 'logs' if kind == 'docker' else 'workloads'
window_names = {
    'key-promoter': 'Key Promoter X',
    'plantuml': 'PlantUML',
    'checkstyle': 'CheckStyle',
    'dart': 'Dart Analysis',
    'flutter-inspector': 'Flutter Inspector',
    'translation': 'Translation.Wordbook',
    'graphql': 'GraphQL',
    'jupyter-variables': 'Jupyter Variables',
}


def instrument_command(directory, scratch, java, base, **kwargs):
    arguments = original_command(directory, scratch, java, base, **kwargs)
    heap = scratch / "heap.txt"
    (coordination / (kind + "-heap")).write_text(str(heap))
    arguments[4:4] = ["-Xdump:none", f"-Xdump:java:events=user,file={heap}",
                      *module.get("HOST_PROPERTIES", ())]
    return arguments


def pause_at_checkpoint(worker):
    remaining, interval = signal.setitimer(signal.ITIMER_REAL, 0)
    try:
        (coordination / kind).write_text(str(worker.pid))
        deadline = time.monotonic() + 180
        while not (coordination / 'release').exists():
            status = worker.poll()
            if status is not None:
                raise RuntimeError(f'{kind} worker exited at the checkpoint with status {status}')
            if time.monotonic() > deadline:
                raise RuntimeError(f'Timed out waiting to release the {kind} checkpoint')
            time.sleep(0.05)
    finally:
        signal.setitimer(signal.ITIMER_REAL, remaining, interval)


def measure(worker, *args):
    if kind in ('translation', 'graphql', 'jupyter-variables'):
        return exercise(worker, *args, ready=pause_at_checkpoint)
    stream = worker.stdout
    class Observed:
        ready = False

        def read(self, size):
            value = stream.read(size)
            if not self.ready and marker in value:
                self.ready = True
                pause_at_checkpoint(worker)
            return value

    worker.stdout = Observed()
    try:
        return exercise(worker, *args)
    finally:
        worker.stdout = stream

signal.signal(signal.SIGALRM, lambda *_: (_ for _ in ()).throw(TimeoutError(kind)))
archive, inventory, host, runtime, java_home, *extra = map(Path, files)
args = SimpleNamespace(archive=archive, inventory=inventory, host=host, runtime=runtime,
                       java_home=java_home, scenario=scenario, idea_app=None,
                       yaml=extra[0] if extra else None, disposable_guest_port=None)
with tempfile.TemporaryDirectory(prefix=f'{kind}-', dir=coordination) as directory:
    directory = Path(directory)
    if kind in window_names:
        from plugin_window_fixture import stage
        dependencies = [(extra[0], module['DRIVER'])] if kind == 'translation' else []
        project = directory / 'fixture-project' if kind in ('translation', 'graphql') else None
        if project is not None:
            project.mkdir()
        if kind == 'graphql':
            (project / 'fixture-subdirectory').mkdir()
        scratch, java, base, initial = stage(args, directory, module["ARCHIVE"], window_name=window_names[kind],
                                              dependencies=dependencies, project_root=project)
        env = {"HOME": str(scratch), "TMPDIR": str(scratch), "PATH": "/usr/bin:/bin"}
        with subprocess.Popen(instrument_command(directory, scratch, java, base), cwd=scratch, env=env,
                              stdin=subprocess.PIPE, stdout=subprocess.PIPE) as worker:
            try:
                signal.alarm(75)
                measure(worker, initial)
            finally:
                signal.alarm(0)
                if worker.poll() is None:
                    worker.kill()
    else:
        run = module["run"]
        run.__globals__["exercise"] = measure
        run.__globals__["command"] = instrument_command
        run(args, directory)
