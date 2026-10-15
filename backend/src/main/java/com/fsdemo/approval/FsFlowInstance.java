package com.fsdemo.approval;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("fs_flow_instance")
public class FsFlowInstance {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String flowCode;
    private Integer defVersion;
    private Integer bizYear;
    private Integer bizMonth;
    private Long orgId;
    private Integer roundNo;
    private String status;
    private Integer activeSlot;
    private String initiatedBy;
    private String initiatorName;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private Integer revision;
    public ApprovalRef ref() { return ApprovalRef.fromCode(flowCode, bizYear, bizMonth, orgId); }
}
