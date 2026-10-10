# Rama `feat/azure-correo-imagenes`

Dos funcionalidades sobre lo que ya estaba en `dev`: **envío de correos** con Azure
Communication Services y **almacenamiento de imágenes** con Azure Blob Storage.

Ambas quedaron como servicios genéricos, no atados a usuarios ni a productos, para que se
reutilicen en lo que venga. El README original del proyecto sigue intacto en `dev` y `main`.

Probado contra Azure real: correo recibido en bandeja y una imagen de 2.9 MB servida desde
el contenedor con URL pública.

---

## Puesta en marcha

```bash
cp .env.ejemplo .env     # y rellenar los valores
./mvnw spring-boot:run
```

Swagger queda en `http://localhost:8080/swagger-ui.html`.

Toda la configuración sale del `.env`, que no se versiona. `application.properties` solo
tiene marcadores `${VARIABLE}`, así que no hay una sola credencial en el código.

Spring Boot no lee `.env` por sí solo, así que hay un `DotEnvPostProcessor` que lo carga
antes de resolver las propiedades. Se agrega al final de las fuentes, de modo que una
variable real del sistema siempre gana sobre el archivo: en producción se inyectan por
entorno sin tocar nada.

### Base de datos para pruebas

```bash
docker compose -f docker-compose.dev.yml up -d
```

Levanta PostgreSQL 16 en el puerto **5433**, para no chocar con una instalación local en el
5432. Las credenciales salen de un `.env` junto al compose.

`RolSeeder` crea `ADMIN`, `CAJERO`, `PRODUCCION` y `CLIENTE` al arrancar si no existen. Sin
esto el registro falla en una base nueva, porque la tabla `roles` arranca vacía. Es
idempotente, no estorba si ya están creados.

---

## Cómo reutilizar los servicios

Esta es la parte que importa si vas a agregar algo parecido.

### Guardar imágenes de cualquier cosa

`AlmacenamientoService` no sabe nada de productos: recibe la carpeta como parámetro. Para
imágenes de categoría, por ejemplo:

```java
@Service
@RequiredArgsConstructor
public class CategoriaImagenService {

    private final CategoriaRepository categoriaRepository;
    private final AlmacenamientoService almacenamiento;

    @Transactional
    public void subir(Integer id, MultipartFile archivo) {
        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La categoria no existe."));

        String blobAnterior = categoria.getImagenBlob();

        var subido = almacenamiento.subirImagen(archivo, "categorias/" + id);

        categoria.setImagenBlob(subido.nombreBlob());
        categoria.setImagenUrl(subido.url());
        categoriaRepository.save(categoria);

        almacenamiento.eliminar(blobAnterior);   // se borra despues de guardar
    }
}
```

El servicio ya se encarga de validar el tipo y el tamaño, generar el nombre y poner las
cabeceras de caché. Solo hay que agregar las dos columnas a la entidad (`imagenUrl` e
`imagenBlob`) y exponer `imagenUrl` en el *response*.

Fijate en el orden del borrado: primero se guarda lo nuevo y después se elimina lo viejo.
Si se hiciera al revés y la subida fallara, el producto quedaría sin imagen.

### Enviar cualquier correo

`EmailService` recibe destinatario, asunto y cuerpo. Para notificar un pedido:

```java
@Service
@RequiredArgsConstructor
public class NotificacionPedidoService {

    private final EmailService emailService;
    private final PlantillaCorreo plantilla;

    public void avisarListo(Pedido pedido) {
        emailService.enviar(
                pedido.getUsuario().getEmail(),
                "Tu pedido " + pedido.getCodigo() + " esta listo",
                plantilla.pedidoListo(pedido)
        );
    }
}
```

La plantilla se agrega en `PlantillaCorreo`, que ya tiene el armazón HTML común:

```java
public String pedidoListo(Pedido pedido) {
    return base("""
            <h2>Tu pedido esta listo</h2>
            <p>Pasa a retirarlo cuando quieras.</p>
            """.formatted(/* ... */));
}
```

Dos cosas a tener en cuenta: el envío corre en otro hilo (`@Async`), así que no retrasa la
respuesta HTTP y tampoco propaga el error — si falla, queda en el log. Y si vas a meter en
el HTML algo que escribió el usuario, pasalo por `HtmlUtils.htmlEscape` como se hace con el
nombre en `verificacionCuenta`, o podría inyectar etiquetas en el correo.

Si no hay credenciales de Azure configuradas, el correo no se envía y el cuerpo completo se
escribe en el log. Eso permite probar el flujo sin cuenta: de ahí se saca el enlace.

---

## Endpoints nuevos

```
POST   /auth/registro            registro publico de clientes
GET    /auth/verificar?token=    destino del enlace del correo
POST   /auth/reenviar            genera un enlace nuevo
POST   /productos/{id}/imagen    multipart, campo "archivo"
DELETE /productos/{id}/imagen
```

### Flujo del registro

1. `POST /auth/registro` crea el usuario con `activo = false`
2. Se genera un token aleatorio de 32 bytes y se guarda **su hash** en `tokens_verificacion`
3. Se envía el correo con el enlace a `GET /auth/verificar`
4. Al abrirlo: se valida, se pone `activo = true` y se redirige a `app.url-frontend`

El enlace apunta a esta API y no al frontend a propósito, para que funcione sin depender de
que el cliente esté desplegado.

Cuando se implemente el login, tiene que rechazar a los usuarios con `activo = false`.

---

## Decisiones de seguridad

| Decisión | Motivo |
| --- | --- |
| Contraseñas con BCrypt factor 12 | Se guardaban en texto plano. El cifrado está en `UsuarioMapper`, el único punto de creación, así que cubre el registro y el alta desde el panel |
| En la base va el hash del token, no el token | Si alguien lee la tabla no puede activar cuentas con lo que encuentre |
| Token de un solo uso y con vencimiento | 24 h configurables; al reenviar se invalida el anterior |
| `RegistroRequest` no acepta `rolId` ni `activo` | Los fija el servidor. Si vinieran del cliente, cualquiera se daría de alta como administrador |
| La imagen se valida por sus primeros bytes | El `Content-Type` y la extensión los manda el cliente y se pueden falsificar; un `.php` renombrado a `.jpg` pasaría el filtro |
| El nombre del blob lo genera el servidor | Usar el del cliente permitiría sobrescribir otros blobs o colar rutas con `../` |
| Mensaje único en credenciales incorrectas | Distinguir correo de contraseña permite averiguar qué cuentas existen |
| Credenciales fuera del repositorio | Todo por `.env`, que está en `.gitignore` |

Falta autenticación: no hay login ni Spring Security todavía, así que estos endpoints están
abiertos. Cuando se agregue, `/productos/{id}/imagen` debe quedar restringido a `ADMIN`.

---

## Qué se cambió de lo que ya estaba

Lo nuevo va en archivos propios. De lo ajeno se tocó lo mínimo:

| Archivo | Cambio |
| --- | --- |
| `pom.xml` | SDK de Azure por BOM, `spring-security-crypto` y `spring-boot-starter-test` |
| `application.properties` | Todos los valores pasan a marcadores `${VARIABLE}` |
| `Producto` | Dos columnas: `imagenUrl` e `imagenBlob` |
| `ProductoResponse` y `ProductoMapper` | Exponen `imagenUrl` |
| `UsuarioMapper` | Cifra la contraseña con BCrypt |
| `RolRepository` | Método `findByNombre` |
| `.gitignore` | `.env` y configuración local |

Los endpoints de imagen van en `ProductoImagenController`, aparte, para no modificar
`ProductoController`.

El manejador de excepciones **no captura `RuntimeException`** a propósito: los servicios que
ya existían la usan para sus errores, y capturarla cambiaría la respuesta de endpoints que
no tienen nada que ver con esto.

### Dos fallos que venían de antes

**El `pom.xml` no tenía `spring-boot-starter-test`** aunque `PanaderiaApplicationTests.java`
ya existía. Eso rompía cualquier comando de Maven que compile pruebas, incluido
`spring-boot:run`. Agregarlo era necesario para poder arrancar.

**La contraseña de la base estaba en el repositorio**, en `application.properties`. Ahora es
`${DB_PASSWORD}`.

También se quitó `src/main.tar.gz`, 25 KB de un empaquetado que quedó versionado.

---

## Pendientes

1. Autenticación y login, que debe respetar `activo = false`
2. Restringir los endpoints de imagen a `ADMIN`
3. Registro DMARC en el dominio, para mejorar la entregabilidad
4. `APP_URL_PUBLICA` tiene que ser la URL real al desplegar, o los enlaces del correo solo
   funcionarán en local
5. El README del equipo menciona Flyway, Spring Security, JasperReports y Testcontainers,
   que todavía no están en el `pom.xml`. También dice Java 21 y Spring Boot 3.5, mientras el
   proyecto corre sobre Java 17 y Spring Boot 4.1.1
