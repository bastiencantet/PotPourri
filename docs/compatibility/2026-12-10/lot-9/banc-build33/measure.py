"""Measure Jzedi with actively connected, separately confined Services fixture workers."""
import json
import os
from pathlib import Path
import re
import signal
import subprocess
import sys
import tempfile
import time

jzedi, potpourri, worker, lab, inventory, java_home, yaml, host, key_promoter, plantuml, checkstyle = map(Path, sys.argv[1:])
build = os.environ.get('POTPOURRI_PERF_BUILD', '33')
extra_archives = {
    'dart': os.environ.get('POTPOURRI_PERF_DART_ARCHIVE'),
    'flutter-inspector': os.environ.get('POTPOURRI_PERF_FLUTTER_ARCHIVE'),
    'translation': os.environ.get('POTPOURRI_PERF_TRANSLATION_ARCHIVE'),
    'graphql': os.environ.get('POTPOURRI_PERF_GRAPHQL_ARCHIVE'),
    'jupyter-variables': os.environ.get('POTPOURRI_PERF_JUPYTER_ARCHIVE'),
}
translation_runtime = os.environ.get('POTPOURRI_PERF_TRANSLATION_RUNTIME')
translation_driver = os.environ.get('POTPOURRI_PERF_TRANSLATION_DRIVER')
window_runtime = Path(os.environ.get('POTPOURRI_PERF_WINDOW_RUNTIME', lab / 'lab/runtime'))
if extra_archives['translation'] and (not translation_runtime or not translation_driver):
    raise ValueError('Translation needs its verified desktop runtime and SQLite JDBC driver')
if not re.fullmatch(r'[0-9]+', build):
    raise ValueError('POTPOURRI_PERF_BUILD must be a build number')



def wait_for_pid(directory, kind, process):
    deadline = time.monotonic() + 20
    while time.monotonic() < deadline and process.poll() is None:
        ready = directory / kind
        if ready.exists() and (pid := ready.read_text().strip()).isdigit():
            return int(pid)
        time.sleep(0.05)
    raise RuntimeError(f'{kind} did not reach the replay checkpoint')


def measure(label, pids, checkpoint_seconds):
    points = {}
    for kind, pid in pids.items():
        rss = int(subprocess.check_output(['/bin/ps', '-o', 'rss=', '-p', str(pid)])) / 1024
        summary = subprocess.run(['/usr/bin/vmmap', '-summary', str(pid)],
                                 capture_output=True, text=True, timeout=12, check=True).stdout
        match = re.search(r'^Physical footprint:\s+([0-9.]+)([KMG])\b', summary, re.M)
        if match is None:
            raise ValueError(f'No physical footprint for {kind}')
        footprint = float(match[1]) * {'K': 1 / 1024, 'M': 1, 'G': 1024}[match[2]]
        points[kind] = {'rss_mib': round(rss, 2), 'physical_mib': footprint}
    print(json.dumps({'stage': label, 'processes': points, 'checkpoint_seconds': round(checkpoint_seconds, 3),
                      'total_rss_mib': round(sum(x['rss_mib'] for x in points.values()), 2),
                      'sum_physical_mib': round(sum(x['physical_mib'] for x in points.values()), 2)}), flush=True)

def cpu_times(processes):
    raw = subprocess.check_output(['/bin/ps', '-o', 'pid=,time=', '-p', ','.join(map(str, processes.values()))],
                                  text=True)
    values = {}
    for line in raw.splitlines():
        pid, elapsed = line.split()
        seconds = 0.0
        for part in elapsed.split(':'):
            seconds = seconds * 60 + float(part)
        values[int(pid)] = seconds
    if set(values) != set(processes.values()):
        missing = [kind for kind, pid in processes.items() if pid not in values]
        raise RuntimeError(f'Measured processes exited during the idle checkpoint: {missing}')
    return values


def measure_idle(run, stage, coordination, processes):
    before = cpu_times(processes)
    started = time.monotonic()
    time.sleep(5)
    after = cpu_times(processes)
    seconds = time.monotonic() - started
    cpu_percent = {kind: round((after[pid] - before[pid]) / seconds * 100, 2)
                   for kind, pid in processes.items()}
    if any(value < 0 for value in cpu_percent.values()):
        raise RuntimeError('A process CPU counter went backwards')
    disk_kib = int(subprocess.check_output(['/usr/bin/du', '-sk', coordination], text=True).split()[0])
    print(json.dumps({'run': run, 'idle_stage': stage, 'sample_seconds': round(seconds, 3),
                      'cpu_percent': cpu_percent, 'scratch_disk_kib': disk_kib}), flush=True)


def measure_heap(run, coordination, processes):
    for kind in (kind for kind in processes if kind != "jzedi"):
        dump = Path((coordination / (kind + "-heap")).read_text())
        os.kill(processes[kind], signal.SIGQUIT)
        deadline = time.monotonic() + 6
        while time.monotonic() < deadline:
            if dump.is_file():
                raw = dump.read_text(errors="replace")
                total = re.search(r"^1STHEAPTOTAL[^:\n]*:\s+([0-9]+)", raw, re.M)
                used = re.search(r"^1STHEAPINUSE[^:\n]*:\s+([0-9]+)", raw, re.M)
                if total and used:
                    diagnostics = lab / f'build{build}-native-{run}-{kind}.txt'
                    diagnostics.write_text('\n'.join(line for line in raw.splitlines() if 'MEMUSER' in line) + '\n')
                    print(json.dumps({"run": run, "heap": kind, "committed_bytes": int(total[1]),
                                      "used_bytes": int(used[1])}), flush=True)
                    break
            time.sleep(0.1)
        else:
            raise RuntimeError(f"No OpenJ9 heap figures for {kind}")


for run in range(1, 4):
    with tempfile.TemporaryDirectory(prefix='pp-m-', dir='/private/tmp') as temporary:
        scratch = Path(temporary)
        home = scratch / 'home'
        data = scratch / 'data'
        project = scratch / 'project'
        for path in (home, data, project):
            path.mkdir()
        fixture = project / 'note.txt'
        fixture.write_text('Jzedi isolated Services performance fixture\n')
        profile = f'''(version 1)
(allow default)
(deny network*)
(deny file-write*)
(allow file-write* (subpath {json.dumps(str(scratch))}) (literal "/dev/null"))
(deny file-read* (subpath {json.dumps(str(Path.home() / 'Library/Application Support/Jzedi'))})
                 (subpath {json.dumps(str(Path.home() / '.kube'))})
                 (subpath {json.dumps(str(Path.home() / '.docker'))}))
'''
        env = {'HOME': str(home), 'CFFIXED_USER_HOME': str(home), 'TMPDIR': str(scratch),
               'PATH': '/usr/bin:/bin', 'USER': os.environ['USER']}
        pids = {}
        tasks = []
        with (scratch / 'ide.log').open('wb') as ide_log, (scratch / 'docker.log').open('wb') as docker_log, (scratch / 'kube.log').open('wb') as kube_log, (scratch / 'key.log').open('wb') as key_log, (scratch / 'plantuml.log').open('wb') as plantuml_log, (scratch / 'checkstyle.log').open('wb') as checkstyle_log:
            checkpoint_started = time.monotonic()
            ide = subprocess.Popen(['/usr/bin/sandbox-exec', '-p', profile, jzedi, '--user-data-dir', data, fixture],
                                   cwd=jzedi.parents[2], env=env, stdout=ide_log, stderr=ide_log, start_new_session=True)
            tasks.append(ide)
            try:
                deadline = time.monotonic() + 20
                while time.monotonic() < deadline and ide.poll() is None:
                    if (data / 'db/0-global/db.sqlite').exists() and any(
                            b'starting zed version' in item.read_bytes() for item in home.rglob('*.log')):
                        break
                    time.sleep(0.05)
                else:
                    raise RuntimeError('IDE did not reach startup')
                ready = time.monotonic() - checkpoint_started
                time.sleep(1)
                pids['jzedi'] = ide.pid
                measure(f'{run}/0', pids, ready)
                measure_idle(run, 'ide', scratch, pids)
                checkpoint_started = time.monotonic()
                docker = subprocess.Popen([sys.executable, '-B', worker, 'docker', potpourri, scratch,
                    lab / 'data/7724-1231788.zip', inventory, host,
                    lab / 'jackson-catalogue.Q3AhKm', java_home], stdout=docker_log, stderr=docker_log, start_new_session=True)
                tasks.append(docker)
                pids['docker'] = wait_for_pid(scratch, 'docker', docker)
                measure(f'{run}/1', pids, time.monotonic() - checkpoint_started)
                checkpoint_started = time.monotonic()
                kube = subprocess.Popen([sys.executable, '-B', worker, 'kubernetes', potpourri, scratch,
                    lab / 'data/10485-1227288.zip', inventory, host,
                    lab / 'lab/runtime-ktor', java_home, yaml], stdout=kube_log, stderr=kube_log, start_new_session=True)
                tasks.append(kube)
                pids['kubernetes'] = wait_for_pid(scratch, 'kubernetes', kube)
                measure(f'{run}/2', pids, time.monotonic() - checkpoint_started)
                checkpoint_started = time.monotonic()
                key = subprocess.Popen([sys.executable, '-B', worker, 'key-promoter', potpourri, scratch,
                    key_promoter, inventory, host, lab / 'lab/runtime', java_home],
                    stdout=key_log, stderr=key_log, start_new_session=True)
                tasks.append(key)
                pids['key-promoter'] = wait_for_pid(scratch, 'key-promoter', key)
                measure(f'{run}/3', pids, time.monotonic() - checkpoint_started)
                checkpoint_started = time.monotonic()
                plant = subprocess.Popen([sys.executable, '-B', worker, 'plantuml', potpourri, scratch,
                    plantuml, inventory, host, lab / 'lab/runtime', java_home],
                    stdout=plantuml_log, stderr=plantuml_log, start_new_session=True)
                tasks.append(plant)
                pids['plantuml'] = wait_for_pid(scratch, 'plantuml', plant)
                measure(f'{run}/4', pids, time.monotonic() - checkpoint_started)
                checkpoint_started = time.monotonic()
                check = subprocess.Popen([sys.executable, '-B', worker, 'checkstyle', potpourri, scratch,
                    checkstyle, inventory, host, lab / 'lab/runtime', java_home],
                    stdout=checkstyle_log, stderr=checkstyle_log, start_new_session=True)
                tasks.append(check)
                pids['checkstyle'] = wait_for_pid(scratch, 'checkstyle', check)
                measure(f'{run}/5', pids, time.monotonic() - checkpoint_started)
                measured = [docker, kube, key, plant, check]
                for kind, archive in extra_archives.items():
                    if not archive:
                        continue
                    with (scratch / f'{kind}.log').open('wb') as log:
                        runtime = lab / 'lab/runtime'
                        if kind == 'translation':
                            runtime = translation_runtime
                        elif kind in ('graphql', 'jupyter-variables'):
                            runtime = window_runtime
                        dependencies = [translation_driver] if kind == 'translation' else []
                        checkpoint_started = time.monotonic()
                        process = subprocess.Popen([sys.executable, '-B', worker, kind, potpourri, scratch,
                            archive, inventory, host, runtime, java_home, *dependencies],
                            stdout=log, stderr=log, start_new_session=True)
                    tasks.append(process)
                    measured.append(process)
                    pids[kind] = wait_for_pid(scratch, kind, process)
                    measure(f'{run}/{len(measured)}', pids, time.monotonic() - checkpoint_started)
                measure_idle(run, f'{len(measured)}-plugins' if len(measured) != 10 else 'ten-plugins', scratch, pids)
                measure_heap(run, scratch, pids)
                (scratch / 'release').touch()
                for process in measured:
                    if process.wait(timeout=12):
                        raise RuntimeError('A measured plugin replay failed after the checkpoint')
            except BaseException:
                for diagnostic in sorted(scratch.glob('*.log')):
                    print(diagnostic.name, diagnostic.read_text(errors='replace')[-2200:], file=sys.stderr)
                raise
            finally:
                (scratch / 'release').touch(exist_ok=True)
                for process in tasks:
                    if process.poll() is None:
                        os.killpg(process.pid, signal.SIGTERM)
                        try:
                            process.wait(timeout=4)
                        except subprocess.TimeoutExpired:
                            os.killpg(process.pid, signal.SIGKILL)
                            process.wait()
