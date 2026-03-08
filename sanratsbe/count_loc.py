#!/usr/bin/env python3
"""Count lines of code for the After System (TABEPM)"""

import os
import re
from collections import defaultdict

def count_lines(filepath):
    """Count total, blank, comment, and code lines in a Java file."""
    try:
        with open(filepath, 'r', encoding='utf-8', errors='ignore') as f:
            lines = f.readlines()
    except:
        return 0, 0, 0, 0

    total = len(lines)
    blank = 0
    comment = 0
    in_block_comment = False

    for line in lines:
        stripped = line.strip()

        if not stripped:
            blank += 1
            continue

        # Block comment handling
        if in_block_comment:
            comment += 1
            if '*/' in stripped:
                in_block_comment = False
            continue

        if stripped.startswith('/*'):
            comment += 1
            if '*/' not in stripped:
                in_block_comment = True
            continue

        if stripped.startswith('//') or stripped.startswith('*'):
            comment += 1
            continue

    code = total - blank - comment
    return total, blank, comment, code

def analyze_directory(root_dir, module_name):
    """Analyze a module directory."""
    results = {
        'module': module_name,
        'files': 0,
        'total': 0,
        'blank': 0,
        'comment': 0,
        'code': 0
    }

    src_path = os.path.join(root_dir, module_name, 'src')
    if not os.path.exists(src_path):
        return results

    for dirpath, _, filenames in os.walk(src_path):
        # Skip target directories
        if 'target' in dirpath:
            continue

        for filename in filenames:
            if filename.endswith('.java'):
                filepath = os.path.join(dirpath, filename)
                total, blank, comment, code = count_lines(filepath)
                results['files'] += 1
                results['total'] += total
                results['blank'] += blank
                results['comment'] += comment
                results['code'] += code

    return results

def main():
    root = r'd:\Projects\san-rats\sanratsbe'

    # Define modules by category
    core_services = [
        'tabepm-service',
        'employee-service',
        'leave-service',
        'attendance-service',
        'payroll-service'
    ]

    shared_modules = [
        'common',
        'extension-point-sdk'
    ]

    customization_services = [
        'techcorp-customizations',
        'healthcare-customizations',
        'manufacturing-customizations'
    ]

    all_modules = core_services + shared_modules + customization_services

    print("=" * 80)
    print("AFTER SYSTEM (TABEPM) - LINES OF CODE ANALYSIS")
    print("=" * 80)
    print()

    results = []
    for module in all_modules:
        result = analyze_directory(root, module)
        results.append(result)

    # Print per-module breakdown
    print(f"{'Module':<35} {'Files':>8} {'Total':>10} {'Blank':>8} {'Comment':>10} {'Code':>10}")
    print("-" * 80)

    core_total = {'files': 0, 'total': 0, 'blank': 0, 'comment': 0, 'code': 0}
    shared_total = {'files': 0, 'total': 0, 'blank': 0, 'comment': 0, 'code': 0}
    custom_total = {'files': 0, 'total': 0, 'blank': 0, 'comment': 0, 'code': 0}

    print("\n[CORE SERVICES]")
    for r in results:
        if r['module'] in core_services:
            print(f"{r['module']:<35} {r['files']:>8} {r['total']:>10} {r['blank']:>8} {r['comment']:>10} {r['code']:>10}")
            for key in ['files', 'total', 'blank', 'comment', 'code']:
                core_total[key] += r[key]
    print(f"{'  CORE SUBTOTAL':<35} {core_total['files']:>8} {core_total['total']:>10} {core_total['blank']:>8} {core_total['comment']:>10} {core_total['code']:>10}")

    print("\n[SHARED MODULES]")
    for r in results:
        if r['module'] in shared_modules:
            print(f"{r['module']:<35} {r['files']:>8} {r['total']:>10} {r['blank']:>8} {r['comment']:>10} {r['code']:>10}")
            for key in ['files', 'total', 'blank', 'comment', 'code']:
                shared_total[key] += r[key]
    print(f"{'  SHARED SUBTOTAL':<35} {shared_total['files']:>8} {shared_total['total']:>10} {shared_total['blank']:>8} {shared_total['comment']:>10} {shared_total['code']:>10}")

    print("\n[TENANT CUSTOMIZATION SERVICES]")
    for r in results:
        if r['module'] in customization_services:
            print(f"{r['module']:<35} {r['files']:>8} {r['total']:>10} {r['blank']:>8} {r['comment']:>10} {r['code']:>10}")
            for key in ['files', 'total', 'blank', 'comment', 'code']:
                custom_total[key] += r[key]
    print(f"{'  CUSTOMIZATION SUBTOTAL':<35} {custom_total['files']:>8} {custom_total['total']:>10} {custom_total['blank']:>8} {custom_total['comment']:>10} {custom_total['code']:>10}")

    # Grand total
    grand_total = {key: core_total[key] + shared_total[key] + custom_total[key] for key in core_total}
    print()
    print("=" * 80)
    print(f"{'GRAND TOTAL':<35} {grand_total['files']:>8} {grand_total['total']:>10} {grand_total['blank']:>8} {grand_total['comment']:>10} {grand_total['code']:>10}")
    print("=" * 80)

    # Summary for the metric table
    print("\n")
    print("=" * 80)
    print("SUMMARY FOR METRIC TABLE (After System)")
    print("=" * 80)
    print(f"Total Java Files:                    {grand_total['files']}")
    print(f"Total Lines (incl. blank/comment):   {grand_total['total']}")
    print(f"Total Blank Lines:                   {grand_total['blank']}")
    print(f"Total Comment Lines:                 {grand_total['comment']}")
    print(f"Total Code Lines:                    {grand_total['code']}")
    print(f"Core Service LOC:                    {core_total['code']}")
    print(f"Shared Module LOC:                   {shared_total['code']}")
    print(f"Customization Service LOC:           {custom_total['code']}")
    print("=" * 80)

if __name__ == '__main__':
    main()
