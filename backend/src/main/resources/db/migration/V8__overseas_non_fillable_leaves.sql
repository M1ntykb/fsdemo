-- P3-1B: overseas project-dept leaves are not independent fillable units.
-- Parent OVERSEAS folders become fillable; leaf children under them become non-fillable.
-- region=OVERSEAS retained so SUMMARY overseas subtotal still works via parent UNIT rows.

UPDATE sys_dept c
JOIN sys_dept p ON p.dept_id = c.parent_id
SET c.fillable = 0
WHERE c.region = 'OVERSEAS'
  AND c.fillable = 1
  AND p.region = 'OVERSEAS';

UPDATE sys_dept p
JOIN (
    SELECT DISTINCT parent_id AS pid
    FROM sys_dept
    WHERE region = 'OVERSEAS'
) x ON x.pid = p.dept_id
SET p.fillable = 1
WHERE p.region = 'OVERSEAS'
  AND p.fillable = 0;

UPDATE fs_org c
JOIN fs_org p ON p.id = c.parent_id
SET c.fillable = 0
WHERE c.region = 'OVERSEAS'
  AND c.fillable = 1
  AND p.region = 'OVERSEAS';

UPDATE fs_org p
JOIN (
    SELECT DISTINCT parent_id AS pid
    FROM fs_org
    WHERE region = 'OVERSEAS'
) x ON x.pid = p.id
SET p.fillable = 1
WHERE p.region = 'OVERSEAS'
  AND p.fillable = 0;
