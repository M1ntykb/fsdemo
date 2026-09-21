package com.fsdemo.trail;

import lombok.Data;

@Data
public class TrailWriteRequest {
    private String action;
    private Integer year;
    private Integer month;
    private Long orgId;
    private String target;
    private String detail;
}
