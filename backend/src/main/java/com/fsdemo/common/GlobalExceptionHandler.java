package com.fsdemo.common;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import com.fsdemo.auth.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({AuthService.UnauthorizedException.class, NotLoginException.class})
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiResult<Void> unauthorized(Exception ex) {
        return ApiResult.fail(401, "未登录");
    }

    @ExceptionHandler({ForbiddenException.class, NotPermissionException.class, NotRoleException.class})
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ApiResult<Void> forbidden(Exception ex) {
        String message = ex instanceof ForbiddenException ? ex.getMessage() : "没有权限";
        return ApiResult.fail(403, message);
    }

    
    @ExceptionHandler(ConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiResult<Void> conflict(ConflictException ex) {
        return ApiResult.fail(409, ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResult<Void> badRequest(IllegalArgumentException ex) {
        return ApiResult.fail(400, ex.getMessage());
    }
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResult<Void> malformedRequest(Exception ex) {
        return ApiResult.fail(400, "请求参数不正确");
    }

}
