"""Measure a pinned tool window across ten closes in the same confined JVM."""
import argparse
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

parser = argparse.ArgumentParser(description=__doc__)
for name in ('repository', 'archive', 'inventory', 'host', 'runtime', 'java_home'):
    parser.add_argument(name, type=Path)
parser.add_argument('probe', type=Path, nargs='?')
parser.add_argument('--fixture', choices=('checkstyle', 'graphql', 'jupyter-variables'), default='checkstyle')
args = parser.parse_args()
sys.path.insert(0, str(args.repository / 'script'))
from plugin_window_fixture import command, read_window_rows, stage

fixture_script, window, start_label = {
    'checkstyle': ('test-checkstyle-plugin-mac', 'CheckStyle', None),
    'graphql': ('test-graphql-project-chooser-mac', 'GraphQL', 'Add Schema Configuration'),
    'jupyter-variables': ('test-jupyter-variables-plugin-mac', 'Jupyter Variables',
                          'Open and run a Jupyter notebook file to preview Jupyter variables'),
}[args.fixture]
fixture = runpy.run_path(str(args.repository / 'script' / fixture_script))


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
        if args.fixture == 'checkstyle':
            click = filter_index(rows, '☑')
            rows = read_window_rows(worker, key + struct.pack('>i', click))
            filter_index(rows, '☐')
        elif not any(kind in (1, 5) and label == start_label for kind, _, label in rows):
            raise RuntimeError(f'{window} did not reach its expected startup view: {rows}')
        worker.stdin.write(key + struct.pack('>i', -2))
        worker.stdin.flush()
        if worker.stdout.read(4) != b'\x00' * 4:
            raise RuntimeError(f'Close did not acknowledge cycle {cycle}')
        time.sleep(0.25)
        result = {'cycle': cycle, 'post_close_physical_mib': footprint(worker.pid, cycle)}
        if args.probe:
            worker.stdin.write(key + struct.pack('>i', -7))
            worker.stdin.flush()
            result['loaders_after_gc'], result['last_retained_cycle'] = struct.unpack('>ii', worker.stdout.read(8))
        print(json.dumps(result), flush=True)
    worker.stdin.close()
    if worker.wait(timeout=10) != 0:
        raise RuntimeError(f'{window} worker failed on shutdown')


def timeout(*_):
    raise TimeoutError(f'{window} close cycle timed out')


signal.signal(signal.SIGALRM, timeout)
with tempfile.TemporaryDirectory(prefix='pp-window-cycles-', dir='/private/tmp') as temporary:
    directory = Path(temporary)
    scratch, java, base, initial = stage(args, directory, fixture['ARCHIVE'], window_name=window)
    env = {'HOME': str(scratch), 'TMPDIR': str(scratch), 'PATH': '/usr/bin:/bin'}
    if args.probe:
        instrument = directory / 'probe.jar'
        shutil.copyfile(args.probe, instrument)
        base.insert(0, instrument)
    worker_command = command(directory, scratch, java, base)
    if args.probe:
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
