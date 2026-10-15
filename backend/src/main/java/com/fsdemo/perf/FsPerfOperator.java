package com.fsdemo.perf;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("fs_perf_operator")
public class FsPerfOperator {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer periodYear;
    private Long orgId;
    private String personName;
    private String roleCode;
    private BigDecimal shareRatio;
    private BigDecimal quota;
    private Integer sortNo;
    private String remark;
}
