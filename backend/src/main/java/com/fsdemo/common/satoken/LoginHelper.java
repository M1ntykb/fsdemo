package com.fsdemo.common.satoken;

import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpUtil;
import com.fsdemo.auth.LoginUser;

/**
 * 对照 RuoYi {@code LoginHelper}：登录态放在 Sa-Token 的 token session 里。
 */
public final class LoginHelper {

    public static final String LOGIN_USER_KEY = "loginUser";

    private LoginHelper() {
    }

    public static void login(LoginUser loginUser) {
        StpUtil.login(loginUser.getUserId());
        loginUser.setToken(StpUtil.getTokenValue());
        StpUtil.getTokenSession().set(LOGIN_USER_KEY, loginUser);
    }

    public static LoginUser getLoginUser() {
        if (!StpUtil.isLogin()) {
            return null;
        }
        return read(StpUtil.getTokenSession());
    }

    public static LoginUser getLoginUser(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return read(StpUtil.getTokenSessionByToken(token));
    }

    private static LoginUser read(SaSession session) {
        if (session == null) {
            return null;
        }
        Object value = session.get(LOGIN_USER_KEY);
        return value instanceof LoginUser user ? user : null;
    }
}
