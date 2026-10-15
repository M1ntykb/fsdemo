package com.fsdemo.perf;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fs_perf_hr_batch")
public class FsPerfHrBatch {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer periodYear;
    private String fileName;
    private String fileSha256;
    private String storedPath;
    private String uploadedBy;
    private LocalDateTime uploadedAt;
    private Integer matchedCount;
    private Integer unmatchedCount;
    private String status;
    private String note;
}
