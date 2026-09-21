package com.fsdemo.sheet;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fs_sheet")
public class FsSheet {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer periodYear;
    private Integer periodMonth;
    private Long orgId;
    private String kind;
    private String dataJson;
    private String updatedBy;
    private LocalDateTime updatedAt;
}
