package org.example.miniloanoriginationapplication.domain;

import java.util.List;

/** Business rule violation. Carries every failed rule so the UI can show them all. */
public class BusinessException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final transient List<String> reasons;

    public BusinessException(String message) {
        this(message, List.of());
    }

    public BusinessException(String message, List<String> reasons) {
        super(message);
        this.reasons = List.copyOf(reasons);
    }

    public List<String> getReasons() {
        return reasons;
    }
}
