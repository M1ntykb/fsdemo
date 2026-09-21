package com.fsdemo.auth;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class LoginUser implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long userId;
    private String username;
    private String displayName;
    private String roleCode;
    private Long orgId;
    private boolean fullAccess;
    private String token;
    private String loginIp;
    private LocalDateTime loginTime;
    private String deptName;

    private List<String> permissions = new ArrayList<>();
}
