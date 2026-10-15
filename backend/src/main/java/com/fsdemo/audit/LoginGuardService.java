package com.fsdemo.audit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class LoginGuardService {

    static final int MAX_FAILS = 5;
    static final int LOCK_MINUTES = 15;
    public static final String LOCKED_MESSAGE = "登录失败次数过多，请15分钟后再试";

    private final FsLoginGuardMapper guardMapper;

    public LoginGuardService(FsLoginGuardMapper guardMapper) {
        this.guardMapper = guardMapper;
    }

    public String rejection(String username) {
        FsLoginGuard row = load(username);
        if (row == null || row.getLockedUntil() == null) {
            return null;
        }
        if (row.getLockedUntil().isAfter(LocalDateTime.now())) {
            return LOCKED_MESSAGE;
        }
        return null;
    }

    @Transactional
    public String onFailure(String username) {
        String name = normalize(username);
        if (name == null) {
            return null;
        }
        LocalDateTime now = LocalDateTime.now();
        FsLoginGuard row = load(name);
        if (row == null) {
            row = new FsLoginGuard();
            row.setUsername(name);
            row.setFailCount(0);
        } else if (row.getLockedUntil() != null && row.getLockedUntil().isAfter(now)) {
            return LOCKED_MESSAGE;
        } else if (row.getLockedUntil() != null) {
            row.setFailCount(0);
            row.setLockedUntil(null);
        }
        int next = (row.getFailCount() == null ? 0 : row.getFailCount()) + 1;
        row.setFailCount(next);
        if (next >= MAX_FAILS) {
            row.setLockedUntil(now.plusMinutes(LOCK_MINUTES));
        }
        if (guardMapper.selectById(name) == null) {
            guardMapper.insert(row);
        } else {
            guardMapper.updateById(row);
        }
        return next >= MAX_FAILS ? LOCKED_MESSAGE : null;
    }

    @Transactional
    public void onSuccess(String username) {
        String name = normalize(username);
        if (name != null && guardMapper.selectById(name) != null) {
            guardMapper.deleteById(name);
        }
    }

    private FsLoginGuard load(String username) {
        String name = normalize(username);
        if (name == null) {
            return null;
        }
        return guardMapper.selectById(name);
    }

    private static String normalize(String username) {
        if (username == null) {
            return null;
        }
        String trimmed = username.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > 50 ? trimmed.substring(0, 50) : trimmed;
    }
}
