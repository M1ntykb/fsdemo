package com.fsdemo.approval;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fs_flow_trail")
public class FsFlowTrail {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long instanceId;
    private Long taskId;
    private String targetNode;
    private String targetUsername;
    private String displayName;
    private String targetDisplayName;
    private Long relatedTrailId;
    private String flowCode;
    private Integer defVersion;
    private Integer bizYear;
    private Integer bizMonth;
    private Long orgId;
    private String nodeCode;
    private String action;
    private String username;
    private String roleCode;
    private String commentText;
    private LocalDateTime createdAt;
}
