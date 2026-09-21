
from pathlib import Path
import secrets, bcrypt, re
raw = secrets.token_urlsafe(18)
hashed = bcrypt.hashpw(raw.encode(), bcrypt.gensalt(rounds=10)).decode()
if hashed.startswith("$2b$"):
    hashed = "$2a$" + hashed[4:]
Path(r"F:/Code/fsdemo/.local/m1nt.bcrypt").write_text(hashed, encoding="utf-8")
Path(r"F:/Code/fsdemo/.local/superadmin.env").write_text(
    "SUPERADMIN_USERNAME=M1nt\nSUPERADMIN_PASSWORD=" + raw + "\nSUPERADMIN_ROLE=SUPER_ADMIN\n",
    encoding="utf-8",
)
sql_path = Path(r"F:/Code/fsdemo/backend/src/main/resources/db/migration-mysql/V12__role_perm_matrix.sql")
t = sql_path.read_text(encoding="utf-8")
t2 = re.sub(r"\$2[ab]\$10\$[A-Za-z0-9./]+", hashed, t)
sql_path.write_text(t2, encoding="utf-8")
print("hash_prefix", hashed[:7])
print("replaced", t != t2)
print("in_sql", hashed[:10] in sql_path.read_text(encoding="utf-8"))
