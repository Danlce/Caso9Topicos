-- =====================================================================
-- Migración: nuevos roles, contraseñas temporales, devolución de títulos
-- y auditoría por universidad.
-- Para una base que ya existía (creada con la versión anterior de titulos.sql).
-- Las instalaciones nuevas no la necesitan: titulos.sql ya trae estos cambios.
-- Conserva todas las cuentas y datos:
--   Administrador -> Administrador General
--   Funcionario   -> Secretario
-- Uso: mysql -u root -p titulos < database/migracion_roles.sql
-- =====================================================================

-- 1) Roles: primero se amplía el enum, luego se convierten las cuentas y al final se quitan los antiguos
ALTER TABLE `usuario` MODIFY `rol`
  enum('Administrador','Funcionario','Administrador General','Administrador Local','Secretario','Rector','Graduado') NOT NULL;
UPDATE `usuario` SET `rol` = 'Administrador General' WHERE `rol` = 'Administrador';
UPDATE `usuario` SET `rol` = 'Secretario' WHERE `rol` = 'Funcionario';
ALTER TABLE `usuario` MODIFY `rol`
  enum('Administrador General','Administrador Local','Secretario','Rector','Graduado') NOT NULL;

-- El Administrador General no pertenece a una universidad
UPDATE `usuario` SET `id_universidad` = NULL, `facultad` = NULL WHERE `rol` = 'Administrador General';

-- Las cuentas de Graduado toman la universidad de su registro de graduado
UPDATE `usuario` u JOIN `graduado` g ON g.`id_graduado` = u.`id_graduado`
   SET u.`id_universidad` = g.`id_universidad`
 WHERE u.`rol` = 'Graduado';

-- 2) Contraseña temporal: obliga a cambiarla en el primer inicio de sesión
ALTER TABLE `usuario` ADD COLUMN `debe_cambiar_clave` tinyint(1) NOT NULL DEFAULT 0;

-- 3) Títulos: el Rector puede devolverlos al Secretario con un motivo
ALTER TABLE `titulo` MODIFY `estado`
  enum('Pendiente','Devuelto','Emitido','Firmado','Anulado') NOT NULL DEFAULT 'Pendiente';
ALTER TABLE `titulo` ADD COLUMN `motivo_devolucion` varchar(500) DEFAULT NULL;

-- 4) Auditoría por universidad (el Administrador Local solo ve la suya)
ALTER TABLE `auditoria` ADD COLUMN `id_universidad` int(11) DEFAULT NULL;
ALTER TABLE `auditoria` ADD KEY `idx_auditoria_universidad` (`id_universidad`);

-- Los Secretarios (antes Funcionarios) y Rectores sin universidad no verán datos
-- hasta que el Administrador Local / General les asigne una:
SELECT `id_usuario`, `nombre`, `correo`, `rol` FROM `usuario`
 WHERE `rol` IN ('Administrador Local','Secretario','Rector') AND `id_universidad` IS NULL;
