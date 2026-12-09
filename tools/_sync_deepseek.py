#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
DeepSeek 契约生成器：一份契约，生成两端源码里的常量。

契约（唯一出处）：android_sticky_note/shared/deepseek-contract.json
生成目标：
  1. android_sticky_note/app/src/main/java/com/passheep/sticky_note/data/remote/DeepSeekClient.kt
  2. android_sticky_note/pc/src/deepseek.ts
  3. pc_tool/src/deepseek.ts                       （与 2 逐字节相同，改完顺手一起写）

生成的是三段：三个 URL、chat 三个参数、21 行系统提示词。
每段外面套一对标记注释，脚本认标记；没有标记时按旧格式匹配一次，之后就一直靠标记。

用法：
  python _sync_deepseek.py            写入
  python _sync_deepseek.py --check    只校验，有差别就 exit 1（进验收清单）
"""
import json
import os
import re
import sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

# 本脚本在 android_sticky_note/tools/ 下，往上三层才是仓库根（2026-11-23-14-57-14）
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
CONTRACT = os.path.join(ROOT, "android_sticky_note", "shared", "deepseek-contract.json")

KOTLIN = os.path.join(
    ROOT, "android_sticky_note", "app", "src", "main", "java", "com", "passheep",
    "sticky_note", "data", "remote", "DeepSeekClient.kt",
)
TS_TARGETS = [
    os.path.join(ROOT, "android_sticky_note", "pc", "src", "deepseek.ts"),
    os.path.join(ROOT, "pc_tool", "src", "deepseek.ts"),
]

MARK = "deepseek-contract"
# 连行尾换行一起吃掉，否则剥标记会留下空行，脚本就不幂等了
MARK_RE = re.compile(r"^[ \t]*//\s*[<>]{3}\s*GEN\s+" + MARK + r"\b[^\n]*(?:\n|$)", re.M)


def strip_marks(text):
    return MARK_RE.sub("", text)


def fmt_num(v):
    if isinstance(v, bool):
        return "true" if v else "false"
    if isinstance(v, int):
        return str(v)
    return ("%g" % v)


def wrap(indent, key, body):
    """给一段生成的代码套标记。body 是已经带好缩进的多行文本（不含首尾空行）。"""
    begin = "%s// >>> GEN %s %s   由 _sync_deepseek.py 生成，别手改" % (indent, MARK, key)
    end = "%s// <<< GEN %s %s" % (indent, MARK, key)
    return begin + "\n" + body + "\n" + end


# ---------------- Kotlin ----------------

def kotlin_urls(ct, indent):
    u = ct["urls"]
    lines = [
        '%sconst val ASR_URL = "%s"' % (indent, u["asr"]),
        '%sconst val CHAT_URL = "%s"' % (indent, u["chat"]),
        '%sconst val BALANCE_URL = "%s"' % (indent, u["balance"]),
    ]
    return wrap(indent, "urls", "\n".join(lines))


def kotlin_params(ct, indent):
    c = ct["chat"]
    lines = [
        '%sput("model", "%s")' % (indent, c["model"]),
        '%sput("temperature", %s)' % (indent, fmt_num(c["temperature"])),
        '%sput("max_tokens", %s)' % (indent, fmt_num(c["max_tokens"])),
    ]
    return wrap(indent, "chat-params", "\n".join(lines))


def kotlin_prompt(ct, indent):
    # 原格式：val SYSTEM_PROMPT = """ 换行，内容每行缩进 12，结尾 """ .trimIndent()
    body_indent = indent + "    "
    lines = [body_indent + l if l.strip() else "" for l in ct["system_prompt"]]
    block = (
        '%sval SYSTEM_PROMPT = """\n' % indent
        + "\n".join(lines) + "\n"
        + '%s""".trimIndent()' % indent
    )
    return wrap(indent, "system-prompt", block)


KT_PATTERNS = {
    "urls": re.compile(
        r'^([ \t]*)const val ASR_URL = [^\n]*\n[ \t]*const val CHAT_URL = [^\n]*\n[ \t]*const val BALANCE_URL = [^\n]*',
        re.M,
    ),
    "chat-params": re.compile(
        r'^([ \t]*)put\("model", [^\n]*\n[ \t]*put\("temperature", [^\n]*\n[ \t]*put\("max_tokens", [^\n]*',
        re.M,
    ),
    "system-prompt": re.compile(
        r'^([ \t]*)val SYSTEM_PROMPT = """[\s\S]*?"""\.trimIndent\(\)',
        re.M,
    ),
}
KT_RENDER = {"urls": kotlin_urls, "chat-params": kotlin_params, "system-prompt": kotlin_prompt}


# ---------------- TypeScript ----------------

def ts_urls(ct, indent):
    u = ct["urls"]
    lines = [
        "%sconst ASR_URL = '%s';" % (indent, u["asr"]),
        "%sconst CHAT_URL = '%s';" % (indent, u["chat"]),
        "%sconst BALANCE_URL = '%s';" % (indent, u["balance"]),
    ]
    return wrap(indent, "urls", "\n".join(lines))


def ts_params(ct, indent):
    c = ct["chat"]
    lines = [
        "%smodel: '%s'," % (indent, c["model"]),
        "%stemperature: %s," % (indent, fmt_num(c["temperature"])),
        "%smax_tokens: %s," % (indent, fmt_num(c["max_tokens"])),
    ]
    return wrap(indent, "chat-params", "\n".join(lines))


def ts_prompt(ct, indent):
    lines = ct["system_prompt"]
    block = "%sconst SYSTEM_PROMPT = `%s" % (indent, lines[0])
    if len(lines) > 1:
        block += "\n" + "\n".join(lines[1:])
    block += "`;"
    return wrap(indent, "system-prompt", block)


TS_PATTERNS = {
    "urls": re.compile(
        r"^([ \t]*)const ASR_URL = [^\n]*\n[ \t]*const CHAT_URL = [^\n]*\n[ \t]*const BALANCE_URL = [^\n]*",
        re.M,
    ),
    "chat-params": re.compile(
        r"^([ \t]*)model: [^\n]*\n[ \t]*temperature: [^\n]*\n[ \t]*max_tokens: [^\n]*",
        re.M,
    ),
    "system-prompt": re.compile(r"^([ \t]*)const SYSTEM_PROMPT = `[\s\S]*?`;", re.M),
}
TS_RENDER = {"urls": ts_urls, "chat-params": ts_params, "system-prompt": ts_prompt}


def patch(text, patterns, renders, ct):
    text = strip_marks(text)
    for key in ("urls", "chat-params", "system-prompt"):
        m = patterns[key].search(text)
        if not m:
            raise SystemExit("匹配不到 %s 段，源码结构可能变了，先看一眼再跑" % key)
        indent = m.group(1)
        text = text[: m.start()] + renders[key](ct, indent) + text[m.end():]
    return text


def kotlin_prompt_value(text):
    """按 trimIndent 的语义算出 Kotlin 里那段字符串实际的值，用来跟契约对账。"""
    m = re.search(r'val SYSTEM_PROMPT = """\n?([\s\S]*?)\n[ \t]*"""\.trimIndent\(\)', text)
    if not m:
        return None
    raw = m.group(1)
    lines = raw.split("\n")
    while lines and not lines[0].strip():
        lines.pop(0)
    while lines and not lines[-1].strip():
        lines.pop()
    indents = [len(l) - len(l.lstrip()) for l in lines if l.strip()]
    cut = min(indents) if indents else 0
    return "\n".join(l[cut:] if l.strip() else "" for l in lines)


def ts_prompt_value(text):
    m = re.search(r"const SYSTEM_PROMPT = `([\s\S]*?)`;", text)
    return m.group(1) if m else None


def main():
    check_only = "--check" in sys.argv
    ct = json.load(open(CONTRACT, encoding="utf-8"))
    expect_prompt = "\n".join(ct["system_prompt"])

    jobs = [(KOTLIN, KT_PATTERNS, KT_RENDER), ]
    for p in TS_TARGETS:
        jobs.append((p, TS_PATTERNS, TS_RENDER))

    changed, problems = [], []
    planned = {}
    for path, patterns, renders in jobs:
        old = open(path, encoding="utf-8").read()
        new = patch(old, patterns, renders, ct)
        planned[path] = new
        if new != old:
            changed.append(path)

    # 生成结果反查：值必须跟契约一字不差
    kv = kotlin_prompt_value(planned[KOTLIN])
    if kv != expect_prompt:
        problems.append("Kotlin 提示词值与契约不符（生成器有 bug，别写盘）")
    for p in TS_TARGETS:
        if ts_prompt_value(planned[p]) != expect_prompt:
            problems.append("%s 提示词值与契约不符" % os.path.relpath(p, ROOT))
    if planned[TS_TARGETS[0]] != planned[TS_TARGETS[1]]:
        problems.append("两份 deepseek.ts 生成结果不一致")

    if problems:
        for p in problems:
            print("FAIL ", p)
        return 2

    if check_only:
        if changed:
            print("FAIL  以下文件与契约不一致（跑一次不带 --check 的）")
            for p in changed:
                print("   ", os.path.relpath(p, ROOT))
            return 1
        print("OK  两端 DeepSeek 常量与契约一致（%d 行提示词，3 个 URL，3 个参数）" % len(ct["system_prompt"]))
        return 0

    for path in changed:
        open(path, "w", encoding="utf-8", newline="\n").write(planned[path])
        print("写入", os.path.relpath(path, ROOT))
    if not changed:
        print("无需改动，两端已与契约一致")
    for p in TS_TARGETS:
        print("  提示词实测值 %d 字符 / %d 行" % (len(expect_prompt), len(ct["system_prompt"])))
        break
    return 0


if __name__ == "__main__":
    sys.exit(main())
