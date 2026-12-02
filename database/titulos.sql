-- phpMyAdmin SQL Dump
-- version 5.2.1
-- https://www.phpmyadmin.net/
--
-- Servidor: 127.0.0.1
-- Tiempo de generación: 06-10-2026 a las 10:58:49
-- Versión del servidor: 10.4.32-MariaDB
-- Versión de PHP: 8.2.12

SET SQL_MODE = "NO_AUTO_VALUE_ON_ZERO";
START TRANSACTION;
SET time_zone = "+00:00";


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8mb4 */;

--
-- Base de datos: `titulos`
--

-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `carrera`
--

CREATE TABLE `carrera` (
  `id_carrera` int(11) NOT NULL,
  `nombre` varchar(150) NOT NULL,
  `duracion_anios` int(11) DEFAULT NULL,
  `grado` varchar(100) DEFAULT NULL,
  `modalidad` enum('Presencial','Virtual','Híbrida') DEFAULT 'Presencial',
  `estado` enum('Activa','Inactiva') NOT NULL DEFAULT 'Activa',
  `id_facultad` int(11) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

--
-- Volcado de datos para la tabla `carrera`
--

INSERT INTO `carrera` (`id_carrera`, `nombre`, `duracion_anios`, `grado`, `modalidad`, `estado`, `id_facultad`) VALUES
(3, 'ingeneria en prueba', 3, 'Ingeniería', 'Virtual', 'Activa', 1);

-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `facultad`
--

CREATE TABLE `facultad` (
  `id_facultad` int(11) NOT NULL,
  `nombre` varchar(150) NOT NULL,
  `id_universidad` int(11) NOT NULL,
  `id_rector` int(11) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

--
-- Volcado de datos para la tabla `facultad`
--

INSERT INTO `facultad` (`id_facultad`, `nombre`, `id_universidad`, `id_rector`) VALUES
(1, 'facultad de ejemplo', 1, 5),
(2, 'facultada de ejemplo 2', 1, 5);

-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `graduado`
--

CREATE TABLE `graduado` (
  `id_graduado` int(11) NOT NULL,
  `nombre` varchar(150) NOT NULL,
  `documento` varchar(30) NOT NULL,
  `carrera` varchar(150) NOT NULL,
  `fecha_graduacion` date NOT NULL,
  `id_universidad` int(11) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

--
-- Volcado de datos para la tabla `graduado`
--

INSERT INTO `graduado` (`id_graduado`, `nombre`, `documento`, `carrera`, `fecha_graduacion`, `id_universidad`) VALUES
(1, 'Diego jimenes', '20-14-7829', 'Ingenieria de software', '2027-11-11', 1),
(3, 'Diego Jaimes', '20-14-7828', 'Ingenieria de software', '2028-11-11', 1),
(5, 'Diego ', '20-14-7821', 'Ingenieria de software', '2010-11-21', 1),
(8, 'pepito', '20-14-7854', 'Carrera de ejemplo', '2010-02-11', 1),
(10, 'Juan jimenez', '20-14-7833', 'Carrera de ejemplo', '2010-10-10', 3);

-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `titulo`
--

CREATE TABLE `titulo` (
  `id_titulo` int(11) NOT NULL,
  `id_graduado` int(11) NOT NULL,
  `id_rector` int(11) DEFAULT NULL,
  `id_universidad` int(11) NOT NULL,
  `carrera` varchar(150) NOT NULL,
  `fecha_emision` date NOT NULL,
  `estado` enum('Pendiente','Devuelto','Emitido','Firmado','Anulado') NOT NULL DEFAULT 'Pendiente',
  `codigo_verificacion` varchar(100) NOT NULL,
  `firma` mediumblob DEFAULT NULL,
  `motivo_devolucion` varchar(500) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `titulo_pdf` (Sprint 8)
-- PDF oficial emitido y su huella SHA-256 para el portal publico
--

CREATE TABLE `titulo_pdf` (
  `id_titulo` int(11) NOT NULL,
  `hash_sha256` char(64) NOT NULL,
  `archivo` mediumblob NOT NULL,
  `generado_en` datetime NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `universidad`
--

CREATE TABLE `universidad` (
  `id_universidad` int(11) NOT NULL,
  `nombre` varchar(150) NOT NULL,
  `tipo` enum('Pública','Privada') NOT NULL,
  `direccion` varchar(255) DEFAULT NULL,
  `telefono` varchar(20) DEFAULT NULL,
  `correo` varchar(150) DEFAULT NULL,
  `estado` enum('Activa','Inactiva') NOT NULL DEFAULT 'Activa'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

--
-- Volcado de datos para la tabla `universidad`
--

INSERT INTO `universidad` (`id_universidad`, `nombre`, `tipo`, `direccion`, `telefono`, `correo`, `estado`) VALUES
(1, 'Universidad de Diego', 'Pública', 'Ciudad de Panamá', '123-4567', 'info@up.ac.pa', 'Inactiva'),
(3, 'universidad 2', 'Pública', 'mi casa', '12345678', 'prueba@gmail.com', 'Activa');

-- --------------------------------------------------------

--
-- Estructura de tabla para la tabla `usuario`
--

CREATE TABLE `usuario` (
  `id_usuario` int(11) NOT NULL,
  `nombre` varchar(150) NOT NULL,
  `correo` varchar(150) NOT NULL,
  `password` varchar(255) NOT NULL,
  `rol` enum('Administrador General','Administrador Local','Secretario','Rector','Graduado') NOT NULL,
  `estado` enum('Activo','Inactivo') NOT NULL DEFAULT 'Activo',
  `id_universidad` int(11) DEFAULT NULL,
  `facultad` varchar(150) DEFAULT NULL,
  `id_graduado` int(11) DEFAULT NULL,
  `debe_cambiar_clave` tinyint(1) NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

--
-- Volcado de datos para la tabla `usuario`
--

INSERT INTO `usuario` (`id_usuario`, `nombre`, `correo`, `password`, `rol`, `estado`, `id_universidad`, `facultad`, `id_graduado`) VALUES
(1, 'Diego Jaimes', 'prueba2@gmail.com', '$2a$10$/kiCysnEzPUF9TwA1iUReObkAmCMfc2LMJx0RS10ELoKutBIQhWvm', 'Administrador General', 'Activo', NULL, NULL, NULL),
(5, 'Juan', 'prueba@gmail.com', '$2a$10$/kiCysnEzPUF9TwA1iUReObkAmCMfc2LMJx0RS10ELoKutBIQhWvm', 'Rector', 'Activo', 3, 'prueba2', NULL),
(6, 'Diego Jaimes', 'graduado@gmail.com', '$2a$10$/kiCysnEzPUF9TwA1iUReObkAmCMfc2LMJx0RS10ELoKutBIQhWvm', 'Graduado', 'Activo', 1, NULL, 3),
(7, 'Administradora Local', 'local@gmail.com', '$2a$10$/kiCysnEzPUF9TwA1iUReObkAmCMfc2LMJx0RS10ELoKutBIQhWvm', 'Administrador Local', 'Activo', 3, NULL, NULL),
(8, 'Secretaria', 'secretario@gmail.com', '$2a$10$/kiCysnEzPUF9TwA1iUReObkAmCMfc2LMJx0RS10ELoKutBIQhWvm', 'Secretario', 'Activo', 3, NULL, NULL);

--
-- Índices para tablas volcadas
--

--
-- Indices de la tabla `carrera`
--
ALTER TABLE `carrera`
  ADD PRIMARY KEY (`id_carrera`),
  ADD KEY `fk_carrera_facultad` (`id_facultad`);

--
-- Indices de la tabla `facultad`
--
ALTER TABLE `facultad`
  ADD PRIMARY KEY (`id_facultad`),
  ADD KEY `fk_facultad_universidad` (`id_universidad`),
  ADD KEY `fk_facultad_rector` (`id_rector`);

--
-- Indices de la tabla `graduado`
--
ALTER TABLE `graduado`
  ADD PRIMARY KEY (`id_graduado`),
  ADD UNIQUE KEY `documento` (`documento`),
  ADD KEY `fk_graduado_universidad` (`id_universidad`);

--
-- Indices de la tabla `titulo`
--
ALTER TABLE `titulo`
  ADD PRIMARY KEY (`id_titulo`),
  ADD UNIQUE KEY `codigo_verificacion` (`codigo_verificacion`),
  ADD KEY `fk_titulo_graduado` (`id_graduado`),
  ADD KEY `fk_titulo_rector` (`id_rector`),
  ADD KEY `fk_titulo_universidad` (`id_universidad`);

--
-- Indices de la tabla `titulo_pdf`
--
ALTER TABLE `titulo_pdf`
  ADD PRIMARY KEY (`id_titulo`),
  ADD UNIQUE KEY `hash_sha256` (`hash_sha256`);

--
-- Indices de la tabla `universidad`
--
ALTER TABLE `universidad`
  ADD PRIMARY KEY (`id_universidad`);

--
-- Indices de la tabla `usuario`
--
ALTER TABLE `usuario`
  ADD PRIMARY KEY (`id_usuario`),
  ADD UNIQUE KEY `correo` (`correo`),
  ADD UNIQUE KEY `uk_usuario_graduado` (`id_graduado`),
  ADD KEY `fk_usuario_universidad` (`id_universidad`);

--
-- AUTO_INCREMENT de las tablas volcadas
--

--
-- AUTO_INCREMENT de la tabla `carrera`
--
ALTER TABLE `carrera`
  MODIFY `id_carrera` int(11) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=4;

--
-- AUTO_INCREMENT de la tabla `facultad`
--
ALTER TABLE `facultad`
  MODIFY `id_facultad` int(11) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=3;

--
-- AUTO_INCREMENT de la tabla `graduado`
--
ALTER TABLE `graduado`
  MODIFY `id_graduado` int(11) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=11;

--
-- AUTO_INCREMENT de la tabla `titulo`
--
ALTER TABLE `titulo`
  MODIFY `id_titulo` int(11) NOT NULL AUTO_INCREMENT;

--
-- AUTO_INCREMENT de la tabla `universidad`
--
ALTER TABLE `universidad`
  MODIFY `id_universidad` int(11) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=4;

--
-- AUTO_INCREMENT de la tabla `usuario`
--
ALTER TABLE `usuario`
  MODIFY `id_usuario` int(11) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=9;

--
-- Restricciones para tablas volcadas
--

--
-- Filtros para la tabla `carrera`
--
ALTER TABLE `carrera`
  ADD CONSTRAINT `fk_carrera_facultad` FOREIGN KEY (`id_facultad`) REFERENCES `facultad` (`id_facultad`) ON DELETE CASCADE ON UPDATE CASCADE;

--
-- Filtros para la tabla `facultad`
--
ALTER TABLE `facultad`
  ADD CONSTRAINT `fk_facultad_universidad` FOREIGN KEY (`id_universidad`) REFERENCES `universidad` (`id_universidad`) ON DELETE CASCADE ON UPDATE CASCADE,
  ADD CONSTRAINT `fk_facultad_rector` FOREIGN KEY (`id_rector`) REFERENCES `usuario` (`id_usuario`);

--
-- Filtros para la tabla `graduado`
--
ALTER TABLE `graduado`
  ADD CONSTRAINT `fk_graduado_universidad` FOREIGN KEY (`id_universidad`) REFERENCES `universidad` (`id_universidad`);

--
-- Filtros para la tabla `titulo`
--
ALTER TABLE `titulo`
  ADD CONSTRAINT `fk_titulo_graduado` FOREIGN KEY (`id_graduado`) REFERENCES `graduado` (`id_graduado`),
  ADD CONSTRAINT `fk_titulo_rector` FOREIGN KEY (`id_rector`) REFERENCES `usuario` (`id_usuario`),
  ADD CONSTRAINT `fk_titulo_universidad` FOREIGN KEY (`id_universidad`) REFERENCES `universidad` (`id_universidad`);

--
-- Filtros para la tabla `titulo_pdf`
--
ALTER TABLE `titulo_pdf`
  ADD CONSTRAINT `fk_titulo_pdf_titulo` FOREIGN KEY (`id_titulo`) REFERENCES `titulo` (`id_titulo`) ON DELETE CASCADE;

--
-- Filtros para la tabla `usuario`
--
ALTER TABLE `usuario`
  ADD CONSTRAINT `fk_usuario_universidad` FOREIGN KEY (`id_universidad`) REFERENCES `universidad` (`id_universidad`),
  ADD CONSTRAINT `fk_usuario_graduado` FOREIGN KEY (`id_graduado`) REFERENCES `graduado` (`id_graduado`) ON DELETE SET NULL;

-- --------------------------------------------------------
-- Sprint 10 - HU-09-01 Auditoria: historial de operaciones (solo se insertan filas)
-- --------------------------------------------------------
CREATE TABLE `auditoria` (
  `id_auditoria` bigint(20) NOT NULL AUTO_INCREMENT,
  `fecha` datetime(6) NOT NULL,
  `accion` varchar(20) NOT NULL,
  `entidad` varchar(30) NOT NULL,
  `id_elemento` int(11) DEFAULT NULL,
  `detalle` varchar(500) DEFAULT NULL,
  `id_usuario` int(11) DEFAULT NULL,
  `usuario_nombre` varchar(150) DEFAULT NULL,
  `usuario_correo` varchar(150) DEFAULT NULL,
  `usuario_rol` varchar(30) DEFAULT NULL,
  `ip` varchar(45) DEFAULT NULL,
  `id_universidad` int(11) DEFAULT NULL,
  PRIMARY KEY (`id_auditoria`),
  KEY `idx_auditoria_fecha` (`fecha`),
  KEY `idx_auditoria_elemento` (`entidad`,`id_elemento`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

COMMIT;

/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
