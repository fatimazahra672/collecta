package com.collecta.item.exception;

/** Un service appele (collection-service) est indisponible : reponse 503 controlee. */
public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
