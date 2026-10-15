package com.fsdemo.perf;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("fs_perf_adjust")
public class FsPerfAdjust {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer periodYear;
    private Long orgId;
    private String direction;
    private String categoryCode;
    private String projectId;
    private Integer bizYear;
    private BigDecimal amount;
    private String remark;
    private Integer countInTotal;
    private Integer preset;
    private Integer sortNo;
}
