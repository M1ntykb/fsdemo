-- V12 role perm matrix + SUPER_ADMIN + M1nt
INSERT INTO sys_role (role_id, role_name, role_key, role_sort, data_scope, status, del_flag, remark)
SELECT 6, N'超级管理员', 'SUPER_ADMIN', 0, '1', '0', 0, N'整站维护'
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_id=6 OR role_key='SUPER_ADMIN');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon)
SELECT 170,'dict:list',7,90,'',NULL,'F','system:dict:list','#' FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id=170);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon)
SELECT 171,'dict:query',7,91,'',NULL,'F','system:dict:query','#' FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id=171);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon)
SELECT 172,'dict:add',7,92,'',NULL,'F','system:dict:add','#' FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id=172);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon)
SELECT 173,'dict:edit',7,93,'',NULL,'F','system:dict:edit','#' FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id=173);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon)
SELECT 174,'dict:remove',7,94,'',NULL,'F','system:dict:remove','#' FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id=174);

DELETE FROM sys_role_menu;
INSERT INTO sys_role_menu (role_id, menu_id) VALUES (5,1),(5,2),(5,3),(5,4),(5,5);
INSERT INTO sys_role_menu (role_id, menu_id) VALUES (1,1),(1,2),(1,3),(1,4),(1,5),(1,150),(1,151),(1,160),(1,161);
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r CROSS JOIN sys_menu m
WHERE r.role_key IN ('DIRECTOR','DIRECTOR_ASSISTANT','DEPUTY_DIRECTOR')
  AND m.menu_id NOT IN (170,171,172,173,174) AND IFNULL(m.perms,'') <> '*';
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 6, m.menu_id FROM sys_menu m WHERE IFNULL(m.perms,'') <> '*';

INSERT INTO sys_user (user_id, dept_id, user_name, nick_name, password, status, del_flag, remark)
SELECT 99, COALESCE(MIN(dept_id),100), 'M1nt', N'超级管理员', '$2a$10$5VSVPV3chPwrj/Ap4Qbxw..iXiBXc.LRqEBuQQP0DYv0OnlHVY.Q2', '0', 0, 'SUPER_ADMIN'
FROM sys_dept WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name='M1nt');
UPDATE sys_user SET password='$2a$10$5VSVPV3chPwrj/Ap4Qbxw..iXiBXc.LRqEBuQQP0DYv0OnlHVY.Q2', nick_name=N'超级管理员', status='0', del_flag=0 WHERE user_name='M1nt';
DELETE FROM sys_user_role WHERE user_id=(SELECT user_id FROM (SELECT user_id FROM sys_user WHERE user_name='M1nt') t);
INSERT INTO sys_user_role (user_id, role_id) SELECT user_id, 6 FROM sys_user WHERE user_name='M1nt';
