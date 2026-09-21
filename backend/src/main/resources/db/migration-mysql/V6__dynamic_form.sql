CREATE TABLE fs_form_template (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    source_sheet VARCHAR(200),
    schema_json LONGTEXT NOT NULL,
    created_by VARCHAR(50),
    created_at TIMESTAMP,
    del_flag TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE fs_form_sheet (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    template_id BIGINT NOT NULL,
    period_year INT NOT NULL,
    period_month INT NOT NULL,
    org_id BIGINT NOT NULL,
    data_json LONGTEXT NOT NULL,
    updated_by VARCHAR(50),
    updated_at TIMESTAMP,
    UNIQUE (template_id, period_year, period_month, org_id)
);

CREATE INDEX idx_form_sheet_template ON fs_form_sheet (template_id);
