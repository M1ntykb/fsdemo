-- 将仍为明文 123456 的演示账号升级为 BCrypt。已改过的其它明文口令会在下次登录时回写哈希。
UPDATE sys_user
SET password = '$2b$10$TZuJsf8Fh0DLj1KaJx/HXO/ZoEIaos/5MunWkXGvPOeNexOUVxYuq'
WHERE password = '123456';
