package filey.modelo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class EditorialDAO {
    private final Connection conexion;

    public EditorialDAO(Connection conexion) {
        this.conexion = Objects.requireNonNull(conexion);
    }

    public List<EditorialRegistro> listarTodas() throws SQLException {
        String consulta = "SELECT id, nombre FROM editoriales ORDER BY id";
        List<EditorialRegistro> editoriales = new ArrayList<>();
        try (PreparedStatement sentencia = conexion.prepareStatement(consulta);
             ResultSet resultados = sentencia.executeQuery()) {
            while (resultados.next()) {
                editoriales.add(new EditorialRegistro(
                        resultados.getInt("id"), resultados.getString("nombre")));
            }
        }
        return List.copyOf(editoriales);
    }

    public Optional<EditorialRegistro> buscarPorId(int identificador) throws SQLException {
        validarIdentificador(identificador);
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "SELECT id, nombre FROM editoriales WHERE id = ?")) {
            sentencia.setInt(1, identificador);
            try (ResultSet resultado = sentencia.executeQuery()) {
                if (!resultado.next()) {
                    return Optional.empty();
                }
                return Optional.of(new EditorialRegistro(
                        resultado.getInt("id"), resultado.getString("nombre")));
            }
        }
    }

    public void crear(EditorialRegistro editorial) throws SQLException {
        validar(editorial);
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "INSERT INTO editoriales (id, nombre) VALUES (?, ?)")) {
            sentencia.setInt(1, editorial.identificadorEditorial());
            sentencia.setString(2, editorial.nombreEditorial().strip());
            sentencia.executeUpdate();
        }
    }

    public void actualizar(EditorialRegistro editorial) throws SQLException {
        validar(editorial);
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "UPDATE editoriales SET nombre = ? WHERE id = ?")) {
            sentencia.setString(1, editorial.nombreEditorial().strip());
            sentencia.setInt(2, editorial.identificadorEditorial());
            if (sentencia.executeUpdate() == 0) {
                throw new RegistroNoEncontradoException("Editorial", editorial.identificadorEditorial());
            }
        }
    }

    public void eliminar(int identificador) throws SQLException {
        validarIdentificador(identificador);
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "DELETE FROM editoriales WHERE id = ?")) {
            sentencia.setInt(1, identificador);
            if (sentencia.executeUpdate() == 0) {
                throw new RegistroNoEncontradoException("Editorial", identificador);
            }
        }
    }

    private static void validar(EditorialRegistro editorial) {
        Objects.requireNonNull(editorial, "La editorial es obligatoria.");
        validarIdentificador(editorial.identificadorEditorial());
        if (editorial.nombreEditorial() == null || editorial.nombreEditorial().isBlank()) {
            throw new IllegalArgumentException("El nombre de la editorial es obligatorio.");
        }
    }

    private static void validarIdentificador(int identificador) {
        if (identificador <= 0) {
            throw new IllegalArgumentException("El ID debe ser positivo.");
        }
    }
}
