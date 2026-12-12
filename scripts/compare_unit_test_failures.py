#!/usr/bin/env python3
"""Compare complete JUnit XML runs using (module, class, method) identities."""

from __future__ import annotations

import argparse
from collections import Counter
import csv
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

MODULES = ("app", "design-system")
PASSED, SKIPPED, FAILED = "passed", "skipped", "failed"
STATUS_ORDER = (PASSED, SKIPPED, FAILED)
Key = tuple[str, str, str]


def result_directories(arguments: list[str]) -> dict[str, Path]:
    directories = {}
    for argument in arguments:
        module, separator, path = argument.partition("=")
        if not separator or module not in MODULES or not path or module in directories:
            raise ValueError(f"无效或重复的结果参数：{argument}，需为 MODULE=DIR")
        directories[module] = Path(path)
    if set(directories) != set(MODULES):
        raise ValueError(f"缺少结果目录：{', '.join(sorted(set(MODULES) - directories.keys()))}")
    return directories


def case_status(case: ET.Element) -> str:
    if case.find("failure") is not None or case.find("error") is not None:
        return FAILED
    return SKIPPED if case.find("skipped") is not None else PASSED


def read_results(directories: dict[str, Path]) -> dict[Key, str]:
    keys: dict[Key, str] = {}
    sources: dict[Key, Path] = {}
    for module, directory in directories.items():
        count = 0
        for xml in sorted(directory.glob("TEST-*.xml")):
            try:
                root = ET.parse(xml).getroot()
            except ET.ParseError as error:
                raise ValueError(f"无法解析 {xml}：{error}") from error
            cases = root.findall("testcase")
            if root.tag != "testsuite" or root.get("tests") != str(len(cases)):
                raise ValueError(f"{xml} 的 testsuite 用例计数与实际节点不符")
            for case in cases:
                class_name = case.get("classname", "")
                method = case.get("name", "").removesuffix("()")
                if not class_name.strip() or not method.strip():
                    raise ValueError(f"{xml} 中的 testcase 缺少 classname 或 name")
                key = (module, class_name, method)
                status = case_status(case)
                if key in keys:
                    worst = max((keys[key], status), key=STATUS_ORDER.index)
                    raise ValueError(f"重复用例 {display_key(key)}，最差状态 {worst}：{sources[key]}、{xml}")
                keys[key] = status
                sources[key] = xml
                count += 1
        if count == 0:
            raise ValueError(f"{module} 没有 testcase：{directory}")
    return keys


def display_key(key: Key) -> str:
    module, class_name, method = key
    return f"{module}:{class_name}#{method}"


def counts(keys: dict[Key, str]) -> Counter:
    return Counter(key[0] for key in keys)


def write_snapshot(directories: dict[str, Path], out: Path) -> int:
    keys = read_results(directories)
    out.parent.mkdir(parents=True, exist_ok=True)
    with out.open("w", encoding="utf-8", newline="") as handle:
        writer = csv.writer(handle, delimiter="\t")
        writer.writerows((*key, keys[key]) for key in sorted(keys))
    for module, count in sorted(counts(keys).items()):
        failed = sum(key[0] == module and status == FAILED for key, status in keys.items())
        print(f"{module}：{count} 个用例，{failed} 个失败")
    print(f"快照写入 {out}")
    return 0


def read_snapshot(path: Path) -> dict[Key, str]:
    keys: dict[Key, str] = {}
    with path.open(encoding="utf-8", newline="") as handle:
        for line, row in enumerate(csv.reader(handle, delimiter="\t", strict=True), 1):
            if len(row) != 4:
                raise ValueError(f"{path}:{line} 需为四列 TSV，请从双模块 XML 重新生成")
            module, class_name, method, status = row
            key = (module, class_name, method)
            if (module not in MODULES or not class_name.strip() or not method.strip()
                    or status not in STATUS_ORDER or key in keys):
                raise ValueError(f"{path}:{line} 含无效字段、状态或重复键")
            keys[key] = status
    if set(counts(keys)) != set(MODULES):
        raise ValueError(f"{path} 缺少模块结果")
    return keys


def compare(before: Path, after: Path, minimum_counts: Path | None = None) -> int:
    old, new = read_snapshot(before), read_snapshot(after)
    old_counts, new_counts = counts(old), counts(new)
    below_minimum = False
    floors = {}
    if minimum_counts is not None:
        for line in minimum_counts.read_text(encoding="utf-8").splitlines():
            module, _, count = line.partition("=")
            if module not in MODULES or module in floors or not count.isdecimal() or int(count) < 1:
                raise ValueError(f"{minimum_counts} 中的模块用例下限无效：{line}")
            floors[module] = int(count)
        if set(floors) != set(MODULES):
            raise ValueError(f"{minimum_counts} 缺少模块用例下限")
    for module in MODULES:
        print(f"{module} 用例：{old_counts[module]} → {new_counts[module]}")
        if new_counts[module] < floors.get(module, 0):
            print(f"{module} 用例数少于下限 {floors[module]}")
            below_minimum = True
    groups = {
        "本轮仍失败": [k for k in new if new[k] == FAILED and old.get(k) == FAILED],
        "已修复": [k for k in new if new[k] == PASSED and old.get(k) == FAILED],
        "新增失败": [k for k in new if new[k] == FAILED and old.get(k) != FAILED],
        "消失用例": set(old) - set(new),
        "新增跳过": [k for k in new if new[k] == SKIPPED and old.get(k) != SKIPPED],
        "新增用例": set(new) - set(old),
    }
    for label, group in groups.items():
        print(f"{label}：{len(group)}")
        for key in sorted(group):
            print(f"  {display_key(key)}")
    return int(below_minimum or any(groups[label] for label in ("新增失败", "消失用例", "新增跳过")))


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    snap = sub.add_parser("snapshot")
    snap.add_argument("--results", action="append", required=True, metavar="MODULE=DIR")
    snap.add_argument("--out", type=Path, required=True)
    cmp_parser = sub.add_parser("compare")
    cmp_parser.add_argument("--before", type=Path, required=True)
    cmp_parser.add_argument("--after", type=Path, required=True)
    cmp_parser.add_argument("--minimum-counts", type=Path)
    args = parser.parse_args(argv)
    try:
        if args.command == "snapshot":
            return write_snapshot(result_directories(args.results), args.out)
        return compare(args.before, args.after, args.minimum_counts)
    except (OSError, ValueError, csv.Error) as error:
        print(error, file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
