import argparse
import itertools
import random
import subprocess
import json
import hashlib
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent
JAR = ROOT / 'target' / 'benchmarks.jar'
FILTERS = ['GaussianBenchmark', 'GrayscaleBenchmark', 'SobelBenchmark']
SIZES = [1024, 2048, 4096]
THREADS = [2, 4, 6, 8, 12]
STRATEGIES = ['BLOCK', 'CYCLIC']
FORKS = 10
WARMUP = 5
MEASUREMENTS = 5
SEED = 42
JVM_ARGS = '-Xms4g -Xmx4g -XX:+UseG1GC'


def valid(path, config, measurements):
    try:
        data = json.loads(path.read_text(encoding='utf-8'))
        if len(data) != 1:
            return False
        r = data[0]
        raw = r['primaryMetric']['rawData']
        return (r['benchmark'] == config['benchmark'] and
                r['params'] == config['params'] and
                r['primaryMetric']['scoreUnit'] == 'ms/op' and
                len(raw) == 1 and len(raw[0]) == measurements and
                all(isinstance(x, (int, float)) and 0 < x < float('inf') for x in raw[0]))
    except (OSError, ValueError, KeyError, TypeError, IndexError):
        return False


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--pilot', action='store_true')
    args = parser.parse_args()
    sizes = [1024] if args.pilot else SIZES
    threads = [4] if args.pilot else THREADS
    rounds = 1 if args.pilot else FORKS
    warmup = 1 if args.pilot else WARMUP
    measurements = 2 if args.pilot else MEASUREMENTS
    out = ROOT / 'results' / ('randomized_pilot_5iter' if args.pilot else 'randomized_5iter')
    out.mkdir(parents=True, exist_ok=True)
    if not JAR.is_file():
        raise SystemExit(f'JAR not found: {JAR}. Run mvn clean verify first.')
    configs = []
    for f, size in itertools.product(FILTERS, sizes):
        configs.append(dict(benchmark=f'image_filters.{f}.sequential', params=dict(imageSize=str(size), nThreads='1', strategy='BLOCK')))
    for f, size, t, s in itertools.product(FILTERS, sizes, threads, STRATEGIES):
        configs.append(dict(benchmark=f'image_filters.{f}.parallel', params=dict(imageSize=str(size), nThreads=str(t), strategy=s)))
    rng = random.Random(SEED)
    schedule = []
    for round_id in range(1, rounds + 1):
        shuffled = configs.copy()
        rng.shuffle(shuffled)
        for config in shuffled:
            schedule.append(dict(config, round=round_id, execution_order=len(schedule)+1))
    java = subprocess.run(['java', '-version'], capture_output=True, text=True, check=True)
    manifest = dict(jar_sha256=hashlib.sha256(JAR.read_bytes()).hexdigest(), java_version=java.stdout+java.stderr, seed=SEED, warmup=warmup, measurements=measurements, duration='1s', jvm_args=JVM_ARGS, schedule=schedule)
    manifest_path = out / 'schedule.json'
    if manifest_path.exists():
        if json.loads(manifest_path.read_text(encoding='utf-8')) != manifest:
            raise SystemExit('Existing schedule or environment differs. Rename the results directory before starting a new experiment.')
    else:
        manifest_path.write_text(json.dumps(manifest, indent=2), encoding='utf-8')
    start = time.perf_counter()
    for config in schedule:
        run_id = config['execution_order']
        path = out / f'run_{run_id:04d}.json'
        if valid(path, config, measurements):
            print(f'Skip completed {run_id}/{len(schedule)}', flush=True)
            continue
        temp = out / f'run_{run_id:04d}.partial.json'
        temp.unlink(missing_ok=True)
        cmd = ['java', '-jar', str(JAR), '^'+config['benchmark'].replace('.', r'\.')+'$', '-f', '1', '-t', '1', '-wi', str(warmup), '-i', str(measurements), '-w', '1s', '-r', '1s', '-jvmArgs', JVM_ARGS, '-rf', 'json', '-rff', str(temp), '-foe', 'true']
        for key, value in config['params'].items():
            cmd.extend(['-p', f'{key}={value}'])
        print(f'Run {run_id}/{len(schedule)} | Round {config["round"]} | {config["benchmark"]} | {config["params"]}', flush=True)
        with (out / f'run_{run_id:04d}.log').open('w', encoding='utf-8') as log:
            subprocess.run(cmd, cwd=ROOT, stdout=log, stderr=subprocess.STDOUT, check=True)
        if not valid(temp, config, measurements):
            raise SystemExit(f'Invalid result: {temp}. Inspect the corresponding log.')
        temp.replace(path)
    print(f'Finished. Results: {out}. Session duration: {(time.perf_counter()-start)/60:.1f} minutes.')


if __name__ == '__main__':
    main()
