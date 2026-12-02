-- Cambia la contraseña de las cuentas de prueba (antes 123456) a: 1234556aA.
-- Ejecutar una sola vez sobre una base ya creada (las instalaciones nuevas con titulos.sql ya la traen).
UPDATE `usuario`
   SET `password` = '$2a$10$/kiCysnEzPUF9TwA1iUReObkAmCMfc2LMJx0RS10ELoKutBIQhWvm'
 WHERE `correo` IN ('prueba2@gmail.com', 'prueba@gmail.com', 'graduado@gmail.com', 'local@gmail.com', 'secretario@gmail.com');
