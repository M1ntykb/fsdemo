-- P4-D2: align path/component with frontend + CASHIER business menus
UPDATE sys_menu SET menu_name='填报工作台', path='workbench', component='workbench/index', icon='dashboard', order_num=1 WHERE menu_id=1;
UPDATE sys_menu SET menu_name='历史归档', path='archive', component='archive/index', icon='documentation', order_num=2 WHERE menu_id=2;
UPDATE sys_menu SET menu_name='收入清理', path='cleanup', component='cleanup/index', icon='form', order_num=3 WHERE menu_id=3;
UPDATE sys_menu SET menu_name='清理工单', path='cleanup/tickets', component='cleanup/tickets', icon='list', order_num=4 WHERE menu_id=4;
UPDATE sys_menu SET menu_name='动态表单', path='forms', component='forms/index', icon='table', order_num=5 WHERE menu_id=5;
UPDATE sys_menu SET menu_name='表单模板', path='forms/templates', component='forms/templates', icon='build', order_num=6 WHERE menu_id=6;
UPDATE sys_menu SET menu_name='系统管理', path='system', component=NULL, icon='system', order_num=7 WHERE menu_id=7;
UPDATE sys_menu SET menu_name='系统监控', path='monitor', component=NULL, icon='monitor', order_num=8 WHERE menu_id=8;
UPDATE sys_menu SET menu_name='部门管理', path='dept', component='system/dept/index', parent_id=7, order_num=1 WHERE menu_id=70;
UPDATE sys_menu SET menu_name='用户管理', path='user', component='system/user/index', parent_id=7, order_num=2 WHERE menu_id=71;
UPDATE sys_menu SET menu_name='角色管理', path='role', component='system/role/index', parent_id=7, order_num=3 WHERE menu_id=72;
UPDATE sys_menu SET menu_name='在线用户', path='online', component='monitor/online/index', parent_id=8, order_num=1 WHERE menu_id=80;

-- CASHIER (role_id=5): business menus only
DELETE FROM sys_role_menu WHERE role_id=5;
INSERT INTO sys_role_menu (role_id, menu_id) VALUES
(5,1),(5,2),(5,3),(5,4),(5,5);