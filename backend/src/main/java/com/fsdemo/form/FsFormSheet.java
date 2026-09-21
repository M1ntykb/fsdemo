package com.fsdemo.form;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fs_form_sheet")
public class FsFormSheet {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long templateId;
    private Integer periodYear;
    private Integer periodMonth;
    private Long orgId;
    private String dataJson;
    private String updatedBy;
    private LocalDateTime updatedAt;
}
