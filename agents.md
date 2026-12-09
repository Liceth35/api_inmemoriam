# API InMemoriam — Documentación del Proyecto

## Descripción

API REST desarrollada con **Spring Boot 4.2** y **Java 21** para la plataforma **InMemoriam**, con arquitectura limpia en capas (**Controller**, **Service**, **Repository** y **Model/Entity**) conectada a **MySQL (XAMPP)** mediante **JDBC (`JdbcTemplate`)** sin ORM.

Incluye dos módulos completos con CRUD, paginación, manejo estandarizado de errores HTTP, CORS global y por controlador, logging con **SLF4J / Logback** e interfaz web integrada en modo oscuro con acentos dorados:

1. **Módulo de Gestión de Usuarios (`/api/usuarios`)**: administración de usuarios (`Titular`, `Funcionario`, `Super Administrador`), búsqueda por nombre/correo/username/ID, filtros por rol y estado, paginación, tarjetas KPI (Total, Activos, Inactivos) y desactivación lógica o eliminación física.
2. **Módulo de Registro de Difuntos (`/api/difuntos`)**: gestión completa de registros de difuntos.

---

## Estructura del Proyecto

```
api/
├── src/
│   ├── main/
│   │   ├── java/com/microservicioInmemoriam/api/
│   │   │   ├── ApiApplication.java               ← Clase principal Spring Boot
│   │   │   ├── config/
│   │   │   │   └── CorsConfig.java               ← Configuración global de CORS (/api/**)
│   │   │   ├── controller/
│   │   │   │   ├── UsuarioController.java        ← REST Controller Gestión de Usuarios (/api/usuarios)
│   │   │   │   └── DifuntoController.java        ← REST Controller Registro de Difuntos (/api/difuntos)
│   │   │   ├── model/
│   │   │   │   ├── Usuario.java                  ← Modelo / Entidad Usuario
│   │   │   │   └── Difunto.java                  ← Modelo / Entidad Difunto
│   │   │   ├── repository/
│   │   │   │   ├── UsuarioRepository.java        ← Acceso JDBC (JdbcTemplate) tabla 'usuarios'
│   │   │   │   └── DifuntoRepository.java        ← Acceso JDBC (JdbcTemplate) tabla 'difuntos'
│   │   │   └── service/
│   │   │       ├── UsuarioService.java           ← Lógica de negocio y validaciones de usuarios
│   │   │       └── DifuntoService.java           ← Lógica de negocio y validaciones de difuntos
│   │   └── resources/
│   │       ├── static/
│   │       │   ├── index.html                    ← Interfaz web unificada (Usuarios + Difuntos)
│   │       │   ├── styles.css                    ← Tema oscuro con acentos dorados InMemoriam
│   │       │   ├── usuarios.js                   ← Cliente REST ES6+ para Gestión de Usuarios
│   │       │   └── app.js                        ← Cliente REST ES6+ para Registro de Difuntos
│   │       ├── application.properties            ← Configuración de servidor (8082), MySQL y logs
│   │       ├── logback-spring.xml                ← Configuración SLF4J / Logback con rotación
│   │       └── db/
│   │           ├── schema.sql                    ← Script completo (BD + difuntos + usuarios)
│   │           └── usuarios.sql                  ← Script dedicado para BD + tabla usuarios
│   └── test/
│       └── java/com/microservicioInmemoriam/api/
│           ├── ApiApplicationTests.java          ← Prueba de carga de contexto
│           └── UsuarioControllerTest.java        ← Pruebas unitarias del módulo de usuarios
├── logs/
│   ├── api-inmemoriam.log                        ← Log general del sistema (rotación 10MB / 30 días)
│   └── api-inmemoriam-error.log                  ← Log dedicado a errores (nivel ERROR)
└── pom.xml                                       ← Dependencias Maven
```

---

## Base de Datos MySQL (XAMPP)

- **Motor:** MySQL / MariaDB (XAMPP)
- **Host y Puerto:** `localhost:3306`
- **Base de datos:** `db_inmemoriam`
- **Usuario:** `root`
- **Contraseña:** *(vacía / sin contraseña)*
- **URL JDBC:** `jdbc:mysql://localhost:3306/db_inmemoriam?useSSL=false&serverTimezone=America/Bogota&allowPublicKeyRetrieval=true`

### Esquema SQL — Tabla `usuarios` (`src/main/resources/db/usuarios.sql` y `schema.sql`)

```sql
CREATE DATABASE IF NOT EXISTS db_inmemoriam
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE db_inmemoriam;

CREATE TABLE IF NOT EXISTS usuarios (
    id        INT AUTO_INCREMENT PRIMARY KEY,
    username  VARCHAR(60)  NOT NULL UNIQUE,
    password  VARCHAR(255) NOT NULL,
    nombres   VARCHAR(120) NOT NULL,
    apellidos VARCHAR(120) NOT NULL,
    correo    VARCHAR(150) NOT NULL UNIQUE,
    rol       VARCHAR(50)  NOT NULL DEFAULT 'Titular',
    estado    VARCHAR(20)  NOT NULL DEFAULT 'ACTIVO',

    INDEX idx_usuarios_nombres   (nombres),
    INDEX idx_usuarios_apellidos (apellidos),
    INDEX idx_usuarios_rol       (rol),
    INDEX idx_usuarios_estado    (estado)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

### Esquema SQL — Tabla `difuntos` (`src/main/resources/db/schema.sql`)

```sql
CREATE TABLE IF NOT EXISTS difuntos (
    id                  INT AUTO_INCREMENT PRIMARY KEY,
    nombre              VARCHAR(100)  NOT NULL,
    apellido            VARCHAR(100)  NOT NULL,
    fecha_nacimiento    DATE          NULL,
    fecha_muerte        DATE          NOT NULL,
    lugar_nacimiento    VARCHAR(200)  NULL,
    lugar_muerte        VARCHAR(200)  NULL,
    causa_muerte        VARCHAR(300)  NULL,
    epitafio            TEXT          NULL,
    activo              TINYINT(1)    NOT NULL DEFAULT 1,
    fecha_registro      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_actualizacion TIMESTAMP     NULL     ON UPDATE CURRENT_TIMESTAMP
);
```

---

## Módulo 1: Gestión de Usuarios (`/api/usuarios`)

### Modelo: `Usuario`

| Campo       | Tipo      | Obligatorio | Restricción / Descripción                                                |
|-------------|-----------|-------------|--------------------------------------------------------------------------|
| `id`        | `Integer` | Auto (PK)   | Identificador único autoincremental                                      |
| `username`  | `String`  | Sí          | Único, entre 3 y 60 caracteres                                           |
| `password`  | `String`  | Sí (POST)   | Mínimo 4 caracteres; anotado `WRITE_ONLY` (no se expone en respuestas)   |
| `nombres`   | `String`  | Sí          | Nombres del usuario                                                      |
| `apellidos` | `String`  | Sí          | Apellidos del usuario                                                    |
| `correo`    | `String`  | Sí          | Único, formato de email válido, normalizado en minúsculas                |
| `rol`       | `String`  | Sí          | Ej.: `Titular`, `Funcionario`, `Super Administrador` (default `Titular`) |
| `estado`    | `String`  | Sí          | `ACTIVO` o `INACTIVO` (por defecto `ACTIVO`)                             |

### Endpoints REST — Usuarios

Base URL: `http://localhost:8082/api/usuarios`

#### 1. `GET /api/usuarios` — Consulta paginada con búsqueda y filtros

| Parámetro | Tipo     | Default | Descripción                                                          |
|-----------|----------|---------|----------------------------------------------------------------------|
| `page`    | `int`    | `0`     | Número de página (inicia en 0)                                       |
| `size`    | `int`    | `10`    | Registros por página (1 a 100)                                       |
| `buscar`  | `String` | `null`  | Búsqueda por nombres, apellidos, correo, username o ID (alias `search`) |
| `estado`  | `String` | `null`  | Filtrar por `ACTIVO` o `INACTIVO`                                    |
| `rol`     | `String` | `null`  | Filtrar por rol (ej. `Titular`, `Funcionario`, `Super Administrador`)|

**Respuesta exitosa `200 OK`:**
```json
{
  "datos": [
    {
      "id": 1,
      "username": "admin.inmemoriam",
      "nombres": "Jefferson Duvan",
      "apellidos": "Martínez López",
      "correo": "admin@inmemoriam.com",
      "rol": "Super Administrador",
      "estado": "ACTIVO"
    }
  ],
  "paginaActual": 0,
  "tamañoPagina": 10,
  "totalRegistros": 5,
  "totalPaginas": 1,
  "esPrimera": true,
  "esUltima": true,
  "resumen": {
    "totalUsuarios": 5,
    "activos": 4,
    "inactivos": 1
  }
}
```

#### 2. `GET /api/usuarios/{id}` — Consultar usuario por ID

**Respuesta exitosa `200 OK`:**
```json
{
  "mensaje": "Usuario encontrado correctamente.",
  "datos": {
    "id": 1,
    "username": "admin.inmemoriam",
    "nombres": "Jefferson Duvan",
    "apellidos": "Martínez López",
    "correo": "admin@inmemoriam.com",
    "rol": "Super Administrador",
    "estado": "ACTIVO"
  }
}
```
Si el ID no existe, responde **`404 Not Found`**.

#### 3. `POST /api/usuarios` — Registrar un nuevo usuario

**Cuerpo de la petición (JSON):**
```json
{
  "username": "ana.perez",
  "password": "MiPassword2026*",
  "nombres": "Ana Sofía",
  "apellidos": "Pérez Morales",
  "correo": "ana.perez@inmemoriam.com",
  "rol": "Funcionario",
  "estado": "ACTIVO"
}
```

**Respuesta exitosa `201 Created`:**
```json
{
  "mensaje": "Usuario registrado correctamente.",
  "datos": {
    "id": 6,
    "username": "ana.perez",
    "nombres": "Ana Sofía",
    "apellidos": "Pérez Morales",
    "correo": "ana.perez@inmemoriam.com",
    "rol": "Funcionario",
    "estado": "ACTIVO"
  }
}
```

#### 4. `PUT /api/usuarios/{id}` — Editar / actualizar usuario existente

**Cuerpo de la petición (JSON):**
*(Si `password` se omite o viene vacío, se conserva la contraseña actual en base de datos.)*
```json
{
  "username": "ana.perez",
  "nombres": "Ana Sofía",
  "apellidos": "Pérez Morales",
  "correo": "ana.perez@inmemoriam.com",
  "rol": "Super Administrador",
  "estado": "ACTIVO"
}
```

**Respuesta exitosa `200 OK`:**
```json
{
  "mensaje": "Usuario actualizado correctamente.",
  "datos": {
    "id": 6,
    "username": "ana.perez",
    "nombres": "Ana Sofía",
    "apellidos": "Pérez Morales",
    "correo": "ana.perez@inmemoriam.com",
    "rol": "Super Administrador",
    "estado": "ACTIVO"
  }
}
```

#### 5. `DELETE /api/usuarios/{id}` — Desactivar o eliminar usuario

| Parámetro | Tipo      | Default | Descripción                                                              |
|-----------|-----------|---------|--------------------------------------------------------------------------|
| `fisico`  | `boolean` | `false` | `false`: desactivación lógica (`estado = 'INACTIVO'`); `true`: borrado SQL |

**Respuesta exitosa `200 OK` (desactivación lógica por defecto):**
```json
{
  "id": 6,
  "desactivado": true,
  "estado": "INACTIVO",
  "modo": "LOGICO",
  "mensaje": "Usuario con id 6 desactivado correctamente (estado: INACTIVO)."
}
```

**Respuesta exitosa `200 OK` (`DELETE /api/usuarios/6?fisico=true`):**
```json
{
  "id": 6,
  "eliminado": true,
  "modo": "FISICO",
  "mensaje": "Usuario con id 6 eliminado permanentemente."
}
```

---

## Módulo 2: Registro de Difuntos (`/api/difuntos`)

Base URL: `http://localhost:8082/api/difuntos`

| Método   | Ruta                 | Descripción                                  |
|----------|----------------------|----------------------------------------------|
| `GET`    | `/api/difuntos`      | Consulta paginada (`page`, `size`)           |
| `GET`    | `/api/difuntos/{id}` | Consulta un difunto por ID                   |
| `POST`   | `/api/difuntos`      | Registra un nuevo difunto (`201 Created`)    |
| `PUT`    | `/api/difuntos/{id}` | Actualiza un difunto existente               |
| `DELETE` | `/api/difuntos/{id}` | Elimina un difunto por ID                    |

---

## Manejo de Errores, Seguridad y Logs

### Códigos de Estado HTTP

| Código | Significado           | Motivo                                                                      |
|--------|-----------------------|-----------------------------------------------------------------------------|
| `200`  | OK                    | Consulta, actualización, desactivación o eliminación exitosa                |
| `201`  | Created               | Creación exitosa de registro                                                |
| `400`  | Bad Request           | Parámetros inválidos, campos faltantes, correo inválido o registro duplicado|
| `404`  | Not Found             | El ID consultado, editado o eliminado no existe en la base de datos         |
| `500`  | Internal Server Error | Error de base de datos (`DataAccessException`) o excepción no controlada    |

**Formato estándar de error:**
```json
{
  "error": true,
  "codigo": 404,
  "mensaje": "No se encontró el usuario con id: 99"
}
```

### CORS
- Configurado globalmente en `CorsConfig.java` para `/api/**` y explícitamente mediante `@CrossOrigin` en `UsuarioController` y `DifuntoController` (`GET`, `POST`, `PUT`, `DELETE`, `OPTIONS`).

### Logging (SLF4J + Logback)
- Configurado en `src/main/resources/logback-spring.xml` y `application.properties`.
- **Log general:** `logs/api-inmemoriam.log` (operaciones exitosas, advertencias y trazas DEBUG del paquete `com.microservicioInmemoriam` y JDBC).
- **Log de errores:** `logs/api-inmemoriam-error.log` (solo eventos `ERROR` con stacktrace detallado).

---

## Interfaz Web Gráfica

Ubicada en `src/main/resources/static/`:
- **`index.html`**: Panel administrativo con navegación entre **Gestión de Usuarios** (vista principal) y **Registro de Difuntos**, tarjetas KPI (`Total Usuarios`, `Usuarios Activos`, `Usuarios Inactivos`), barra de búsqueda y filtros por rol/estado, tabla paginada con acciones (`Ver`, `Editar`, `Desactivar`/`Activar`, `Eliminar`), panel de detalle y modal **Registrar Usuario**.
- **`styles.css`**: Diseño oscuro elegante con acentos dorados (`#d4af37`) propio de InMemoriam, totalmente responsivo.
- **`usuarios.js`**: Cliente REST asíncrono (`fetch`) para `/api/usuarios` con debounce de búsqueda y actualización reactiva de tarjetas y tabla.
- **`app.js`**: Cliente REST asíncrono para `/api/difuntos`.

---

## Cómo Ejecutar el Proyecto

### 1. Preparar MySQL en XAMPP
1. Abrir **XAMPP Control Panel** e iniciar el servicio **MySQL** (puerto `3306`, usuario `root`, sin contraseña).
2. Importar en phpMyAdmin o cliente MySQL el archivo:
   - `api/src/main/resources/db/schema.sql` *(crea la BD `db_inmemoriam` y ambas tablas `difuntos` y `usuarios`)*, o
   - `api/src/main/resources/db/usuarios.sql` *(solo BD + tabla `usuarios` con 5 usuarios de prueba)*.

### 2. Compilar y ejecutar la API (PowerShell)

```powershell
# 1. Configurar JAVA_HOME con JDK 21 (si no está en el PATH)
$env:JAVA_HOME = "C:\Program Files\Android\openjdk\jdk-21.0.8"
$env:PATH = "$env:JAVA_HOME\bin;" + $env:PATH

# 2. Entrar al directorio del proyecto Maven
cd "c:\Users\Jefferson Duvan\Downloads\api\api"

# 3. Compilar y ejecutar
.\mvnw.cmd spring-boot:run -DskipTests
```

### 3. Acceder a la aplicación
- **Interfaz Web (Gestión de Usuarios y Difuntos):** [http://localhost:8082](http://localhost:8082)
- **API Usuarios:** `http://localhost:8082/api/usuarios`
- **API Difuntos:** `http://localhost:8082/api/difuntos`
