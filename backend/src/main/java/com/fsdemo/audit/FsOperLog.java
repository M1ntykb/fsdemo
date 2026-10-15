package com.fsdemo.audit;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fs_oper_log")
public class FsOperLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String roleCode;
    private Long orgId;
    private String action;
    private String target;
    private Integer periodYear;
    private Integer periodMonth;
    private Long targetOrgId;
    private String summary;
    private LocalDateTime createdAt;
}
