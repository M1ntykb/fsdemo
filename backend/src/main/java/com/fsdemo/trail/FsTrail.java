package com.fsdemo.trail;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fs_trail")
public class FsTrail {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String displayName;
    private String roleCode;
    private Long orgId;
    private Integer periodYear;
    private Integer periodMonth;
    private String target;
    private String action;
    private String detail;
    private String result;
    private LocalDateTime createdAt;
}
