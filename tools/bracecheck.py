#!/usr/bin/env python3
"""بررسی ساختاری سادهٔ فایل‌های PHP: فقط داخل تگ‌های <?php ... ?> آکولاد/پرانتز/براکت را می‌سنجد."""
import sys, re

def strip_php_code(src: str) -> str:
    """فقط محتوای بلوک‌های PHP را برمی‌گرداند (HTML بیرون نادیده گرفته می‌شود)."""
    out = []
    i, n = 0, len(src)
    in_php = False
    while i < n:
        if not in_php:
            m = re.compile(r'<\?(php\b|=)?').search(src, i)
            if not m:
                break
            in_php = True
            i = m.end()
            if m.group(1) == '=':
                out.append('echo ')
            continue
        j = src.find('?>', i)
        end = n if j < 0 else j
        out.append(src[i:end])
        out.append('\n')
        i = n if j < 0 else j + 2
        in_php = False
    return ''.join(out)

def strip_literals(src: str) -> str:
    out = []
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        nxt = src[i+1] if i+1 < n else ''
        if c == '/' and nxt == '*':
            j = src.find('*/', i+2)
            i = n if j < 0 else j+2
            continue
        if (c == '/' and nxt == '/') or c == '#':
            j = src.find('\n', i)
            i = n if j < 0 else j
            continue
        if c in ('"', "'"):
            q = c
            i += 1
            while i < n:
                if src[i] == '\\':
                    i += 2
                    continue
                if src[i] == q:
                    i += 1
                    break
                i += 1
            out.append(' ')
            continue
        if src.startswith('<<<', i):
            m = re.match(r"<<<(['\"]?)([A-Za-z_]\w*)\1\r?\n", src[i:])
            if m:
                tag = m.group(2)
                start = i + m.end()
                endm = re.search(r"\n\s*" + re.escape(tag) + r"\s*;?", src[start:])
                i = start + (endm.end() if endm else len(src) - start)
                out.append(' ')
                continue
        out.append(c)
        i += 1
    return ''.join(out)

def check(path: str) -> list:
    src = open(path, encoding='utf-8', errors='replace').read()
    code = strip_literals(strip_php_code(src))
    pairs = {')': '(', '}': '{', ']': '['}
    stack, errs, line = [], [], 1
    for ch in code:
        if ch == '\n':
            line += 1
        elif ch in '({[':
            stack.append((ch, line))
        elif ch in ')}]':
            if not stack or stack[-1][0] != pairs[ch]:
                errs.append(f'{path}:{line} بستن ناهماهنگ {ch}')
                return errs
            stack.pop()
    for ch, ln in stack:
        errs.append(f'{path}:{ln} باز مانده {ch}')
    return errs

if __name__ == '__main__':
    bad = 0
    for p in sys.argv[1:]:
        e = check(p)
        if e:
            bad += 1
            print('\n'.join(e))
    print('OK' if not bad else f'{bad} file(s) with issues')
