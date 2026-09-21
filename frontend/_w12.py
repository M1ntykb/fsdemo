
from pathlib import Path
hashed = Path(r"F:/Code/fsdemo/.local/m1nt.bcrypt").read_text(encoding="utf-8").strip().replace("'", "''")
lines = [
"-- V12 role perm matrix + SUPER_ADMIN + M1nt",
"INSERT INTO sys_role (role_id, role_name, role_key, role_sort, data_scope, status, del_flag, remark)",
"SELECT 6, '超级管理员', 'SUPER_ADMIN', 0, '1', '0', 0, '整站维护'",
"WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_id=6 OR role_key='SUPER_ADMIN');",
"",
]
for mid, name, order, perm in [
 (170,"dict:list",90,"system:dict:list"),
 (171,"dict:query",91,"system:dict:query"),
 (172,"dict:add",92,"system:dict:add"),
 (173,"dict:edit",93,"system:dict:edit"),
 (174,"dict:remove",94,"system:dict:remove"),
]:
 lines.append("INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon)")
 lines.append(f"SELECT {mid},'{name}',7,{order},'',NULL,'F','{perm}','#' FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id={mid});")
lines += [
"",
"DELETE FROM sys_role_menu;",
"INSERT INTO sys_role_menu (role_id, menu_id) VALUES (5,1),(5,2),(5,3),(5,4),(5,5);",
"INSERT INTO sys_role_menu (role_id, menu_id) VALUES (1,1),(1,2),(1,3),(1,4),(1,5),(1,150),(1,151),(1,160),(1,161);",
"INSERT INTO sys_role_menu (role_id, menu_id)",
"SELECT r.role_id, m.menu_id FROM sys_role r CROSS JOIN sys_menu m",
"WHERE r.role_key IN ('DIRECTOR','DIRECTOR_ASSISTANT','DEPUTY_DIRECTOR')",
"  AND m.menu_id NOT IN (170,171,172,173,174) AND IFNULL(m.perms,'') <> '*';",
"INSERT INTO sys_role_menu (role_id, menu_id)",
"SELECT 6, m.menu_id FROM sys_menu m WHERE IFNULL(m.perms,'') <> '*';",
f"INSERT INTO sys_user (user_id, dept_id, user_name, nick_name, password, status, del_flag, remark)",
f"SELECT 99, COALESCE(MIN(dept_id),100), 'M1nt', '超级管理员', '{hashed}', '0', 0, 'SUPER_ADMIN'",
"FROM sys_dept WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name='M1nt');",
f"UPDATE sys_user SET password='{hashed}', nick_name='超级管理员', status='0', del_flag=0 WHERE user_name='M1nt';",
"DELETE FROM sys_user_role WHERE user_id=(SELECT user_id FROM (SELECT user_id FROM sys_user WHERE user_name='M1nt') t);",
"INSERT INTO sys_user_role (user_id, role_id) SELECT user_id, 6 FROM sys_user WHERE user_name='M1nt';",
]
out = Path(r"F:/Code/fsdemo/backend/src/main/resources/db/migration-mysql/V12__role_perm_matrix.sql")
out.write_text("\n".join(lines)+"\n", encoding="utf-8")
print("v12", out.stat().st_size)

p = Path(r"F:/Code/fsdemo/backend/src/main/java/com/fsdemo/form/FormController.java")
t = p.read_text(encoding="utf-8")
# find preview mapping flexibly
import re
m = re.search(r'@PostMapping\([^)]*templates/preview[^)]*\)', t)
if m and "form:template:add" not in t[max(0,m.start()-150):m.start()]:
    t = t[:m.start()] + '@SaCheckPermission("form:template:add")\n    ' + t[m.start():]
    p.write_text(t, encoding="utf-8")
    print("form patched", m.group(0)[:80])
else:
    print("form skip", bool(m))

sms = Path(r"F:/Code/fsdemo/backend/src/main/java/com/fsdemo/system/SysMenuService.java").read_text(encoding="utf-8")
print("has_by_user", "selectMenusByUserId" in sms)
print("fullAccess_in_routers", "isFullAccess" in sms)
print("DONE")
