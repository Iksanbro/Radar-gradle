"""Описание для CurseForge и Modrinth: release/curseforge_description.md -> release/curseforge_description.html
(CurseForge) и release/modrinth_description.md (Modrinth - тот же Markdown со спойлерами <details>).

Режим Markdown на CurseForge не понимает <details>; спойлеры CurseForge - <div class="spoiler"> в режиме WYSIWYG.
Каждый <details><summary><b>Заголовок</b></summary> становится заголовком (h2 - верхний уровень, h3 - вложенный) и
блоком-спойлером под ним. Вставлять: редактор описания -> WYSIWYG -> кнопка «</>» (исходный код) -> заменить всё.

Запуск (нужен пакет markdown: pip install markdown):
    python3 devtools/curseforge_description_html.py
"""
import re
import sys

import markdown

src = sys.argv[1] if len(sys.argv) > 1 else 'release/curseforge_description.md'
out = sys.argv[2] if len(sys.argv) > 2 else 'release/curseforge_description.html'
lines = open(src, encoding='utf-8').read().split('\n')
res = []
depth = 0
i = 0
while i < len(lines):
    line = lines[i]
    if line.strip() == '<details>':
        depth += 1
        m = re.match(r'<summary><b>(.*)</b></summary>', lines[i + 1].strip())
        if not m:
            sys.exit(f'line {i + 2}: expected <summary><b>...</b></summary>')
        h = 'h2' if depth == 1 else 'h3'
        res += ['', f'<{h}>{m.group(1)}</{h}>', '<div class="spoiler" markdown="1">', '']
        i += 2
        continue
    if line.strip() == '</details>':
        depth -= 1
        res += ['', '</div>', '']
        i += 1
        continue
    res.append(line)
    i += 1
if depth != 0:
    sys.exit('unbalanced <details>')
html = markdown.markdown('\n'.join(res), extensions=['md_in_html'])
html = re.sub(r'\n{3,}', '\n\n', html)
open(out, 'w', encoding='utf-8').write(html + '\n')
print(f'{out}: {html.count("class=\"spoiler\"")} spoilers')
# Modrinth понимает Markdown с <details>/<summary> - тот же источник как есть (описания не расходятся)
if len(sys.argv) <= 1:
    modrinth = 'release/modrinth_description.md'
    open(modrinth, 'w', encoding='utf-8').write(open(src, encoding='utf-8').read())
    print(f'{modrinth}: copy of {src}')
