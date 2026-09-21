
from pathlib import Path
h = Path(r"F:/Code/fsdemo/.local/m1nt.bcrypt").read_text(encoding="utf-8").strip()
p = Path(r"F:/Code/fsdemo/backend/src/main/resources/db/migration-mysql/V12__role_perm_matrix.sql")
t = p.read_text(encoding="utf-8")
old = "'$10$.yGmQgzdn4Fcg7eyjNeZCulfjCLrzbeIngFaMqSai7vWq/N/wZAHG'"
if old not in t:
    # find any $10$ password
    import re
    m = re.search(r"'\$10\$[^']+'", t)
    print("found", m.group(0) if m else None)
    if m:
        t = t.replace(m.group(0), "'" + h + "'")
else:
    t = t.replace(old, "'" + h + "'")
p.write_text(t, encoding="utf-8")
print("ok", h[:10] in p.read_text(encoding="utf-8"))
