package com.ejet.partner.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.slf4j.MDC;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class R<T> {
    private int code;
    private String message;
    private T data;
    private String requestId;

    public static <T> R<T> ok(T data) {
        return new R<>(200, "ok", data, MDC.get("requestId"));
    }

    public static R<Void> ok() {
        return new R<>(200, "ok", null, MDC.get("requestId"));
    }

    public static <T> R<T> fail(int code, String message) {
        return new R<>(code, message, null, MDC.get("requestId"));
    }
}
