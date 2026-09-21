
from pathlib import Path
q = chr(39)
h = Path(r"F:/Code/fsdemo/.local/m1nt.bcrypt").read_text(encoding="utf-8").strip()
if h.startswith("$2b$"):
    h = "$2a$" + h[4:]
    Path(r"F:/Code/fsdemo/.local/m1nt.bcrypt").write_text(h, encoding="utf-8")
admin = bytes.fromhex("e8b685e7baa7e7aea1e79086e59198").decode()
remark = bytes.fromhex("e695b4e7ab99e7bbb4e68aa4").decode()
hh = h.replace(q, q+q)
empty = q+q
star = q+"*"+q
def S(*a):
    return "".join(a)
rows = []
rows.append("-- V12 role perm matrix + SUPER_ADMIN + M1nt")
rows.append("INSERT INTO sys_role (role_id, role_name, role_key, role_sort, data_scope, status, del_flag, remark)")
rows.append(S("SELECT 6, N", q, admin, q, ", ", q, "SUPER_ADMIN", q, ", 0, ", q, "1", q, ", ", q, "0", q, ", 0, N", q, remark, q))
rows.append(S("WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_id=6 OR role_key=", q, "SUPER_ADMIN", q, ");"))
rows.append("")
for mid, name, order, perm in [
    (170, "dict:list", 90, "system:dict:list"),
    (171, "dict:query", 91, "system:dict:query"),
    (172, "dict:add", 92, "system:dict:add"),
    (173, "dict:edit", 93, "system:dict:edit"),
    (174, "dict:remove", 94, "system:dict:remove"),
]:
    rows.append("INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon)")
    rows.append(S("SELECT ", str(mid), ",", q, name, q, ",7,", str(order), ",", empty, ",NULL,", q, "F", q, ",", q, perm, q, ",", q, "#", q, " FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id=", str(mid), ");"))
rows.append("")
rows.append("DELETE FROM sys_role_menu;")
rows.append("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (5,1),(5,2),(5,3),(5,4),(5,5);")
rows.append("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (1,1),(1,2),(1,3),(1,4),(1,5),(1,150),(1,151),(1,160),(1,161);")
rows.append("INSERT INTO sys_role_menu (role_id, menu_id)")
rows.append("SELECT r.role_id, m.menu_id FROM sys_role r CROSS JOIN sys_menu m")
rows.append(S("WHERE r.role_key IN (", q, "DIRECTOR", q, ",", q, "DIRECTOR_ASSISTANT", q, ",", q, "DEPUTY_DIRECTOR", q, ")"))
rows.append(S("  AND m.menu_id NOT IN (170,171,172,173,174) AND IFNULL(m.perms,", empty, ") <> ", star, ";"))
rows.append("INSERT INTO sys_role_menu (role_id, menu_id)")
rows.append(S("SELECT 6, m.menu_id FROM sys_menu m WHERE IFNULL(m.perms,", empty, ") <> ", star, ";"))
rows.append("")
rows.append("INSERT INTO sys_user (user_id, dept_id, user_name, nick_name, password, status, del_flag, remark)")
rows.append(S("SELECT 99, COALESCE(MIN(dept_id),100), ", q, "M1nt", q, ", N", q, admin, q, ", ", q, hh, q, ", ", q, "0", q, ", 0, ", q, "SUPER_ADMIN", q))
rows.append(S("FROM sys_dept WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name=", q, "M1nt", q, ");"))
rows.append(S("UPDATE sys_user SET password=", q, hh, q, ", nick_name=N", q, admin, q, ", status=", q, "0", q, ", del_flag=0 WHERE user_name=", q, "M1nt", q, ";"))
rows.append(S("DELETE FROM sys_user_role WHERE user_id=(SELECT user_id FROM (SELECT user_id FROM sys_user WHERE user_name=", q, "M1nt", q, ") t);"))
rows.append(S("INSERT INTO sys_user_role (user_id, role_id) SELECT user_id, 6 FROM sys_user WHERE user_name=", q, "M1nt", q, ";"))
out = Path(r"F:/Code/fsdemo/backend/src/main/resources/db/migration-mysql/V12__role_perm_matrix.sql")
out.write_text("\n".join(rows) + "\n", encoding="utf-8")
print("OK", out.stat().st_size, admin, h[:7])
