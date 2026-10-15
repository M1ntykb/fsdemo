package com.fsdemo.audit;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fs_login_guard")
public class FsLoginGuard {
    @TableId(type = IdType.INPUT)
    private String username;
    private Integer failCount;
    private LocalDateTime lockedUntil;
}
