package com.nutcards.admin.dto;

import lombok.Data;

/**
 * 统一接口返回结构
 */
@Data
public class ApiResult<T> {

    private int code = 0;
    private String message = "ok";
    private T data;

    public static <T> ApiResult<T> ok(T data) {
        ApiResult<T> r = new ApiResult<>();
        r.data = data;
        return r;
    }

    public static <T> ApiResult<T> fail(String message) {
        ApiResult<T> r = new ApiResult<>();
        r.code = 1;
        r.message = message;
        return r;
    }
}
