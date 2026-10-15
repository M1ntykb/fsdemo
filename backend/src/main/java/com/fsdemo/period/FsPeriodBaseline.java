package com.fsdemo.period;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fs_period_baseline")
public class FsPeriodBaseline {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer periodYear;
    private Integer periodMonth;
    private Long orgId;
    private String dataJson;
    private LocalDateTime updatedAt;
}
