package filey.controlador;

import filey.modelo.EditorialDAO;
import filey.modelo.EditorialRegistro;
import filey.modelo.EditorialPagoRegistro;
import filey.modelo.PagoDAO;
import filey.modelo.PagoRegistro;
import filey.modelo.ReservaDAO;
import filey.modelo.ReservaRegistro;
import filey.modelo.StandDAO;
import filey.modelo.StandRegistro;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class ControladorFiley {
    private final Connection conexion;
    private final StandDAO standDAO;
    private final EditorialDAO editorialDAO;
    private final ReservaDAO reservaDAO;
    private final PagoDAO pagoDAO;

    public ControladorFiley(Connection conexion) {
        this.conexion = Objects.requireNonNull(conexion);
        standDAO = new StandDAO(conexion);
        editorialDAO = new EditorialDAO(conexion);
        reservaDAO = new ReservaDAO(conexion);
        pagoDAO = new PagoDAO(conexion);
    }

    public List<StandRegistro> listarStands() throws SQLException {
        return standDAO.listarTodos();
    }

    public List<EditorialRegistro> listarEditoriales() throws SQLException {
        return editorialDAO.listarTodas();
    }

    public List<ReservaRegistro> listarReservas() throws SQLException {
        return reservaDAO.listarTodas();
    }

    public List<EditorialPagoRegistro> listarEditorialesConPagosCompletos()
            throws SQLException {
        return reservaDAO.listarEditorialesConPagosCompletos();
    }

    public List<EditorialPagoRegistro> listarEditorialesConPagosPendientes()
            throws SQLException {
        return reservaDAO.listarEditorialesConPagosPendientes();
    }

    public List<EditorialPagoRegistro> listarSaldosPorEditorial()
            throws SQLException {
        return reservaDAO.listarEstadosPago();
    }

    public void registrarPago(int identificadorReserva, BigDecimal importe, LocalDate fecha)
            throws SQLException {
        pagoDAO.registrarPago(identificadorReserva, importe, fecha);
    }

    public List<PagoRegistro> listarPagos() throws SQLException {
        return pagoDAO.listarTodos();
    }

    public List<PagoRegistro> listarPagosPorMes(YearMonth mes) throws SQLException {
        return pagoDAO.listarPorMes(mes);
    }

    public List<PagoRegistro> listarPagosPorReservaEditorial(int identificadorReserva,
                                                              int identificadorEditorial)
            throws SQLException {
        return pagoDAO.listarPorReservaEditorial(identificadorReserva, identificadorEditorial);
    }

    public Optional<StandRegistro> buscarStand(int identificador) throws SQLException {
        return standDAO.buscarPorId(identificador);
    }

    public void crearStand(StandRegistro stand) throws SQLException {
        standDAO.crear(stand);
    }

    public void actualizarStand(StandRegistro stand) throws SQLException {
        standDAO.actualizar(stand);
    }

    public void eliminarStand(int identificador) throws SQLException {
        standDAO.eliminar(identificador);
    }

    public Optional<EditorialRegistro> buscarEditorial(int identificador) throws SQLException {
        return editorialDAO.buscarPorId(identificador);
    }

    public void crearEditorial(EditorialRegistro editorial) throws SQLException {
        editorialDAO.crear(editorial);
    }

    public void actualizarEditorial(EditorialRegistro editorial) throws SQLException {
        editorialDAO.actualizar(editorial);
    }

    public void eliminarEditorial(int identificador) throws SQLException {
        editorialDAO.eliminar(identificador);
    }

    public Optional<ReservaRegistro> buscarReserva(int identificador) throws SQLException {
        return reservaDAO.buscarPorId(identificador);
    }

    public void crearReserva(ReservaRegistro reserva) throws SQLException {
        boolean autoCommit = conexion.getAutoCommit();
        if (autoCommit) {
            conexion.setAutoCommit(false);
        }
        try {
            editorialDAO.buscarPorId(reserva.identificadorEditorial()).orElseThrow(
                    () -> new IllegalArgumentException("La editorial indicada no existe."));
            StandRegistro stand = standDAO.buscarPorId(reserva.identificadorStand()).orElseThrow(
                    () -> new IllegalArgumentException("El stand indicado no existe."));
            if (!"DISPONIBLE".equals(stand.estado())) {
                throw new IllegalStateException("Solo se puede reservar un stand disponible.");
            }

            reservaDAO.crear(reserva);
            standDAO.actualizar(new StandRegistro(
                    stand.identificadorStand(), stand.anchoEnMetros(), stand.largoEnMetros(),
                    stand.precioPorMetroCuadrado(), "RESERVADO"));
            if (autoCommit) {
                conexion.commit();
            }
        } catch (SQLException | RuntimeException excepcion) {
            if (autoCommit) {
                try {
                    conexion.rollback();
                } catch (SQLException errorRollback) {
                    excepcion.addSuppressed(errorRollback);
                }
            }
            throw excepcion;
        } finally {
            if (autoCommit) {
                conexion.setAutoCommit(true);
            }
        }
    }

    public void actualizarReserva(ReservaRegistro reserva) throws SQLException {
        reservaDAO.actualizar(reserva);
    }

    public void eliminarReserva(int identificador) throws SQLException {
        reservaDAO.eliminar(identificador);
    }

    public void cancelarReserva(int identificador) throws SQLException {
        reservaDAO.cancelarSinPagos(identificador);
    }
}
