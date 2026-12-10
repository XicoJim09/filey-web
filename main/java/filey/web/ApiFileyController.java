package filey.web;

import filey.controlador.ControladorFiley;
import filey.modelo.EditorialPagoRegistro;
import filey.modelo.EditorialRegistro;
import filey.modelo.PagoRegistro;
import filey.modelo.RegistroNoEncontradoException;
import filey.modelo.ReservaRegistro;
import filey.modelo.StandRegistro;
import filey.persistencia.ConexionSQLite;
import filey.persistencia.InicializadorSQLite;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")

public class ApiFileyController {

    @PostConstruct
    public void inicializarBaseDeDatos() throws SQLException, IOException {
        try (Connection conexion = ConexionSQLite.abrirConexion()) {
            InicializadorSQLite.inicializar(conexion);
        }
    }

    // --- EDITORIALES ---

    @GetMapping("/editoriales")
    public List<EditorialRegistro> listarEditoriales() throws SQLException, IOException {
        return ejecutar(ControladorFiley::listarEditoriales);
    }

    @PostMapping("/editoriales")
    public ResponseEntity<Map<String,String>> crearEditorial(@RequestBody EditorialRegistro editorial)
            throws SQLException, IOException {
        ejecutarSinResultado(controlador -> controlador.crearEditorial(editorial));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("mensaje", "Editorial creada."));
    }

    @PutMapping("/editoriales/{id}")
    public Map<String, String> actualizarEditorial(@PathVariable int id,
                                                   @RequestBody EditorialRegistro editorial)
            throws SQLException, IOException {
        ejecutarSinResultado(controlador -> controlador.actualizarEditorial(
                new EditorialRegistro(id, editorial.nombreEditorial())));
        return Map.of("mensaje", "Editorial actualizada.");
    }

    // --- STANDS ---

    @GetMapping("/stands")
    public List<StandRegistro> listarStands() throws SQLException, IOException {
        return ejecutar(ControladorFiley::listarStands);
    }

    @PostMapping("/stands")
    public ResponseEntity<Map<String,String>> crearStand(@RequestBody StandRegistro stand)
            throws SQLException, IOException {
        ejecutarSinResultado(controlador -> controlador.crearStand(new StandRegistro(
                stand.identificadorStand(), stand.anchoEnMetros(), stand.largoEnMetros(),
                stand.precioPorMetroCuadrado(), "DISPONIBLE")));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("mensaje", "Stand creado."));
    }

    @PutMapping("/stands/{id}")
    public Map<String, String> actualizarStand(@PathVariable int id,
                                               @RequestBody StandRegistro stand)
            throws SQLException, IOException {
        ejecutarSinResultado(controlador -> controlador.actualizarStand(new StandRegistro(
                id, stand.anchoEnMetros(), stand.largoEnMetros(),
                stand.precioPorMetroCuadrado(), stand.estado())));
        return Map.of("mensaje", "Stand actualizado.");
    }

    // --- RESERVAS ---

    @GetMapping("/reservas")
    public List<ReservaRegistro> listarReservas() throws SQLException, IOException {
        return ejecutar(ControladorFiley::listarReservas);
    }

    @PostMapping("/reservas")
    public ResponseEntity<Map<String,String>> crearReserva(@RequestBody SolicitudReserva solicitud)
            throws SQLException, IOException {
        ejecutarSinResultado(controlador -> {
            String nombreEditorial = controlador.buscarEditorial(solicitud.identificadorEditorial())
                    .orElseThrow(() -> new IllegalArgumentException("La editorial indicada no existe."))
                    .nombreEditorial();
            controlador.crearReserva(new ReservaRegistro(
                    solicitud.identificadorReserva(),
                    solicitud.identificadorEditorial(),
                    nombreEditorial,
                    solicitud.identificadorStand(),
                    solicitud.fechaCreacion(),
                    solicitud.fechaVencimiento(),
                    solicitud.fechaLimiteLiquidacion(),
                    solicitud.precioTotal(),
                    "RESERVADA"));
        });
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("mensaje", "Reserva creada."));
    }

    @DeleteMapping("/reservas/{id}")
    public Map<String, String> cancelarReserva(@PathVariable int id)
            throws SQLException, IOException {
        ejecutarSinResultado(controlador -> controlador.cancelarReserva(id));
        return Map.of("mensaje", "Reserva cancelada.");
    }

    // --- PAGOS ---

    @GetMapping("/pagos")
    public List<PagoRegistro> listarPagos() throws SQLException, IOException {
        return ejecutar(ControladorFiley::listarPagos);
    }

    @PostMapping("/pagos")
    public ResponseEntity<Map<String,String>> registrarPago(@RequestBody SolicitudPago pago)
            throws SQLException, IOException {
        ejecutarSinResultado(controlador -> controlador.registrarPago(
                pago.identificadorReserva(), pago.importePago(), pago.fechaPago()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("mensaje", "Pago registrado."));
    }

    // --- ESTADO DE PAGOS (PD7) ---

    @GetMapping("/estado-pagos/completos")
    public List<RespuestaEstadoPago> listarPagosCompletos() throws SQLException, IOException {
        return ejecutar(ControladorFiley::listarEditorialesConPagosCompletos).stream()
                .map(RespuestaEstadoPago::desde)
                .toList();
    }

    @GetMapping("/estado-pagos/saldos")
    public List<RespuestaEstadoPago> listarSaldos() throws SQLException, IOException {
        return ejecutar(ControladorFiley::listarSaldosPorEditorial).stream()
                .map(RespuestaEstadoPago::desde)
                .toList();
    }

    // --- MANEJO DE ERRORES ---

    @ExceptionHandler(RegistroNoEncontradoException.class)
    public ResponseEntity<Map<String,String>> manejarNoEncontrado(RegistroNoEncontradoException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<Map<String,String>> manejarErrorValidacion(RuntimeException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler({SQLException.class, IOException.class})
    public ResponseEntity<Map<String,String>> manejarErrorServidor(Exception e) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", e.getMessage()));
    }

    // --- AUXILIARES ---

    private synchronized <T> T ejecutar(AccionConResultado<T> accion)
            throws SQLException, IOException {
        try (Connection conexion = ConexionSQLite.abrirConexion()) {
            return accion.ejecutar(new ControladorFiley(conexion));
        }
    }

    private synchronized void ejecutarSinResultado(AccionSinResultado accion)
            throws SQLException, IOException {
        try (Connection conexion = ConexionSQLite.abrirConexion()) {
            accion.ejecutar(new ControladorFiley(conexion));
        }
    }

    @FunctionalInterface
    private interface AccionConResultado<T> {
        T ejecutar(ControladorFiley controlador) throws SQLException;
    }

    @FunctionalInterface
    private interface AccionSinResultado {
        void ejecutar(ControladorFiley controlador) throws SQLException;
    }

    public record SolicitudReserva(int identificadorReserva, int identificadorEditorial,
                                   int identificadorStand, LocalDate fechaCreacion,
                                   LocalDate fechaVencimiento, LocalDate fechaLimiteLiquidacion,
                                   BigDecimal precioTotal) {}

    public record SolicitudPago(int identificadorReserva, BigDecimal importePago,
                                LocalDate fechaPago) {}

    public record RespuestaEstadoPago(int identificadorEditorial, String nombreEditorial,
                                      BigDecimal totalReservado, BigDecimal totalPagado,
                                      BigDecimal saldoPendiente) {
        static RespuestaEstadoPago desde(EditorialPagoRegistro registro) {
            return new RespuestaEstadoPago(
                    registro.identificadorEditorial(),
                    registro.nombreEditorial(),
                    registro.totalReservado(),
                    registro.totalPagado(),
                    registro.saldoPendiente());
        }
    }
    
}
