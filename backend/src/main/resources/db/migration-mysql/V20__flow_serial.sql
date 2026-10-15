-- 审批定义第 2 版：出纳提交 → 会计 → 副主任 → 主任。在途任务仍用自己的版本。

ALTER TABLE fs_flow_task ADD COLUMN assignee_username VARCHAR(50) NULL;

INSERT INTO fs_flow_def (flow_code, version, node_code, node_order, assignee_role) VALUES
('MONTH_CLOSE', 2, 'SUBMIT', 1, 'CASHIER'),
('MONTH_CLOSE', 2, 'REVIEW', 2, 'ACCOUNTANT'),
('MONTH_CLOSE', 2, 'DEPUTY', 3, 'DEPUTY_DIRECTOR'),
('MONTH_CLOSE', 2, 'LOCK', 4, 'DIRECTOR'),
('YEAR_LOCK', 2, 'SUBMIT', 1, 'CASHIER'),
('YEAR_LOCK', 2, 'REVIEW', 2, 'ACCOUNTANT'),
('YEAR_LOCK', 2, 'DEPUTY', 3, 'DEPUTY_DIRECTOR'),
('YEAR_LOCK', 2, 'LOCK', 4, 'DIRECTOR');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 188 FROM sys_role r
WHERE r.role_key IN ('DEPUTY_DIRECTOR', 'DIRECTOR', 'DIRECTOR_ASSISTANT')
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x WHERE x.role_id = r.role_id AND x.menu_id = 188
  );
