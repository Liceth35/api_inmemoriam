package com.microservicioInmemoriam.api;

import com.microservicioInmemoriam.api.controller.UsuarioController;
import com.microservicioInmemoriam.api.model.Usuario;
import com.microservicioInmemoriam.api.repository.UsuarioRepository;
import com.microservicioInmemoriam.api.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioControllerTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    private UsuarioService usuarioService;
    private UsuarioController usuarioController;

    @BeforeEach
    void setUp() {
        usuarioService = new UsuarioService(usuarioRepository);
        usuarioController = new UsuarioController(usuarioService);
    }

    @Test
    void consultarUsuarios_retorna200ConPaginacionYResumen() {
        Usuario u = new Usuario(1, "admin.inmemoriam", "secret", "Jefferson", "Martínez",
                "admin@inmemoriam.com", "Super Administrador", "ACTIVO");
        when(usuarioRepository.findAll(0, 10, "admin", null, null)).thenReturn(List.of(u));
        when(usuarioRepository.countAll("admin", null, null)).thenReturn(1);
        when(usuarioRepository.countTotal()).thenReturn(5);
        when(usuarioRepository.countByEstado("ACTIVO")).thenReturn(4);
        when(usuarioRepository.countByEstado("INACTIVO")).thenReturn(1);

        ResponseEntity<Map<String, Object>> response =
                usuarioController.consultarUsuarios(0, 10, "admin", null, null, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().get("totalRegistros"));
        @SuppressWarnings("unchecked")
        Map<String, Object> resumen = (Map<String, Object>) response.getBody().get("resumen");
        assertEquals(5, resumen.get("totalUsuarios"));
        assertEquals(4, resumen.get("activos"));
        assertEquals(1, resumen.get("inactivos"));
    }

    @Test
    void consultarUsuarios_conParametrosInvalidos_retorna400() {
        ResponseEntity<Map<String, Object>> respPage =
                usuarioController.consultarUsuarios(-1, 10, null, null, null, null);
        assertEquals(HttpStatus.BAD_REQUEST, respPage.getStatusCode());

        ResponseEntity<Map<String, Object>> respSize =
                usuarioController.consultarUsuarios(0, 150, null, null, null, null);
        assertEquals(HttpStatus.BAD_REQUEST, respSize.getStatusCode());
    }

    @Test
    void consultarPorId_existente_retorna200() {
        Usuario u = new Usuario(2, "laura.gomez", "pass123", "Laura", "Gómez",
                "laura@inmemoriam.com", "Funcionario", "ACTIVO");
        when(usuarioRepository.findById(2)).thenReturn(u);

        ResponseEntity<Map<String, Object>> response = usuarioController.consultarPorId(2);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(u, response.getBody().get("datos"));
    }

    @Test
    void consultarPorId_inexistente_retorna404() {
        when(usuarioRepository.findById(99)).thenReturn(null);

        ResponseEntity<Map<String, Object>> response = usuarioController.consultarPorId(99);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals(404, response.getBody().get("codigo"));
    }

    @Test
    void crearUsuario_valido_retorna201() {
        Usuario nuevo = new Usuario(null, "ana.perez", "Clave2026*", "Ana", "Pérez",
                "ANA.PEREZ@INMEMORIAM.COM", "Titular", null);
        when(usuarioRepository.findByUsername("ana.perez")).thenReturn(null);
        when(usuarioRepository.findByCorreo("ana.perez@inmemoriam.com")).thenReturn(null);
        when(usuarioRepository.create(any(Usuario.class))).thenAnswer(inv -> {
            Usuario arg = inv.getArgument(0);
            arg.setId(6);
            return arg;
        });

        ResponseEntity<Map<String, Object>> response = usuarioController.crearUsuario(nuevo);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        Usuario creado = (Usuario) response.getBody().get("datos");
        assertEquals(6, creado.getId());
        assertEquals("ACTIVO", creado.getEstado());
        assertEquals("ana.perez@inmemoriam.com", creado.getCorreo());
    }

    @Test
    void crearUsuario_correoDuplicado_retorna400() {
        Usuario nuevo = new Usuario(null, "nuevo.user", "Clave2026*", "Nuevo", "Usuario",
                "admin@inmemoriam.com", "Titular", "ACTIVO");
        when(usuarioRepository.findByUsername("nuevo.user")).thenReturn(null);
        when(usuarioRepository.findByCorreo("admin@inmemoriam.com")).thenReturn(
                new Usuario(1, "admin.inmemoriam", "x", "Admin", "Sys", "admin@inmemoriam.com", "Super Administrador", "ACTIVO")
        );

        ResponseEntity<Map<String, Object>> response = usuarioController.crearUsuario(nuevo);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(400, response.getBody().get("codigo"));
    }

    @Test
    void actualizarUsuario_sinPassword_conservaPasswordExistenteYRetorna200() {
        Usuario existente = new Usuario(3, "carlos.mendez", "PassOriginal*", "Carlos", "Méndez",
                "carlos@inmemoriam.com", "Funcionario", "ACTIVO");
        Usuario editado = new Usuario(null, "carlos.mendez", "", "Carlos Andrés", "Méndez",
                "carlos@inmemoriam.com", "Super Administrador", "ACTIVO");

        when(usuarioRepository.findById(3)).thenReturn(existente);
        when(usuarioRepository.findByUsername("carlos.mendez")).thenReturn(existente);
        when(usuarioRepository.findByCorreo("carlos@inmemoriam.com")).thenReturn(existente);
        when(usuarioRepository.update(eq(3), any(Usuario.class))).thenReturn(1);

        ResponseEntity<Map<String, Object>> response = usuarioController.actualizarUsuario(3, editado);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        Usuario resultado = (Usuario) response.getBody().get("datos");
        assertEquals("PassOriginal*", resultado.getPassword());
        assertEquals("Super Administrador", resultado.getRol());
    }

    @Test
    void eliminarUsuario_logicoYFisico_retorna200() {
        Usuario existente = new Usuario(4, "maria.rojas", "pass", "María", "Rojas",
                "maria@correo.com", "Titular", "ACTIVO");
        when(usuarioRepository.findById(4)).thenReturn(existente);
        when(usuarioRepository.desactivarById(4)).thenReturn(1);
        when(usuarioRepository.deleteById(4)).thenReturn(1);

        ResponseEntity<Map<String, Object>> respLogico = usuarioController.eliminarUsuario(4, false);
        assertEquals(HttpStatus.OK, respLogico.getStatusCode());
        assertEquals("LOGICO", respLogico.getBody().get("modo"));
        assertEquals("INACTIVO", respLogico.getBody().get("estado"));

        ResponseEntity<Map<String, Object>> respFisico = usuarioController.eliminarUsuario(4, true);
        assertEquals(HttpStatus.OK, respFisico.getStatusCode());
        assertEquals("FISICO", respFisico.getBody().get("modo"));
        assertEquals(true, respFisico.getBody().get("eliminado"));
    }

    @Test
    void consultarUsuarios_errorBaseDeDatos_retorna500() {
        when(usuarioRepository.findAll(anyInt(), anyInt(), any(), any(), any()))
                .thenThrow(new DataAccessResourceFailureException("MySQL connection refused"));

        ResponseEntity<Map<String, Object>> response =
                usuarioController.consultarUsuarios(0, 10, null, null, null, null);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals(500, response.getBody().get("codigo"));
    }
}
