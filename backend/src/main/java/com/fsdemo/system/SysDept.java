package com.fsdemo.system;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
@TableName("sys_dept")
public class SysDept {
    @TableId
    private Long deptId;
    private Long parentId;
    private String ancestors;
    private String deptName;
    private String deptCategory;
    private Integer orderNum;
    private Long leader;
    private String phone;
    private String email;
    private String status;
    @TableLogic
    private Integer delFlag;
    private String region;
    private String branch;
    private Integer fillable;

    @TableField(exist = false)
    private List<SysDept> children = new ArrayList<>();
}
