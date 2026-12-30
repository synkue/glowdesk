package com.glowdesk.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class BizException extends RuntimeException {

    private final int code;
    private final HttpStatus status;

    public BizException(String message) {
        this(400, HttpStatus.BAD_REQUEST, message);
    }

    public BizException(int code, String message) {
        this(code, HttpStatus.valueOf(code >= 400 && code < 600 ? code : 400), message);
    }

    public BizException(int code, HttpStatus status, String message) {
        super(message);
        this.code = code;
        this.status = status;
    }

    public static BizException notFound(String message) {
        return new BizException(404, HttpStatus.NOT_FOUND, message);
    }

    public static BizException forbidden(String message) {
        return new BizException(403, HttpStatus.FORBIDDEN, message);
    }

    public static BizException conflict(String message) {
        return new BizException(409, HttpStatus.CONFLICT, message);
    }

    public static BizException badRequest(String message) {
        return new BizException(400, HttpStatus.BAD_REQUEST, message);
    }
}
