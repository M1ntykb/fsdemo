package com.fsdemo.period;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fs_period_status")
public class FsPeriodStatus {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer periodYear;
    private Integer periodMonth;
    private Long orgId;
    private String status;
    private Integer returned;
    private String updatedBy;
    private LocalDateTime updatedAt;
}
