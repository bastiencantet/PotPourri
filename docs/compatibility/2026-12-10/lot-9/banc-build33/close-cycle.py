"""Measure a pinned CheckStyle window across ten closes in the same confined JVM."""
import json
from pathlib import Path
import re
import runpy
import shutil
import signal
import struct
import subprocess
import sys
import tempfile
import time
from types import SimpleNamespace

repository, archive, inventory, host, runtime, java_home, *probe = (Path(arg) for arg in sys.argv[1:])
sys.path.insert(0, str(repository / 'script'))
from plugin_window_fixture import command, read_window_rows, stage

fixture = runpy.run_path(str(repository / 'script/test-checkstyle-plugin-mac'))
args = SimpleNamespace(archive=archive, inventory=inventory, host=host, runtime=runtime, java_home=java_home)


def footprint(pid, cycle):
    summary = subprocess.check_output(['/usr/bin/vmmap', '-summary', str(pid)], text=True, timeout=12)
    found = re.search(r'^Physical footprint:\s+([0-9.]+)([KMG])\b', summary, re.M)
    if found is None:
        raise RuntimeError(f'No footprint after cycle {cycle}')
    return round(float(found[1]) * {'K': 1 / 1024, 'M': 1, 'G': 1024}[found[2]], 2)


def filter_index(rows, expected):
    hits = [index for kind, index, label in rows if kind == 5 and label == f'{expected} Display Warnings']
    if len(hits) != 1 or not any(kind == 0 and label == 'Scan' for kind, _, label in rows):
        raise RuntimeError(f'CheckStyle did not open with the expected warning filter: {rows}')
    return hits[0]


def measure(worker, initial):
    for cycle in range(1, 11):
        key = struct.pack('>q', cycle)
        rows = read_window_rows(worker, key + initial[8:])
        click = filter_index(rows, '☑')
        rows = read_window_rows(worker, key + struct.pack('>i', click))
        filter_index(rows, '☐')
        worker.stdin.write(key + struct.pack('>i', -2))
        worker.stdin.flush()
        if worker.stdout.read(4) != b'\x00' * 4:
            raise RuntimeError(f'Close did not acknowledge cycle {cycle}')
        time.sleep(0.25)
        result = {'cycle': cycle, 'post_close_physical_mib': footprint(worker.pid, cycle)}
        if probe:
            worker.stdin.write(key + struct.pack('>i', -6))
            worker.stdin.flush()
            result['loaders_after_gc'], = struct.unpack('>i', worker.stdout.read(4))
        print(json.dumps(result), flush=True)
    worker.stdin.close()
    if worker.wait(timeout=10) != 0:
        raise RuntimeError('CheckStyle worker failed on shutdown')


def timeout(*_):
    raise TimeoutError('CheckStyle close cycle timed out')


signal.signal(signal.SIGALRM, timeout)
with tempfile.TemporaryDirectory(prefix='pp-checkstyle-cycles-', dir='/private/tmp') as temporary:
    directory = Path(temporary)
    scratch, java, base, initial = stage(args, directory, fixture['ARCHIVE'], window_name='CheckStyle')
    env = {'HOME': str(scratch), 'TMPDIR': str(scratch), 'PATH': '/usr/bin:/bin'}
    if probe:
        instrument = directory / 'probe.jar'
        shutil.copyfile(probe[0], instrument)
        base.insert(0, instrument)
    worker_command = command(directory, scratch, java, base)
    if probe:
        worker_command[-1] = 'potpourri.MeasuredWindowPool'
    with subprocess.Popen(worker_command, cwd=scratch, env=env,
                          stdin=subprocess.PIPE, stdout=subprocess.PIPE) as worker:
        try:
            signal.alarm(55)
            measure(worker, initial)
        finally:
            signal.alarm(0)
            if worker.poll() is None:
                worker.kill()
