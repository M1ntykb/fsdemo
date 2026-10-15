package com.fsdemo.perf;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("fs_perf_year_param")
public class FsPerfYearParam {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer periodYear;
    private BigDecimal cashflowSlope;
    private BigDecimal cashflowCap;
    private BigDecimal cashflowOverDeduct;
    private BigDecimal instituteRatio;
    private String note;
}
