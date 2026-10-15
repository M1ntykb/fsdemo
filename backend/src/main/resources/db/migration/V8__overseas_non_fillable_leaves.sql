-- P3-1B: overseas project-dept leaves are not independent fillable units.
-- Parent OVERSEAS folders become fillable; leaf children under them become non-fillable.
-- region=OVERSEAS retained so SUMMARY overseas subtotal still works via parent UNIT rows.
-- H2 rejects UPDATE JOIN, so this copy uses nested IN lists. MySQL keeps the JOIN script.

UPDATE sys_dept
SET fillable = 0
WHERE region = 'OVERSEAS'
  AND fillable = 1
  AND parent_id IN (
      SELECT dept_id FROM (
          SELECT dept_id FROM sys_dept WHERE region = 'OVERSEAS'
      ) parents
  );

UPDATE sys_dept
SET fillable = 1
WHERE region = 'OVERSEAS'
  AND fillable = 0
  AND dept_id IN (
      SELECT pid FROM (
          SELECT DISTINCT parent_id AS pid FROM sys_dept WHERE region = 'OVERSEAS'
      ) kids
  );

UPDATE fs_org
SET fillable = 0
WHERE region = 'OVERSEAS'
  AND fillable = 1
  AND parent_id IN (
      SELECT id FROM (
          SELECT id FROM fs_org WHERE region = 'OVERSEAS'
      ) parents
  );

UPDATE fs_org
SET fillable = 1
WHERE region = 'OVERSEAS'
  AND fillable = 0
  AND id IN (
      SELECT pid FROM (
          SELECT DISTINCT parent_id AS pid FROM fs_org WHERE region = 'OVERSEAS'
      ) kids
  );
