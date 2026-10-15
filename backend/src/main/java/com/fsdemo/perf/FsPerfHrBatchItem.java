package com.fsdemo.perf;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("fs_perf_hr_batch_item")
public class FsPerfHrBatchItem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long batchId;
    private Long orgId;
    private String orgName;
    private String sheetName;
    private BigDecimal operatorCount;
    private BigDecimal employeeCount;
    private BigDecimal headcountTotal;
    private String sourceKind;
    private String matchStatus;
}
