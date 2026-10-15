-- 将超级管理员 M1nt 的登录口令更新为创建者指定的值。只存 BCrypt，不写明文。

UPDATE sys_user
SET password = '$2a$10$mwzjBGEDVJUZ3BrvsktAguXNuFKV7k4eDQrG0.WL3ank0NT.LNRly',
    nick_name = N'超级管理员',
    status = '0',
    del_flag = 0
WHERE user_name = 'M1nt';
