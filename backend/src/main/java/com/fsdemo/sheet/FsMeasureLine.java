package com.fsdemo.sheet;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("fs_measure_line")
public class FsMeasureLine {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orgId;
    private Integer periodYear;
    private Integer periodMonth;
    private String projectId;
    private String partyA;
    private String projectName;
    private String signDate;
    private String duration;
    private String progress;
    private String dataJson;
}
