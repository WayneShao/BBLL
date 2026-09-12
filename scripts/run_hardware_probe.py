"""Bounded MainActivity component check with same-PID CPU samples and local evidence."""
import argparse
import json
from pathlib import Path
import re
import subprocess
import time

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--serial', required=True)
parser.add_argument('--output', required=True)
parser.add_argument('--hardware', choices=['true', 'false'], default='true')
parser.add_argument('--probe', choices=['true', 'false'], default='true')
parser.add_argument('--mode', choices=['danmaku', 'video'], default='danmaku')
parser.add_argument('--media')
parser.add_argument('--seconds', type=int, choices=range(6, 21), default=8)
args = parser.parse_args()
if not re.fullmatch(r'[\w.:\[\]-]+', args.serial):
    parser.error('Invalid serial')
if args.mode == 'video' and (not args.media or not re.fullmatch(r'/[\w./-]+', args.media)):
    parser.error('Video mode needs an absolute media path without shell metacharacters')
out = Path(args.output)
out.mkdir(parents=True, exist_ok=False)
PACKAGE = 'com.wayneshao.bbll'


def adb(*items, check=True, raw=False):
    result = subprocess.run(['adb', '-s', args.serial, *items], capture_output=True, timeout=15)
    if check and result.returncode:
        raise RuntimeError(result.stdout.decode('utf-8', 'replace') + result.stderr.decode('utf-8', 'replace'))
    return result.stdout if raw else result.stdout.decode('utf-8', 'replace').strip()


def sample(pid):
    stat = adb('shell', 'cat', f'/proc/{pid}/stat')
    fields = stat[stat.rfind(')') + 2:].split()
    uptime = adb('shell', 'cat', '/proc/uptime')
    return dict(pid=pid, ticks=int(fields[11]) + int(fields[12]), start_time=fields[19],
                uptime=float(uptime.split()[0]), raw_stat=stat, raw_uptime=uptime)


model = adb('shell', 'getprop', 'ro.product.model')
if model != 'ARGF20':
    raise ValueError('Selected target is not the confirmed RayNeo model')
fingerprint = adb('shell', 'getprop', 'ro.build.fingerprint')
device_serial = adb('shell', 'getprop', 'ro.serialno')
if device_serial != 'BC94240BF25C062':
    raise ValueError('Selected transport is not the confirmed RayNeo device')
apk_path = adb('shell', 'pm', 'path', PACKAGE).removeprefix('package:')
if not re.fullmatch(r'/data/app/[\w./~+=-]+', apk_path):
    raise ValueError('Unexpected installed APK layout')
apk_hash = adb('shell', 'sha256sum', apk_path).split()[0]
hz = int(adb('shell', 'getconf', 'CLK_TCK'))
command = ['adb', '-s', args.serial, 'shell', 'am', 'instrument', '-w', '-r',
           '-e', 'mode', args.mode, '-e', 'seconds', str(args.seconds),
           '-e', 'hardware', args.hardware, '-e', 'probe', args.probe]
if args.media: command += ['-e', 'media', args.media]
command += ['com.wayneshao.bbll.rayneo.tests/com.xx.blbl.rayneo.tests.HardwareMirrorTests']
report = dict(model=model, fingerprint=fingerprint, package=PACKAGE, apk_sha256=apk_hash,
              hardware=args.hardware, probe=args.probe, mode=args.mode, clock_ticks=hz,
              seconds=args.seconds, samples=[], screenshots=[])
log = out / 'instrumentation.txt'
process = None
trace = None
trace_stream = None
started = None
pid = None
deadline = time.monotonic() + 85
try:
    trace_stream = (out / 'device-tags.log').open('wb')
    trace = subprocess.Popen(['adb', '-s', args.serial, 'logcat', '-T', '1', '-v', 'threadtime', '-s',
        'BBLLHardwareMirror:I', 'BBLLHardwareTest:I', 'MediaCodec:I', 'CCodec:I', 'AndroidRuntime:E'],
        stdout=trace_stream, stderr=subprocess.STDOUT)
    with log.open('w', encoding='utf-8') as stream:
        process = subprocess.Popen(command, stdout=stream, stderr=subprocess.STDOUT)
        while process.poll() is None:
            text = log.read_text(encoding='utf-8', errors='replace')
            match = re.search(r'RUNNING pid=(\d+)', text)
            if match and started is None:
                started = time.monotonic(); pid = int(match[1])
                report['samples'].append(sample(pid))
                (out / 'gfxinfo-reset.txt').write_text(adb('shell', 'dumpsys', 'gfxinfo', PACKAGE, 'reset'), encoding='utf-8')
                print('Measuring', pid, args.mode, 'hardware=' + args.hardware, flush=True)
            if started is not None:
                elapsed = time.monotonic() - started
                for index, threshold in enumerate((2.0, 5.0)):
                    name = f'frame-{index}.png'
                    if elapsed >= threshold and name not in report['screenshots']:
                        (out / name).write_bytes(adb('exec-out', 'screencap', '-p', raw=True))
                        report['screenshots'].append(name)
                if elapsed >= args.seconds - 1.5 and len(report['samples']) == 1:
                    report['samples'].append(sample(pid))
                    (out / 'gfxinfo.txt').write_text(adb('shell', 'dumpsys', 'gfxinfo', PACKAGE, 'framestats'), encoding='utf-8')
            if time.monotonic() >= deadline:
                raise TimeoutError('Component check exceeded its bound')
            time.sleep(.1)
        text = log.read_text(encoding='utf-8', errors='replace')
        report['process_exit'] = process.returncode
        report['passed'] = ('INSTRUMENTATION_CODE: -1' in text and 'FAIL ' not in text
                            and 'PASS hardware preference restored' in text)
        print(text, flush=True)
finally:
    if process is not None and process.poll() is None:
        process.terminate()
        process.wait(timeout=5)
    report['cleanup_errors'] = []
    try:
        if trace is not None:
            trace.terminate(); trace.wait(timeout=5)
        if trace_stream is not None:
            trace_stream.close()
        if pid is not None:
            lines = (out / 'device-tags.log').read_text(encoding='utf-8', errors='replace').splitlines()
            (out / 'runtime.log').write_text('\n'.join(line for line in lines
                if len(line.split()) > 2 and line.split()[2] == str(pid)) + '\n', encoding='utf-8')
    except Exception as error:
        report['cleanup_errors'].append(str(error))
    try:
        adb('shell', 'am', 'force-stop', PACKAGE)
        report['stopped'] = not adb('shell', 'pidof', PACKAGE, check=False)
    except Exception as error:
        report['stopped'] = False
        report['cleanup_errors'].append(str(error))
    if len(report['samples']) == 2:
        first, last = report['samples']
        if first['start_time'] != last['start_time']:
            raise RuntimeError('PID was reused during sampling')
        duration = last['uptime'] - first['uptime']
        report['cpu_single_core_percent'] = 100 * (last['ticks'] - first['ticks']) / hz / duration
        report['cpu_sample_seconds'] = duration
    (out / 'report.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
    print(json.dumps({k: v for k, v in report.items() if k not in ('samples', 'fingerprint')}, indent=2), flush=True)
if not report.get('passed') or not report['stopped']:
    raise SystemExit(1)
