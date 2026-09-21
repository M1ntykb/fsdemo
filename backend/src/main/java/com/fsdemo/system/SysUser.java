package com.fsdemo.system;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_user")
public class SysUser {
    @TableId
    private Long userId;
    private Long deptId;
    private String userName;
    private String nickName;
    private String password;
    private String status;
    @TableLogic
    private Integer delFlag;
    private String loginIp;
    private LocalDateTime loginDate;
    private String remark;
}
