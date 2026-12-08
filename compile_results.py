import argparse
import csv
import json
import statistics
import math
from pathlib import Path

ROOT = Path(__file__).resolve().parent

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--pilot', action='store_true')
    args = parser.parse_args()
    folder = ROOT / 'results' / ('randomized_pilot_5iter' if args.pilot else 'randomized_5iter')
    manifest = json.loads((folder / 'schedule.json').read_text(encoding='utf-8'))
    n = manifest['measurements']
    rows, missing = [], []
    for config in manifest['schedule']:
        run = config['execution_order']
        path = folder / f'run_{run:04d}.json'
        if not path.exists():
            missing.append(run)
            continue
        data = json.loads(path.read_text(encoding='utf-8'))
        if len(data) != 1:
            raise ValueError(f'Expected one benchmark in {path}')
        result = data[0]
        metric = result['primaryMetric']
        raw = metric['rawData']
        if (result['benchmark'] != config['benchmark'] or result['params'] != config['params']
                or metric['scoreUnit'] != 'ms/op' or len(raw) != 1 or len(raw[0]) != n
                or not all(isinstance(x, (int, float)) and math.isfinite(x) and x > 0 for x in raw[0])):
            raise ValueError(f'Invalid or mismatched result: {path}')
        values = raw[0]
        name, method = result['benchmark'].split('.')[-2:]
        p = result['params']
        rows.append(dict(execution_order=run, round=config['round'], filter=name.removesuffix('Benchmark'),
                         method=method, image_size=int(p['imageSize']), threads=int(p['nThreads']), strategy=p['strategy'],
                         **{f'iteration_{i}': v for i, v in enumerate(values, 1)},
                         time=statistics.mean(values), std=statistics.stdev(values) if n > 1 else '', unit=metric['scoreUnit']))
    if not rows:
        raise SystemExit('No completed results found.')
    output = folder / ('compiled_results_partial.csv' if missing else 'compiled_results.csv')
    with output.open('w', newline='', encoding='utf-8') as f:
        writer = csv.DictWriter(f, fieldnames=list(rows[0]))
        writer.writeheader()
        writer.writerows(rows)
    print(f'Saved {len(rows)} / {len(manifest["schedule"])} runs to {output}')
    if missing:
        print(f'WARNING: {len(missing)} runs missing. Dataset is incomplete; rerun extraction after benchmarking finishes.')
    for method in ('sequential', 'parallel'):
        print(f'{method}: {sum(r["method"] == method for r in rows)}')

if __name__ == '__main__':
    main()
