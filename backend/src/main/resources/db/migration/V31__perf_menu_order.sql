-- 年度考核侧栏：全院总表在最上，专项奖先从菜单拿掉。

UPDATE sys_menu SET order_num = 1 WHERE menu_id = 91;
UPDATE sys_menu SET order_num = 2 WHERE menu_id = 90;
UPDATE sys_menu SET order_num = 3 WHERE menu_id = 93;
UPDATE sys_menu SET menu_name = '预览快照', order_num = 4 WHERE menu_id = 189;
UPDATE sys_menu SET menu_name = '人力资源数据', order_num = 5 WHERE menu_id = 190;
UPDATE sys_menu SET visible = '1' WHERE menu_id = 92;
