CREATE TABLE fs_measure_line (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    org_id BIGINT NOT NULL,
    period_year INT NOT NULL,
    period_month INT NOT NULL,
    project_id VARCHAR(64) NOT NULL,
    party_a VARCHAR(200),
    project_name VARCHAR(200),
    sign_date VARCHAR(40),
    duration VARCHAR(80),
    progress VARCHAR(40),
    data_json LONGTEXT NOT NULL,
    UNIQUE (org_id, period_year, period_month, project_id)
);
