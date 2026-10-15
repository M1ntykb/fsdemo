-- 月报审批第 3 版：综合员提交 → 项目运营中心专员 → 部门经理 → 会计 → 财务主任。
-- 在途月报仍走自己的版本。考核年定义保持第 2 版。

INSERT INTO sys_role (role_id, role_name, role_key, role_sort, data_scope, status, del_flag, remark)
SELECT 7, '综合员', 'COMPREHENSIVE', 7, '3', '0', 0, '经营单位填报并提交'
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_key = 'COMPREHENSIVE');

INSERT INTO sys_role (role_id, role_name, role_key, role_sort, data_scope, status, del_flag, remark)
SELECT 8, '项目运营中心专员', 'OPS_SPECIALIST', 8, '1', '0', 0, '审批各经营单位已提交的月报'
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_key = 'OPS_SPECIALIST');

INSERT INTO sys_role (role_id, role_name, role_key, role_sort, data_scope, status, del_flag, remark)
SELECT 9, '部门经理', 'DEPT_MANAGER', 9, '3', '0', 0, '审批本经营单位已提交的月报'
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_key = 'DEPT_MANAGER');

INSERT INTO fs_flow_def (flow_code, version, node_code, node_order, assignee_role) VALUES
('MONTH_CLOSE', 3, 'SUBMIT', 1, 'COMPREHENSIVE'),
('MONTH_CLOSE', 3, 'OPS', 2, 'OPS_SPECIALIST'),
('MONTH_CLOSE', 3, 'MANAGER', 3, 'DEPT_MANAGER'),
('MONTH_CLOSE', 3, 'REVIEW', 4, 'ACCOUNTANT'),
('MONTH_CLOSE', 3, 'LOCK', 5, 'DIRECTOR');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 7, s.menu_id FROM sys_role_menu s
WHERE s.role_id = 5
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 7 AND x.menu_id = s.menu_id);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 8, s.menu_id FROM sys_role_menu s
JOIN sys_menu m ON m.menu_id = s.menu_id
WHERE s.role_id = 1
  AND IFNULL(m.perms, '') NOT LIKE 'system:%'
  AND IFNULL(m.perms, '') NOT LIKE 'monitor:%'
  AND IFNULL(m.perms, '') <> 'workbench:period:lock'
  AND m.menu_id NOT IN (7, 8, 70, 71, 72, 80)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 8 AND x.menu_id = s.menu_id);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 9, s.menu_id FROM sys_role_menu s
WHERE s.role_id = 5
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 9 AND x.menu_id = s.menu_id);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 9, m.menu_id FROM sys_menu m
WHERE m.menu_id IN (186, 188)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 9 AND x.menu_id = m.menu_id);

INSERT INTO sys_user (user_id, dept_id, user_name, nick_name, password, status, del_flag)
SELECT 201, 2, 'xiangyun', '项目运营中心专员', '$2a$10$h6oKXOl97Sdq5SSex15PduI9C116L93bbqjmD2Kt3RlHRN2pUhaxa', '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'xiangyun');

INSERT INTO sys_user (user_id, dept_id, user_name, nick_name, password, status, del_flag)
SELECT 202, 21, 'jingli', '部门经理', '$2a$10$h6oKXOl97Sdq5SSex15PduI9C116L93bbqjmD2Kt3RlHRN2pUhaxa', '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'jingli');

INSERT INTO sys_user (user_id, dept_id, user_name, nick_name, password, status, del_flag)
SELECT 203, 21, 'jingli2', '部门经理乙', '$2a$10$h6oKXOl97Sdq5SSex15PduI9C116L93bbqjmD2Kt3RlHRN2pUhaxa', '0', 0
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'jingli2');

INSERT INTO sys_user_role (user_id, role_id)
SELECT u.user_id, 8 FROM sys_user u
WHERE u.user_name = 'xiangyun'
  AND NOT EXISTS (SELECT 1 FROM sys_user_role x WHERE x.user_id = u.user_id AND x.role_id = 8);

INSERT INTO sys_user_role (user_id, role_id)
SELECT u.user_id, 9 FROM sys_user u
WHERE u.user_name = 'jingli'
  AND NOT EXISTS (SELECT 1 FROM sys_user_role x WHERE x.user_id = u.user_id AND x.role_id = 9);

INSERT INTO sys_user_role (user_id, role_id)
SELECT u.user_id, 9 FROM sys_user u
WHERE u.user_name = 'jingli2'
  AND NOT EXISTS (SELECT 1 FROM sys_user_role x WHERE x.user_id = u.user_id AND x.role_id = 9);
