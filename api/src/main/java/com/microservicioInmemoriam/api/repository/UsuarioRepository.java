package com.microservicioInmemoriam.api.repository;

import com.microservicioInmemoriam.api.model.Usuario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Repositorio JDBC (JdbcTemplate) para la tabla 'usuarios'.
 */
@Repository
public class UsuarioRepository {

    private static final Logger logger = LoggerFactory.getLogger(UsuarioRepository.class);

    private final JdbcTemplate jdbcTemplate;

    public UsuarioRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<Usuario> usuarioRowMapper = new RowMapper<Usuario>() {
        @Override
        public Usuario mapRow(ResultSet rs, int rowNum) throws SQLException {
            Usuario u = new Usuario();
            u.setId(rs.getInt("id"));
            u.setUsername(rs.getString("username"));
            u.setPassword(rs.getString("password"));
            u.setNombres(rs.getString("nombres"));
            u.setApellidos(rs.getString("apellidos"));
            u.setCorreo(rs.getString("correo"));
            u.setRol(rs.getString("rol"));
            u.setEstado(rs.getString("estado"));
            return u;
        }
    };

    /**
     * Consulta paginada de usuarios con filtros opcionales por texto (nombre, apellido, correo, username o ID),
     * estado y rol.
     */
    public List<Usuario> findAll(int page, int size, String buscar, String estado, String rol) {
        int offset = page * size;
        StringBuilder sql = new StringBuilder(
                "SELECT id, username, password, nombres, apellidos, correo, rol, estado FROM usuarios WHERE 1=1");
        List<Object> params = new ArrayList<>();

        appendFilters(sql, params, buscar, estado, rol);

        sql.append(" ORDER BY id ASC LIMIT ? OFFSET ?");
        params.add(size);
        params.add(offset);

        logger.debug("Consultando usuarios - page={}, size={}, offset={}, buscar='{}', estado='{}', rol='{}'",
                page, size, offset, buscar, estado, rol);
        return jdbcTemplate.query(sql.toString(), usuarioRowMapper, params.toArray());
    }

    /**
     * Cuenta el total de usuarios que coinciden con los filtros aplicados.
     */
    public int countAll(String buscar, String estado, String rol) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM usuarios WHERE 1=1");
        List<Object> params = new ArrayList<>();

        appendFilters(sql, params, buscar, estado, rol);

        Integer count = jdbcTemplate.queryForObject(sql.toString(), Integer.class, params.toArray());
        return count != null ? count : 0;
    }

    /**
     * Cuenta el total global de usuarios en la tabla (sin filtros).
     */
    public int countTotal() {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM usuarios", Integer.class);
        return count != null ? count : 0;
    }

    /**
     * Cuenta usuarios por estado (ACTIVO / INACTIVO).
     */
    public int countByEstado(String estado) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM usuarios WHERE UPPER(estado) = ?",
                Integer.class,
                estado.toUpperCase());
        return count != null ? count : 0;
    }

    /**
     * Busca un usuario por su ID.
     */
    public Usuario findById(int id) {
        String sql = "SELECT id, username, password, nombres, apellidos, correo, rol, estado FROM usuarios WHERE id = ?";
        logger.debug("Buscando usuario con id: {}", id);
        List<Usuario> resultados = jdbcTemplate.query(sql, usuarioRowMapper, id);
        return resultados.isEmpty() ? null : resultados.get(0);
    }

    /**
     * Busca un usuario por su username (case-insensitive).
     */
    public Usuario findByUsername(String username) {
        String sql = "SELECT id, username, password, nombres, apellidos, correo, rol, estado FROM usuarios WHERE LOWER(username) = LOWER(?)";
        List<Usuario> resultados = jdbcTemplate.query(sql, usuarioRowMapper, username);
        return resultados.isEmpty() ? null : resultados.get(0);
    }

    /**
     * Busca un usuario por su correo electrónico (case-insensitive).
     */
    public Usuario findByCorreo(String correo) {
        String sql = "SELECT id, username, password, nombres, apellidos, correo, rol, estado FROM usuarios WHERE LOWER(correo) = LOWER(?)";
        List<Usuario> resultados = jdbcTemplate.query(sql, usuarioRowMapper, correo);
        return resultados.isEmpty() ? null : resultados.get(0);
    }

    /**
     * Inserta un nuevo usuario y retorna el objeto con su ID autoincremental generado.
     */
    public Usuario create(Usuario usuario) {
        String sql = "INSERT INTO usuarios (username, password, nombres, apellidos, correo, rol, estado) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        logger.debug("Insertando nuevo usuario: username='{}', correo='{}', rol='{}'",
                usuario.getUsername(), usuario.getCorreo(), usuario.getRol());

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, usuario.getUsername());
            ps.setString(2, usuario.getPassword());
            ps.setString(3, usuario.getNombres());
            ps.setString(4, usuario.getApellidos());
            ps.setString(5, usuario.getCorreo());
            ps.setString(6, usuario.getRol());
            ps.setString(7, usuario.getEstado());
            return ps;
        }, keyHolder);

        if (keyHolder.getKey() != null) {
            usuario.setId(keyHolder.getKey().intValue());
        }
        return usuario;
    }

    /**
     * Actualiza un usuario existente por ID.
     */
    public int update(int id, Usuario usuario) {
        String sql = "UPDATE usuarios SET username = ?, password = ?, nombres = ?, apellidos = ?, " +
                     "correo = ?, rol = ?, estado = ? WHERE id = ?";
        logger.debug("Actualizando usuario con id: {}", id);

        return jdbcTemplate.update(sql,
                usuario.getUsername(),
                usuario.getPassword(),
                usuario.getNombres(),
                usuario.getApellidos(),
                usuario.getCorreo(),
                usuario.getRol(),
                usuario.getEstado(),
                id
        );
    }

    /**
     * Desactiva lógicamente un usuario cambiando su estado a INACTIVO.
     */
    public int desactivarById(int id) {
        String sql = "UPDATE usuarios SET estado = 'INACTIVO' WHERE id = ?";
        logger.debug("Desactivando usuario con id: {}", id);
        return jdbcTemplate.update(sql, id);
    }

    /**
     * Elimina físicamente un usuario por ID.
     */
    public int deleteById(int id) {
        String sql = "DELETE FROM usuarios WHERE id = ?";
        logger.debug("Eliminando físicamente usuario con id: {}", id);
        return jdbcTemplate.update(sql, id);
    }

    // ─── Helper de filtros dinámicos ────────────────────────────────────────────

    private void appendFilters(StringBuilder sql, List<Object> params, String buscar, String estado, String rol) {
        if (buscar != null && !buscar.trim().isEmpty()) {
            String termino = buscar.trim();
            String like = "%" + termino.toLowerCase() + "%";
            sql.append(" AND (LOWER(nombres) LIKE ? OR LOWER(apellidos) LIKE ? " +
                       "OR LOWER(CONCAT(nombres, ' ', apellidos)) LIKE ? " +
                       "OR LOWER(correo) LIKE ? OR LOWER(username) LIKE ? OR CAST(id AS CHAR) = ?)");
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(termino);
        }

        if (estado != null && !estado.trim().isEmpty()) {
            sql.append(" AND UPPER(estado) = ?");
            params.add(estado.trim().toUpperCase());
        }

        if (rol != null && !rol.trim().isEmpty()) {
            sql.append(" AND LOWER(rol) = ?");
            params.add(rol.trim().toLowerCase());
        }
    }
}
