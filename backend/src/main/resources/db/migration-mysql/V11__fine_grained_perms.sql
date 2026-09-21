-- Fine-grained permissions: drop wildcard menu; add trail F codes.
-- system:dict intentionally omitted (no dict page in phase 1).

DELETE FROM sys_role_menu WHERE menu_id = 999;
DELETE FROM sys_menu WHERE menu_id = 999;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon) VALUES
(160, 'trail:list', 1, 2, '', NULL, 'F', 'trail:list', '#'),
(161, 'trail:export', 1, 3, '', NULL, 'F', 'trail:export', '#');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 160 FROM sys_role r WHERE r.role_key <> 'CASHIER';

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 161 FROM sys_role r WHERE r.role_key <> 'CASHIER';
