package com.fsdemo.approval;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("fs_flow_def")
public class FsFlowDef {
    private String flowCode;
    private Integer version;
    private String nodeCode;
    private Integer nodeOrder;
    private String assigneeRole;
}
