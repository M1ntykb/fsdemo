package com.fsdemo.approval;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fs_flow_task")
public class FsFlowTask {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long instanceId;
    private String flowCode;
    private Integer defVersion;
    private Integer bizYear;
    private Integer bizMonth;
    private Long orgId;
    private String nodeCode;
    private String assigneeUsername;
    private String status;
    private LocalDateTime openedAt;
    private LocalDateTime closedAt;
}
