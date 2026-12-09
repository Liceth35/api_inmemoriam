-- ============================================================
-- Script SQL: Módulo de Gestión de Usuarios - InMemoriam
-- Base de datos MySQL (XAMPP - localhost:3306, user: root, pass: '')
-- ============================================================

CREATE DATABASE IF NOT EXISTS db_inmemoriam
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE db_inmemoriam;

-- ============================================================
-- Tabla: usuarios
-- ============================================================
CREATE TABLE IF NOT EXISTS usuarios (
    id        INT AUTO_INCREMENT PRIMARY KEY,
    username  VARCHAR(60)  NOT NULL UNIQUE COMMENT 'Nombre de usuario único para acceso',
    password  VARCHAR(255) NOT NULL        COMMENT 'Contraseña del usuario',
    nombres   VARCHAR(120) NOT NULL        COMMENT 'Nombres del usuario',
    apellidos VARCHAR(120) NOT NULL        COMMENT 'Apellidos del usuario',
    correo    VARCHAR(150) NOT NULL UNIQUE COMMENT 'Correo electrónico único',
    rol       VARCHAR(50)  NOT NULL DEFAULT 'Titular' COMMENT 'Rol: Titular, Funcionario, Super Administrador',
    estado    VARCHAR(20)  NOT NULL DEFAULT 'ACTIVO'  COMMENT 'Estado del usuario: ACTIVO o INACTIVO',

    INDEX idx_usuarios_nombres   (nombres),
    INDEX idx_usuarios_apellidos (apellidos),
    INDEX idx_usuarios_rol       (rol),
    INDEX idx_usuarios_estado    (estado)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Gestión de usuarios del sistema InMemoriam';

-- ============================================================
-- Datos iniciales de prueba (idempotentes con INSERT IGNORE)
-- ============================================================
INSERT IGNORE INTO usuarios (username, password, nombres, apellidos, correo, rol, estado)
VALUES
('admin.inmemoriam', 'Admin2026*',  'Jefferson Duvan', 'Martínez López',   'admin@inmemoriam.com',        'Super Administrador', 'ACTIVO'),
('laura.gomez',      'Func2026*',   'Laura Camila',    'Gómez Herrera',    'laura.gomez@inmemoriam.com',  'Funcionario',         'ACTIVO'),
('carlos.mendez',    'Func2026*',   'Carlos Andrés',   'Méndez Torres',    'carlos.mendez@inmemoriam.com','Funcionario',         'ACTIVO'),
('maria.rojas',      'Titular2026*','María Fernanda',  'Rojas Castillo',   'maria.rojas@correo.com',      'Titular',             'ACTIVO'),
('jorge.silva',      'Titular2026*','Jorge Alejandro', 'Silva Ramírez',    'jorge.silva@correo.com',      'Titular',             'INACTIVO');
