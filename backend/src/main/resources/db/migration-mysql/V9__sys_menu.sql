-- P4-D: sys_menu + sys_role_menu
CREATE TABLE IF NOT EXISTS sys_menu (
  menu_id      BIGINT       NOT NULL PRIMARY KEY,
  menu_name    VARCHAR(50)  NOT NULL,
  parent_id    BIGINT       NOT NULL DEFAULT 0,
  order_num    INT          NOT NULL DEFAULT 0,
  path         VARCHAR(200) DEFAULT '',
  component    VARCHAR(255) DEFAULT NULL,
  menu_type    CHAR(1)      NOT NULL COMMENT 'M/C/F',
  visible      CHAR(1)      NOT NULL DEFAULT '0',
  status       CHAR(1)      NOT NULL DEFAULT '0',
  perms        VARCHAR(100) DEFAULT NULL,
  icon         VARCHAR(100) DEFAULT '#',
  create_time  DATETIME     DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sys_role_menu (
  role_id BIGINT NOT NULL,
  menu_id BIGINT NOT NULL,
  PRIMARY KEY (role_id, menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon) VALUES
(1,  'Workbench', 0, 1, 'workbench', NULL, 'C', 'workbench:sheet:list', 'dashboard'),
(2,  'Archive', 0, 2, 'archive', NULL, 'C', 'workbench:archive:list', 'documentation'),
(3,  'Cleanup', 0, 3, 'cleanup', NULL, 'C', 'cleanup:sheet:list', 'form'),
(4,  'Tickets', 0, 4, 'cleanup/tickets', NULL, 'C', 'cleanup:ticket:list', 'list'),
(5,  'Forms', 0, 5, 'forms', NULL, 'C', 'form:sheet:list', 'table'),
(6,  'Templates', 0, 6, 'forms/templates', NULL, 'C', 'form:template:list', 'build'),
(7,  'System', 0, 7, 'system', NULL, 'M', NULL, 'system'),
(70, 'Dept', 7, 1, 'system/dept', NULL, 'C', 'system:dept:list', 'tree'),
(71, 'User', 7, 2, 'system/user', NULL, 'C', 'system:user:list', 'user'),
(72, 'Role', 7, 3, 'system/role', NULL, 'C', 'system:role:list', 'peoples'),
(8,  'Monitor', 0, 8, 'monitor', NULL, 'M', NULL, 'monitor'),
(80, 'Online', 8, 1, 'monitor/online', NULL, 'C', 'monitor:online:list', 'online');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon) VALUES
(100, 'user:list', 71, 1, '', NULL, 'F', 'system:user:list', '#'),
(101, 'user:add', 71, 2, '', NULL, 'F', 'system:user:add', '#'),
(102, 'user:edit', 71, 3, '', NULL, 'F', 'system:user:edit', '#'),
(103, 'user:remove', 71, 4, '', NULL, 'F', 'system:user:remove', '#'),
(104, 'user:resetPwd', 71, 5, '', NULL, 'F', 'system:user:resetPwd', '#'),
(110, 'role:list', 72, 1, '', NULL, 'F', 'system:role:list', '#'),
(111, 'role:add', 72, 2, '', NULL, 'F', 'system:role:add', '#'),
(112, 'role:edit', 72, 3, '', NULL, 'F', 'system:role:edit', '#'),
(113, 'role:remove', 72, 4, '', NULL, 'F', 'system:role:remove', '#'),
(120, 'dept:list', 70, 1, '', NULL, 'F', 'system:dept:list', '#'),
(121, 'dept:add', 70, 2, '', NULL, 'F', 'system:dept:add', '#'),
(122, 'dept:edit', 70, 3, '', NULL, 'F', 'system:dept:edit', '#'),
(123, 'dept:remove', 70, 4, '', NULL, 'F', 'system:dept:remove', '#'),
(130, 'online:list', 80, 1, '', NULL, 'F', 'monitor:online:list', '#'),
(131, 'online:forceLogout', 80, 2, '', NULL, 'F', 'monitor:online:forceLogout', '#'),
(140, 'tpl:list', 6, 1, '', NULL, 'F', 'form:template:list', '#'),
(141, 'tpl:add', 6, 2, '', NULL, 'F', 'form:template:add', '#'),
(142, 'tpl:edit', 6, 3, '', NULL, 'F', 'form:template:edit', '#'),
(143, 'tpl:remove', 6, 4, '', NULL, 'F', 'form:template:remove', '#'),
(150, 'newMonth', 1, 1, '', NULL, 'F', 'workbench:sheet:newMonth', '#'),
(151, 'archiveImport', 2, 1, '', NULL, 'F', 'workbench:archive:import', '#'),
(999, 'all', 0, 999, '', NULL, 'F', '*', '#');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r CROSS JOIN sys_menu m
WHERE r.role_key <> 'CASHIER';