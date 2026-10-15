package com.fsdemo.perf;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("fs_perf_duty_month")
public class FsPerfDutyMonth {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer periodYear;
    private Integer periodMonth;
    private Long orgId;
    private String personName;
    private String roleCode;
    private String regionCode;
    private BigDecimal attendDays;
    private Integer calendarDays;
    private String note;
}
