package com.fsdemo.perf;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fs_perf_year")
public class FsPerfYear {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer periodYear;
    private String status;
    private String lockedBy;
    private LocalDateTime lockedAt;
}
