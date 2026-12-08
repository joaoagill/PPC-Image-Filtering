import csv
import itertools
import json
import random
import statistics
import subprocess
from pathlib import Path

FILTERS = ['Gaussian', 'Grayscale', 'Sobel']
IMAGES = ['original', 'alternative']
IMAGE_SIZE = 2048
THREADS = 6
STRATEGY = 'BLOCK'
ROUNDS = 10
WARMUP = 5
ITERATIONS = 5
ROOT = Path(__file__).resolve().parent
JAR = ROOT / 'target' / 'benchmarks.jar'
OUT = ROOT / 'results' / 'image_comparison'


def main():
    if not JAR.is_file():
        raise FileNotFoundError(f'{JAR} not found. Run mvn clean verify first.')
    OUT.mkdir(parents=True, exist_ok=True)
    if (OUT / 'schedule.json').exists() or any(OUT.glob('run_*.json')):
        raise RuntimeError(f'Existing experiment in {OUT}. Rename that directory before starting a new experiment.')
    rng = random.Random(42)
    schedule = []
    for round_id in range(1, ROUNDS + 1):
        configs = list(itertools.product(FILTERS, IMAGES))
        rng.shuffle(configs)
        for filter_name, image in configs:
            schedule.append(dict(execution_order=len(schedule)+1, round=round_id,
                                 filter=filter_name, image=image))
    (OUT / 'schedule.json').write_text(json.dumps(schedule, indent=2), encoding='utf-8')
    fields = ['execution_order', 'round', 'filter', 'image', 'image_size', 'threads', 'strategy', 'time', 'std', 'unit'] + [f'iteration_{i}' for i in range(1, ITERATIONS+1)]
    with (OUT / 'compiled_results.csv').open('w', newline='', encoding='utf-8') as csv_file:
        writer = csv.DictWriter(csv_file, fieldnames=fields)
        writer.writeheader()
        for config in schedule:
            order = config['execution_order']
            name = config['filter']
            image = config['image']
            json_path = OUT / f'run_{order:03d}.json'
            log_path = OUT / f'run_{order:03d}.log'
            command = ['java', '-jar', str(JAR), f'image_filters.{name}Benchmark.parallel$',
                       '-p', f'imageSize={IMAGE_SIZE}', '-p', f'nThreads={THREADS}',
                       '-p', f'strategy={STRATEGY}', '-p', f'imageContent={image}',
                       '-f', '1', '-wi', str(WARMUP), '-i', str(ITERATIONS),
                       '-w', '1s', '-r', '1s', '-t', '1',
                       '-jvmArgs', '-Xms4g -Xmx4g -XX:+UseG1GC',
                       '-foe', 'true', '-rf', 'json', '-rff', str(json_path)]
            print(f'[{order}/{len(schedule)}] Round {config["round"]}: {name}, {image}', flush=True)
            with log_path.open('w', encoding='utf-8') as log:
                try:
                    subprocess.run(command, cwd=ROOT, stdout=log, stderr=subprocess.STDOUT, check=True)
                except subprocess.CalledProcessError as exc:
                    raise RuntimeError(f'Benchmark failed. See {log_path}') from exc
            results = json.loads(json_path.read_text(encoding='utf-8'))
            if len(results) != 1:
                raise ValueError(f'Expected one benchmark result in {json_path}')
            metric = results[0]['primaryMetric']
            raw = metric['rawData']
            if len(raw) != 1 or len(raw[0]) != ITERATIONS:
                raise ValueError(f'Unexpected fork or iteration count in {json_path}')
            times = raw[0]
            row = dict(config, image_size=IMAGE_SIZE, threads=THREADS, strategy=STRATEGY,
                       time=statistics.mean(times), std=statistics.stdev(times), unit=metric['scoreUnit'])
            row.update({f'iteration_{i}': value for i, value in enumerate(times, 1)})
            writer.writerow(row)
            csv_file.flush()
            print(f'  {row["time"]:.3f} {row["unit"]}', flush=True)
    print(f'Finished. Results: {OUT / "compiled_results.csv"}')


if __name__ == '__main__':
    main()
