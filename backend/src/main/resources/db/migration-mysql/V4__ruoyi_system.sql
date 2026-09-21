-- 对齐 RuoYi-Vue-Plus 系统管理：部门 / 用户 / 角色；填报扩展列挂在 sys_dept
CREATE TABLE sys_dept (
    dept_id BIGINT PRIMARY KEY,
    parent_id BIGINT NOT NULL DEFAULT 0,
    ancestors VARCHAR(500) NOT NULL DEFAULT '0',
    dept_name VARCHAR(100) NOT NULL,
    dept_category VARCHAR(20),
    order_num INT NOT NULL DEFAULT 0,
    leader BIGINT,
    phone VARCHAR(20),
    email VARCHAR(50),
    status CHAR(1) NOT NULL DEFAULT '0',
    del_flag TINYINT NOT NULL DEFAULT 0,
    region VARCHAR(20) NOT NULL DEFAULT 'NONE',
    branch VARCHAR(20) NOT NULL DEFAULT 'NONE',
    fillable TINYINT NOT NULL DEFAULT 0
);

INSERT INTO sys_dept (dept_id, parent_id, ancestors, dept_name, dept_category, order_num, status, del_flag, region, branch, fillable)
SELECT
    id,
    parent_id,
    CASE WHEN parent_id = 0 THEN '0' ELSE CONCAT('0,', CAST(parent_id AS CHAR)) END,
    name,
    node_type,
    sort_no,
    '0',
    del_flag,
    region,
    branch,
    fillable
FROM fs_org;

CREATE TABLE sys_role (
    role_id BIGINT PRIMARY KEY,
    role_name VARCHAR(50) NOT NULL,
    role_key VARCHAR(50) NOT NULL,
    role_sort INT NOT NULL DEFAULT 0,
    data_scope CHAR(1) NOT NULL DEFAULT '1',
    status CHAR(1) NOT NULL DEFAULT '0',
    del_flag TINYINT NOT NULL DEFAULT 0,
    remark VARCHAR(200)
);

INSERT INTO sys_role (role_id, role_name, role_key, role_sort, data_scope, remark) VALUES
(1, '会计', 'ACCOUNTANT', 1, '1', '机关财务部完整权限'),
(2, '主任', 'DIRECTOR', 2, '1', '机关财务部完整权限'),
(3, '主任助理', 'DIRECTOR_ASSISTANT', 3, '1', '机关财务部完整权限'),
(4, '副主任', 'DEPUTY_DIRECTOR', 4, '1', '机关财务部完整权限'),
(5, '出纳', 'CASHIER', 5, '3', '仅本部门明细');

CREATE TABLE sys_user (
    user_id BIGINT PRIMARY KEY,
    dept_id BIGINT NOT NULL,
    user_name VARCHAR(50) NOT NULL UNIQUE,
    nick_name VARCHAR(50) NOT NULL,
    password VARCHAR(100) NOT NULL,
    status CHAR(1) NOT NULL DEFAULT '0',
    del_flag TINYINT NOT NULL DEFAULT 0,
    login_ip VARCHAR(50),
    login_date TIMESTAMP,
    remark VARCHAR(200)
);

INSERT INTO sys_user (user_id, dept_id, user_name, nick_name, password, status, del_flag, remark)
SELECT id, org_id, username, display_name, password, '0', del_flag, role_code
FROM fs_user;

CREATE TABLE sys_user_role (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id)
);

INSERT INTO sys_user_role (user_id, role_id)
SELECT u.user_id, r.role_id
FROM sys_user u
JOIN sys_role r ON r.role_key = u.remark;

UPDATE sys_user SET remark = NULL;
