ALTER TABLE productos ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE pedidos ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
UPDATE usuarios SET activo = FALSE
WHERE correo = 'admin@gmail.com' AND contrasena = '$2a$10$mMMCZR5XNl0cPZCatDPBlONjwJmSQwpKy15O8Z/JQ7ZvhsOo1it4y';
