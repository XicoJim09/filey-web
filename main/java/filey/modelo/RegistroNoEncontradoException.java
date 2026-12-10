package filey.modelo;

public final class RegistroNoEncontradoException extends RuntimeException {
    public RegistroNoEncontradoException(String entidad, int identificador) {
        super(entidad + " con ID " + identificador + " no existe.");
    }
}
