package com.fsdemo.period;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fs_lock_snapshot")
public class FsLockSnapshot {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String sourceNo;
    private String kind;
    private Integer bizYear;
    private Integer bizMonth;
    private Long orgId;
    private String payloadJson;
    private String lockedBy;
    private LocalDateTime lockedAt;
}
