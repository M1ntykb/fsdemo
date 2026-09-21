package com.fsdemo.common.satoken;

import cn.dev33.satoken.stp.StpInterface;
import com.fsdemo.auth.LoginUser;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class StpInterfaceImpl implements StpInterface {

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getPermissions() == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>(user.getPermissions());
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getRoleCode() == null || user.getRoleCode().isBlank()) {
            return new ArrayList<>();
        }
        return List.of(user.getRoleCode());
    }
}
