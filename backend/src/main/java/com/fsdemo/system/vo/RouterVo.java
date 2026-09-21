package com.fsdemo.system.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.util.List;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RouterVo {
    private String name;
    private String path;
    private String component;
    private String redirect;
    private Boolean hidden;
    private MetaVo meta;
    private List<RouterVo> children;
}