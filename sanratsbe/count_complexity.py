#!/usr/bin/env python3
"""Estimate cyclomatic complexity for Java files."""

import os
import re
import sys

def count_complexity(filepath):
    """Estimate cyclomatic complexity by counting decision points."""
    try:
        with open(filepath, 'r', encoding='utf-8', errors='ignore') as f:
            content = f.read()
    except:
        return 0

    # Count decision points
    decisions = 0
    patterns = [
        r'\bif\s*\(',
        r'\belse\s+if\s*\(',
        r'\bfor\s*\(',
        r'\bwhile\s*\(',
        r'\bcase\s+',
        r'\bcatch\s*\(',
        r'\?\s*[^:]+:',  # ternary
        r'\s&&\s',
        r'\s\|\|\s',
    ]

    for pattern in patterns:
        decisions += len(re.findall(pattern, content))

    return decisions + 1  # base complexity

def analyze_directory(root_dir, module_name):
    """Analyze a module directory."""
    src_path = os.path.join(root_dir, module_name, 'src')
    if not os.path.exists(src_path):
        return []

    results = []
    for dirpath, _, filenames in os.walk(src_path):
        if 'target' in dirpath:
            continue

        for filename in filenames:
            if filename.endswith('.java'):
                filepath = os.path.join(dirpath, filename)
                complexity = count_complexity(filepath)
                rel_path = os.path.relpath(filepath, root_dir)
                results.append((rel_path, complexity, module_name))

    return results

def main():
    root = r'd:\Projects\san-rats\sanratsbe'

    modules = [
        'tabepm-service',
        'employee-service',
        'leave-service',
        'attendance-service',
        'payroll-service',
        'common',
        'extension-point-sdk',
        'techcorp-customizations',
        'healthcare-customizations',
        'manufacturing-customizations'
    ]

    all_results = []
    module_stats = {}

    for module in modules:
        results = analyze_directory(root, module)
        all_results.extend(results)

        if results:
            complexities = [c for _, c, _ in results]
            module_stats[module] = {
                'files': len(results),
                'total': sum(complexities),
                'avg': sum(complexities) / len(complexities),
                'max': max(complexities)
            }

    # Sort by complexity
    all_results.sort(key=lambda x: x[1], reverse=True)

    print("=" * 90)
    print("CYCLOMATIC COMPLEXITY ANALYSIS - AFTER SYSTEM (TABEPM)")
    print("=" * 90)
    print()

    # Per-module stats
    print(f"{'Module':<35} {'Files':>8} {'Total':>10} {'Average':>10} {'Max':>8}")
    print("-" * 90)

    grand_total = 0
    grand_files = 0
    grand_max = 0

    for module in modules:
        if module in module_stats:
            stats = module_stats[module]
            print(f"{module:<35} {stats['files']:>8} {stats['total']:>10} {stats['avg']:>10.1f} {stats['max']:>8}")
            grand_total += stats['total']
            grand_files += stats['files']
            grand_max = max(grand_max, stats['max'])

    print("-" * 90)
    grand_avg = grand_total / grand_files if grand_files > 0 else 0
    print(f"{'TOTAL':<35} {grand_files:>8} {grand_total:>10} {grand_avg:>10.1f} {grand_max:>8}")
    print()

    # Top 15 most complex files
    print("=" * 90)
    print("TOP 15 MOST COMPLEX FILES")
    print("=" * 90)
    print(f"{'Complexity':>10}  {'Module':<30}  File")
    print("-" * 90)
    for filepath, complexity, module in all_results[:15]:
        filename = os.path.basename(filepath)
        print(f"{complexity:>10}  {module:<30}  {filename}")

    print()
    print("=" * 90)
    print("SUMMARY FOR METRIC TABLE")
    print("=" * 90)
    print(f"Total Cyclomatic Complexity:     {grand_total}")
    print(f"Total Files Analyzed:            {grand_files}")
    print(f"Average Complexity per File:     {grand_avg:.1f}")
    print(f"Max Complexity (single file):    {grand_max}")
    print(f"Files with Complexity > 20:      {len([r for r in all_results if r[1] > 20])}")
    print(f"Files with Complexity > 50:      {len([r for r in all_results if r[1] > 50])}")
    print("=" * 90)

if __name__ == '__main__':
    main()
