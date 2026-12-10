# PD7 - Sistema Filey: Adición de listas de pagos pendientes y pagos completados

Programa realizado para administrar editoriales, stands, reservas y pagos dee una feria del libro. Antes realizar la modificación, se tuvo que resolver de inmediato el detalle sobre la MVC, ya que la salida lo arrojaba en PowerShell y las variables ya estaban declaradas, usted podrá ver la PD6 y comparar los cambios realizados en la PD7 al respecto.

Por falta de tiempo, la interfaz está hecha con Swing gracias a la ayuda de mi poco confiable asistente personal (Copilot) y los datos se guardan en SQLite.

## Requisitos

- JDK 25 o posterior.
- Maven 3.x.
- Conexión a Internet la primera vez que se compila, para descargar SQLite JDBC.

Swing ya viene incluido con Java. Maven descarga el controlador SQLite indicado en `pom.xml`.

## Arquitectura MVC

- **Vista:** `VentanaFiley` muestra las pestañas y formularios para editar la información.
- **Controlador:** `ControladorFiley` recibe las acciones de la ventana y las dirige a la operación adecuada.
- **Modelo:** las clases `*DAO` consultan o cambian la base de datos. Los registros representan los datos que pasan entre las capas.
- **Persistencia:** `ConexionSQLite` abre la conexión y `InicializadorSQLite` prepara las tablas.

El recorrido básico es: **Ventana → Controlador → DAO → SQLite**.

### Diagrama de clases

```mermaid
classDiagram
    Main ..> ConexionSQLite : abre
    Main ..> InicializadorSQLite : prepara tablas
    Main --> VentanaFiley : inicia
    VentanaFiley --> ControladorFiley : acciones del usuario
    ControladorFiley --> EditorialDAO
    ControladorFiley --> StandDAO
    ControladorFiley --> ReservaDAO
    ControladorFiley --> PagoDAO
    EditorialDAO --> Connection : JDBC
    StandDAO --> Connection : JDBC
    ReservaDAO --> Connection : JDBC
    PagoDAO --> Connection : JDBC
```

## Persistencia y lecturas JDBC

La aplicación crea `filey.db` en la carpeta desde donde se ejecuta (si se inicia desde la raíz del proyecto, queda allí). Al iniciar, crea las tablas si todavía no existen y agrega algunos datos de ejemplo sin duplicarlos.

La base de datos tiene cuatro tablas:

- `editoriales`: nombre e identificador.
- `stands`: ancho, largo, precio por metro cuadrado y estado.
- `reservas`: editorial, stand, fechas, total y estado.
- `pagos`: reserva, importe y fecha.

Las relaciones se guardan con claves foráneas. La conexión activa la validación de estas relaciones en SQLite.
Los IDs se guardan como enteros; las medidas, importes y fechas se guardan como texto.

Los DAO usan `PreparedStatement` para ejecutar consultas y `ResultSet` para leer los resultados. Entre las lecturas implementadas están:

- Listar y buscar editoriales, stands y reservas.
- Listar todos los pagos, los pagos de un mes o los pagos de una reserva y editorial.
- Calcular el total reservado, pagado y pendiente por editorial.

### Diagrama entidad-relación

```mermaid
erDiagram
    EDITORIALES ||--o{ RESERVAS : realiza
    STANDS ||--o{ RESERVAS : se_asigna
    RESERVAS ||--o{ PAGOS : recibe

    EDITORIALES {
        int id PK
        string nombre
    }
    STANDS {
        int id PK
        decimal ancho
        decimal largo
        decimal precio_por_metro_cuadrado
        string estado
    }
    RESERVAS {
        int id PK
        int editorial_id FK
        int stand_id FK
        date fecha_creacion
        date fecha_vencimiento
        date fecha_limite_liquidacion
        decimal precio_total
        string estado
    }
    PAGOS {
        int id PK
        int reserva_id FK
        decimal importe
        date fecha
    }
```

## Uso de pagos

En la pestaña **Pagos**, ingresa el ID de la reserva, el importe y la fecha. La fecha debe escribirse como `AAAA-MM-DD`; el importe acepta punto o coma decimal.

El sistema revisa que el importe sea positivo, no tenga más de dos decimales y no supere el saldo. También valida las fechas de la reserva y que los pagos se registren en orden. Hay que pagar al menos el 15% antes o en la fecha de vencimiento inicial; después se pueden registrar pagos hasta la fecha límite de liquidación. Al llegar al 15%, el stand reservado pasa a ocupado.

En **Estado de pagos** se muestran las editoriales con saldo cero y las que todavía deben dinero. Una reserva que ya tiene pagos no se puede cancelar desde la ventana, para conservar el historial.

## Excepciones y errores

- `IllegalArgumentException`: datos con formato o valores no permitidos, como IDs inválidos o importes incorrectos.
- `IllegalStateException`: una acción no permitida por el estado o los plazos, como cancelar una reserva con pagos.
- `RegistroNoEncontradoException`: no existe el registro indicado.
- `SQLException` e `IOException`: problemas al acceder a la base de datos o preparar su carpeta.

Los errores de las operaciones de la ventana se muestran en un mensaje para que el usuario sepa qué corregir.

## Compilar y ejecutar

Desde una terminal abierta en la carpeta del proyecto:

```powershell
mvn clean compile
mvn exec:java
```

También se puede abrir `main/java/filey/Main.java` en VS Code y usar **Run Java**. El proyecto está configurado para compilar con Java 25.
