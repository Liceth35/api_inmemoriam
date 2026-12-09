package com.microservicioInmemoriam.api.controller;

import com.microservicioInmemoriam.api.model.Usuario;
import com.microservicioInmemoriam.api.service.UsuarioService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Controlador REST para la Gestión de Usuarios del proyecto InMemoriam.
 * Ruta base: /api/usuarios
 */
@RestController
@RequestMapping("/api/usuarios")
@CrossOrigin(origins = "*", allowedHeaders = "*", methods = {
        RequestMethod.GET,
        RequestMethod.POST,
        RequestMethod.PUT,
        RequestMethod.DELETE,
        RequestMethod.OPTIONS
})
public class UsuarioController {

    private static final Logger logger = LoggerFactory.getLogger(UsuarioController.class);

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    /**
     * GET /api/usuarios?page=0&size=10&buscar=&estado=&rol=
     * Consulta paginada de usuarios con búsqueda por nombre, correo, username o ID.
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>> consultarUsuarios(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String buscar,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String rol) {

        String filtroBusqueda = (buscar != null && !buscar.trim().isEmpty()) ? buscar : search;
        logger.info("Solicitud GET /api/usuarios - page={}, size={}, buscar='{}', estado='{}', rol='{}'",
                page, size, filtroBusqueda, estado, rol);

        try {
            if (page < 0) {
                logger.warn("Parámetro 'page' inválido: {}", page);
                return buildErrorResponse(HttpStatus.BAD_REQUEST, "El parámetro 'page' no puede ser negativo.");
            }
            if (size <= 0 || size > 100) {
                logger.warn("Parámetro 'size' inválido: {}", size);
                return buildErrorResponse(HttpStatus.BAD_REQUEST, "El parámetro 'size' debe estar entre 1 y 100.");
            }

            Map<String, Object> resultado = usuarioService.consultarUsuarios(page, size, filtroBusqueda, estado, rol);
            logger.info("Respuesta exitosa 200 OK en GET /api/usuarios");
            return ResponseEntity.ok(resultado);

        } catch (IllegalArgumentException e) {
            logger.warn("Error de validación en GET /api/usuarios: {}", e.getMessage());
            return buildErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (DataAccessException e) {
            logger.error("Error de base de datos en GET /api/usuarios: {}", e.getMessage(), e);
            return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error de base de datos al consultar los usuarios.");
        } catch (Exception e) {
            logger.error("Error interno inesperado en GET /api/usuarios: {}", e.getMessage(), e);
            return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error interno del servidor al consultar los usuarios.");
        }
    }

    /**
     * GET /api/usuarios/{id}
     * Consulta un usuario por su ID.
     */
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> consultarPorId(@PathVariable int id) {
        logger.info("Solicitud GET /api/usuarios/{}", id);

        try {
            if (id <= 0) {
                logger.warn("ID inválido recibido en GET /api/usuarios/{}", id);
                return buildErrorResponse(HttpStatus.BAD_REQUEST, "El ID debe ser un número entero positivo.");
            }

            Usuario usuario = usuarioService.consultarPorId(id);

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("mensaje", "Usuario encontrado correctamente.");
            respuesta.put("datos", usuario);

            logger.info("Respuesta exitosa 200 OK en GET /api/usuarios/{}", id);
            return ResponseEntity.ok(respuesta);

        } catch (NoSuchElementException e) {
            logger.warn("Usuario no encontrado (404) en GET /api/usuarios/{}: {}", id, e.getMessage());
            return buildErrorResponse(HttpStatus.NOT_FOUND, e.getMessage());
        } catch (DataAccessException e) {
            logger.error("Error de base de datos en GET /api/usuarios/{}: {}", id, e.getMessage(), e);
            return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error de base de datos al consultar el usuario.");
        } catch (Exception e) {
            logger.error("Error interno en GET /api/usuarios/{}: {}", id, e.getMessage(), e);
            return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error interno del servidor al consultar el usuario.");
        }
    }

    /**
     * POST /api/usuarios
     * Registra un nuevo usuario en el sistema.
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> crearUsuario(@RequestBody Usuario usuario) {
        logger.info("Solicitud POST /api/usuarios - username='{}'",
                usuario != null ? usuario.getUsername() : "null");

        try {
            Usuario creado = usuarioService.crearUsuario(usuario);

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("mensaje", "Usuario registrado correctamente.");
            respuesta.put("datos", creado);

            logger.info("Respuesta exitosa 201 CREATED en POST /api/usuarios - id={}", creado.getId());
            return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);

        } catch (IllegalArgumentException e) {
            logger.warn("Validación fallida (400) en POST /api/usuarios: {}", e.getMessage());
            return buildErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (DuplicateKeyException e) {
            logger.warn("Clave duplicada (400) en POST /api/usuarios: {}", e.getMessage());
            return buildErrorResponse(HttpStatus.BAD_REQUEST,
                    "El nombre de usuario o el correo electrónico ya existen en el sistema.");
        } catch (DataAccessException e) {
            logger.error("Error de base de datos en POST /api/usuarios: {}", e.getMessage(), e);
            return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error de base de datos al registrar el usuario.");
        } catch (Exception e) {
            logger.error("Error interno en POST /api/usuarios: {}", e.getMessage(), e);
            return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error interno del servidor al registrar el usuario.");
        }
    }

    /**
     * PUT /api/usuarios/{id}
     * Edita/actualiza un usuario existente.
     */
    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> actualizarUsuario(
            @PathVariable int id,
            @RequestBody Usuario usuario) {

        logger.info("Solicitud PUT /api/usuarios/{}", id);

        try {
            if (id <= 0) {
                logger.warn("ID inválido para actualización en PUT /api/usuarios/{}", id);
                return buildErrorResponse(HttpStatus.BAD_REQUEST, "El ID debe ser un número entero positivo.");
            }

            Usuario actualizado = usuarioService.actualizarUsuario(id, usuario);

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("mensaje", "Usuario actualizado correctamente.");
            respuesta.put("datos", actualizado);

            logger.info("Respuesta exitosa 200 OK en PUT /api/usuarios/{}", id);
            return ResponseEntity.ok(respuesta);

        } catch (NoSuchElementException e) {
            logger.warn("Usuario no encontrado (404) en PUT /api/usuarios/{}: {}", id, e.getMessage());
            return buildErrorResponse(HttpStatus.NOT_FOUND, e.getMessage());
        } catch (IllegalArgumentException e) {
            logger.warn("Validación fallida (400) en PUT /api/usuarios/{}: {}", id, e.getMessage());
            return buildErrorResponse(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (DuplicateKeyException e) {
            logger.warn("Clave duplicada (400) en PUT /api/usuarios/{}: {}", id, e.getMessage());
            return buildErrorResponse(HttpStatus.BAD_REQUEST,
                    "El nombre de usuario o el correo electrónico ya pertenecen a otro registro.");
        } catch (DataAccessException e) {
            logger.error("Error de base de datos en PUT /api/usuarios/{}: {}", id, e.getMessage(), e);
            return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error de base de datos al actualizar el usuario.");
        } catch (Exception e) {
            logger.error("Error interno en PUT /api/usuarios/{}: {}", id, e.getMessage(), e);
            return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error interno del servidor al actualizar el usuario.");
        }
    }

    /**
     * DELETE /api/usuarios/{id}?fisico=false
     * Desactiva un usuario (estado = INACTIVO) por defecto, o lo elimina físicamente si fisico=true.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> eliminarUsuario(
            @PathVariable int id,
            @RequestParam(defaultValue = "false") boolean fisico) {

        logger.info("Solicitud DELETE /api/usuarios/{} (fisico={})", id, fisico);

        try {
            if (id <= 0) {
                logger.warn("ID inválido para eliminación en DELETE /api/usuarios/{}", id);
                return buildErrorResponse(HttpStatus.BAD_REQUEST, "El ID debe ser un número entero positivo.");
            }

            Map<String, Object> respuesta = usuarioService.eliminarODesactivarUsuario(id, fisico);
            logger.info("Respuesta exitosa 200 OK en DELETE /api/usuarios/{} (fisico={})", id, fisico);
            return ResponseEntity.ok(respuesta);

        } catch (NoSuchElementException e) {
            logger.warn("Usuario no encontrado (404) en DELETE /api/usuarios/{}: {}", id, e.getMessage());
            return buildErrorResponse(HttpStatus.NOT_FOUND, e.getMessage());
        } catch (DataAccessException e) {
            logger.error("Error de base de datos en DELETE /api/usuarios/{}: {}", id, e.getMessage(), e);
            return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error de base de datos al eliminar/desactivar el usuario.");
        } catch (Exception e) {
            logger.error("Error interno en DELETE /api/usuarios/{}: {}", id, e.getMessage(), e);
            return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error interno del servidor al eliminar/desactivar el usuario.");
        }
    }

    // ─── Método auxiliar para respuestas de error estandarizadas ────────────────

    private ResponseEntity<Map<String, Object>> buildErrorResponse(HttpStatus status, String mensaje) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("error", true);
        error.put("codigo", status.value());
        error.put("mensaje", mensaje);
        return ResponseEntity.status(status).body(error);
    }
}
