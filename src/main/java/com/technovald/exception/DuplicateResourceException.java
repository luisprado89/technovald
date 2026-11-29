package com.technovald.exception;

/**
 * Ya existe otro recurso con el mismo valor único (DNI, email, nombre, CIF o EAN).
 */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
