package com.microservicioInmemoriam.api.service;

import com.microservicioInmemoriam.api.model.Usuario;
import com.microservicioInmemoriam.api.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.regex.Pattern;

/**
 * Capa de servicio para la gestión de usuarios (lógica de negocio y validaciones).
 */
@Service
public class UsuarioService {

    private static final Logger logger = LoggerFactory.getLogger(UsuarioService.class);

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UsuarioRepository usuarioRepository;

    public UsuarioService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    /**
     * Consulta paginada de usuarios con búsqueda/filtros y resumen estadístico global.
     */
    public Map<String, Object> consultarUsuarios(int page, int size, String buscar, String estado, String rol) {
        logger.info("Iniciando consulta paginada de usuarios - page={}, size={}, buscar='{}', estado='{}', rol='{}'",
                page, size, buscar, estado, rol);

        if (estado != null && !estado.trim().isEmpty()) {
            String estadoNorm = estado.trim().toUpperCase();
            if (!"ACTIVO".equals(estadoNorm) && !"INACTIVO".equals(estadoNorm)) {
                throw new IllegalArgumentException("El filtro 'estado' solo admite los valores ACTIVO o INACTIVO.");
            }
        }

        List<Usuario> usuarios = usuarioRepository.findAll(page, size, buscar, estado, rol);
        int totalRegistros = usuarioRepository.countAll(buscar, estado, rol);
        int totalPaginas = totalRegistros == 0 ? 1 : (int) Math.ceil((double) totalRegistros / size);

        // Resumen global para las tarjetas del panel (Total, Activos, Inactivos)
        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("totalUsuarios", usuarioRepository.countTotal());
        resumen.put("activos", usuarioRepository.countByEstado("ACTIVO"));
        resumen.put("inactivos", usuarioRepository.countByEstado("INACTIVO"));

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("datos", usuarios);
        respuesta.put("paginaActual", page);
        respuesta.put("tamañoPagina", size);
        respuesta.put("totalRegistros", totalRegistros);
        respuesta.put("totalPaginas", totalPaginas);
        respuesta.put("esPrimera", page == 0);
        respuesta.put("esUltima", page >= totalPaginas - 1);
        respuesta.put("resumen", resumen);

        logger.info("Consulta de usuarios completada - {} registros en página, {} totales filtrados",
                usuarios.size(), totalRegistros);
        return respuesta;
    }

    /**
     * Consulta un usuario por su ID. Lanza NoSuchElementException si no existe.
     */
    public Usuario consultarPorId(int id) {
        logger.info("Consultando usuario con id: {}", id);
        Usuario usuario = usuarioRepository.findById(id);
        if (usuario == null) {
            logger.warn("No se encontró usuario con id: {}", id);
            throw new NoSuchElementException("No se encontró el usuario con id: " + id);
        }
        logger.info("Usuario encontrado: id={}, username='{}'", usuario.getId(), usuario.getUsername());
        return usuario;
    }

    /**
     * Valida y registra un nuevo usuario.
     */
    public Usuario crearUsuario(Usuario usuario) {
        logger.info("Validando y registrando nuevo usuario: username='{}', correo='{}'",
                usuario.getUsername(), usuario.getCorreo());

        validarYNormalizarUsuario(usuario, true);

        if (usuarioRepository.findByUsername(usuario.getUsername()) != null) {
            logger.warn("Intento de registro con username duplicado: '{}'", usuario.getUsername());
            throw new IllegalArgumentException("El nombre de usuario '" + usuario.getUsername() + "' ya se encuentra registrado.");
        }

        if (usuarioRepository.findByCorreo(usuario.getCorreo()) != null) {
            logger.warn("Intento de registro con correo duplicado: '{}'", usuario.getCorreo());
            throw new IllegalArgumentException("El correo '" + usuario.getCorreo() + "' ya se encuentra registrado.");
        }

        Usuario creado = usuarioRepository.create(usuario);
        logger.info("Usuario registrado exitosamente con id: {} (username='{}')", creado.getId(), creado.getUsername());
        return creado;
    }

    /**
     * Valida y actualiza un usuario existente por ID.
     */
    public Usuario actualizarUsuario(int id, Usuario usuario) {
        logger.info("Iniciando actualización del usuario con id: {}", id);

        Usuario existente = usuarioRepository.findById(id);
        if (existente == null) {
            logger.warn("Intento de actualizar usuario inexistente con id: {}", id);
            throw new NoSuchElementException("No se encontró el usuario con id: " + id);
        }

        // Si en la edición no se envía contraseña nueva, se conserva la contraseña actual
        if (usuario.getPassword() == null || usuario.getPassword().trim().isEmpty()) {
            usuario.setPassword(existente.getPassword());
        }

        validarYNormalizarUsuario(usuario, false);

        Usuario porUsername = usuarioRepository.findByUsername(usuario.getUsername());
        if (porUsername != null && !porUsername.getId().equals(id)) {
            logger.warn("Conflicto de username '{}' al actualizar usuario id={}", usuario.getUsername(), id);
            throw new IllegalArgumentException("El nombre de usuario '" + usuario.getUsername() + "' ya pertenece a otro usuario.");
        }

        Usuario porCorreo = usuarioRepository.findByCorreo(usuario.getCorreo());
        if (porCorreo != null && !porCorreo.getId().equals(id)) {
            logger.warn("Conflicto de correo '{}' al actualizar usuario id={}", usuario.getCorreo(), id);
            throw new IllegalArgumentException("El correo '" + usuario.getCorreo() + "' ya pertenece a otro usuario.");
        }

        usuario.setId(id);
        int filas = usuarioRepository.update(id, usuario);
        if (filas <= 0) {
            logger.error("No se actualizaron filas en BD para el usuario con id: {}", id);
            throw new IllegalStateException("No se pudo actualizar el usuario con id: " + id);
        }

        logger.info("Usuario con id: {} actualizado correctamente (username='{}', estado='{}')",
                id, usuario.getUsername(), usuario.getEstado());
        return usuario;
    }

    /**
     * Desactiva (estado = INACTIVO) o elimina físicamente un usuario según el parámetro 'fisico'.
     */
    public Map<String, Object> eliminarODesactivarUsuario(int id, boolean fisico) {
        logger.info("Iniciando operación DELETE sobre usuario id={} (fisico={})", id, fisico);

        Usuario existente = usuarioRepository.findById(id);
        if (existente == null) {
            logger.warn("Intento de eliminar/desactivar usuario inexistente con id: {}", id);
            throw new NoSuchElementException("No se encontró el usuario con id: " + id);
        }

        Map<String, Object> resultado = new HashMap<>();
        resultado.put("id", id);

        if (fisico) {
            int filas = usuarioRepository.deleteById(id);
            if (filas <= 0) {
                throw new IllegalStateException("No se pudo eliminar el usuario con id: " + id);
            }
            resultado.put("eliminado", true);
            resultado.put("modo", "FISICO");
            resultado.put("mensaje", "Usuario con id " + id + " eliminado permanentemente.");
            logger.info("Usuario con id {} eliminado permanentemente", id);
        } else {
            int filas = usuarioRepository.desactivarById(id);
            if (filas <= 0) {
                throw new IllegalStateException("No se pudo desactivar el usuario con id: " + id);
            }
            resultado.put("desactivado", true);
            resultado.put("estado", "INACTIVO");
            resultado.put("modo", "LOGICO");
            resultado.put("mensaje", "Usuario con id " + id + " desactivado correctamente (estado: INACTIVO).");
            logger.info("Usuario con id {} desactivado lógicamente", id);
        }

        return resultado;
    }

    // ─── Validaciones internas ──────────────────────────────────────────────────

    private void validarYNormalizarUsuario(Usuario usuario, boolean esCreacion) {
        if (usuario == null) {
            throw new IllegalArgumentException("El cuerpo de la petición no puede estar vacío.");
        }

        if (usuario.getUsername() == null || usuario.getUsername().trim().isEmpty()) {
            throw new IllegalArgumentException("El campo 'username' es obligatorio.");
        }
        usuario.setUsername(usuario.getUsername().trim());
        if (usuario.getUsername().length() < 3 || usuario.getUsername().length() > 60) {
            throw new IllegalArgumentException("El campo 'username' debe tener entre 3 y 60 caracteres.");
        }

        if (esCreacion && (usuario.getPassword() == null || usuario.getPassword().trim().isEmpty())) {
            throw new IllegalArgumentException("El campo 'password' es obligatorio.");
        }
        if (usuario.getPassword() != null && usuario.getPassword().trim().length() < 4) {
            throw new IllegalArgumentException("El campo 'password' debe tener al menos 4 caracteres.");
        }

        if (usuario.getNombres() == null || usuario.getNombres().trim().isEmpty()) {
            throw new IllegalArgumentException("El campo 'nombres' es obligatorio.");
        }
        usuario.setNombres(usuario.getNombres().trim());

        if (usuario.getApellidos() == null || usuario.getApellidos().trim().isEmpty()) {
            throw new IllegalArgumentException("El campo 'apellidos' es obligatorio.");
        }
        usuario.setApellidos(usuario.getApellidos().trim());

        if (usuario.getCorreo() == null || usuario.getCorreo().trim().isEmpty()) {
            throw new IllegalArgumentException("El campo 'correo' es obligatorio.");
        }
        usuario.setCorreo(usuario.getCorreo().trim().toLowerCase());
        if (!EMAIL_PATTERN.matcher(usuario.getCorreo()).matches()) {
            throw new IllegalArgumentException("El formato del campo 'correo' no es válido.");
        }

        if (usuario.getRol() == null || usuario.getRol().trim().isEmpty()) {
            usuario.setRol("Titular");
        } else {
            usuario.setRol(usuario.getRol().trim());
        }

        if (usuario.getEstado() == null || usuario.getEstado().trim().isEmpty()) {
            usuario.setEstado("ACTIVO");
        } else {
            String estadoNorm = usuario.getEstado().trim().toUpperCase();
            if ("TRUE".equals(estadoNorm) || "1".equals(estadoNorm)) {
                estadoNorm = "ACTIVO";
            } else if ("FALSE".equals(estadoNorm) || "0".equals(estadoNorm)) {
                estadoNorm = "INACTIVO";
            }
            if (!"ACTIVO".equals(estadoNorm) && !"INACTIVO".equals(estadoNorm)) {
                throw new IllegalArgumentException("El campo 'estado' debe ser 'ACTIVO' o 'INACTIVO'.");
            }
            usuario.setEstado(estadoNorm);
        }
    }
}
