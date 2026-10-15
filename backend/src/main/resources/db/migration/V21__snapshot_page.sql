-- 锁定快照只读页。出纳不进这个菜单。

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon) VALUES
(189, '锁定快照', 41, 5, 'snapshot', 'perf/snapshot', 'C', 'workbench:home:list', 'documentation');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 189 FROM sys_role r
WHERE r.role_key <> 'CASHIER'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x WHERE x.role_id = r.role_id AND x.menu_id = 189
  );
