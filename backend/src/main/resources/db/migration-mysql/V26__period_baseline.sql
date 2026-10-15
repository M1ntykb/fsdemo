-- 初稿通过后留下对照底稿，再次提交时只审相对底稿的改动。

CREATE TABLE fs_period_baseline (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_year INT NOT NULL,
    period_month INT NOT NULL,
    org_id BIGINT NOT NULL,
    data_json LONGTEXT NOT NULL,
    updated_at TIMESTAMP NULL,
    UNIQUE (period_year, period_month, org_id)
);
