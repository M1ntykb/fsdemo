package com.fsdemo.perf;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("fs_perf_award")
public class FsPerfAward {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer periodYear;
    private Long orgId;
    private String awardCode;
    private BigDecimal declaredAmt;
    private BigDecimal approvedAmt;
    private String status;
    private String remark;
}
