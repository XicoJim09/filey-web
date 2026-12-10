package filey.modelo;

import filey.datos.EstadoStand;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class StandDAO {
    private final Connection conexion;

    public StandDAO(Connection conexion) {
        this.conexion = Objects.requireNonNull(conexion);
    }

    public List<StandRegistro> listarTodos() throws SQLException {
        String consulta = """
                SELECT id, ancho, largo, precio_por_metro_cuadrado, estado
                FROM stands
                ORDER BY id
                """;
        List<StandRegistro> stands = new ArrayList<>();
        try (PreparedStatement sentencia = conexion.prepareStatement(consulta);
             ResultSet resultados = sentencia.executeQuery()) {
            while (resultados.next()) {
                stands.add(new StandRegistro(
                        resultados.getInt("id"),
                        new BigDecimal(resultados.getString("ancho")),
                        new BigDecimal(resultados.getString("largo")),
                        new BigDecimal(resultados.getString("precio_por_metro_cuadrado")),
                        resultados.getString("estado")));
            }
        }
        return List.copyOf(stands);
    }

    public Optional<StandRegistro> buscarPorId(int identificador) throws SQLException {
        validarIdentificador(identificador);
        String consulta = """
                SELECT id, ancho, largo, precio_por_metro_cuadrado, estado
                FROM stands WHERE id = ?
                """;
        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setInt(1, identificador);
            try (ResultSet resultado = sentencia.executeQuery()) {
                if (!resultado.next()) {
                    return Optional.empty();
                }
                return Optional.of(new StandRegistro(
                        resultado.getInt("id"),
                        new BigDecimal(resultado.getString("ancho")),
                        new BigDecimal(resultado.getString("largo")),
                        new BigDecimal(resultado.getString("precio_por_metro_cuadrado")),
                        resultado.getString("estado")));
            }
        }
    }

    public void crear(StandRegistro stand) throws SQLException {
        validar(stand);
        String consulta = """
                INSERT INTO stands (id, ancho, largo, precio_por_metro_cuadrado, estado)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setInt(1, stand.identificadorStand());
            sentencia.setString(2, stand.anchoEnMetros().toPlainString());
            sentencia.setString(3, stand.largoEnMetros().toPlainString());
            sentencia.setString(4, stand.precioPorMetroCuadrado().toPlainString());
            sentencia.setString(5, stand.estado());
            sentencia.executeUpdate();
        }
    }

    public void actualizar(StandRegistro stand) throws SQLException {
        validar(stand);
        String consulta = """
                UPDATE stands
                SET ancho = ?, largo = ?, precio_por_metro_cuadrado = ?, estado = ?
                WHERE id = ?
                """;
        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setString(1, stand.anchoEnMetros().toPlainString());
            sentencia.setString(2, stand.largoEnMetros().toPlainString());
            sentencia.setString(3, stand.precioPorMetroCuadrado().toPlainString());
            sentencia.setString(4, stand.estado());
            sentencia.setInt(5, stand.identificadorStand());
            if (sentencia.executeUpdate() == 0) {
                throw new RegistroNoEncontradoException("Stand", stand.identificadorStand());
            }
        }
    }

    public void eliminar(int identificador) throws SQLException {
        validarIdentificador(identificador);
        try (PreparedStatement sentencia = conexion.prepareStatement("DELETE FROM stands WHERE id = ?")) {
            sentencia.setInt(1, identificador);
            if (sentencia.executeUpdate() == 0) {
                throw new RegistroNoEncontradoException("Stand", identificador);
            }
        }
    }

    private static void validar(StandRegistro stand) {
        Objects.requireNonNull(stand, "El stand es obligatorio.");
        validarIdentificador(stand.identificadorStand());
        validarPositivo(stand.anchoEnMetros(), "El ancho");
        validarPositivo(stand.largoEnMetros(), "El largo");
        validarPositivo(stand.precioPorMetroCuadrado(), "El precio");
        try {
            stand.precioPorMetroCuadrado().setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException excepcion) {
            throw new IllegalArgumentException("El precio debe tener como máximo dos decimales.", excepcion);
        }
        if (stand.anchoEnMetros().multiply(stand.largoEnMetros())
                .multiply(stand.precioPorMetroCuadrado())
                .setScale(2, RoundingMode.HALF_UP).signum() == 0) {
            throw new IllegalArgumentException("El precio total del stand debe ser al menos un centavo.");
        }
        Objects.requireNonNull(stand.estado(), "El estado es obligatorio.");
        try {
            EstadoStand.valueOf(stand.estado());
        } catch (IllegalArgumentException excepcion) {
            throw new IllegalArgumentException("Estado de stand inválido: " + stand.estado(), excepcion);
        }
    }

    private static void validarPositivo(BigDecimal valor, String campo) {
        if (Objects.requireNonNull(valor, campo + " es obligatorio.").signum() <= 0) {
            throw new IllegalArgumentException(campo + " debe ser positivo.");
        }
    }

    private static void validarIdentificador(int identificador) {
        if (identificador <= 0) {
            throw new IllegalArgumentException("El ID debe ser positivo.");
        }
    }
}
