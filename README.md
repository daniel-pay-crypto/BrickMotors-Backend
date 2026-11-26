# BrickMotors-Backend

API REST de la tienda Brick Motors, desarrollada con Spring Boot, JPA, Flyway y PostgreSQL.

## Ejecutar

Desde `ms-usuarios`, configurar `DB_URL` (JDBC de PostgreSQL), `DB_USER` y `DB_PASS`. Ejecutar `./mvnw spring-boot:run` con Java 21. En Windows se puede usar `mvnw.cmd`. El puerto predeterminado es 8081. Flyway aplica las migraciones al arrancar.

Para HTTP local, usar `COOKIE_SECURE=false`. En producción se requiere HTTPS. La cookie es HttpOnly, Secure y SameSite Strict por defecto. Configurar `BRICK_JWT_SECRET` con una clave aleatoria Base64 de al menos 32 bytes para usar una clave estable. Si se omite, el proceso genera una clave aleatoria. Las sesiones y los carritos se guardan en la sesión del servidor y expiran tras 30 minutos de inactividad. Un reinicio requiere volver a ingresar. El límite absoluto de autenticación es de ocho horas.

## Roles y sesión

El registro público asigna CLIENTE. Para habilitar el primer administrador, registrar una cuenta propia y asignarle ADMIN mediante una operación de administración de la base de datos. La migración V3 desactiva la cuenta inicial si conserva el hash de la contraseña de demostración.

El login valida BCrypt, reemplaza la sesión anterior y conserva el carrito del visitante. Devuelve el usuario y un JWT de diez minutos. Para operaciones protegidas se envían el JWT en Authorization Bearer y la cookie de sesión. El servidor comprueba la firma, emisor, expiración, titular, vínculo de sesión y rol vigente. Renovar y cerrar sesión requieren la cabecera X-Brick-Client. CORS acepta orígenes explícitos configurados en CORS_ALLOWED_ORIGINS.

## Recursos

La documentación interactiva está en `/swagger-ui.html` y la especificación en `/v3/api-docs`. Las rutas siguientes usan el prefijo `/api/v1`.

| Recurso | Operaciones | Acceso |
|---|---|---|
| usuarios | POST registro, login, renovar y salir | Público, con sesión válida para renovar |
| usuarios y usuarios/personal | GET, POST personal, PUT, DELETE | Administrador |
| productos y categorias | GET lista o detalle, POST, PUT, DELETE | Lectura pública, escritura del personal |
| carrito | GET, PUT por producto, DELETE por producto o completo | Carrito de la sesión |
| carrito/confirmar | POST | Cliente o personal autenticado |
| pedidos | POST, GET lista y detalle, PATCH estado | Pedidos propios para clientes, gestión global para personal |
| contacto | POST, GET, PATCH leído, DELETE | Envío público, gestión por personal |

El servidor crea el pedido y sus detalles en una transacción. Guarda el precio, descuento y nombre de cada producto en el momento de compra. El bloqueo optimista protege el stock y los cambios de estado concurrentes. Cancelar un pedido devuelve el stock. Los datos de usuarios, productos, categorías, pedidos y contacto se conservan en la base de datos.

## Pruebas

Ejecutar `./mvnw test`. Las pruebas de integración aplican las migraciones en una base H2 con compatibilidad PostgreSQL. La prueba de navegador del repositorio frontend permite verificar el flujo completo con PostgreSQL.
