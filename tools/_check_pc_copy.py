#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
电脑端工程两份源码一致性校验。

背景：同一份 ChirrupTodo 源码在两个地方各存一份
  A  android_sticky_note/pc/   ← 仓库里跟踪的那份（有远端备份），以它为准
  B  pc_tool/                  ← 本机构建工作区（独立 git 仓，无远端）

口径：A 为准，B 必须与 A 逐字节相同。谁改了 B 忘了同步回 A，这个脚本会报出来。

用法：
  python _check_pc_copy.py             只报告
  python _check_pc_copy.py --sync-b-to-a   把 B 覆盖到 A（A 为准的反向同步，慎用）
"""
import os
import sys
import shutil

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

# 本脚本在 android_sticky_note/tools/ 下，往上三层才是仓库根（2026-11-23-14-57-14）
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
A = os.path.join(ROOT, "android_sticky_note", "pc")   # 仓库里那份，准
B = os.path.join(ROOT, "pc_tool")                     # 构建工作区

# 构建产物与本地产物不比：这些目录两边本来就该不一样，或者根本不该进仓
SKIP_DIRS = {".git", "node_modules", "dist", "bin"}
SKIP_FILES = {"icon_sizes.png"}          # 图标尺寸对照图，pc_tool 侧生成的检查件


def walk(base):
    out = {}
    for dirpath, dirnames, filenames in os.walk(base):
        dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS]
        for name in filenames:
            if name in SKIP_FILES:
                continue
            full = os.path.join(dirpath, name)
            rel = os.path.relpath(full, base).replace("\\", "/")
            out[rel] = full
    return out


def main():
    if not os.path.isdir(A) or not os.path.isdir(B):
        print("找不到目录：%s / %s" % (A, B))
        return 2

    a = walk(A)
    b = walk(B)

    only_a = sorted(set(a) - set(b))
    only_b = sorted(set(b) - set(a))
    differ = []
    for rel in sorted(set(a) & set(b)):
        if open(a[rel], "rb").read() != open(b[rel], "rb").read():
            differ.append(rel)

    if not (only_a or only_b or differ):
        print("OK  两份逐字节相同（%d 个文件）" % len(a))
        return 0

    print("FAIL  两份不一致")
    if differ:
        print("\n内容不同 %d 个：" % len(differ))
        for rel in differ:
            print("   ", rel)
    if only_a:
        print("\n只在仓库 pc/ 里有 %d 个：" % len(only_a))
        for rel in only_a:
            print("   ", rel)
    if only_b:
        print("\n只在 pc_tool/ 里有 %d 个：" % len(only_b))
        for rel in only_b:
            print("   ", rel)

    if "--sync-b-to-a" in sys.argv:
        print("\n按 B→A 同步……")
        for rel in differ:
            shutil.copy2(b[rel], a[rel])
            print("   覆盖", rel)
        for rel in only_b:
            dst = os.path.join(A, rel.replace("/", os.sep))
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            shutil.copy2(b[rel], dst)
            print("   新增", rel)
        print("同步完，再跑一次本脚本确认")
    else:
        print("\n口径：A（仓库 pc/）为准。把差别搬到 A，或把 A 的文件覆盖到 B。")
    return 1


if __name__ == "__main__":
    sys.exit(main())
