ALTER TABLE fs_form_template
    ADD COLUMN biz_code VARCHAR(50);

CREATE UNIQUE INDEX uk_form_template_biz ON fs_form_template (biz_code);
