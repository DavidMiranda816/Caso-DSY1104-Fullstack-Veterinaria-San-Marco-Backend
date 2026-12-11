package cl.veterinariasanmarcos.veterinaria_backend.exception;

public class MercadoPagoException extends ApplicationException {

    private final String codigo;

    public MercadoPagoException(
            Type type, String codigo, String mensaje) {
        super(type, mensaje);
        this.codigo = codigo;
    }

    public String getCodigo() {
        return codigo;
    }
}
