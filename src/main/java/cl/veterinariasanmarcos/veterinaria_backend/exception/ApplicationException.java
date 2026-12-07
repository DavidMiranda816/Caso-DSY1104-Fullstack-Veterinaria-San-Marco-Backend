package cl.veterinariasanmarcos.veterinaria_backend.exception;

public class ApplicationException extends RuntimeException {

    public enum Type {
        INVALID_INPUT,
        UNAUTHENTICATED,
        NOT_FOUND,
        CONFLICT
    }

    private final Type type;

    public ApplicationException(Type type, String message) {
        super(message);
        this.type = type;
    }

    public Type getType() {
        return type;
    }
}
