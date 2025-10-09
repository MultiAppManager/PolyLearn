import random
import math
from pathlib import Path

random.seed(42)
rows = []

def add_points(label, count, generator):
    for _ in range(count):
        x, y = generator()
        rows.append((label, x, y))

add_points('A', 300, lambda: (
    random.gauss(-4.5, 1.2),
    random.gauss(4.5, 1.3)
))

add_points('B', 300, lambda: (
    random.gauss(4.2, 1.1),
    random.gauss(-4.2, 1.4)
))

add_points('A', 120, lambda: (
    random.gauss(1.5, 1.4),
    random.gauss(1.6, 1.4)
))

add_points('B', 120, lambda: (
    random.gauss(1.3, 1.4),
    random.gauss(1.7, 1.4)
))

add_points('A', 80, lambda: (
    (2.5 + random.gauss(0, 0.2)) * math.cos(random.uniform(0, 2*math.pi)),
    (2.5 + random.gauss(0, 0.2)) * math.sin(random.uniform(0, 2*math.pi))
))

add_points('B', 80, lambda: (
    (1.2 + random.gauss(0, 0.15)) * math.cos(random.uniform(0, 2*math.pi)),
    (1.2 + random.gauss(0, 0.15)) * math.sin(random.uniform(0, 2*math.pi))
))

add_points('A', 30, lambda: (
    random.uniform(-15, 15),
    random.uniform(8, 15)
))

add_points('B', 30, lambda: (
    random.uniform(-15, 15),
    random.uniform(-15, -8)
))

add_points('A', 30, lambda: (
    random.uniform(-12, 12),
    random.uniform(-2, 12)
))

add_points('B', 30, lambda: (
    random.uniform(-12, 12),
    random.uniform(-12, 2)
))

random.shuffle(rows)

path = Path('data/lineClassComplex.txt')
with path.open('w', encoding='utf-8') as fh:
    fh.write('# Challenging dataset combining overlap, non-linear structures, and noise\n')
    fh.write('# Format: label,x,y\n')
    for label, x, y in rows:
        fh.write(f"{label},{x:.5f},{y:.5f}\n")

print('Total rows:', len(rows))
print('Preview:', rows[:3])
