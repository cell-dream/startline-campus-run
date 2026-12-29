package com.startline.api.common;

/** 业务异常：携带 HTTP 状态、统一业务码与面向用户的提示信息。 */
public class ApiException extends RuntimeException {

    private final int httpStatus;
    private final int code;

    public ApiException(int httpStatus, int code, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.code = code;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public int getCode() {
        return code;
    }

    public static ApiException badRequest(String message) {
        return new ApiException(200, 1001, message);
    }

    public static ApiException unauthorized(String message) {
        return new ApiException(401, 1002, message);
    }

    public static ApiException forbidden(String message) {
        return new ApiException(403, 1003, message);
    }

    public static ApiException business(String message) {
        return new ApiException(200, 2001, message);
    }

    public static ApiException conflict(String message) {
        return new ApiException(200, 2002, message);
    }

    public static ApiException notFound(String message) {
        return new ApiException(200, 2003, message);
    }

    /** 文件不合规：类型白名单、大小超限、空文件或路径非法，统一返回 3001。 */
    public static ApiException fileInvalid(String message) {
        return new ApiException(200, 3001, message);
    }
}
