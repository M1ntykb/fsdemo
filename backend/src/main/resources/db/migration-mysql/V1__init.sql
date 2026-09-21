CREATE TABLE fs_org (
    id BIGINT PRIMARY KEY,
    parent_id BIGINT NOT NULL DEFAULT 0,
    name VARCHAR(100) NOT NULL,
    node_type VARCHAR(20) NOT NULL,
    region VARCHAR(20) NOT NULL DEFAULT 'NONE',
    branch VARCHAR(20) NOT NULL DEFAULT 'NONE',
    sort_no INT NOT NULL DEFAULT 0,
    fillable TINYINT NOT NULL DEFAULT 0,
    del_flag TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE fs_user (
    id BIGINT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(100) NOT NULL,
    display_name VARCHAR(50) NOT NULL,
    role_code VARCHAR(30) NOT NULL,
    org_id BIGINT NOT NULL,
    del_flag TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE fs_sheet (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_year INT NOT NULL,
    period_month INT NOT NULL,
    org_id BIGINT NOT NULL,
    kind VARCHAR(20) NOT NULL,
    data_json LONGTEXT NOT NULL,
    updated_by VARCHAR(50),
    updated_at TIMESTAMP,
    UNIQUE (period_year, period_month, org_id, kind)
);

CREATE TABLE fs_trail (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL,
    role_code VARCHAR(30) NOT NULL,
    action VARCHAR(50) NOT NULL,
    detail VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 组织树
INSERT INTO fs_org (id, parent_id, name, node_type, region, branch, sort_no, fillable) VALUES
(1, 0, '五一七大队', 'FOLDER', 'NONE', 'NONE', 1, 0),
(2, 1, '五一七大队机关财务部', 'HQ', 'NONE', 'NONE', 1, 0),
(3, 1, '国内', 'FOLDER', 'DOMESTIC', 'NONE', 2, 0),
(4, 3, '水文地质分院', 'FOLDER', 'DOMESTIC', 'WATER', 1, 0),
(5, 3, '工程勘察分院', 'FOLDER', 'DOMESTIC', 'ENG', 2, 0),
(6, 3, '环境地质分院', 'FOLDER', 'DOMESTIC', 'ENV', 3, 0),
(7, 3, '国内其他', 'FOLDER', 'DOMESTIC', 'NONE', 4, 0),
(8, 1, '国外', 'FOLDER', 'OVERSEAS', 'NONE', 3, 1),
(9, 1, '其他', 'FOLDER', 'OTHER', 'NONE', 4, 0);

-- 水文
INSERT INTO fs_org (id, parent_id, name, node_type, region, branch, sort_no, fillable) VALUES
(11, 4, '地下水资源（水文）', 'LEAF', 'DOMESTIC', 'WATER', 1, 1),
(12, 4, '地下水治理（云南）', 'LEAF', 'DOMESTIC', 'WATER', 2, 1),
(13, 4, '地下水环境', 'LEAF', 'DOMESTIC', 'WATER', 3, 1);

-- 工程
INSERT INTO fs_org (id, parent_id, name, node_type, region, branch, sort_no, fillable) VALUES
(21, 5, '勘察公司', 'LEAF', 'DOMESTIC', 'ENG', 1, 1),
(22, 5, '勘察一公司', 'LEAF', 'DOMESTIC', 'ENG', 2, 1),
(23, 5, '勘察二公司', 'LEAF', 'DOMESTIC', 'ENG', 3, 1),
(24, 5, '广东', 'LEAF', 'DOMESTIC', 'ENG', 4, 1),
(25, 5, '岩土施工', 'LEAF', 'DOMESTIC', 'ENG', 5, 1),
(26, 5, '地勘公司', 'LEAF', 'DOMESTIC', 'ENG', 6, 1),
(27, 5, '矿建公司', 'LEAF', 'DOMESTIC', 'ENG', 7, 1),
(28, 5, '土工实验室', 'LEAF', 'DOMESTIC', 'ENG', 8, 1),
(29, 5, '院部工程', 'LEAF', 'DOMESTIC', 'ENG', 9, 1),
(30, 5, '华勘岩土', 'LEAF', 'DOMESTIC', 'ENG', 10, 1),
(31, 5, '天津华勘地热', 'LEAF', 'DOMESTIC', 'ENG', 11, 1),
(32, 5, '注浆公司', 'LEAF', 'DOMESTIC', 'ENG', 12, 1),
(33, 5, '地信', 'LEAF', 'DOMESTIC', 'ENG', 13, 1),
(34, 5, '地信一公司', 'LEAF', 'DOMESTIC', 'ENG', 14, 1),
(35, 5, '地信二公司', 'LEAF', 'DOMESTIC', 'ENG', 15, 1);

-- 环境
INSERT INTO fs_org (id, parent_id, name, node_type, region, branch, sort_no, fillable) VALUES
(41, 6, '环境公司', 'LEAF', 'DOMESTIC', 'ENV', 1, 1),
(42, 6, '环境工程一公司', 'LEAF', 'DOMESTIC', 'ENV', 2, 1),
(43, 6, '环境工程二公司', 'LEAF', 'DOMESTIC', 'ENV', 3, 1);

INSERT INTO fs_org (id, parent_id, name, node_type, region, branch, sort_no, fillable) VALUES
(51, 7, '内蒙', 'LEAF', 'DOMESTIC', 'NONE', 1, 1);

-- 国外
INSERT INTO fs_org (id, parent_id, name, node_type, region, branch, sort_no, fillable) VALUES
(61, 8, '苏丹公司', 'LEAF', 'OVERSEAS', 'NONE', 1, 0),
(62, 8, '刚果（金）公司', 'LEAF', 'OVERSEAS', 'NONE', 2, 0),
(63, 8, '刚果（金）公司国内', 'LEAF', 'OVERSEAS', 'NONE', 3, 0),
(64, 8, '加纳项目部', 'LEAF', 'OVERSEAS', 'NONE', 4, 0),
(65, 8, '印尼公司', 'LEAF', 'OVERSEAS', 'NONE', 5, 0),
(66, 8, '尼日利亚', 'LEAF', 'OVERSEAS', 'NONE', 6, 0),
(67, 8, '圭亚那项目部', 'LEAF', 'OVERSEAS', 'NONE', 7, 0),
(68, 8, '津巴布韦项目部', 'LEAF', 'OVERSEAS', 'NONE', 8, 0),
(69, 8, '国外项目部', 'LEAF', 'OVERSEAS', 'NONE', 9, 0);

-- 其他
INSERT INTO fs_org (id, parent_id, name, node_type, region, branch, sort_no, fillable) VALUES
(71, 9, '华勘设计研究院', 'LEAF', 'OTHER', 'NONE', 1, 1),
(72, 9, '华勘国际印尼公司', 'LEAF', 'OTHER', 'NONE', 2, 1),
(73, 9, '华勘巴西工程公司', 'LEAF', 'OTHER', 'NONE', 3, 1),
(74, 9, '华勘赞比亚公司', 'LEAF', 'OTHER', 'NONE', 4, 1),
(75, 9, '华勘博茨瓦纳公司', 'LEAF', 'OTHER', 'NONE', 5, 1),
(76, 9, '圭亚那工程公司', 'LEAF', 'OTHER', 'NONE', 6, 1),
(77, 9, '哈萨克斯坦公司', 'LEAF', 'OTHER', 'NONE', 7, 1),
(78, 9, '厄瓜多尔公司', 'LEAF', 'OTHER', 'NONE', 8, 1),
(79, 9, '印尼（国外）', 'LEAF', 'OTHER', 'NONE', 9, 1);

-- 演示用户 密码 123456 明文，仅 demo
INSERT INTO fs_user (id, username, password, display_name, role_code, org_id) VALUES
(1, 'kuaiji', '123456', '机关会计', 'ACCOUNTANT', 2),
(2, 'zhuren', '123456', '财务主任', 'DIRECTOR', 2),
(3, 'zhuren_assist', '123456', '主任助理', 'DIRECTOR_ASSISTANT', 2),
(4, 'fuzhuren', '123456', '副主任', 'DEPUTY_DIRECTOR', 2),
(5, 'chuna', '123456', '勘察公司出纳', 'CASHIER', 21);
