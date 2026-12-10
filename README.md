# PD Extra - Sistema Filey: desplegado a web en Render

## Video demostrativo

[Sistema de Stands Filey](https://youtu.be/CKfO65_0hus)


Programa realizado para administrar editoriales, stands, reservas y pagos de una feria del libro. El proyecto evolucionó desde una aplicación de escritorio con arquitectura MVC y persistencia en SQLite hacia una **aplicación web desplegada en la nube** mediante Spring Boot, Docker y Render, conservando intacta la lógica de negocio y la base de datos originales.

Para este trabajo, Se uso como punto de partida la entrega pasada (PD7), se corrigieron ambiguedades en los archivos `.java` (como en `reservaDAO` o el `main.java`) con la intención de hacer el código más robusto que su versión anterior, así como modificaciones en el `pom.xml` existente para preparar el despliegue. Se agregaron también archivos y carpetas para crear la interfaz y los controladores web necesarios para que el sistema fuese lo más fiel a la versión en Swing. 

Tambíen se eliminaron archivos que no tenían utilidad alguna dentro y resultaban redundantes dentro del repositorio.

Las correcciones son mínimas (exceptuando las que hicieron posibles el despliegue). si desea realizar más comparativas técnicas y de carácter documental, le exhorto a revisar y comparar respecto a su antecesora, la [PD7](https://github.com/XicoJim09/PD7).


🔗 **Aplicación en línea:** [Sistema Filey](https://filey-web-j5ub.onrender.com)

> **Nota sobre el plan gratuito de Render:** el servicio entra en reposo tras 15 minutos de inactividad (el primer acceso puede tardar ~30–50 segundos en despertar) y el almacenamiento es efímero, por lo que `filey.db` regresa a su estado inicial en cada reinicio o nuevo despliegue.

## Requisitos

- JDK 21 o posterior (compatible con el contenedor Docker `eclipse-temurin:21`).
- Maven 3.x.
- Conexión a Internet la primera vez que se compila, para descargar Spring Boot y el controlador SQLite JDBC definidos en `pom.xml`.

Swing ya viene incluido con Java. Maven descarga el controlador SQLite indicado en `pom.xml`.

## Arquitectura MVC

El sistema mantiene la separación **MVC** original y agrega una capa web que reutiliza el mismo controlador y los mismos DAO:

- **Vista de escritorio (Swing):** `VentanaFiley` muestra las pestañas y formularios locales.
- **Vista web (HTML/CSS/JS):** `main/resources/static/index.html` ofrece las 5 pestañas de administración (*Editoriales*, *Stands*, *Reservas*, *Pagos* y *Estado de pagos*) comunicándose con el backend mediante `fetch`.
- **API REST:** `ApiFileyController` expone los endpoints bajo `/api/**` (`/editoriales`, `/stands`, `/reservas`, `/pagos`, `/estado-pagos/completos` y `/estado-pagos/saldos`).
- **Controlador:** `ControladorFiley` recibe las acciones (tanto de Swing como de la API REST) y las dirige a la operación adecuada.
- **Modelo:** las clases `*DAO` consultan o cambian la base de datos. Los registros representan los datos que pasan entre las capas.
- **Persistencia:** `ConexionSQLite` abre la conexión y `InicializadorSQLite` prepara las tablas.

El recorrido básico es: **Vista (Web / Swing) → ApiFileyController → ControladorFiley → DAO → SQLite**.

### Diagrama de clases

```mermaid
classDiagram
    AplicacionWebFiley --> ApiFileyController : expone API REST
    index_html ..> ApiFileyController : peticiones HTTP/JSON
    ApiFileyController --> ControladorFiley : delega operaciones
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

La aplicación crea `filey.db` en la raíz del proyecto. Al iniciar, crea las tablas si todavía no existen y agrega datos iniciales de ejemplo sin duplicarlos.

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

En **Estado de pagos** se muestran las editoriales con pagos completos (saldo cero) y el saldo pendiente de cada editorial. Una reserva que ya tiene pagos registrados no se puede cancelar para conservar el historial.

## Excepciones y errores

- `IllegalArgumentException`: datos con formato o valores no permitidos, como IDs inválidos o importes incorrectos.
- `IllegalStateException`: una acción no permitida por el estado o los plazos, como cancelar una reserva con pagos.
- `RegistroNoEncontradoException`: no existe el registro indicado.
- `SQLException` e `IOException`: problemas al acceder a la base de datos o preparar su carpeta.

Los errores de las operaciones de la ventana se muestran en un mensaje para que el usuario sepa qué corregir.

En la versión web, estas excepciones se traducen en respuestas HTTP con mensajes JSON claros que se muestran en la barra de estado de la interfaz.

## Compilar y ejecutar en local

Desde una terminal abierta en la raíz del proyecto:

```powershell
mvn spring-boot:run
```

O abriendo `main/java/filey/AplicacionWebFiley.java` en VS Code y seleccionando **Run Java**. Una vez iniciado, abre `http://localhost:8080` en tu navegador.

### Versión de escritorio (Swing)

Abre `main/java/filey/Main.java` en VS Code y selecciona **Run Java**.

## Despliegue en la nube (Docker y Render)

El proyecto incluye un `Dockerfile` multietapa que compila el `.jar` con Maven (`maven:3.9-eclipse-temurin-21`) y lo ejecuta sobre `eclipse-temurin:21-jre` junto con `filey.db`, adaptándose automáticamente al puerto dinámico asignado por Render (`${PORT:-8080}`).
