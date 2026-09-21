package com.fsdemo.form;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fs_form_template")
public class FsFormTemplate {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String sourceSheet;
    private String bizCode;
    private String schemaJson;
    private String createdBy;
    private LocalDateTime createdAt;
    @TableLogic
    private Integer delFlag;
}
